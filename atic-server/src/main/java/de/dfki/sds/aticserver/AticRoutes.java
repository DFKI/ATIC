package de.dfki.sds.aticserver;

import com.auth0.jwt.exceptions.JWTVerificationException;
import de.dfki.sds.atic.ac.Agent;
import de.dfki.sds.atic.ac.Group;
import de.dfki.sds.atic.ac.Permission;
import de.dfki.sds.atic.ac.PermissionDeniedException;
import de.dfki.sds.atic.ac.Principal;
import de.dfki.sds.atic.ac.PrincipalPermission;
import de.dfki.sds.atic.ac.User;
import de.dfki.sds.atic.ac.UserGroupManagement;
import de.dfki.sds.atic.agent.Attachment;
import de.dfki.sds.atic.agent.Message;
import de.dfki.sds.atic.agent.Session;
import de.dfki.sds.atic.agent.SessionListener;
import de.dfki.sds.atic.conf.ConfigLoader;
import de.dfki.sds.atic.helper.JSONUtils;
import de.dfki.sds.atic.invex.AticCategorizedResults;
import de.dfki.sds.atic.invex.AticQueryResults;
import de.dfki.sds.atic.invex.CategorizedResults;
import de.dfki.sds.atic.invex.QueryOptions;
import de.dfki.sds.atic.invex.QueryResults;
import de.dfki.sds.atic.invex.ScoredID;
import de.dfki.sds.atic.jenatic.AticGraph;
import de.dfki.sds.atic.jenatic.AticVirtualGraph;
import de.dfki.sds.atic.jenatic.AticVirtualGraphResponse;
import de.dfki.sds.atic.jenatic.Fragment;
import de.dfki.sds.atic.jenatic.FragmentSettings;
import de.dfki.sds.atic.jenatic.InvocationContext;
import de.dfki.sds.aticsqlite.BlobGraph;
import de.dfki.sds.aticsqlite.FragmentStorage;
import de.dfki.sds.aticsqlite.FragmentStorage.FragmentSettingsEntry;
import de.dfki.sds.aticsqlite.SqliteAticDatasetGraph;
import de.dfki.sds.aticsqlite.SqliteAticDatasetGraph.OntologyFormat;
import de.dfki.sds.aticsqlite.SqliteAticGraph;
import de.dfki.sds.aticsqlite.VueComponent;
import de.dfki.sds.aticsqlite.bridge.RdfJsonBridge;
import io.javalin.config.RoutesConfig;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.ContentType;
import io.javalin.http.Context;
import io.javalin.http.Cookie;
import io.javalin.http.HandlerType;
import io.javalin.http.HttpStatus;
import io.javalin.http.NotFoundResponse;
import io.javalin.http.UnauthorizedResponse;
import io.javalin.http.UploadedFile;
import io.javalin.http.sse.SseClient;
import jakarta.json.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.apache.commons.io.input.ReaderInputStream;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.apache.jena.graph.Graph;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.query.ARQ;
import org.apache.jena.query.Dataset;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.query.Query;
import org.apache.jena.query.QueryCancelledException;
import org.apache.jena.query.QueryExecution;
import org.apache.jena.query.QueryFactory;
import org.apache.jena.query.ReadWrite;
import org.apache.jena.query.ResultSet;
import org.apache.jena.query.ResultSetFormatter;
import org.apache.jena.query.TxnType;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdfpatch.RDFPatch;
import org.apache.jena.rdfpatch.RDFPatchOps;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RDFFormat;
import org.apache.jena.riot.RDFLanguages;
import org.apache.jena.riot.RDFParser;
import org.apache.jena.sparql.core.Quad;
import org.apache.jena.sparql.graph.GraphFactory;
import org.apache.jena.system.Txn;
import org.apache.jena.update.UpdateExecution;
import org.apache.jena.update.UpdateExecutionFactory;
import org.apache.jena.update.UpdateFactory;
import org.apache.jena.update.UpdateRequest;
import org.apache.jena.vocabulary.RDF;
import org.apache.jena.vocabulary.RDFS;
import org.apache.jena.vocabulary.VOID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.mindrot.jbcrypt.BCrypt;

/**
 * HTTP route registration and handler methods for ATIC.
 * <p>
 * This class is self-contained and can be used with any Javalin instance:
 * <pre>
 *   Javalin javalin = Javalin.create(...);
 *   AticRoutes routes = new AticRoutes(datasetGraph, config);
 *   routes.registerRoutes(javalin.getRoutes());
 * </pre>
 * <p>
 * When used via {@code AticServer}, the {@code init()} method internally creates this class and delegates route registration to it.
 */
public class AticRoutes {

    private static final Logger DEFAULT_LOGGER = Logger.getLogger(AticRoutes.class.getName());

    private Logger logger;

    private final SqliteAticDatasetGraph datasetGraph;
    private final AticConfig config;
    private MoleculeEndpoint moleculeEndpoint;

    /** Tracks running SPARQL queries by their unique ID for abort support. */
    private final ConcurrentHashMap<String, QueryExecution> runningQueries = new ConcurrentHashMap<>();

    /** Tracks query IDs that were explicitly aborted by the user (not timeout). */
    private final ConcurrentHashMap<String, Boolean> explicitlyAborted = new ConcurrentHashMap<>();

    /**
     * Creates a new AticRoutes instance with the given dependencies.
     *
     * @param datasetGraph the RDF dataset graph (must not be null)
     * @param config the ATIC configuration (must not be null)
     */
    public AticRoutes(SqliteAticDatasetGraph datasetGraph, AticConfig config) {
        this(datasetGraph, config, DEFAULT_LOGGER);
    }

