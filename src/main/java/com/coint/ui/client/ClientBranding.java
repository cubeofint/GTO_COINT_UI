package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Client-side cache of the last server's menu branding. The title screen is shown
 * before connecting, so the values are persisted and reused on the next launch.
 */
public final class ClientBranding {
    private static final String FILE = "branding.properties";
    private static volatile String badge;
    private static volatile String serverLine;
    private static volatile String edition;

    private ClientBranding() {}

    public static String badge() {
        load();
        return badge == null ? "" : badge;
    }

    public static String serverLine() {
        load();
        return serverLine == null ? "" : serverLine;
    }

    public static String edition() {
        load();
        return edition == null ? "" : edition;
    }

    public static boolean expert() {
        return "expert".equalsIgnoreCase(edition());
    }

    public static void apply(String newBadge, String newServerLine, String newEdition) {
        badge = newBadge == null ? "" : newBadge;
        serverLine = newServerLine == null ? "" : newServerLine;
        edition = newEdition == null ? "" : newEdition;
        save();
    }

    private static synchronized void load() {
        if (badge != null) return;
        Properties props = new Properties();
        try {
            Path path = path();
            if (Files.exists(path)) {
                try (var reader = Files.newBufferedReader(path, java.nio.charset.StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
            }
        } catch (Throwable ignored) {
            // empty defaults
        }
        badge = sanitize(props.getProperty("badge", ""));
        serverLine = sanitize(props.getProperty("serverLine", ""));
        edition = sanitize(props.getProperty("edition", ""));
    }

    /** Old caches were written as ISO-8859-1, which turned "·" into "Â·". */
    private static String sanitize(String value) {
        if (value == null) return "";
        return value.replace("Â·", "·").replace("Â ", " ").trim();
    }

    private static void save() {
        try {
            Properties props = new Properties();
            props.setProperty("badge", badge == null ? "" : badge);
            props.setProperty("serverLine", serverLine == null ? "" : serverLine);
            props.setProperty("edition", edition == null ? "" : edition);
            Path path = path();
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                props.store(out, "Last COINT server menu branding");
            }
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[Branding] cannot cache menu branding: {}", t.toString());
        }
    }

    private static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_ui-client").resolve(FILE);
    }
}
