package de.dfki.sds.aticserver;

import java.io.InputStream;
import java.util.Properties;
import org.apache.jena.graph.Node;
import org.apache.jena.rdfpatch.RDFChanges;
import org.apache.jena.rdfpatch.RDFPatch;
import org.apache.jena.rdfpatch.RDFPatchOps;

/**
 *
 */
public class Utils {

    public static String getVersion() {
        try (InputStream is = Utils.class.getClassLoader()
                .getResourceAsStream("META-INF/atic/build-info.properties")) {

            if (is == null) {
                return "";
            }

            Properties props = new Properties();
            props.load(is);
            return props.getProperty("build.version", "");

        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Load build-info.properties and return the formatted build date/time.
     */
    public static String getBuildDate() {
        try (InputStream is = Utils.class.getClassLoader()
                .getResourceAsStream("META-INF/atic/build-info.properties")) {

            if (is == null) {
                return "unknown";
            }

            Properties props = new Properties();
            props.load(is);
            return props.getProperty("build.timestamp", "unknown");

        } catch (Exception e) {
            return "unknown";
        }
    }

    /**
     * Return the Java version the server is running on.
     */
    public static String getJavaVersion() {
        return System.getProperty("java.version", "unknown");
    }

    /**
     * Return the OS name.
     */
    public static String getOsName() {
        return System.getProperty("os.name", "unknown");
    }

    /**
     * Return the OS version.
     */
    public static String getOsVersion() {
        return System.getProperty("os.version", "unknown");
    }

    /**
     * Return the absolute user home directory.
     */
    public static String getUserHome() {
        return System.getProperty("user.home", "unknown");
    }

    /**
     * Return heap memory usage in human-readable format.
     */
    public static String getMemoryUsage() {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        long max = rt.maxMemory();
        return formatBytes(used) + " / " + formatBytes(max);
    }

    /**
     * Return the short git commit hash, or "unknown" if not available.
     */
    public static String getGitHash() {
        try (InputStream is = Utils.class.getClassLoader()
                .getResourceAsStream("META-INF/atic/git.properties")) {

            if (is == null) {
                return "unknown";
            }

            Properties props = new Properties();
            props.load(is);
            return props.getProperty("git.commit.id.abbrev", "unknown");

        } catch (Exception e) {
            return "unknown";
        }
    }

    /**
     * Format bytes as human-readable string.
     */
    private static String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024 * 1024) {
            return String.format("%.1f MB", bytes / (1024.0 * 1024));
        }
        return String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024));
    }

    public static RDFPatch invertPatch(RDFPatch patch) {
        return RDFPatchOps.build(changes -> {
            patch.apply(new RDFChanges() {

                @Override
                public void header(String field, Node value) {
                    // Keep headers as-is (or ignore them)
                    changes.header(field, value);
                }

                @Override
                public void add(Node g, Node s, Node p, Node o) {
                    changes.delete(g, s, p, o);
                }

                @Override
                public void delete(Node g, Node s, Node p, Node o) {
                    changes.add(g, s, p, o);
                }

                @Override
                public void addPrefix(Node gn, String prefix, String uriStr) {
                    changes.deletePrefix(gn, prefix);
                }

                @Override
                public void deletePrefix(Node gn, String prefix) {
                    // Cannot invert without knowing the old URI.
                }

                @Override
                public void txnAbort() {
                    changes.txnAbort();
                }

                @Override
                public void segment() {
                    changes.segment();
                }

                @Override
                public void start() {
                    changes.start();
                }

                @Override
                public void finish() {
                    changes.finish();
                }

                @Override
                public void txnBegin() {
                    changes.txnBegin();
                }

                @Override
                public void txnCommit() {
                    changes.txnCommit();
                }
            });
        });
    }

}
