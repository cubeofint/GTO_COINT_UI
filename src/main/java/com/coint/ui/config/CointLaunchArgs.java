package com.coint.ui.config;

import com.coint.ui.CointUiMod;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Launch-time configuration, driven by JVM arguments (or environment variables).
 *
 * <pre>
 * -Dcoint.edition=expert|normal   edition flag (default: build marker / normal)
 * -Dcoint.badge=GTO EXPERT        top-bar badge text (server branding still wins)
 * -Dcoint.serverLine=...          small line under the online card
 * -Dcoint.debug=true              verbose COINT logging
 * </pre>
 *
 * <p>Resolution order for the edition: server branding (runtime, handled by the client),
 * {@code -Dcoint.edition}, {@code COINT_EDITION}, the jar marker
 * {@code assets/coint_ui/edition.txt}, then {@code normal}.</p>
 */
public final class CointLaunchArgs {
    public static final String PROP_EDITION = "coint.edition";
    public static final String PROP_BADGE = "coint.badge";
    public static final String PROP_SERVER_LINE = "coint.serverLine";
    public static final String PROP_DEBUG = "coint.debug";
    public static final String ENV_EDITION = "COINT_EDITION";

    public enum Edition {
        NORMAL, EXPERT;

        public String label() {
            return this == EXPERT ? "EXPERT" : "NORMAL";
        }
    }

    private static volatile Edition edition;
    private static volatile String source;
    private static volatile boolean logged;

    private CointLaunchArgs() {}

    public static Edition edition() {
        Edition current = edition;
        if (current != null) return current;
        synchronized (CointLaunchArgs.class) {
            if (edition != null) return edition;
            String property = property(PROP_EDITION);
            if (!property.isEmpty()) {
                edition = parse(property, PROP_EDITION);
                source = "-D" + PROP_EDITION;
            } else {
                String env = System.getenv().getOrDefault(ENV_EDITION, "").trim();
                if (!env.isEmpty()) {
                    edition = parse(env, ENV_EDITION);
                    source = "env " + ENV_EDITION;
                } else {
                    edition = markerEdition();
                    source = "edition.txt";
                }
            }
            logOnce();
            return edition;
        }
    }

    public static boolean expert() {
        return edition() == Edition.EXPERT;
    }

    /**
     * Edition explicitly requested by {@code -Dcoint.edition} or {@code COINT_EDITION}.
     * Returns {@code null} when neither is set, so callers can fall back to runtime
     * sources (server branding, title, marker).
     */
    public static Edition explicitEdition() {
        String property = property(PROP_EDITION);
        if (!property.isEmpty()) return parse(property, PROP_EDITION);
        String env = System.getenv().getOrDefault(ENV_EDITION, "").trim();
        if (!env.isEmpty()) return parse(env, ENV_EDITION);
        return null;
    }

    public static String editionLabel() {
        return edition().label();
    }

    /** Where the edition came from, e.g. {@code -Dcoint.edition}. */
    public static String editionSource() {
        edition();
        return source;
    }

    /** Optional top-bar badge; empty means "use the edition default". */
    public static String badge() {
        return property(PROP_BADGE);
    }

    /** Optional line under the online card; empty means "use the default". */
    public static String serverLine() {
        return property(PROP_SERVER_LINE);
    }

    public static boolean debug() {
        String value = property(PROP_DEBUG);
        return value.equalsIgnoreCase("true") || value.equalsIgnoreCase("1")
                || value.equalsIgnoreCase("yes");
    }

    /** For tests / launcher integration; next {@link #edition()} re-reads the properties. */
    public static void reload() {
        edition = null;
        source = null;
        logged = false;
    }

    private static String property(String key) {
        try {
            return System.getProperty(key, "").trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static Edition parse(String raw, String origin) {
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.equals("expert")) return Edition.EXPERT;
        if (value.equals("normal")) return Edition.NORMAL;
        CointUiMod.LOGGER.warn("[COINT] unknown edition '{}' from {}; using normal", raw, origin);
        return Edition.NORMAL;
    }

    private static Edition markerEdition() {
        try (InputStream in = CointLaunchArgs.class.getResourceAsStream(
                "/assets/coint_ui/edition.txt")) {
            if (in != null) {
                String value = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
                if (!value.isEmpty()) return parse(value, "edition.txt");
            }
        } catch (Throwable ignored) {
            // missing marker = normal
        }
        return Edition.NORMAL;
    }

    private static void logOnce() {
        if (logged) return;
        logged = true;
        CointUiMod.LOGGER.info("[COINT] edition={} (source: {})", edition.label(), source);
        if (debug()) {
            CointUiMod.LOGGER.info("[COINT] launch args: badge='{}', serverLine='{}'",
                    badge(), serverLine());
        }
    }

}
