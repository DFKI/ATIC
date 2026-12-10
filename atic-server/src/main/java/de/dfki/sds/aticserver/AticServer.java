package de.dfki.sds.aticserver;

import de.dfki.sds.atic.ac.PermissionDeniedException;
import de.dfki.sds.atic.jenatic.InvocationContext;
import de.dfki.sds.aticsqlite.Capabilities;
import de.dfki.sds.aticsqlite.Database;
import de.dfki.sds.aticsqlite.DatabaseLongLivedConnection;
import de.dfki.sds.aticsqlite.DatabaseOptions;
import de.dfki.sds.aticsqlite.SqliteAticDatasetGraph;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.http.staticfiles.Location;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * ATIC server entry point.
 * <p>
 * This class manages the server lifecycle (initialization, startup, shutdown) and the RDF storage layer. All HTTP route registration is delegated to
 * {@link AticRoutes} so that routes can be reused with an external Javalin instance.
 * <p>
 * Typical usage:
 * <pre>
 *   AticConfig config = ConfigLoader.load(AticConfig.class, args);
 *   AticServer server = new AticServer(config);
 *   server.init();
 * </pre>
 * <p>
 * For embedding ATIC routes into an external Javalin instance:
 * <pre>
 *   AticConfig config = ...;
 *   AticServer server = new AticServer(config);
 *   // Initialize database and folders, but don't start Javalin
 *   server.initNoStart();
 *
 *   Javalin externalJavalin = Javalin.create(...);
 *   AticRoutes routes = new AticRoutes(server.getDatasetGraph(), config,
 *          java.util.logging.Logger.getLogger("root"));
 *   routes.registerRoutes(externalJavalin.getRoutes());
 *   externalJavalin.start(...);
 * </pre>
 */
public class AticServer {

    private static final Logger LOGGER = Logger.getLogger(AticServer.class.getName());

    private static final long startMillis = System.currentTimeMillis();

    public static final String ATIC_ADMIN_SECRET_ENV = "ATIC_ADMIN_SECRET";
    public static final String JWT_SECRET_ENV = "JWT_SECRET";