    /**
     * Creates a new AticRoutes instance, reusing the given Logger so all log output goes through a single handler chain.
     *
     * @param datasetGraph the RDF dataset graph (must not be null)
     * @param config the ATIC configuration (must not be null)
     * @param logger the Logger to use (reused from AticServer or caller)
     */
    public AticRoutes(SqliteAticDatasetGraph datasetGraph, AticConfig config, Logger logger) {
        this.datasetGraph = Objects.requireNonNull(datasetGraph, "datasetGraph must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.logger = Objects.requireNonNull(logger, "logger must not be null");
    }

    // ==============================
    // Route Registration
    // ==============================
    /**
     * Registers all ATIC HTTP routes on the given {@link RoutesConfig}.
     *
     * @param routes the Javalin routes configuration to register on
     */
    public void registerRoutes(RoutesConfig routes) {
        routes.before("/*", this::authorizationMiddleware);

        routes.get("/", ctx -> ctx.redirect("/app"));
        routes.get("/app", ctx -> ctx.redirect("/app/login.html"));
        routes.get("/app/login.html", this::getAppLogin);

        if (config.isRegistrationEnabled()) {
            routes.post("/auth/register", this::postRegister);
        } else {
            routes.get("/app/reg.html", ctx -> {
                ctx.status(404);
            });
        }

        routes.get("/about", this::getAbout);

        routes.post("/auth/token", this::postToken);
        routes.get("/auth/me", this::getAuthMe);
        routes.post("/auth/logout", this::postLogout);
        routes.put("/auth/password", this::putPassword);
        if (config.isAdminsecretEnabled() || config.isSwitchuserEnabled()) {
            routes.post("/auth/su/{username}", this::postSwitchUser);
        }

        routes.get("/config", this::getAllConfig);
        routes.get("/config/{name}", this::getSingleConfig);

        // SPARQL endpoint (supports GET + POST)
        routes.get("/sparql", this::handleSparql);
        routes.post("/sparql", this::handleSparql);
        // SPARQL abort endpoint
        routes.post("/sparql:abort", this::handleSparqlAbort);
        // SPARQL update endpoint
        routes.post("/update", this::handleSparqlUpdate);

        routes.get("/invex", this::handleInvex);
        routes.query("/invex", this::handleInvex);
        routes.get("/invex/health", this::getInvexHealth);
        routes.post("/invex/rebuild", this::postInvexRebuild);

        routes.patch("/dataset", this::patchDataset);

        // Share/Unshare Graphs
        routes.post("/graph/share", this::postShareGraphs);
        routes.delete("/graph/share", this::deleteShareGraphs);
        routes.get("/graph/access", this::getGraphAccess);

        // Share/Unshare Resources
        routes.post("/resource/share", this::postShareResources);
        routes.delete("/resource/share", this::deleteShareResources);
        routes.get("/resource/access", this::getResourceAccess);

        routes.get("/graph", this::getGraph);
        routes.post("/graph", this::postGraph);
        routes.delete("/graph/{uri}", this::deleteGraph);
        routes.post("/graph/derived-ontology", this::postDerivedOntology);
        routes.post("/graph/derived-bridge-template", this::postDerivedBridgeTemplate);

        routes.post("/rml/execution", this::postRmlExecution);

        routes.post("/querylogger:enable", this::postQueryLoggerEnable);
        routes.post("/querylogger:disable", this::postQueryLoggerDisable);

        routes.post("/agent:enable", this::postAgentEnable);
        routes.post("/agent:disable", this::postAgentDisable);

        routes.post("/session", this::postSessionAdd);
        routes.post("/session/{agentUsername}/{sessionId}/messages", this::postSessionMessage);
        routes.sse("/session/{agentUsername}/{sessionId}/stream", this::sessionStream);
        routes.get("/session", this::getSessionList);
        routes.get("/session/{agentUsername}/{sessionId}", this::getSessionGet);
        routes.delete("/session/{agentUsername}/{sessionId}", this::postSessionRemove);
        routes.put("/session/{agentUsername}/{sessionId}/title", this::putSessionTitle);

        routes.post("/upload", this::postUpload);

        // =========================================================================
        //  BlobGraph endpoints
        // =========================================================================
        routes.post("/blob", this::postBlobUpload);
        routes.get("/blob", this::getBlobList);
        routes.get("/blob/serve/*", this::serveBlob);
        routes.get("/blob/{path*}", this::getBlobUri);
        routes.delete("/blob", this::deleteBlobs);
        routes.put("/blob/rename", this::putBlobRename);
        routes.post("/blob/copy", this::postBlobCopy);
        routes.post("/blob/paste", this::postBlobPaste);
        routes.post("/blob/move", this::postBlobMove);

        routes.get("/user", this::getQueryUser);
        routes.get("/users", this::getUsers);
        routes.get("/agents", this::getAgents);
        routes.get("/principal", this::getQueryPrincipal);

        // Fragment Settings CRUD
        routes.post("/fragment/settings", this::postFragmentSettings);
        routes.get("/fragment/settings", this::getFragmentSettings);
        routes.get("/fragment/settings/all", this::getFragmentSettingsAll);
        routes.delete("/fragment/settings", this::deleteFragmentSettings);

        routes.post("/vue-components", this::postVueComponent);
        routes.get("/vue-components", this::getVueComponents);
        routes.delete("/vue-components", this::deleteVueComponent);
        routes.get("/vue-sandbox/*", this::getVueSandbox);
        routes.get("/vue-components/zip", this::getVueComponentsZip);

        // Fragment by URI (builds fragment using current settings)
        routes.get("/fragment/{uri}", this::getFragment);

        routes.get("/vkg/{uri}/**", this::handleVirtualGraphRequest);

        routes.get("/bridge", this::handleBridge); // TODO GET is legacy, is done by QUERY
        routes.query("/bridge", this::handleBridge);
        routes.post("/bridge", this::handleBridge);
        routes.put("/bridge", this::handleBridge);
        routes.patch("/bridge", this::handleBridge);
        routes.delete("/bridge", this::handleBridge);

        initMoleculeEndpoint(routes);
        initCDCE(routes);
    }

    // ==============================
    // Configuration-Driven CRUD Endpoints (CDCE)
    // ==============================
    private void initCDCE(RoutesConfig routes) {
        File cdceFolder = new File(config.home, "cdce");
        if (!cdceFolder.exists() || !cdceFolder.isDirectory()) {
            logger.warning("CDCE folder not found: " + cdceFolder.getAbsolutePath());
            return;
        }

        String resourcePath = "/de/dfki/sds/aticserver/cdce/";
        List<String> resourceNames = List.of("rml-project.yml");
        for (String resourceName : resourceNames) {
            logger.info("Load CDCE config from resources: " + resourceName);
            ConfigDrivenCrudEndpoints cdce = new ConfigDrivenCrudEndpoints(resourcePath + resourceName);
            cdce.register(routes, config.cdceEndpointPath, datasetGraph);
        }

        File[] files = cdceFolder.listFiles();
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file.isFile() && file.getName().endsWith(".yml")) {
                logger.info("Found CDCE config: " + file.getAbsolutePath());
                ConfigDrivenCrudEndpoints cdce = new ConfigDrivenCrudEndpoints(file);
                cdce.register(routes, config.cdceEndpointPath, datasetGraph);
            }
        }
    }

    private void initMoleculeEndpoint(RoutesConfig routes) {
        moleculeEndpoint = new MoleculeEndpoint();
        moleculeEndpoint.register(routes, "", datasetGraph);
    }

    // ==============================
    // Static utility (called from AticServer for backward compatibility)
    // ==============================
    /**
     * Static wrapper for backward compatibility. AticServer.transferContext() delegates to this method.
     */
    /*package*/ static void transferContext(Context javalinContext, org.apache.jena.sparql.util.Context jenaContext) {
        int userId = javalinContext.attribute("user.id");
        jenaContext.put(InvocationContext.USER_ID, userId);

        int primaryGroupId = javalinContext.attribute("user.primaryGroupId");
        jenaContext.put(InvocationContext.PRIMARY_GROUP_ID, primaryGroupId);

        Set<Integer> groupIds = new HashSet<>();
        List<Map> groups = javalinContext.attribute("user.groups");
        for (Map group : groups) {
            groupIds.add((int) group.get("id"));
        }
        jenaContext.put(InvocationContext.GROUP_IDS, groupIds);
    }

    /**
     * Converts a Javalin context to an ATIC InvocationContext.
     */
    /*package*/ static InvocationContext fromJavalinContext(Context ctx) {
        InvocationContext.Builder builder = new InvocationContext.Builder();

        int userId = ctx.attribute("user.id");
        builder.userId(userId);

        int primaryGroupId = ctx.attribute("user.primaryGroupId");
        builder.primaryGroupId(primaryGroupId);

        List<Map> groups = ctx.attribute("user.groups");
        for (Map group : groups) {
            builder.addGroupId((int) group.get("id"));
        }

        return builder.build();
    }

    // ==============================
    // HTTP Handlers
    // ==============================
    private void getAppLogin(Context ctx) throws IOException {
        InputStream is = AticRoutes.class.getResourceAsStream(
                "/de/dfki/sds/aticserver/www/app/login.html"
        );

        String html = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        html = html.replace("{{instanceName}}", config.instanceName);

        ctx.html(html);
    }

    private void getAbout(Context ctx) throws IOException {
        StringBuilder sb = new StringBuilder();
        
        sb.append(Main.ASCII_LOGO).append("\n");
        sb.append("https://github.com/DFKI/ATIC").append("\n\n");
        
        sb.append("== Instance ==\n\n");
        sb.append("Instance Name: ").append(config.instanceName).append("\n");
        sb.append("Home: ").append(config.home.getAbsolutePath()).append("\n");
        sb.append("\n");
        
        sb.append("== Build ==\n\n");
        sb.append("Version: ").append(Utils.getVersion()).append("\n");
        sb.append("Commit: ").append(Utils.getGitHash()).append("\n");
        sb.append("Build Date: ").append(Utils.getBuildDate()).append("\n");
        sb.append("\n");
        
        sb.append("== Runtime ==\n\n");
        sb.append("Uptime: ").append(AticServer.getUptime()).append(" (since ").append(AticServer.getStartTime()).append(")\n");
        sb.append("Memory: ").append(Utils.getMemoryUsage()).append("\n");
        sb.append("Java: ").append(Utils.getJavaVersion()).append(" (").append(Utils.getOsName()).append(" ").append(Utils.getOsVersion()).append(")\n");
        sb.append("\n");
        
        ctx.contentType(ContentType.TEXT_PLAIN);
        ctx.result(sb.toString());
    }

    // ---------- graph ----------
    private void getGraph(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);

        boolean showTriples = ctx.queryParamMap().containsKey("triples");
        boolean showPermissions = ctx.queryParamMap().containsKey("permissions");

        try {
            Graph result = GraphFactory.createDefaultGraph();

            Txn.executeRead(datasetGraph, () -> {
                List<Node> graphs = new ArrayList<>();

                try {
                    SqliteAticGraph defaultGraph = (SqliteAticGraph) datasetGraph.getDefaultGraph(ictx);
                    graphs.add(defaultGraph.asNodes().get(0));
                } catch (PermissionDeniedException e) {
                    // ignore
                }

                Iterator<Node> it = datasetGraph.listGraphNodes(ictx);
                while (it.hasNext()) {
                    graphs.add(it.next());
                }

                Map<String, Permission> permissions = Map.of();
                if (showPermissions) {
                    Set<String> graphUris = graphs.stream()
                            .map(Node::getURI)
                            .collect(Collectors.toSet());
                    permissions = datasetGraph.listGraphPermissions(graphUris, ictx);
                }

                Node container = NodeFactory.createBlankNode();

                for (Node graph : graphs) {
                    result.add(container, RDF.type.asNode(), RDFS.Container.asNode());
                    result.add(container, RDFS.member.asNode(), graph);
                    result.add(graph, RDF.type.asNode(), VOID.Dataset.asNode());

                    if (showTriples) {
                        AticGraph g = datasetGraph.getGraph(graph, ictx);
                        result.add(graph, VOID.triples.asNode(), NodeFactory.createLiteralByValue(g.size(ictx)));
                    }

                    if (showPermissions) {
                        Permission perm = permissions.get(graph.getURI());
                        if (perm != null) {
                            result.add(graph, NodeFactory.createURI("urn:atic:permission"), perm.asNode());
                            result.add(perm.asNode(), RDFS.label.asNode(), NodeFactory.createLiteralString(perm.toString()));
                        }
                    }
                }
            });

            StringWriter writer = new StringWriter();
            RDFDataMgr.write(writer, result, RDFFormat.JSONLD11_PRETTY);
            String jsonld = writer.toString();

            String frameCfg = """
                    {
                      "@context": {
                        "rdfs": "http://www.w3.org/2000/01/rdf-schema#",
                        "void": "http://rdfs.org/ns/void#",
                        "items": {
                          "@id": "http://www.w3.org/2000/01/rdf-schema#member",
                          "@container": "@set"
                        },
                        "triples": {
                          "@id": "void:triples",
                          "@type": "xsd:integer"
                        }
                      },
                      "@type": "rdfs:Container",
                      "items": {
                        "@embed": "@always",
                        "@default": []
                      }
                    }
                    """;

            com.apicatalog.jsonld.document.JsonDocument input = com.apicatalog.jsonld.document.JsonDocument.of(
                    jakarta.json.Json.createReader(new StringReader(jsonld)).read()
            );
            com.apicatalog.jsonld.document.JsonDocument frame = com.apicatalog.jsonld.document.JsonDocument.of(
                    jakarta.json.Json.createReader(new StringReader(frameCfg)).read()
            );
            JsonObject framed = com.apicatalog.jsonld.JsonLd.frame(input, frame).get();

            ctx.contentType("application/ld+json");
            ctx.result(framed.toString());

        } catch (Exception e) {
            ctx.status(500).json(Map.of(
                    "success", false,
                    "error", "Failed to list graphs"
            ));
        }
    }

    private void postGraph(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);

        try {
            Node graphNode;

            if (ctx.body().isBlank()) {
                graphNode = Txn.calculateWrite(datasetGraph, ()
                        -> datasetGraph.addGraph(Graph.emptyGraph, ictx));
            } else {
                JSONObject body = new JSONObject(ctx.body());
                String graphNameStr = body.optString("graph", null);
                if (graphNameStr == null || graphNameStr.isBlank()) {
                    ctx.status(400).json(Map.of("success", false, "error", "Missing graph name"));
                    return;
                }
                graphNode = NodeFactory.createURI(graphNameStr);

                String method = body.optString("method", null);
                JSONObject config = body.optJSONObject("config");

                if (method != null && config != null) {
                    Txn.executeWrite(datasetGraph, ()
                            -> datasetGraph.addVirtualGraph(graphNode, method, config, ictx));
                } else {
                    Txn.executeWrite(datasetGraph, ()
                            -> datasetGraph.addGraph(graphNode, Graph.emptyGraph, ictx));
                }
            }

            ctx.header("Location", "/graph/" + URLEncoder.encode(graphNode.getURI(), StandardCharsets.UTF_8));
            ctx.header(AticHeaders.RESOURCE_URI, graphNode.getURI());
            ctx.status(201).json(Map.of("success", true, "graph", graphNode.getURI()));

        } catch (Exception e) {
            ctx.status(500).json(Map.of("success", false, "error", "Failed to create graph"));
        }
    }

    private void deleteGraph(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);

        try {
            String graphNameStr = ctx.pathParam("uri");
            if (graphNameStr == null || graphNameStr.isBlank()) {
                ctx.status(400).json(Map.of("success", false, "error", "Missing 'uri' parameter"));
                return;
            }
            Node graphNode = NodeFactory.createURI(graphNameStr);

            Txn.executeWrite(datasetGraph, () -> {
                try {
                    datasetGraph.removeGraph(graphNode, ictx);
                    ctx.json(Map.of("success", true, "graph", graphNameStr));
                } catch (IllegalArgumentException e) {
                    ctx.status(HttpStatus.BAD_REQUEST).json(Map.of("success", false, "error", e.getMessage()));
                }
            });

        } catch (Exception e) {
            ctx.status(500).json(Map.of("success", false, "error", "Failed to delete graph"));
        }
    }

    // ---------- graph helpers for sorted ontology output ----------
    private static int category(Triple t) {
        Node predicate = t.getPredicate();
        Node object = t.getObject();

        if (predicate.equals(RDF.type.asNode())) {
            String objUri = object.getURI();
            if ("http://www.w3.org/2002/07/owl#Class".equals(objUri)
                    || "http://www.w3.org/2000/01/rdf-schema#Class".equals(objUri)) {
                return 0;
            }
            if ("http://www.w3.org/2002/07/owl#ObjectProperty".equals(objUri)
                    || "http://www.w3.org/2002/07/owl#DatatypeProperty".equals(objUri)
                    || "http://www.w3.org/2002/07/owl#FunctionalProperty".equals(objUri)
                    || "http://www.w3.org/2002/07/owl#InverseFunctionalProperty".equals(objUri)
                    || "http://www.w3.org/2002/07/owl#SymmetricProperty".equals(objUri)
                    || "http://www.w3.org/2002/07/owl#AsymmetricProperty".equals(objUri)
                    || "http://www.w3.org/2002/07/owl#TransitiveProperty".equals(objUri)
                    || "http://www.w3.org/1999/02/22-rdf-syntax-ns#Property".equals(objUri)) {
                return 1;
            }
        }
        return 2;
    }

    private static String nodeKey(Node node) {
        if (node.isURI()) {
            return "U:" + node.getURI();
        }
        if (node.isBlank()) {
            return "B:" + node.getBlankNodeLabel();
        }
        if (node.isLiteral()) {
            return "L:" + node.getLiteralLexicalForm()
                    + "|lang=" + Objects.toString(node.getLiteralLanguage(), "")
                    + "|datatype=" + Objects.toString(node.getLiteralDatatypeURI(), "");
        }
        return node.toString();
    }

    private void postDerivedOntology(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject jsonConf = new JSONObject(ctx.body());

        String uri = jsonConf.getString("uri");
        OntologyFormat format = OntologyFormat.valueOf(jsonConf.getString("format").toUpperCase());
        String prefix = jsonConf.getString("prefix");
        String iri = jsonConf.getString("iri");

        Graph ontology = datasetGraph.calculateRead(() -> {
            AticGraph graph = datasetGraph.getGraph(NodeFactory.createURI(uri), ictx);
            return datasetGraph.deriveOntologyFromABox(graph, prefix, iri, format, ictx);
        });

        ctx.contentType("text/turtle");
        Comparator<Triple> classFirst = Comparator
                .comparing((Triple t) -> category(t))
                .thenComparing(t -> nodeKey(t.getSubject()))
                .thenComparing(t -> nodeKey(t.getPredicate()))
                .thenComparing(t -> nodeKey(t.getObject()));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        OrderedTurtleWriter.writeSorted(out, ontology, classFirst);
        ctx.result(out.toString(StandardCharsets.UTF_8));
    }

    private void postDerivedBridgeTemplate(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject jsonConf = new JSONObject(ctx.body());
        String uri = jsonConf.getString("uri");

        List<JSONObject> templates = datasetGraph.calculateRead(() -> {
            AticGraph graph = datasetGraph.getGraph(NodeFactory.createURI(uri), ictx);
            return datasetGraph.deriveBridgeTemplatesFromABox(graph, ictx);
        });

        JSONArray result = new JSONArray();
        templates.stream()
                .sorted(Comparator.comparing(entry -> entry.getString("$wasDerivedFrom")))
                .forEach(entry -> {
                    JSONObject item = new JSONObject();
                    item.put("uri", entry.getString("$wasDerivedFrom"));
                    item.put("name", entry.getString("$name"));
                    item.put("template", entry);
                    result.put(item);
                });

        ctx.contentType("application/json");
        ctx.result(result.toString());
    }

    // ---------- rml ----------
    private void postRmlExecution(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject body = new JSONObject(ctx.body());

        String graphNameStr = body.optString("graph", Quad.defaultGraphIRI.getURI());
        String projectStr = body.optString("project", null);
        if (projectStr == null || projectStr.isBlank()) {
            ctx.status(400).json(Map.of("success", false, "error", "Missing project resource"));
            return;
        }

        Node rmlProjectGraph = NodeFactory.createURI(graphNameStr);
        Node rmlProjectResource = NodeFactory.createURI(projectStr);
        int bufferSize = body.optInt("bufferSize", 100_000);

        synchronized (this) {
            datasetGraph.executeWrite(() -> {
                datasetGraph.runRML(rmlProjectGraph, rmlProjectResource, bufferSize, ictx);
            });
        }

        ctx.status(HttpStatus.NO_CONTENT);
    }

    // ---------- share ----------
    private void postShareGraphs(Context ctx) {
        handleShareUnshare(ctx, "graph", true);
    }

    private void deleteShareGraphs(Context ctx) {
        handleShareUnshare(ctx, "graph", false);
    }

    private void getGraphAccess(Context ctx) {
        handleGetAccess(ctx, "graph");
    }

    private void postShareResources(Context ctx) {
        handleShareUnshare(ctx, "resource", true);
    }

    private void deleteShareResources(Context ctx) {
        handleShareUnshare(ctx, "resource", false);
    }

    private void getResourceAccess(Context ctx) {
        handleGetAccess(ctx, "resource");
    }

    private void handleShareUnshare(Context ctx, String mode, boolean isShare) {
        JSONObject json = new JSONObject(ctx.body());
        String itemsKey = mode.equals("graph") ? "graphs" : "resources";
        JSONArray itemsArray = json.getJSONArray(itemsKey);

        Set<String> items = new HashSet<>();
        for (int i = 0; i < itemsArray.length(); i++) {
            items.add(itemsArray.getString(i));
        }

        JSONArray groupArray = json.getJSONArray("groups");
        Set<String> groupUris = new HashSet<>();
        for (int i = 0; i < groupArray.length(); i++) {
            groupUris.add(groupArray.getString(i));
        }

        String message = json.optString("message", "");
        String sessionId = json.optString("sessionId", "session-" + UUID.randomUUID().toString());
        InvocationContext ictx = fromJavalinContext(ctx);

        Txn.executeWrite(datasetGraph, () -> {
            if (isShare) {
                String permStr = json.getString("permission");
                Permission permission = Permission.valueOf(permStr);
                if (mode.equals("graph")) {
                    datasetGraph.shareGraphs(items, groupUris, permission, message, sessionId, ictx);
                } else {
                    datasetGraph.shareResources(items, groupUris, permission, message, sessionId, ictx);
                }
            } else {
                if (mode.equals("graph")) {
                    datasetGraph.unshareGraphs(items, groupUris, message, sessionId, ictx);
                } else {
                    datasetGraph.unshareResources(items, groupUris, message, sessionId, ictx);
                }
            }
            ctx.status(204);
        });
    }

    private void handleGetAccess(Context ctx, String mode) {
        List<String> uris = ctx.queryParams("uri");
        if (uris == null || uris.isEmpty()) {
            uris = ctx.queryParams("uri[]");
            if (uris == null || uris.isEmpty()) {
                ctx.json(Map.of());
                return;
            }
        }

        InvocationContext ictx = fromJavalinContext(ctx);
        boolean forGraphs = mode.equals("graph");
        Set<String> uriSet = new HashSet<>(uris);

        Map<String, List<PrincipalPermission>> result = Txn.calculateRead(datasetGraph,
                () -> datasetGraph.listPrincipalPermissions(uriSet, forGraphs, ictx));

        JSONObject response = new JSONObject();
        for (Map.Entry<String, List<PrincipalPermission>> entry : result.entrySet()) {
            JSONArray principalsArray = new JSONArray();
            for (PrincipalPermission pp : entry.getValue()) {
                JSONObject ppJson = new JSONObject();
                ppJson.put("principalName", pp.getPrincipal().getName());
                ppJson.put("principalUri", pp.getPrincipal().getUri());
                ppJson.put("principalShareUri", pp.getPrincipal().getShareUri());
                ppJson.put("permission", pp.getPermission().name());
                if (pp.getPrincipal() instanceof User) {
                    ppJson.put("type", "user");
                } else if (pp.getPrincipal() instanceof Group) {
                    ppJson.put("type", "group");
                }
                principalsArray.put(ppJson);
            }
            response.put(entry.getKey(), principalsArray);
        }
        ctx.json(response.toMap());
    }

    // ---------- user management ----------
    private void getQueryUser(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        String query = ctx.queryParam("query");
        if (query == null || query.isBlank()) {
            ctx.json(Map.of("users", List.of()));
            return;
        }
        List<User> users = datasetGraph.calculateRead(() -> datasetGraph.searchUsers(query, ictx));
        List<Map<String, Object>> result = users.stream().map(User::toMap).toList();
        ctx.json(Map.of("users", result));
    }

    private void getUsers(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        List<User> users = datasetGraph.calculateRead(() -> datasetGraph.getAllUsers(ictx));
        List<Map<String, Object>> result = users.stream().map(User::toMap).toList();
        ctx.json(Map.of("users", result));
    }

    private void getAgents(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        List<Agent> agents = datasetGraph.calculateRead(() -> datasetGraph.getAllAgents(ictx));
        List<Map<String, Object>> result = agents.stream().map(Agent::toMap).toList();
        ctx.json(Map.of("agents", result));
    }

    private void getQueryPrincipal(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        String query = ctx.queryParam("query");
        if (query == null || query.isBlank()) {
            ctx.json(Map.of("principals", List.of()));
            return;
        }
        List<Principal> principals = datasetGraph.calculateRead(() -> datasetGraph.searchPrincipals(query, ictx));
        List<Map<String, Object>> result = principals.stream().map(Principal::toMap).toList();
        ctx.json(Map.of("principals", result));
    }

    // ---------- sparql ----------
    private void handleSparql(Context ctx) throws IOException {
        String accept = ctx.header("Accept");

        if (accept != null && accept.contains("text/html")) {
            try (InputStream is = AticRoutes.class.getResourceAsStream("/de/dfki/sds/aticserver/www/app/sparql.html")) {
                if (is == null) {
                    ctx.status(404).result("sparql.html not found");
                    return;
                }
                String html = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                html = html.replace("{{defaultTimeout}}", "" + config.sparqlTimeout);
                html = html.replace("{{defaultQuery}}", config.sparqlDefaultquery.trim());
                html = html.replace("{{defaultPrefixes}}", config.sparqlDefaultprefixes.trim());
                html = html.replace("{{instanceName}}", config.instanceName);
                html = html.replace("{{token}}", getToken(ctx));
                ctx.html(html);
                return;
            }
        }

        HandlerType method = ctx.method();
        String queryString;

        if (HandlerType.GET.equals(method)) {
            queryString = ctx.queryParam("query");
        } else if (HandlerType.POST.equals(method)) {
            String contentType = ctx.contentType();
            if ("application/sparql-query".equalsIgnoreCase(contentType)) {
                queryString = ctx.body();
            } else {
                queryString = ctx.formParam("query");
            }
        } else {
            ctx.status(405).result("Method not allowed");
            return;
        }

        if (queryString == null || queryString.isEmpty()) {
            ctx.status(400).result("Missing SPARQL query");
            return;
        }

        if (accept == null || accept.isEmpty()) {
            accept = "application/sparql-results+json";
        }

        Query queryObj = QueryFactory.create(queryString);
        Dataset dataset = DatasetFactory.wrap(datasetGraph);
        AticRoutes.transferContext(ctx, dataset.getContext());

        String timeoutHeader = ctx.header(AticHeaders.TIMEOUT);
        int timeout;
        try {
            timeout = timeoutHeader != null ? Integer.parseInt(timeoutHeader) : config.sparqlTimeout;
        } catch (NumberFormatException e) {
            timeout = config.sparqlTimeout;
        }

        String queryId = ctx.header(AticHeaders.QUERY_ID);

        // Test-only: if a _test_queryId parameter is provided, use it as the
        // query ID so the caller knows the exact ID before the query starts.
        String testQueryId = ctx.formParam("_test_queryId");
        if (testQueryId != null && !testQueryId.trim().isEmpty()) {
            queryId = testQueryId.trim();
        } else if (queryId == null || queryId.trim().isEmpty()) {
            queryId = UUID.randomUUID().toString();
        }

        datasetGraph.begin(TxnType.READ);
        QueryExecution qExec = null;
        try {
            qExec = QueryExecution.dataset(dataset)
                    .query(queryObj)
                    .initialTimeout(timeout, TimeUnit.MILLISECONDS)
                    .overallTimeout(timeout, TimeUnit.MILLISECONDS)
                    .build();

            /*logger.fine("SPARQL query timeout: "
                    + qExec.getTimeout1() + " / "
                    + qExec.getTimeout2() + " ms");*/

            // Register for abort support
            runningQueries.put(queryId, qExec);
            ctx.header(AticHeaders.QUERY_ID, queryId);

            if (queryObj.isSelectType()) {
                ResultSet rs = qExec.execSelect();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                if (accept.contains("csv")) {
                    ResultSetFormatter.outputAsCSV(out, rs);
                    ctx.contentType("text/csv");
                } else {
                    ResultSetFormatter.outputAsJSON(out, rs);
                    ctx.contentType("application/sparql-results+json");
                }
                ctx.result(out.toString(StandardCharsets.UTF_8));
            } else if (queryObj.isAskType()) {
                boolean boolResult = qExec.execAsk();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                if (accept.contains("csv")) {
                    ResultSetFormatter.outputAsCSV(out, boolResult);
                    ctx.contentType("text/csv");
                } else {
                    ResultSetFormatter.outputAsJSON(out, boolResult);
                    ctx.contentType("application/sparql-results+json");
                }
                ctx.result(out.toString(StandardCharsets.UTF_8));
            } else if (queryObj.isConstructType()) {
                Model model = qExec.execConstruct();
                String format;
                if (accept.contains("json") && accept.contains("ld+json")) {
                    format = "JSON-LD";
                    ctx.contentType("application/ld+json");
                } else if (accept.contains("turtle")) {
                    format = "TURTLE";
                    ctx.contentType("text/turtle");
                } else if (accept.contains("rdf+xml")) {
                    format = "RDF/XML";
                    ctx.contentType("application/rdf+xml");
                } else {
                    format = "N-TRIPLES";
                    ctx.contentType("application/n-triples");
                }
                StringWriter sw = new StringWriter();
                model.write(sw, format);
                ctx.result(sw.toString());
            } else {
                ctx.status(400).result("Unsupported SPARQL query type");
            }
        } catch (QueryCancelledException e) {
            // Distinguish explicit abort (409) from timeout (408) via tracking set
            boolean wasExplicitlyAborted = explicitlyAborted.remove(queryId) != null;
            if (wasExplicitlyAborted) {
                logger.fine("Query " + queryId + " explicitly aborted by user");
                ctx.status(409).contentType("application/json")
                    .result(new JSONObject().put("error", "Query was aborted").toString());
            } else {
                logger.fine("Query " + queryId + " timed out");
                ctx.status(408).contentType("application/json")
                    .result(new JSONObject().put("error", "Query timed out after " + timeout + " seconds").toString());
            }
        } catch (PermissionDeniedException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
        } catch (Exception e) {
            ctx.status(500).result("SPARQL execution error:\n" + e.getMessage() + "\n\n" + ExceptionUtils.getStackTrace(e));
        } finally {
            if (qExec != null) {
                runningQueries.remove(queryId);
                qExec.close();
            }
            datasetGraph.end();
        }
    }

    // ---------- sparql abort ----------
    /**
     * Abort a running SPARQL query by its ID.
     * Expects form param {@code queryId} with the UUID of the query to abort.
     */
    private void handleSparqlAbort(Context ctx) {
        String queryId = ctx.formParam("queryId");
        if (queryId == null || queryId.trim().isEmpty()) {
            ctx.status(400).result("Missing queryId");
            return;
        }

        QueryExecution qExec = runningQueries.remove(queryId);
        if (qExec == null) {
            ctx.status(404).result("Query not found or already completed: " + queryId);
            return;
        }

        // Mark as explicitly aborted so the query thread can distinguish from timeout
        explicitlyAborted.put(queryId, Boolean.TRUE);

        try {
            qExec.abort();
            ctx.contentType("application/json")
                .result(new JSONObject().put("message", "Query aborted: " + queryId).toString());
        } catch (Exception e) {
            logger.warning("Failed to abort query " + queryId + ": " + e.getMessage());
            ctx.status(500).result("Abort failed: " + e.getMessage());
        }
    }

    private void handleSparqlUpdate(Context ctx) {
        String contentType = ctx.contentType();
        String updateString;
        if ("application/sparql-update".equalsIgnoreCase(contentType)) {
            updateString = ctx.body();
        } else {
            updateString = ctx.formParam("update");
        }

        if (updateString == null || updateString.isEmpty()) {
            ctx.status(400).result("Missing SPARQL update");
            return;
        }

        Dataset dataset = DatasetFactory.wrap(datasetGraph);
        AticRoutes.transferContext(ctx, dataset.getContext());

        String timeoutHeader = ctx.header(AticHeaders.TIMEOUT);
        int timeout;
        try {
            timeout = timeoutHeader != null ? Integer.parseInt(timeoutHeader) : config.sparqlTimeout;
        } catch (NumberFormatException e) {
            timeout = config.sparqlTimeout;
        }

        datasetGraph.begin(TxnType.WRITE);
        try {
            UpdateRequest request = UpdateFactory.create(updateString);
            UpdateExecution updateExecution = UpdateExecutionFactory.create(request, dataset);
            updateExecution.getContext().set(ARQ.updateTimeout, timeout);
            updateExecution.execute();
            datasetGraph.commit();
            ctx.status(204);
        } catch (PermissionDeniedException e) {
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
            datasetGraph.abort();
        } catch (QueryCancelledException e) {
            // Update queries aren't tracked for abort; treat cancellation as timeout
            logger.fine("Update query cancelled: " + e.getMessage());
            datasetGraph.abort();
            ctx.status(408).contentType("application/json")
                .result(new JSONObject().put("error", "Update query timed out after " + timeout + " seconds").toString());
        } catch (Exception e) {
            datasetGraph.abort();
            ctx.status(500).result("SPARQL update error:\n" + e.getMessage());
        } finally {
            datasetGraph.end();
        }
    }

    // ---------- invex ----------
    private void handleInvex(Context ctx) throws IOException, Exception {
        String accept = ctx.header("Accept");
        HandlerType method = ctx.method();

        //HTML version for human
        if (HandlerType.GET.equals(method) && accept != null && accept.contains("text/html")) {
            try (InputStream is = AticServer.class.getResourceAsStream(
                    "/de/dfki/sds/aticserver/www/app/invex.html")) {
                if (is == null) {
                    ctx.status(404).result("invex.html not found");
                    return;
                }
                String html = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                ctx.html(html);
                return;
            }
        }

        //need QUERY
        if (!HandlerType.QUERY.equals(method)) {
            ctx.status(405).result("Method not allowed. Use QUERY.");
            return;
        }

        //from auth
        InvocationContext ictx = fromJavalinContext(ctx);
        int userId = ctx.attribute("user.id");

        JSONObject body = new JSONObject(ctx.body());
        if (!body.has("operation")
                || body.isNull("operation")
                || !(body.opt("operation") instanceof String)
                || body.getString("operation").isBlank()) {
            ctx.status(400).json(Map.of(
                    "status", "failed",
                    "message", "Missing or invalid 'operation'. Allowed values: initialize, continue."
            ));
            return;
        }
        String operation = body.getString("operation");
        if (!operation.equals("initialize") && !operation.equals("continue")) {
            ctx.status(400).json(Map.of(
                    "status", "failed",
                    "message", "Unsupported operation '" + operation
                    + "'. Allowed values: initialize, continue."
            ));
            return;
        }

        AticQueryResults aqr = null;

        if (operation.equals("continue")) {
            String queryProcessId = body.optString("queryProcessID");

            aqr = datasetGraph.calculateRead(() -> {
                try {
                    return datasetGraph.proceedWithQuery(queryProcessId);
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            });

        } else if (operation.equals("initialize")) {

            QueryOptions qo = new QueryOptions();
            qo.fromJson(body);

            //from auth
            qo.setUserID(userId);

            aqr = datasetGraph.initializeQuery(qo, ictx);
        }

        if (aqr == null) {
            ctx.status(500).json(Map.of(
                    "status", "failed",
                    "message", "AticQueryResults was null"
            ));
            return;
        }

        JSONObject resp = JSONUtils.createJSONObject();
        resp.put("success", aqr.isSuccess());
        resp.put("queryAccepted", aqr.isQueryAccepted());

        // Old
        // Found nodes
        List<Node> nodes = aqr.getFoundNodes();
        if (nodes != null) {
            JSONArray nodesJson = new JSONArray();
            for (Node node : nodes) {
                if (node != null) {
                    nodesJson.put(node.toString());
                } else {
                    nodesJson.put(JSONObject.NULL);
                }
            }
            resp.put("foundNodes", nodesJson);
        }

        //New
        // Categorized results
        List<AticCategorizedResults> catResults = aqr.getCategorizedResults();
        if (catResults != null) {
            JSONArray catResultArray = new JSONArray();
            
            for(AticCategorizedResults catResult : catResults) {
                JSONObject obj = new JSONObject();
                obj.put("categoryName", catResult.getCategoryName());
                JSONArray fragmentArray = new JSONArray();
                for(Fragment f : catResult.getFragments()) {
                    JSONObject fragObj = f.toJsonFragment(ictx.getLocale());
                    fragmentArray.put(fragObj);
                }
                obj.put("fragments", fragmentArray);
                
                catResultArray.put(obj);
            }
            
            resp.put("categorizedResults", catResultArray);
        }
        
        String processID = aqr.getQueryProcessID();
        if (processID != null) {
            resp.put("queryProcessID", processID);
        }

        // Raw query result metadata
        QueryResults raw = aqr.getRawResults();

        if (raw != null) {
            JSONObject rawJson = new JSONObject();

            rawJson.put("success", raw.isSuccess());
            rawJson.put("queryAccepted", raw.isQueryAccepted());
            rawJson.put("responseTime", raw.getResponseTime());
            rawJson.put("limit", raw.getLimit());
            rawJson.put("offset", raw.getOffset());
            rawJson.put("luceneUpperBoundGuestimation", raw.getLuceneUpperBoundGuestimation());
            rawJson.put("luceneUpperBoundGuestimationTime", raw.getLuceneUpperBoundGuestimationTime());
            rawJson.put("luceneLowerBound", raw.getLuceneLowerBound());
            //rawJson.put("returnedResourceIDsCount", raw.getReturnedResourceIDsCount());
            rawJson.put("complete", true); //TODO
            
            String rawProcessID = raw.getQueryProcessID();
            if (rawProcessID != null) {
                rawJson.put("queryProcessID", rawProcessID);
            }

            String error = raw.getError();
            if (error != null) {
                rawJson.put("error", error);
            }

            CategorizedResults[] rawCatResults = raw.getFoundResourcesCategorized();
            if (rawCatResults != null) {
                JSONArray idsJson = new JSONArray();
                for (CategorizedResults catRes : rawCatResults) {
                    JSONArray resultArray = new JSONArray();
                    for(ScoredID scoredId : catRes.getFoundResourceIDs()) {
                        resultArray.put(JSONUtils.createJSONObject().put("id", scoredId.getId()).put("score", scoredId.getScore()));
                    }
                    idsJson.put(JSONUtils.createJSONObject().put("category", catRes.getCategory()).put("results", resultArray));
                }
                rawJson.put("foundResourceIDs", idsJson);
            }

            resp.put("rawResults", rawJson);
        }

        ctx.json(resp.toString(4));
    }

    private void getInvexHealth(Context ctx) {
        ctx.status(200).contentType("application/json")
                .result(new JSONObject().put("available", datasetGraph.isInvexAvailable()).toString());
    }

    private void postInvexRebuild(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        if (!datasetGraph.isAdmin(ictx)) {
            ctx.status(403).json(Map.of("status", "failed", "message", "Administrator privileges are required."));
            return;
        }
        try {
            datasetGraph.rebuildInvex();
            ctx.status(200).json(new JSONObject().put("status", "success").toString());
        } catch (Exception ex) {
            JSONObject json = new JSONObject();
            json.put("status", "failed");
            json.put("stacktrace", ExceptionUtils.getStackTrace(ex));
            json.put("message", ex.getMessage());
            ctx.status(500).contentType("application/json").result(json.toString());
        }
    }

    // ---------- patch ----------
    private void patchDataset(Context ctx) throws IOException {
        InvocationContext ictx = fromJavalinContext(ctx);
        boolean undo = ctx.queryParamMap().containsKey("undo") && !"false".equalsIgnoreCase(ctx.queryParam("undo"));

        RDFPatch patch = RDFPatchOps.read(new ReaderInputStream.Builder()
                .setReader(new StringReader(ctx.body())).setCharset(StandardCharsets.UTF_8).get());

        if (undo) {
            patch = Utils.invertPatch(patch);
        }

        final RDFPatch finalPatch = patch;
        datasetGraph.executeWrite(() -> datasetGraph.apply(finalPatch, ictx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    // ---------- vkg ----------
    private void handleVirtualGraphRequest(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        HandlerType method = ctx.method();
        String uri = ctx.pathParam("uri");
        String path = ctx.path();
        Map<String, List<String>> queryParamMap = ctx.queryParamMap();

        String[] parts = path.split("/");
        String cleanPath = "/" + (parts.length > 3
                ? Arrays.stream(parts).skip(3).collect(Collectors.joining("/")) : "");

        Map<Node, AticVirtualGraph> vkgMap = datasetGraph.getVirtualGraphMap();
        AticVirtualGraph graph = vkgMap.get(NodeFactory.createURI(uri));
        if (graph == null) {
            throw new IllegalStateException("Virtual graph not loaded: " + uri);
        }

        try {
            AticVirtualGraphResponse resp = datasetGraph.calculateRead(()
                    -> graph.handleRequest(method.toString(), cleanPath, queryParamMap, ictx));
            if (resp == null) {
                throw new RuntimeException("response is null");
            }
            ctx.status(resp.getStatus());
            ctx.contentType(resp.getContentType());
            ctx.result(resp.getInputStream());
        } catch (Exception e) {
            ctx.status(500).result("Virtual graph failed to handle request");
        }
    }

    // ---------- config ----------
    private void getAllConfig(Context ctx) {
        try {
            ctx.json(ConfigLoader.toJson(config).toMap());
        } catch (Exception e) {
            ctx.status(500).result("Failed to serialize config");
        }
    }

    private void getSingleConfig(Context ctx) {
        String name = ctx.pathParam("name");
        try {
            Object value = ConfigLoader.getConfig(name, config);
            ctx.contentType(ContentType.TEXT_PLAIN).result(String.valueOf(value));
        } catch (IllegalArgumentException e) {
            ctx.status(404).result(e.getMessage());
        } catch (Exception e) {
            ctx.status(500).result("Failed to read config");
        }
    }

    // ---------- upload ----------
    private void postUpload(Context ctx) {
        String graphUri = ctx.formParam("graph");
        Set<String> principalUris = new HashSet<>(ctx.formParams("group"));
        String permissionStr = ctx.formParam("permission");
        Permission permission = permissionStr != null ? Permission.valueOf(permissionStr) : null;

        String bufferSizeStr = ctx.formParam("buffer-size");
        int bufferSize = bufferSizeStr != null ? Integer.parseInt(bufferSizeStr) : 500;
        String batchSizeStr = ctx.formParam("batch-size");
        int batchSize = batchSizeStr != null ? Integer.parseInt(batchSizeStr) : 500;

        InvocationContext ictx = fromJavalinContext(ctx);

        Node graphNode;
        SqliteAticGraph graph;
        datasetGraph.begin(ReadWrite.READ);
        try {
            if (graphUri != null) {
                graphNode = NodeFactory.createURI(graphUri);
                graph = (SqliteAticGraph) datasetGraph.getGraph(graphNode, ictx);
            } else {
                graphNode = Quad.defaultGraphIRI;
                graph = (SqliteAticGraph) datasetGraph.getDefaultGraph(ictx);
            }
        } catch (PermissionDeniedException e) {
            datasetGraph.abort();
            ctx.status(HttpStatus.FORBIDDEN).result(e.getMessage());
            return;
        } finally {
            datasetGraph.end();
        }

        for (UploadedFile file : ctx.uploadedFiles("file")) {
            Lang lang = RDFLanguages.filenameToLang(file.filename());
            if (lang == null) {
                lang = Lang.TURTLE;
            }

            datasetGraph.begin(ReadWrite.WRITE);
            try (InputStream in = file.content()) {
                Graph g = RDFParser.create().source(in).lang(lang).toGraph();
                datasetGraph.addAndShare(g, graphNode, bufferSize, permission, principalUris, ictx);
                datasetGraph.commit();
            } catch (Exception e) {
                datasetGraph.abort();
                throw new RuntimeException("Failed to process file: " + file.filename(), e);
            } finally {
                datasetGraph.end();
            }
        }

        ctx.status(200).result("Upload successful");
    }

    // ---------- BlobGraph ----------
    private void postBlobUpload(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();
        String pathPrefix = ctx.formParam("path");

        List<UploadedFile> files = ctx.uploadedFiles("file");
        if (files.isEmpty()) {
            ctx.status(400).json(Map.of("success", false, "error", "No files uploaded. Send a 'file' multipart field."));
            return;
        }

        List<Map<String, String>> results = new ArrayList<>();
        for (UploadedFile uploadedFile : files) {
            String originalFilename = uploadedFile.filename();
            String logicalPath;
            boolean fullPath = "true".equals(ctx.formParam("fullPath"));
            if (pathPrefix != null && !pathPrefix.isBlank()) {
                if (fullPath) {
                    logicalPath = pathPrefix;
                } else {
                    if (!pathPrefix.startsWith("/")) {
                        pathPrefix = "/" + pathPrefix;
                    }
                    logicalPath = pathPrefix.endsWith("/") ? pathPrefix + originalFilename : pathPrefix + "/" + originalFilename;
                }
            } else {
                logicalPath = "/" + originalFilename;
            }
            logicalPath = normalizePath(logicalPath);
            final String finalLogicalPath = logicalPath;

            try {
                InputStream content = uploadedFile.content();
                String mimeType = uploadedFile.contentType();
                if (mimeType == null || mimeType.isBlank()) {
                    mimeType = "application/octet-stream";
                }
                final InputStream fileContent = content;
                final String finalMimeType = mimeType;

                Node[] blobNodeHolder = new Node[1];
                datasetGraph.executeWrite(() -> {
                    blobNodeHolder[0] = blobGraph.saveByPath(finalLogicalPath, originalFilename, finalMimeType, fileContent, ictx);
                });
                String blobUri = blobNodeHolder[0].getURI();

                Map<String, String> entry = new LinkedHashMap<>();
                entry.put("filepath", logicalPath);
                entry.put("filename", originalFilename);
                entry.put("mimeType", mimeType);
                entry.put("blobUri", blobUri);
                entry.put("sha256", blobUri.substring(BlobGraph.NS_BLOB.length()));
                results.add(entry);
            } catch (Exception e) {
                Map<String, String> entry = new LinkedHashMap<>();
                entry.put("filename", originalFilename);
                entry.put("error", e.getMessage());
                results.add(entry);
            }
        }

        ctx.status(201).json(Map.of("success", true, "count", results.size(), "blobs", results));
    }

    private void getBlobList(Context ctx) {
        String accept = ctx.header("Accept");
        HandlerType method = ctx.method();

        if (HandlerType.GET.equals(method) && accept != null && accept.contains("text/html")) {
            try (InputStream is = AticRoutes.class.getResourceAsStream("/de/dfki/sds/aticserver/www/app/blob.html")) {
                if (is == null) {
                    ctx.status(404).result("blob.html not found");
                    return;
                }
                ctx.html(new String(is.readAllBytes(), StandardCharsets.UTF_8));
                return;
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        }

        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();
        String folder = ctx.queryParam("path");
        if (folder == null || folder.isBlank()) {
            folder = "";
        }

        final String fp = folder;
        List<JSONObject> blobs = datasetGraph.calculateRead(() -> {
            List<JSONObject> entries = blobGraph.list(fp, ictx);
            List<JSONObject> result = new ArrayList<>();
            for (JSONObject entry : entries) {
                if (!entry.optBoolean("isFolder")) {
                    entry.put("blobUri", blobGraph.getURI(entry.getString("path"), ictx));
                    entry.put("sha256", blobGraph.getSHA256(entry.getString("path"), ictx));
                    String mimeType = blobGraph.getMimeTypeByPath(entry.getString("path"), ictx);
                    if (mimeType != null) {
                        entry.put("mimeType", mimeType);
                    }
                }
                result.add(entry);
            }
            return result;
        });

        JSONObject result = new JSONObject();
        result.put("path", fp);
        result.put("count", blobs.size());
        result.put("blobs", new JSONArray(blobs));
        ctx.json(result.toString());
    }

    private void getBlobUri(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();
        String filepath = ctx.pathParam("path");

        try {
            String[] info = datasetGraph.calculateRead(()
                    -> new String[]{blobGraph.getURI(filepath, ictx), blobGraph.getSHA256(filepath, ictx)});
            ctx.json(Map.of("filepath", filepath, "blobUri", info[0], "sha256", info[1]));
        } catch (IllegalStateException e) {
            ctx.status(404).json(Map.of("success", false, "error", "File not found: " + filepath));
        }
    }

    private void serveBlob(Context ctx) throws IOException {
        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();
        String rawPath = ctx.path();
        String resource = rawPath.startsWith("/blob/serve/") ? rawPath.substring("/blob/serve/".length()) : rawPath;

        InputStream is;
        String mimeType;

        try {
            if (resource.startsWith(BlobGraph.NS_BLOB)) {
                final String blobUri = resource;
                mimeType = datasetGraph.calculateRead(() -> blobGraph.getMimeType(blobUri, ictx));
                is = blobGraph.loadContent(resource, ictx);
            } else {
                resource = "/" + resource.replaceFirst("^/+", "");
                String pathForLookup = resource;
                String[] info = datasetGraph.calculateRead(() -> new String[]{
                    blobGraph.getSHA256(pathForLookup, ictx),
                    blobGraph.getMimeTypeByPath(pathForLookup, ictx)});
                String sha256 = info[0];
                mimeType = info[1];
                if (sha256 == null || sha256.isBlank()) {
                    ctx.status(404).result("File not found: " + pathForLookup);
                    return;
                }
                is = datasetGraph.calculateRead(() -> blobGraph.loadContentByPath(pathForLookup, ictx));
            }
        } catch (IllegalStateException e) {
            ctx.status(404).result("Blob not found: " + resource);
            return;
        }

        if (mimeType == null) {
            mimeType = "application/octet-stream";
        }

        String filename;
        if (resource.startsWith(BlobGraph.NS_BLOB)) {
            filename = resource.substring(resource.lastIndexOf(':') + 1);
        } else {
            filename = new File(resource).getName();
        }

        ctx.status(200);
        ctx.contentType(mimeType);
        ctx.header("Content-Disposition", "inline; filename=\"" + filename + "\"");
        ctx.result(is);
    }

    private void deleteBlobs(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();

        JSONObject body;
        try {
            body = new JSONObject(ctx.body());
        } catch (JSONException e) {
            ctx.status(400).json(Map.of("success", false, "error", "Invalid JSON body"));
            return;
        }

        Object[] resultHolder = new Object[1];
        datasetGraph.executeWrite(() -> {
            List<String> deleted = new ArrayList<>();
            List<Map<String, String>> errors = new ArrayList<>();

            if (body.has("uris")) {
                JSONArray uriArray = body.optJSONArray("uris");
                if (uriArray != null) {
                    for (int i = 0; i < uriArray.length(); i++) {
                        if (uriArray.isNull(i)) {
                            continue;
                        }
                        String blobUri = uriArray.optString(i);
                        if (blobUri == null || blobUri.isEmpty()) {
                            continue;
                        }
                        try {
                            String sha256 = blobUri.startsWith(BlobGraph.NS_BLOB)
                                    ? blobUri.substring(BlobGraph.NS_BLOB.length()) : blobUri;
                            List<String> filepaths = blobGraph.getPaths(sha256, ictx);
                            for (String fp : filepaths) {
                                blobGraph.deleteByPath(fp, ictx);
                                deleted.add(fp);
                            }
                        } catch (Exception e) {
                            errors.add(Map.of("uri", blobUri, "error", e.getMessage()));
                        }
                    }
                }
            }

            if (body.has("paths")) {
                JSONArray pathArray = body.optJSONArray("paths");
                if (pathArray != null) {
                    for (int i = 0; i < pathArray.length(); i++) {
                        if (pathArray.isNull(i)) {
                            continue;
                        }
                        String fp = pathArray.optString(i);
                        if (fp == null || fp.isEmpty()) {
                            continue;
                        }
                        try {
                            blobGraph.deleteByPath(fp, ictx);
                            deleted.add(fp);
                        } catch (Exception e) {
                            errors.add(Map.of("path", fp, "error", e.getMessage()));
                        }
                    }
                }
            }

            resultHolder[0] = new Object[]{deleted, errors};
        });

        @SuppressWarnings("unchecked")
        Object[] result = (Object[]) resultHolder[0];
        List<String> deleted = result != null ? (List<String>) result[0] : new ArrayList<>();
        List<Map<String, String>> errors = result != null ? (List<Map<String, String>>) result[1] : new ArrayList<>();

        ctx.json(Map.of("success", true, "deleted", deleted.size(), "deletedPaths", deleted, "errors", errors));
    }

    private void putBlobRename(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();

        JSONObject body;
        try {
            body = new JSONObject(ctx.body());
        } catch (JSONException e) {
            ctx.status(400).json(Map.of("success", false, "error", "Invalid JSON body"));
            return;
        }

        String sourcePath = normalizePath(body.optString("sourcePath"));
        String targetPath = normalizePath(body.optString("targetPath"));
        if (sourcePath == null || targetPath == null) {
            ctx.status(400).json(Map.of("success", false, "error", "Missing sourcePath and targetPath"));
            return;
        }

        try {
            final String sp = sourcePath;
            final String tp = targetPath;
            datasetGraph.executeWrite(() -> blobGraph.move(sp, tp, ictx));
            ctx.json(Map.of("success", true, "sourcePath", sp, "targetPath", tp));
        } catch (Exception e) {
            ctx.status(400).json(Map.of("success", false, "error", e.getMessage()));
        }
    }

    private void postBlobCopy(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();

        JSONObject body;
        try {
            body = new JSONObject(ctx.body());
        } catch (JSONException e) {
            ctx.status(400).json(Map.of("success", false, "error", "Invalid JSON body"));
            return;
        }

        String sourcePath = body.optString("path");
        if (sourcePath == null) {
            ctx.status(400).json(Map.of("success", false, "error", "Missing required field: path"));
            return;
        }

        String[] info;
        try {
            info = datasetGraph.calculateRead(() -> new String[]{
                blobGraph.getURI(sourcePath, ictx), blobGraph.getSHA256(sourcePath, ictx)});
        } catch (Exception e) {
            ctx.status(404).json(Map.of("success", false, "error", "File not found: " + sourcePath));
            return;
        }

        ctx.sessionAttribute("blobClipboard", sourcePath);
        ctx.json(Map.of("success", true, "clipboard", sourcePath, "blobUri", info[0], "sha256", info[1]));
    }

    private void postBlobPaste(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();

        JSONObject body;
        try {
            body = new JSONObject(ctx.body());
        } catch (JSONException e) {
            ctx.status(400).json(Map.of("success", false, "error", "Invalid JSON body"));
            return;
        }

        String clipboardPath = ctx.sessionAttribute("blobClipboard");
        String destFolder = body.optString("destFolder");
        if (clipboardPath == null || clipboardPath.isBlank()) {
            ctx.status(400).json(Map.of("success", false, "error", "Clipboard is empty. Copy a file first."));
            return;
        }
        if (destFolder == null) {
            destFolder = "";
        }
        destFolder = normalizePath(destFolder);

        String baseName = new File(clipboardPath).getName();
        String targetPath = destFolder.equals("/") ? "/" + baseName : destFolder + "/" + baseName;
        targetPath = normalizePath(targetPath);
        final String finalTargetPath = targetPath;

        try {
            datasetGraph.executeWrite(() -> blobGraph.copy(clipboardPath, finalTargetPath, ictx));
            ctx.json(Map.of("success", true, "source", clipboardPath, "target", targetPath));
        } catch (Exception e) {
            ctx.status(400).json(Map.of("success", false, "error", e.getMessage()));
        }
    }

    private void postBlobMove(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        BlobGraph blobGraph = datasetGraph.getBlobGraph();

        JSONObject body;
        try {
            body = new JSONObject(ctx.body());
        } catch (JSONException e) {
            ctx.status(400).json(Map.of("success", false, "error", "Invalid JSON body"));
            return;
        }

        String sourcePath = body.optString("sourcePath");
        String destFolder = body.optString("destFolder");
        if (sourcePath == null) {
            ctx.status(400).json(Map.of("success", false, "error", "Missing required field: sourcePath"));
            return;
        }
        if (destFolder == null) {
            destFolder = "";
        }
        destFolder = normalizePath(destFolder);

        String baseName = new File(sourcePath).getName();
        String targetPath = destFolder.equals("/") ? "/" + baseName : destFolder + "/" + baseName;
        targetPath = normalizePath(targetPath);
        final String finalTargetPath = targetPath;

        try {
            datasetGraph.executeWrite(() -> blobGraph.move(sourcePath, finalTargetPath, ictx));
            ctx.json(Map.of("success", true, "sourcePath", sourcePath, "targetPath", targetPath));
        } catch (Exception e) {
            ctx.status(400).json(Map.of("success", false, "error", e.getMessage()));
        }
    }

    private static String normalizePath(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        while (path.contains("//")) {
            path = path.replace("//", "/");
        }
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }

    // ---------- bridge ----------
    private void handleBridge(Context ctx) throws IOException {
        String method = ctx.method().name();
        String accept = ctx.header("Accept");

        if (method.equals("GET") && accept != null && accept.contains("text/html")) {
            try (InputStream is = AticRoutes.class.getResourceAsStream("/de/dfki/sds/aticserver/www/app/bridge.html")) {
                if (is == null) {
                    ctx.status(404).result("bridge.html not found");
                    return;
                }
                String html = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                html = html.replace("{{defaultTimeout}}", "" + config.bridgeTimeout);
                html = html.replace("{{defaultTemplate}}", config.bridgeDefaulTemplate.trim());
                html = html.replace("{{instanceName}}", config.instanceName);
                html = html.replace("{{token}}", getToken(ctx));
                ctx.html(html);
                return;
            }
        }

        InvocationContext ictx = fromJavalinContext(ctx);
        RdfJsonBridge rdfJsonBridge = new RdfJsonBridge();

        datasetGraph.executeRead(() -> {
            rdfJsonBridge.setFragmentSettings(datasetGraph.getFragmentStorage().suggestSettings(ictx));
        });

        switch (method) {
            case "GET":
            case "QUERY": {
                Map<String, List<String>> queryParams = ctx.queryParamMap();
                JSONObject template = JSONUtils.parseOrdered(ctx.body());
                Object result = datasetGraph.calculateRead(()
                        -> rdfJsonBridge.toJson(queryParams, template, datasetGraph, ictx));

                String stringRepr;
                if (result instanceof JSONObject jsonObj) {
                    stringRepr = jsonObj.toString(2);
                } else if (result instanceof JSONArray jsonArr) {
                    stringRepr = jsonArr.toString(2);
                } else {
                    stringRepr = result.toString();
                }
                ctx.json(stringRepr);
                break;
            }

            case "POST":
            case "PUT":
            case "PATCH":
            case "DELETE": {
                Map<String, List<String>> queryParamsForPatch = ctx.queryParamMap();
                JSONObject request = new JSONObject(ctx.body());

                RDFPatch patch = datasetGraph.calculateRead(()
                        -> rdfJsonBridge.toPatch(method, queryParamsForPatch, request.get("data"),
                                request.getJSONObject("template"),
                                () -> SqliteAticDatasetGraph.createURNForResource(),
                                datasetGraph, ictx));

                boolean dryRun = "true".equalsIgnoreCase(ctx.header(AticHeaders.DRY_RUN));
                if (!dryRun) {
                    datasetGraph.executeWrite(() -> datasetGraph.apply(patch, ictx));
                }

                ctx.contentType("text/plain");
                ctx.result(RDFPatchOps.str(patch));
                break;
            }

            default:
                ctx.status(405).result("Method not supported");
        }
    }

    // ---------- query logger ----------
    private void postQueryLoggerEnable(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject body = new JSONObject(ctx.body());
        datasetGraph.enableQueryLogger(body.getString("path"), ictx);
    }

    private void postQueryLoggerDisable(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        datasetGraph.disableQueryLogger(ictx);
    }

    // ---------- agent ----------
    private void postAgentEnable(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject body = new JSONObject(ctx.body());
        String username = body.getString("username");
        String factory = body.getString("factory");
        JSONObject config = body.optJSONObject("config");
        datasetGraph.executeWrite(() -> datasetGraph.enableAgent(username, factory, config, ictx));
        ctx.json(Map.of("success", true));
    }

    private void postAgentDisable(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject body = new JSONObject(ctx.body());
        datasetGraph.executeWrite(() -> datasetGraph.disableAgent(body.getString("username"), ictx));
        ctx.json(Map.of("success", true));
    }

    // ---------- session ----------
    private void postSessionAdd(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject body = new JSONObject(ctx.body());
        String sessionId = body.getString("sessionId");
        String agentUsername = body.getString("agentUsername");

        User principal = Txn.calculateRead(datasetGraph, () -> datasetGraph.getUser(ictx.getUserId(), ictx));
        Agent agent = Txn.calculateRead(datasetGraph, () -> datasetGraph.getUser(agentUsername, ictx).asAgent());

        Session session = datasetGraph.getAgentSessionManager().addSession(principal, sessionId, agent, datasetGraph, ictx);
        ctx.json(sessionToMap(session));
    }

    private void postSessionMessage(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        String agentUsername = ctx.pathParam("agentUsername");
        String sessionId = ctx.pathParam("sessionId");
        JSONObject body = new JSONObject(ctx.body());
        String messageText = body.getString("message");

        Session session = datasetGraph.getAgentSessionManager().getSession(sessionId, agentUsername, ictx);
        if (session == null) {
            ctx.status(404).json(Map.of("error", "Session not found"));
            return;
        }

        User principal = Txn.calculateRead(datasetGraph, () -> datasetGraph.getUser(ictx.getUserId(), ictx));
        Message msg = Message.plainText(principal, messageText);
        session.submit(msg);
        ctx.json(Map.of("success", true));
    }

    private void sessionStream(SseClient client) {
        Context ctx = client.ctx();
        InvocationContext ictx = fromJavalinContext(ctx);
        String agentUsername = ctx.pathParam("agentUsername");
        String sessionId = ctx.pathParam("sessionId");

        Session session = datasetGraph.getAgentSessionManager().getSession(sessionId, agentUsername, ictx);
        if (session == null) {
            client.close();
            return;
        }

        for (Message m : session.getMessages()) {
            client.sendEvent("message", new JSONObject(messageToMap(m)).toString());
        }
        for (LogRecord r : session.getLogRecords()) {
            client.sendEvent("log", logRecordToJson(r).toString());
        }

        SessionListener listener = new SessionListener() {
            @Override
            public void onMessage(Session session, Message message) {
                client.sendEvent("message", new JSONObject(messageToMap(message)).toString());
            }

            @Override
            public void onMessageProcessingStarted(Session session, Message message) {
                client.sendEvent("started", new JSONObject(messageToMap(message)).toString());
            }

            @Override
            public void onMessageProcessingFinished(Session session, Message message) {
                client.sendEvent("finished", new JSONObject(messageToMap(message)).toString());
            }

            @Override
            public void onLog(Session session, LogRecord record) {
                client.sendEvent("log", logRecordToJson(record).toString());
            }

            @Override
            public void onError(Session session, Throwable error) {
                client.sendEvent("error", new JSONObject().put("message", error.getMessage())
                        .put("stacktrace", ExceptionUtils.getStackTrace(error)).toString());
            }

            @Override
            public void onClosed(Session session) {
                client.sendEvent("closed", session.getSessionId());
                client.close();
            }
        };

        session.addListener(listener);
        client.onClose(() -> session.removeListener(listener));
        client.keepAlive();
    }

    private JSONObject logRecordToJson(LogRecord record) {
        JSONObject json = new JSONObject();
        json.put("sequenceNumber", record.getSequenceNumber());
        json.put("instant", record.getInstant().toString());
        json.put("millis", record.getMillis());
        json.put("level", record.getLevel().getName());
        json.put("loggerName", record.getLoggerName());
        json.put("message", record.getMessage());
        json.put("threadId", record.getLongThreadID());
        json.put("sourceClassName", record.getSourceClassName());
        json.put("sourceMethodName", record.getSourceMethodName());
        json.put("resourceBundleName", record.getResourceBundleName());

        if (record.getParameters() != null) {
            JSONArray params = new JSONArray();
            for (Object parameter : record.getParameters()) {
                params.put(parameter);
            }
            json.put("parameters", params);
        }

        if (record.getThrown() != null) {
            Throwable t = record.getThrown();
            JSONObject thrown = new JSONObject();
            thrown.put("type", t.getClass().getName());
            thrown.put("message", t.getMessage());
            thrown.put("stackTrace", ExceptionUtils.getStackTrace(t));
            json.put("thrown", thrown);
        }
        return json;
    }

    private Map<String, Object> messageToMap(Message m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sender", m.sender().toMap());
        map.put("timestamp", m.timestamp().toString());
        map.put("content", m.content());
        map.put("contentType", m.contentType());
        map.put("attachments", m.attachments().stream().map(Attachment::toMap).toList());
        return map;
    }

    private void getSessionList(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        List<Session> sessions = datasetGraph.getAgentSessionManager().listSessions(ictx);
        ctx.json(Map.of("sessions", sessions.stream().map(this::sessionToMap).toList()));
    }

    private void getSessionGet(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        String agentUsername = ctx.pathParam("agentUsername");
        String sessionId = ctx.pathParam("sessionId");
        Session session = datasetGraph.getAgentSessionManager().getSession(sessionId, agentUsername, ictx);
        if (session == null) {
            ctx.status(404).json(Map.of("error", "Session not found"));
            return;
        }
        ctx.json(sessionToMap(session));
    }

    private void postSessionRemove(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        String agentUsername = ctx.pathParam("agentUsername");
        String sessionId = ctx.pathParam("sessionId");
        datasetGraph.getAgentSessionManager().removeSession(sessionId, agentUsername, ictx);
        ctx.json(Map.of("success", true));
    }

    private Map<String, Object> sessionToMap(Session session) {
        List<Map<String, Object>> messages = new ArrayList<>();
        for (Message m : session.getMessages()) {
            messages.add(messageToMap(m));
        }
        return Map.of(
                "sessionId", session.getSessionId(),
                "agentUsername", session.getAgent().getUsername(),
                "agentFactory", session.getAgent().getFactory(),
                "principalId", session.getPrincipal().getId(),
                "principalUsername", session.getPrincipal().getUsername(),
                "title", session.getTitle(),
                "expiresAt", session.getExpiresAt().toString(),
                "messages", messages
        );
    }

    private void putSessionTitle(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        String agentUsername = ctx.pathParam("agentUsername");
        String sessionId = ctx.pathParam("sessionId");
        String title = ctx.body();
        Session session = datasetGraph.getAgentSessionManager().getSession(sessionId, agentUsername, ictx);
        if (session == null) {
            ctx.status(404).json(Map.of("error", "Session not found"));
            return;
        }
        session.setTitle(title);
        ctx.json(Map.of("success", true));
    }

    // ---------- fragment settings ----------
    private void postFragmentSettings(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject body = new JSONObject(ctx.body());
        String contextUri = body.optString("contextUri", null);
        String groupName = body.optString("groupName", null);
        FragmentSettings settings = FragmentSettings.fromJson(body.getJSONObject("settings"));
        Node context = contextUri != null ? NodeFactory.createURI(contextUri) : null;
        datasetGraph.executeWrite(() -> datasetGraph.getFragmentStorage().save(context, groupName, settings, ictx));
        ctx.json(Map.of("success", true));
    }

    private void getFragmentSettings(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        String contextUri = ctx.queryParam("contextUri");
        String groupName = ctx.queryParam("groupName");
        Node context = contextUri != null ? NodeFactory.createURI(contextUri) : null;

        FragmentSettings settings = datasetGraph.calculateRead(() -> {
            if (groupName != null && !groupName.isEmpty()) {
                return datasetGraph.getFragmentStorage().load(context, groupName, ictx);
            } else if (context != null) {
                return datasetGraph.getFragmentStorage().load(context, ictx);
            } else {
                return datasetGraph.getFragmentStorage().load(ictx);
            }
        });

        if (settings == null) {
            ctx.status(404).json(Map.of("error", "Fragment settings not found"));
            return;
        }
        ctx.json(settings.toJson().toMap());
    }

    private void getFragmentSettingsAll(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        List<FragmentSettingsEntry> entries = datasetGraph.calculateRead(() -> datasetGraph.getFragmentStorage().loadAll(ictx));
        JSONArray array = new JSONArray();
        for (FragmentSettingsEntry entry : entries) {
            array.put(entry.toJson());
        }
        ctx.json(Map.of("fragmentSettings", array.toList()));
    }

    private void deleteFragmentSettings(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        String contextUri = ctx.queryParam("contextUri");
        String groupName = ctx.queryParam("groupName");
        Node context = contextUri != null ? NodeFactory.createURI(contextUri) : null;

        datasetGraph.executeWrite(() -> {
            if (groupName != null && !groupName.isEmpty()) {
                datasetGraph.getFragmentStorage().delete(context, groupName, ictx);
            } else if (context != null) {
                datasetGraph.getFragmentStorage().delete(context, ictx);
            } else {
                datasetGraph.getFragmentStorage().delete(ictx);
            }
        });
        ctx.json(Map.of("success", true));
    }

    private void getFragment(Context ctx) {
        String uri = ctx.pathParam("uri");
        InvocationContext ictx = fromJavalinContext(ctx);
        Locale locale = Locale.ENGLISH;

        String acceptLang = ctx.header("Accept-Language");
        if (acceptLang != null && !acceptLang.isBlank()) {
            try {
                List<Locale.LanguageRange> ranges = Locale.LanguageRange.parse(acceptLang);
                if (!ranges.isEmpty() && !ranges.get(0).getRange().equals("*")) {
                    locale = Locale.forLanguageTag(ranges.get(0).getRange());
                }
            } catch (IllegalArgumentException ignored) {
                // Fall back to English
            }
        }

        try {
            Node node = NodeFactory.createURI(uri);
            List<Fragment> fragments = datasetGraph.calculateRead(() -> {
                FragmentStorage storage = datasetGraph.getFragmentStorage();
                storage.suggestSettings(ictx);
                return storage.buildFragments(List.of(node), ictx);
            });

            Fragment fragment = fragments.get(0);
            if (fragment.getSubgraph().isEmpty()) {
                ctx.status(HttpStatus.NOT_FOUND);
                ctx.json(Map.of("error", "No fragment found for URI: " + uri));
                return;
            }

            ctx.json(fragment.toJsonFragment(locale).toString());
        } catch (IllegalArgumentException e) {
            ctx.status(HttpStatus.BAD_REQUEST);
            ctx.json(Map.of("error", "Invalid URI: " + uri));
        } catch (Exception e) {
            ctx.status(HttpStatus.INTERNAL_SERVER_ERROR);
            ctx.json(Map.of("error", "Failed to build fragment: " + e.getMessage()));
        }
    }

    // ---------- vue components ----------
    private void postVueComponent(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        JSONObject json;
        try {
            json = JSONUtils.parseOrdered(ctx.body());
        } catch (Exception ex) {
            throw new BadRequestResponse("Invalid JSON request body");
        }

        VueComponent component;
        try {
            component = VueComponent.fromJson(json);
            if (component.getPath().isBlank() || component.getName().isBlank()) {
                throw new BadRequestResponse("'path' and 'name' are required");
            }
            if (!(json.opt("bridges") instanceof JSONArray)) {
                throw new BadRequestResponse("'bridges' must be a JSON array");
            }
        } catch (BadRequestResponse ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestResponse("Invalid Vue component JSON");
        }

        datasetGraph.executeWrite(() -> datasetGraph.getVueComponentStorage().save(component, ictx));
        ctx.status(201).json(component.toJson().toString(4));
    }

    private void getVueComponents(Context ctx) {
        String path = ctx.queryParam("path");
        String name = ctx.queryParam("name");

        if (name != null && path == null) {
            throw new BadRequestResponse("'path' is required when 'name' is provided");
        }
        if (path != null && path.isBlank()) {
            throw new BadRequestResponse("'path' must not be blank");
        }
        if (name != null && name.isBlank()) {
            throw new BadRequestResponse("'name' must not be blank");
        }

        if (path != null && name != null) {
            VueComponent component = datasetGraph.calculateRead(() -> datasetGraph.getVueComponentStorage().load(path, name));
            if (component == null) {
                throw new NotFoundResponse("Vue component not found");
            }
            ctx.json(component.toJson().toString(4));
        } else if (path != null) {
            List<VueComponent> components = datasetGraph.calculateRead(() -> datasetGraph.getVueComponentStorage().loadByPath(path));
            JSONArray result = new JSONArray();
            for (VueComponent component : components) {
                result.put(component.toJson());
            }
            ctx.json(result.toString(4));
        } else {
            List<VueComponent> components = datasetGraph.calculateRead(() -> datasetGraph.getVueComponentStorage().loadAll());
            JSONArray result = new JSONArray();
            for (VueComponent component : components) {
                result.put(component.toJson());
            }
            ctx.json(result.toString(4));
        }
    }

    private void deleteVueComponent(Context ctx) {
        String path = ctx.queryParam("path");
        String name = ctx.queryParam("name");
        if (path == null || path.isBlank() || name == null || name.isBlank()) {
            throw new BadRequestResponse("Query parameters 'path' and 'name' are required");
        }

        VueComponent existing = datasetGraph.calculateRead(() -> datasetGraph.getVueComponentStorage().load(path, name));
        if (existing == null) {
            throw new NotFoundResponse("Vue component not found");
        }

        datasetGraph.executeWrite(() -> datasetGraph.getVueComponentStorage().delete(path, name));
        ctx.status(204);
    }

    private void getVueSandbox(Context ctx) {
        String prefix = "/vue-sandbox/";
        String requestPath = ctx.path();
        if (!requestPath.startsWith(prefix)) {
            ctx.status(404);
            return;
        }

        String relativePath = requestPath.substring(prefix.length());
        int lastDot = relativePath.lastIndexOf('.');
        if (lastDot < 0) {
            ctx.status(404);
            return;
        }

        String format = relativePath.substring(lastDot + 1);
        if (!format.equals("html") && !format.equals("js")) {
            ctx.status(404);
            return;
        }

        relativePath = relativePath.substring(0, lastDot);
        int lastSlash = relativePath.lastIndexOf('/');
        String path = lastSlash >= 0 ? relativePath.substring(0, lastSlash) : "";
        String name = lastSlash >= 0 ? relativePath.substring(lastSlash + 1) : relativePath;

        if (name.isBlank()) {
            ctx.status(404);
            return;
        }
        String finalPath = path.isBlank() ? "/" : "/" + path;

        String content = datasetGraph.calculateRead(()
                -> datasetGraph.getVueComponentStorage().loadAs(finalPath, name, "/app/", "/vue-sandbox/", format));

        if ("html".equals(format)) {
            ctx.contentType("text/html; charset=utf-8");
        } else {
            ctx.contentType("application/javascript; charset=utf-8");
        }
        ctx.result(content);
    }

    private void getVueComponentsZip(Context ctx) throws IOException {
        File tempZip;
        try {
            tempZip = File.createTempFile("vue-components-", ".zip");
            tempZip.deleteOnExit();
        } catch (IOException e) {
            ctx.status(500).result("Failed to create temp file: " + e.getMessage());
            return;
        }

        try {
            datasetGraph.executeRead(() -> datasetGraph.getVueComponentStorage().exportZip(tempZip));
        } catch (RuntimeException e) {
            tempZip.delete();
            ctx.status(500).result("Failed to create zip: " + e.getMessage());
            return;
        }

        String downloadName = "vue-components.zip";
        ctx.header("Content-Disposition", "attachment; filename=\"" + downloadName + "\"");
        ctx.contentType("application/zip");
        ctx.result(new java.io.FileInputStream(tempZip));
    }

    // ==============================
    // Authentication Handlers
    // ==============================
    private void postRegister(Context ctx) {
        String firstname = ctx.formParam("firstname");
        String lastname = ctx.formParam("lastname");
        String email = ctx.formParam("email");
        String username = ctx.formParam("username");

        if (firstname == null || lastname == null || email == null || username == null
                || firstname.isBlank() || lastname.isBlank() || email.isBlank() || username.isBlank()) {
            ctx.status(400).json(Map.of("success", false, "error", "Missing required form fields"));
            return;
        }

        try {
            User user = Txn.calculateRead(datasetGraph, () -> {
                try {
                    return datasetGraph.getUser(username, InvocationContext.EMPTY);
                } catch (IllegalStateException e) {
                    return null;
                }
            });

            if (user != null) {
                ctx.status(400).json(Map.of("success", false, "error", "Username already exists"));
                return;
            }

            String generatedPassword = Txn.calculateWrite(datasetGraph, ()
                    -> datasetGraph.addUser(firstname, lastname, email, username, InvocationContext.EMPTY));

            ctx.status(201).json(Map.of("success", true, "username", username, "generatedPassword", generatedPassword));

        } catch (Exception e) {
            e.printStackTrace();
            ctx.status(500).json(Map.of("success", false, "error", "Failed to register user"));
        }
    }

    private void postToken(Context ctx) {
        String username = ctx.formParam("username");
        String password = ctx.formParam("password");
        logger.info(() -> "Login attempt (password): username=" + username);

        User user;
        try {
            user = Txn.calculateRead(datasetGraph, () -> datasetGraph.getUser(username, InvocationContext.EMPTY));
        } catch (IllegalStateException ex) {
            logger.warning(() -> "Login failed (password): username=" + username + " reason=User not found");
            ctx.status(401).json(Map.of("successful", false));
            return;
        }

        if (!BCrypt.checkpw(password, user.getHashedPassword())) {
            logger.warning(() -> "Login failed (password): username=" + username + " reason=Wrong password");
            ctx.status(401).json(Map.of("successful", false));
            return;
        }

        logger.info(() -> "Login successful (password): username=" + username);
        giveToken(user, ctx);
    }

    private void postLogout(Context ctx) {
        Cookie cookie = new Cookie("access_token", "");
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        cookie.setMaxAge(0);
        ctx.cookie(cookie);
        ctx.json(Map.of("successful", true, "redirect", "/"));
    }

    private void getAuthMe(Context ctx) {
        InvocationContext ictx = fromJavalinContext(ctx);
        User user = Txn.calculateRead(datasetGraph, ()
                -> datasetGraph.getUser(ctx.attribute("user.username"), ictx));
        ctx.json(user.toMap());
    }

    private void putPassword(Context ctx) {
        String username = ctx.attribute("user.username");
        try {
            JSONObject body = new JSONObject(ctx.body());
            String oldPassword = body.getString("oldPassword");
            String newPassword = body.getString("newPassword");

            Txn.executeWrite(datasetGraph, () -> datasetGraph.changePassword(username, oldPassword, newPassword));
            ctx.status(204);

        } catch (JSONException e) {
            ctx.status(400).result("Request must contain 'oldPassword' and 'newPassword'.");
        } catch (IllegalArgumentException e) {
            ctx.status(400).result(e.getMessage());
        } catch (SecurityException e) {
            ctx.status(401).result(e.getMessage());
        } catch (Exception e) {
            ctx.status(500).result("Failed to change password.");
        }
    }

    private void postSwitchUser(Context ctx) {
        String username = ctx.pathParam("username");
        logger.info(() -> "Switch user attempt: target=" + username);

        String token = getToken(ctx);

        // 1. token is secret and /auth/su/admin is used
        if (config.isAdminsecretEnabled()) {
            if (username.equals(UserGroupManagement.ADMIN_USERNAME)) {
                String secret = Objects.requireNonNull(
                        System.getProperty(AticServer.ATIC_ADMIN_SECRET_ENV, System.getenv(AticServer.ATIC_ADMIN_SECRET_ENV)),
                        AticServer.ATIC_ADMIN_SECRET_ENV + " configuration missing");

                if (token.equals(secret)) {
                    User user;
                    try {
                        user = Txn.calculateRead(datasetGraph, () -> datasetGraph.getUser(username, InvocationContext.EMPTY));
                    } catch (IllegalStateException ex) {
                        logger.warning(() -> "Switch user failed: target=" + username + " reason=Admin user not found");
                        ctx.status(401).json(Map.of("successful", false));
                        return;
                    }
                    logger.info(() -> "Switch user successful: target=" + username + " method=admin_secret");
                    giveToken(user, ctx);
                    return;
                } else {
                    logger.warning(() -> "Switch user failed: target=" + username + " method=admin_secret reason=Wrong secret");
                    ctx.status(401).json(Map.of("successful", false));
                    return;
                }
            }
        }

        // 2. token is admin token and /auth/su/user is used
        if (config.isSwitchuserEnabled()) {
            try {
                JSONObject payload = JwtUtil.validateToken(token);
                String type = payload.getString("type");
                String un = payload.getString("username");
                if (type.equals("user") && un.equals(UserGroupManagement.ADMIN_USERNAME)) {
                    User user;
                    try {
                        user = Txn.calculateRead(datasetGraph, () -> datasetGraph.getUser(username, InvocationContext.EMPTY));
                    } catch (IllegalStateException ex) {
                        logger.warning(() -> "Switch user failed: target=" + username + " method=admin_jwt reason=User not found");
                        ctx.status(401).json(Map.of("successful", false));
                        return;
                    }
                    logger.info(() -> "Switch user successful: target=" + username + " method=admin_jwt");
                    giveToken(user, ctx);
                } else {
                    logger.warning(() -> "Switch user failed: target=" + username + " method=admin_jwt reason=Not admin (user=" + un + ")");
                    throw new UnauthorizedResponse("Unauthorized: admin required");
                }
            } catch (JWTVerificationException e) {
                logger.warning(() -> "Switch user failed: target=" + username + " method=admin_jwt reason=Invalid token: " + e.getMessage());
                throw new UnauthorizedResponse("Unauthorized: " + e.getMessage());
            }
        }
    }

    private void giveToken(User user, Context ctx) {
        String jwt = JwtUtil.createToken(user);
        Cookie cookie = new Cookie("access_token", jwt);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(60 * 60 * 24);
        cookie.setSecure(ctx.req().isSecure());
        ctx.cookie(cookie);
        ctx.json(Map.of("access_token", jwt, "successful", true, "redirect", getConfig().getLandingpage()));
    }

    // ==============================
    // Authorization Middleware
    // ==============================
    private void authorizationMiddleware(Context ctx) {
        if (ctx.method() == HandlerType.OPTIONS) {
            return;
        }

        String path = ctx.path();
        if (path.equals("/") || path.equals("/about") || path.equals("/favicon.ico")
                || path.equals("/auth/token") || path.equals("/auth/register")
                || path.startsWith("/app")) {
            return;
        }

        if ((config.isAdminsecretEnabled() || config.isSwitchuserEnabled())
                && path.startsWith("/auth/su/")) {
            return;
        }

        String token = getToken(ctx);
        try {
            JSONObject payload = JwtUtil.validateToken(token);
            for (String key : payload.keySet()) {
                ctx.attribute("user." + key, payload.get(key));
            }
        } catch (JWTVerificationException e) {
            throw new UnauthorizedResponse("Unauthorized: " + e.getMessage());
        }
    }

    private String getToken(Context ctx) {
        String token = null;

        String auth = ctx.header("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            token = auth.substring("Bearer ".length());
        }

        if (token == null) {
            token = ctx.cookie("access_token");
        }

        if (token == null || token.isEmpty()) {
            throw new UnauthorizedResponse("Missing token");
        }

        return token;
    }

    /**
     * Returns the ATIC configuration.
     */
    public AticConfig getConfig() {
        return config;
    }

    /**
     * Returns the RDF dataset graph.
     */
    public SqliteAticDatasetGraph getDatasetGraph() {
        return datasetGraph;
    }

    /**
     * Returns the MoleculeEndpoint (initialized during route registration).
     */
    public MoleculeEndpoint getMoleculeEndpoint() {
        return moleculeEndpoint;
    }
}
