package com.coint.ui.branding;

import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Per-server menu branding, read from {@code config/coint_ui/branding.properties}.
 *
 * <pre>
 * badge=GTO EXPERT
 * serverLine=GREG TECH ODYSSEY · COINT GTO EXPERT
 * </pre>
 *
 * <p>Synced to clients on login, so one jar can serve both the normal and the
 * expert server without branching the build.</p>
 */
public final class ServerBranding {
    private static volatile Properties cache;

    private ServerBranding() {}

    public static void reload() {
        cache = null;
    }

    public static String badge() {
        return value("badge");
    }

    public static String serverLine() {
        return value("serverLine");
    }

    /** {@code normal} or {@code expert}; controls the small tag under the subtitle. */
    public static String edition() {
        return value("edition");
    }

    private static String value(String key) {
        Properties props = load();
        return props.getProperty(key, "").trim();
    }

    private static Properties load() {
        Properties current = cache;
        if (current != null) return current;
        Properties props = new Properties();
        try {
            Path path = FMLPaths.CONFIGDIR.get().resolve("coint_ui").resolve("branding.properties");
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, """
                        # Text shown in the COINT main menu top bar (empty = hidden).
                        badge=
                        # Small line under the online card (empty = default text).
                        serverLine=GREG TECH ODYSSEY · COINT GTO
                        # normal | expert - small tag under the subtitle.
                        edition=normal
                        """, StandardCharsets.UTF_8);
            }
            if (Files.exists(path)) {
                // UTF-8: Properties.load(InputStream) is ISO-8859-1 and mangles "·".
                try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
            }
        } catch (Throwable ignored) {
            // defaults below
        }
        cache = props;
        return props;
    }
}