    /**
     * Returns the formatted uptime since server start.
     */
    public static String getUptime() {
        Duration elapsed = Duration.ofMillis(System.currentTimeMillis() - startMillis);
        long days = elapsed.toDays();
        long hours = elapsed.toHours() % 24;
        long minutes = elapsed.toMinutes() % 60;
        long seconds = elapsed.getSeconds() % 60;

        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append("d ");
        }
        if (hours > 0 || days > 0) {
            sb.append(hours).append("h ");
        }
        if (minutes > 0 || hours > 0 || days > 0) {
            sb.append(minutes).append("m ");
        }
        sb.append(seconds).append("s");
        return sb.toString();
    }

    /**
     * Returns the server start time as a formatted date string.
     */
    public static String getStartTime() {
        java.time.Instant instant = java.time.Instant.ofEpochMilli(startMillis);
        java.time.ZoneId zoneId = java.time.ZoneId.systemDefault();
        return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
                .format(instant.atZone(zoneId));
    }

    private Javalin app;

    private AticConfig config;
    private File dataFolder;
    private File logsFolder;
    private File cdceFolder;
    private File patchesFolder;

    private SqliteAticDatasetGraph datasetGraph;
    private MoleculeEndpoint moleculeEndpoint;

    private RDFPatchWriter rdfPatchWriter;
    private AticRoutes aticRoutes;

    /**
     * Creates a new ATIC server with the given configuration.
     * <p>
     * This constructor initializes folders, logging, and the database but does not start the HTTP server. Call {@link #init()} to start.
     *
     * @param config the ATIC configuration
     */
    public AticServer(AticConfig config) {
        this.config = config;
        initFolders();
        initLogging();
        logStartup();

        // write rdf patches to folder
        rdfPatchWriter = new RDFPatchWriter(patchesFolder,
                Duration.ofSeconds(config.getRdfpatchRotationinterval()));

        // database
        File sqliteDatabaseFile = new File(dataFolder, "atic.sqlite");
        DatabaseOptions options = new DatabaseOptions.Builder(sqliteDatabaseFile.toString())
                .busyTimeoutMs(config.databaseBusyTimeoutMs)
                .enableWal(config.databaseWalEnabled)
                .enableForeignKeys(config.databaseForeignKeysEnabled)
                .build();
        Database database = new DatabaseLongLivedConnection(options);

        // from config to capabilities
        Capabilities.Builder capBuilder = Capabilities.builder();
        capBuilder.rdfStarEnabled(config.isRdfStarEnabled());
        capBuilder.propertyTypeAware(config.isPropertyTypeAware());
        capBuilder.invexEnabled(config.isInvexEnabled());

        datasetGraph = new SqliteAticDatasetGraph(database, rdfPatchWriter, capBuilder.build());
        
        LOGGER.info(() -> "isInvexAvailable: " + datasetGraph.isInvexAvailable());
    }

    private void logStartup() {
        LOGGER.info("==========================================================");
        LOGGER.info("  ATIC Server Starting");
        LOGGER.info("==========================================================");

        // --- log concrete folder paths (these are always the same) ---
        LOGGER.info(() -> "  Home directory : " + config.home.getAbsolutePath());
        LOGGER.info(() -> "  Data folder    : " + dataFolder.getAbsolutePath());
        LOGGER.info(() -> "  Logs folder    : " + logsFolder.getAbsolutePath());
        LOGGER.info(() -> "  CDCE folder    : " + cdceFolder.getAbsolutePath());
        LOGGER.info(() -> "  Patches folder : " + patchesFolder.getAbsolutePath());
        LOGGER.info(() -> "  Database       : " + new File(dataFolder, "atic.sqlite").getAbsolutePath());

        // --- log all config fields generically via reflection ---
        LOGGER.info("  --- Configuration ---");
        Map<String, Object> allFields = collectConfigFields(config);
        allFields.forEach((key, value)
                -> LOGGER.info(() -> "  " + key + " : " + truncate(value)));
        LOGGER.info("  --- End Configuration ---");
    }

    /**
     * Collect all public fields and getter-derived properties from the config object. Fields and getters with the same name are merged (getter value wins).
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> collectConfigFields(Object config) {
        // Use TreeMap for sorted keys → admin can scan easily
        Map<String, Object> fields = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        for (Class<?> clazz = config.getClass(); clazz != null; clazz = clazz.getSuperclass()) {
            for (Field f : clazz.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    continue;
                }
                try {
                    f.setAccessible(true);
                    fields.put(f.getName(), f.get(config));
                } catch (IllegalAccessException ignored) {
                }
            }
        }

        return fields;
    }

    /**
     * Returns true if the value is small/simple enough for startup logging (primitives, Strings ≤ 100 chars, File, small Maps/Collections of simple items).
     */
    private static boolean isSimple(Object value) {
        if (value instanceof String s && s.length() > 100) {
            return false;
        }
        if (value instanceof CharSequence) {
            return value.toString().length() <= 100;
        }
        if (value instanceof Map<?, ?> map) {
            if (map.size() > 10) {
                return false;
            }
            return map.values().stream().allMatch(AticServer::isSimple);
        }
        if (value instanceof Iterable<?> iter) {
            return java.util.stream.StreamSupport.stream(iter.spliterator(), false)
                    .limit(100).noneMatch(v -> !isSimple(v));
        }
        return true;
    }

    /**
     * Truncates a value to one line: replaces newlines/whitespace runs with spaces, and truncates at 200 chars.
     */
    private static String truncate(Object value) {
        if (value == null) {
            return "null";
        }
        String s = value.toString()
                .replaceAll("\\s+", " ")
                .trim();
        return s.length() > 200 ? s.substring(0, 200) + "…" : s;
    }

    // ==============================
    // Lifecycle
    // ==============================
    /**
     * Initializes and starts the HTTP server with default settings.
     */
    public void init() {
        init(null);
    }

    /**
     * Initializes and starts the HTTP server with optional additional configuration.
     *
     * @param additionalInit optional callback for additional Javalin configuration
     */
    public void init(BiConsumer<JavalinConfig, AticConfig> additionalInit) {
        LOGGER.info("Initializing Javalin HTTP server...");

        app = Javalin.create(javalinConf -> {
            javalinConf.http.defaultContentType = "application/json";
            javalinConf.staticFiles.add(staticFiles -> {
                staticFiles.hostedPath = "/app";
                staticFiles.directory = "/de/dfki/sds/aticserver/www/app";
                staticFiles.location = Location.CLASSPATH;
            });

            if (config.getCorsAllowHost() != null) {
                javalinConf.bundledPlugins.enableCors(cors -> {
                    cors.addRule(rule -> {
                        rule.allowHost(config.getCorsAllowHost(),
                                "http://" + config.getHost() + ":" + config.getPort());
                        rule.allowCredentials = config.isCorsAllowCredentials();
                    });
                });
                javalinConf.bundledPlugins.enableHttpAllowedMethodsOnRoutes();
            }

            javalinConf.routes.exception(PermissionDeniedException.class, (e, ctx) -> {
                ctx.status(HttpStatus.FORBIDDEN);
                ctx.result(e.getMessage());
            });
            javalinConf.routes.exception(Exception.class, (e, ctx) -> {
                System.err.println("==========================================");
                System.err.println(LocalDateTime.now().toString());
                e.printStackTrace();
                ctx.status(HttpStatus.INTERNAL_SERVER_ERROR);
                ctx.result(e.getMessage());
            });

            // Redirect paths ending with "/" (except root)
            javalinConf.routes.before(ctx -> {
                String path = ctx.path();
                if (!path.equals("/") && path.endsWith("/")) {
                    ctx.redirect(path.substring(0, path.length() - 1));
                }
            });

            // Delegate route registration to AticRoutes
            aticRoutes = new AticRoutes(datasetGraph, config, LOGGER);
            aticRoutes.registerRoutes(javalinConf.routes);
            LOGGER.info("Route registration complete");

            if (additionalInit != null) {
                additionalInit.accept(javalinConf, config);
            }
        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOGGER.info("Received shutdown signal. Stopping server...");
            close();
        }, "shutdown-hook"));

        app.start(config.getHost(), config.getPort());
        LOGGER.info("==========================================================");
        LOGGER.info("  ATIC Server started");
        LOGGER.info(() -> "  Listen       : http://" + config.getHost() + ":" + config.getPort());
        LOGGER.info("==========================================================");
    }

    /**
     * Initializes the server infrastructure (database, folders, logging) but does not start the HTTP server. Call this when embedding ATIC routes into an
     * external Javalin instance.
     * <p>
     * After calling this, use {@link AticRoutes} to register routes:
     * <pre>
     *   server.initNoStart();
     *   AticRoutes routes = new AticRoutes(server.getDatasetGraph(), config,
     *          java.util.logging.Logger.getLogger("root"));
     *   routes.registerRoutes(externalJavalin.getRoutes());
     * </pre>
     */
    public void initNoStart() {
        LOGGER.info("Initializing ATIC routes (no-start mode)...");
        aticRoutes = new AticRoutes(datasetGraph, config, LOGGER);
        LOGGER.info("Route registration complete (no-start mode)");
    }

    /**
     * Stops the HTTP server and closes the database.
     */
    public void close() {
        datasetGraph.close();
        app.stop();
    }

    // ==============================
    // Configuration & Folders
    // ==============================
    private void initFolders() {
        dataFolder = new File(config.home, "data");
        dataFolder.mkdirs();

        logsFolder = new File(config.home, "logs");
        logsFolder.mkdirs();

        cdceFolder = new File(config.home, "cdce");
        cdceFolder.mkdirs();

        patchesFolder = new File(config.home, "patches");
        patchesFolder.mkdirs();
    }

    private static final String LOG_FORMAT = "%1$tF %1$tT.%1$tL %-7s [%3$s] %4$s%5$s%n";

    private void initLogging() {
        try {
            if (config.getLocale() != null && !config.getLocale().isEmpty()) {
                Locale locale = Locale.forLanguageTag(config.locale);
                Locale.setDefault(locale);
            }

            File logFile = new File(logsFolder, "atic.log");

            // always disable parent handlers FIRST
            LOGGER.setUseParentHandlers(false);

            FileHandler fileHandler = new FileHandler(logFile.getAbsolutePath(), true);
            fileHandler.setFormatter(createLogFormatter());
            LOGGER.addHandler(fileHandler);

            if (config.isPrintLog()) {
                ConsoleHandler consoleHandler = new ConsoleHandler();
                consoleHandler.setFormatter(createLogFormatter());
                LOGGER.addHandler(consoleHandler);
            }

            LOGGER.info("Logging initialized at " + logFile.getAbsolutePath());

        } catch (IOException e) {
            throw new RuntimeException("Failed to initialize logging", e);
        }
    }

    private static SimpleFormatter createLogFormatter() {
        return new SimpleFormatter() {
            @Override
            public synchronized String format(LogRecord record) {
                String exception = "";
                if (record.getThrown() != null) {
                    StringWriter sw = new StringWriter();
                    record.getThrown().printStackTrace(new PrintWriter(sw));
                    exception = sw.toString();
                }
                return String.format(LOG_FORMAT,
                        record.getMillis(),
                        record.getLevel().getLocalizedName(),
                        record.getLoggerName(),
                        formatMessage(record),
                        exception);
            }
        };
    }

    // ==============================
    // Accessors (for tests and embedding)
    // ==============================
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
     * Returns the data folder.
     */
    public File getDataFolder() {
        return dataFolder;
    }

    /**
     * Returns the logs folder.
     */
    public File getLogsFolder() {
        return logsFolder;
    }

    /**
     * Returns the CDCE configuration folder.
     */
    public File getCdceFolder() {
        return cdceFolder;
    }

    /**
     * Returns the RDF patches folder.
     */
    public File getPatchesFolder() {
        return patchesFolder;
    }

    /**
     * Returns the MoleculeEndpoint instance.
     */
    public MoleculeEndpoint getMoleculeEndpoint() {
        return aticRoutes != null ? aticRoutes.getMoleculeEndpoint() : null;
    }

    /**
     * Returns the RDFPatchWriter instance.
     */
    public RDFPatchWriter getRdfPatchWriter() {
        return rdfPatchWriter;
    }

    /**
     * Returns the AticRoutes instance (for embedding scenarios).
     */
    public AticRoutes getAticRoutes() {
        return aticRoutes;
    }

    // ==============================
    // Static wrappers (backward compatibility for MoleculeEndpoint, ConfigDrivenCrudEndpoints)
    // ==============================
    /**
     * Transfers user context from a Javalin Context to a Jena Context.
     */
    public static void transferContext(Context javalinContext, org.apache.jena.sparql.util.Context jenaContext) {
        AticRoutes.transferContext(javalinContext, jenaContext);
    }

    /**
     * Transfers an InvocationContext directly to a Jena Context. Used by tests and internal code.
     */
    public static void transferContext(InvocationContext ictx, org.apache.jena.sparql.util.Context jenaContext) {
        jenaContext.put(InvocationContext.USER_ID, ictx.getUserId());
        jenaContext.put(InvocationContext.PRIMARY_GROUP_ID, ictx.getPrimaryGroupId());
        jenaContext.put(InvocationContext.GROUP_IDS, ictx.getGroupIds());
    }

    /**
     * Creates an ATIC InvocationContext from a Javalin HTTP request context.
     */
    public static InvocationContext fromJavalinContext(Context ctx) {
        return AticRoutes.fromJavalinContext(ctx);
    }
}
