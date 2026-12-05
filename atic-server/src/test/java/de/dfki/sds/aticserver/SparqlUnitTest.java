package de.dfki.sds.aticserver;

import de.dfki.sds.atic.ac.User;
import de.dfki.sds.atic.ac.UserGroupManagement;
import de.dfki.sds.atic.conf.ConfigLoader;
import de.dfki.sds.atic.jenatic.InvocationContext;
import de.dfki.sds.aticsqlite.SqliteAticDatasetGraph;
import de.dfki.sds.aticsqlite.SqliteAticGraph;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.net.Socket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.apache.jena.query.Dataset;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.query.TxnType;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.update.UpdateExecutionFactory;
import org.apache.jena.update.UpdateFactory;
import org.apache.jena.update.UpdateRequest;
import org.apache.jena.vocabulary.RDF;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the SPARQL endpoint and query abort feature.
 */
public class SparqlUnitTest {

    private static Path tempDir;
    private static AticConfig appConfig;
    private static AticServer server;

    @BeforeEach
    public void setUp() throws Exception {
        System.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "error");

        tempDir = Files.createTempDirectory("atic-test-sparql-");
        System.setProperty("user.dir", tempDir.toAbsolutePath().toString());

        String[] args = new String[]{
            "--home", tempDir.toAbsolutePath().toString(),
            "--no-print.log"
        };

        appConfig = ConfigLoader.load(AticConfig.class, args);
        server = new AticServer(appConfig);

        server.init();
    }

    @AfterEach
    public void tearDown() {
        server.close();
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private String loginAsAdmin() throws IOException, InterruptedException {
        File passwordsFile = new File(server.getDataFolder(), "passwords.json.generated");
        JSONObject passwords = new JSONObject(
                org.apache.commons.io.FileUtils.readFileToString(
                        passwordsFile, StandardCharsets.UTF_8));

        String username = "admin";
        String password = passwords.getString(username);
        String form = "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + appConfig.getHost() + ":"
                        + appConfig.getPort() + "/auth/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        return new JSONObject(response.body()).getString("access_token");
    }

    /** Insert a small dataset via the SPARQL Update endpoint so SELECT queries have data. */
    private void seedGraph(String host, int port, String token) throws Exception {
        String update = "INSERT DATA { "
                + "<urn:test:alice> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://xmlns.com/foaf/0.1/Person> . "
                + "<urn:test:alice> <http://xmlns.com/foaf/0.1/name> \"Alice\" . "
                + "<urn:test:alice> <http://www.w3.org/2000/01/rdf-schema#label> \"Alice Smith\" . "
                + "<urn:test:bob>   <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://xmlns.com/foaf/0.1/Person> . "
                + "<urn:test:bob>   <http://xmlns.com/foaf/0.1/name> \"Bob\" . "
                + "}";

        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://" + host + ":" + port + "/update"))
                        .header("Authorization", "Bearer " + token)
                        .header("Content-Type", "application/sparql-update")
                        .POST(HttpRequest.BodyPublishers.ofString(update))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertEquals(204, response.statusCode(),
                "SPARQL Update to seed graph should succeed");
    }

    /** Insert a small dataset directly via the dataset graph (no auth needed). */
    private void seedGraphDirectly() {
        String updateStr = "INSERT DATA { "
                + "<urn:test:alice> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://xmlns.com/foaf/0.1/Person> . "
                + "<urn:test:alice> <http://xmlns.com/foaf/0.1/name> \"Alice\" . "
                + "<urn:test:alice> <http://www.w3.org/2000/01/rdf-schema#label> \"Alice Smith\" . "
                + "<urn:test:bob>   <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://xmlns.com/foaf/0.1/Person> . "
                + "<urn:test:bob>   <http://xmlns.com/foaf/0.1/name> \"Bob\" . "
                + "}";

        Dataset dataset = DatasetFactory.wrap(server.getDatasetGraph());
        UpdateRequest updateRequest = UpdateFactory.create(updateStr);

        server.getDatasetGraph().begin(TxnType.WRITE);
        try {
            UpdateExecutionFactory.create(updateRequest, dataset).execute();
            server.getDatasetGraph().commit();
        } catch (Exception e) {
            server.getDatasetGraph().abort();
            throw new RuntimeException("Failed to seed graph", e);
        } finally {
            server.getDatasetGraph().end();
        }
    }

    // ------------------------------------------------------------------
    // connection
    // ------------------------------------------------------------------

    @Test
    public void testSparqlServerConnection() {
        String host = appConfig.getHost();
        int port = appConfig.getPort();

        try (Socket socket = new Socket(host, port)) {
            assertTrue(socket.isConnected(), "Socket should be connected to SPARQL server");
        } catch (Exception e) {
            fail("Could not connect to server at " + host + ":" + port + " -> " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // SELECT queries
    // ------------------------------------------------------------------

    @Test
    public void testSelectQuery() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        String query = "PREFIX foaf: <http://xmlns.com/foaf/0.1/> "
                + "SELECT ?name WHERE { ?s foaf:name ?name } LIMIT 10";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/sparql-results+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode(), "Expected HTTP 200");

        JSONObject body = new JSONObject(response.body());

        // Verify JSON structure
        assertTrue(body.has("results"), "Response should have 'results' key");
        assertTrue(body.has("head"), "Response should have 'head' key");

        JSONObject results = body.getJSONObject("results");
        assertTrue(results.has("bindings"), "Results should have 'bindings'");

        List<?> bindings = results.getJSONArray("bindings").toList();
        assertFalse(bindings.isEmpty(), "Should have at least one result row");

        // Check that we got name values
        java.util.Map<?, ?> firstBinding = (java.util.Map<?, ?>) bindings.get(0);
        assertTrue(firstBinding.containsKey("name"), "First binding should have 'name' variable");
    }

    @Test
    public void testSelectQueryReturnsQueryId() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        String query = "SELECT * { ?s ?p ?o } LIMIT 1";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/sparql-results+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());

        String queryId = response.headers().firstValue(AticHeaders.QUERY_ID).orElse(null);
        assertNotNull(queryId, "Response should contain Atic-Query-Id header");
        // Should be a valid UUID
        UUID.fromString(queryId);
    }

    @Test
    public void testSelectWithCustomPrefixes() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        String query = "PREFIX ex: <http://example.org/> "
                + "SELECT (COUNT(?s) AS ?count) WHERE { ?s a ex:Person }";

        // Should return results without error (even if count is 0)
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/sparql-results+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        JSONObject body = new JSONObject(response.body());
        List<?> bindings = body.getJSONObject("results").getJSONArray("bindings").toList();
        assertEquals(1, bindings.size(), "COUNT query should return exactly one row");
    }

    // ------------------------------------------------------------------
    // ASK queries
    // ------------------------------------------------------------------

    @Test
    public void testAskQuery() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        String query = "ASK WHERE { <urn:test:alice> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://xmlns.com/foaf/0.1/Person> }";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/sparql-results+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());

        JSONObject body = new JSONObject(response.body());
        assertTrue(body.getBoolean("boolean"),
                "ASK should return true for existing foaf:Person");
    }

    @Test
    public void testAskQueryFalse() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        String query = "ASK WHERE { <urn:test:nonexistent> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://xmlns.com/foaf/0.1/Person> }";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/sparql-results+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());

        JSONObject body = new JSONObject(response.body());
        assertFalse(body.getBoolean("boolean"),
                "ASK should return false for non-existing resource");
    }

    // ------------------------------------------------------------------
    // Construct queries
    // ------------------------------------------------------------------

    @Test
    public void testConstructQuery() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        String query = "PREFIX foaf: <http://xmlns.com/foaf/0.1/> "
                + "CONSTRUCT { ?s foaf:name ?name } "
                + "WHERE { ?s foaf:name ?name } LIMIT 1";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/ld+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.contains("application/ld+json"),
                "Construct response should be JSON-LD, got: " + contentType);

        // Verify response is parseable as RDF
        Model model = ModelFactory.createDefaultModel();
        RDFDataMgr.read(model, new StringReader(response.body()), null, Lang.JSONLD);
        assertFalse(model.isEmpty(), "Construct should return some triples");
    }

    // ------------------------------------------------------------------
    // Error handling
    // ------------------------------------------------------------------

    @Test
    public void testMissingQuery() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("query="))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(400, response.statusCode(),
                "Missing query should return 400");
    }

    @Test
    public void testInvalidSyntax() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        String query = "THIS IS NOT VALID SPARQL @@@@";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/sparql-results+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(500, response.statusCode(),
                "Invalid SPARQL syntax should return 500");
        String body = response.body();
        assertTrue(body.contains("SPARQL execution error")
                        || body.toLowerCase().contains("error")
                        || body.toLowerCase().contains("syntax"),
                "Error response should mention error: " + body);
    }

    // ------------------------------------------------------------------
    // Abort endpoint
    // ------------------------------------------------------------------

    @Test
    public void testAbortMissingQueryId() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql:abort"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("queryId="))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(400, response.statusCode(),
                "Empty queryId should return 400");
    }

    @Test
    public void testAbortNonExistentQueryId() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();

        String fakeQueryId = UUID.randomUUID().toString();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql:abort"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "queryId=" + fakeQueryId))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(404, response.statusCode(),
                "Non-existent queryId should return 404");
    }

    @Test
    public void testAbortCompletedQueryId() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        // Execute a fast query and capture its ID
        String query = "SELECT * { ?s ?p ?o } LIMIT 1";

        HttpRequest executeRequest = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/sparql-results+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> executeResponse = HttpClient.newHttpClient()
                .send(executeRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, executeResponse.statusCode());
        String queryId = executeResponse.headers()
                .firstValue(AticHeaders.QUERY_ID).orElse(null);
        assertNotNull(queryId);

        // Now try to abort the already-completed query
        HttpRequest abortRequest = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql:abort"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "queryId=" + queryId))
                .build();

        HttpResponse<String> abortResponse = HttpClient.newHttpClient()
                .send(abortRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(404, abortResponse.statusCode(),
                "Already completed query should return 404 on abort");
    }

    // ------------------------------------------------------------------
    // Real abort scenario
    // ------------------------------------------------------------------

    /**
     * End-to-end test that aborts a running, CPU-intensive SPARQL query.
     *
     * <p>Uses a Cartesian product via six {@code VALUES} clauses (10 values each
     * = 1,000,000 combinations) to ensure the query takes measurable time so
     * the test thread can send an abort request mid-flight.
     *
     * <p>Flow:
     * <ol>
     *   <li>Generate a known UUID (test-only {@code _test_queryId} param)</li>
     *   <li>Start the slow query in a background thread</li>
     *   <li>Wait ~1.5 s for Jena to enter result consumption</li>
     *   <li>Call {@code /sparql:abort} with the known ID</li>
     *   <li>Verify the abort endpoint returns 200</li>
     *   <li>Verify the query thread receives 409 (QueryCancelledException → abort)</li>
     * </ol>
     */
    @Test
    public void testAbortRunningQuery() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();

        // ---- Build a CPU-intensive query (10^6 combinations) ----
        StringBuilder sb = new StringBuilder();
        sb.append("SELECT ?v1 ?v2 ?v3 ?v4 ?v5 ?v6 ?result WHERE { ");
        for (int i = 1; i <= 6; i++) {
            sb.append("VALUES ?v").append(i).append(" { ");
            for (int j = 1; j <= 10; j++) {
                sb.append(j).append(" ");
            }
            sb.append("} ");
        }
        sb.append("BIND(?v1 * ?v2 * ?v3 * ?v4 * ?v5 * ?v6 AS ?result) ");
        sb.append("}");
        String query = sb.toString();

        // ---- Known query ID (test-only feature in AticRoutes) ----
        String testQueryId = UUID.randomUUID().toString();

        java.util.concurrent.ExecutorService executor
                = java.util.concurrent.Executors.newSingleThreadExecutor();
        java.util.concurrent.Future<HttpResponse<String>> queryFuture
                = executor.submit(() -> {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                    .header("Authorization", "Bearer " + token)
                    .header("Accept", "application/sparql-results+json")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                                    + "&_test_queryId=" + testQueryId))
                    .build();

            return HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString());
        });

        // ---- Wait for the server to register the query and start executing ----
        Thread.sleep(1500);

        // ---- Abort the running query ----
        HttpRequest abortRequest = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql:abort"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "queryId=" + testQueryId))
                .build();

        HttpResponse<String> abortResponse
                = HttpClient.newHttpClient()
                        .send(abortRequest, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, abortResponse.statusCode(),
                "Abort of running query should return 200");
        assertTrue(abortResponse.body().toLowerCase().contains("aborted"),
                "Abort response should mention aborted: " + abortResponse.body());

        // ---- Wait for the query thread to complete ----
        HttpResponse<String> queryResponse = queryFuture.get(30,
                java.util.concurrent.TimeUnit.SECONDS);

        // The server catches QueryCancelledException and returns 409 (Conflict).
        // The HTTP client receives whatever the server sends as the final status.
        assertTrue(queryResponse.statusCode() == 409
                        || queryResponse.statusCode() == 500,
                "Aborted query should return 409 or 500, got "
                        + queryResponse.statusCode()
                        + " body=" + queryResponse.body().substring(0,
                                Math.min(200, queryResponse.body().length())));

        executor.shutdownNow();
        executor.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
    }

    // ------------------------------------------------------------------
    // Data presence verification
    // ------------------------------------------------------------------

    @Test
    public void testSelectWithNamedGraphs() throws Exception {
        String host = appConfig.getHost();
        int port = appConfig.getPort();
        String token = loginAsAdmin();
        seedGraph(host, port, token);

        // Query using URI with # inside angle brackets (tests the highlighting fix indirectly)
        String query = "PREFIX foaf: <http://xmlns.com/foaf/0.1/> "
                + "SELECT ?name WHERE { ?s <http://xmlns.com/foaf/0.1/name> ?name }";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://" + host + ":" + port + "/sparql"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/sparql-results+json")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        JSONObject body = new JSONObject(response.body());
        List<?> bindings = body.getJSONObject("results")
                .getJSONArray("bindings").toList();
        assertEquals(2, bindings.size(), "Should return both Alice and Bob names");
    }
}
