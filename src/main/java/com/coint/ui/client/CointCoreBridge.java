package com.coint.ui.client;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * The lobby login hook uses the CointCoreGTO API. Prefer these same routes over
 * stale entries in legacy {@code config/cointcoregto-servers.properties}.
 */
public final class CointCoreBridge {
    private static final String FILE = "cointcoregto-servers.properties";
    private static volatile Properties cache;

    private CointCoreBridge() {}

    public static String normal() {
        return value("normal");
    }

    public static String expert() {
        return value("expert");
    }

    public static String mirror() {
        String relay = reflective("mirror");
        return relay.isBlank() ? property("mirror") : relay;
    }

    public static String hub() {
        String lobby = reflective("hub");
        return lobby.isBlank() ? property("hub") : lobby;
    }

    /** Forces a re-read (e.g. after the player edits the CointCore file). */
    public static void reload() {
        cache = null;
    }

    private static String property(String key) {
        return load().getProperty(key, "").trim();
    }

    private static String value(String key) {
        String fromFile = property(key);
        if (!fromFile.isEmpty()) return fromFile;
        return reflective(key);
    }

    private static Properties load() {
        Properties current = cache;
        if (current != null) return current;
        Properties props = new Properties();
        try {
            Path path = FMLPaths.CONFIGDIR.get().resolve(FILE);
            if (Files.exists(path)) {
                try (InputStream in = Files.newInputStream(path)) {
                    props.load(in);
                }
            }
        } catch (Throwable ignored) {
            // no CointCore config: reflective fallback below
        }
        cache = props;
        return props;
    }

    private static String reflective(String key) {
        try {
            Class<?> type = Class.forName("Crazer.cubeofinterest.cointcoregto.CointCoreServers");
            Object value = type.getMethod(key).invoke(null);
            return value instanceof String text ? text.trim() : "";
        } catch (Throwable ignored) {
            return "";
        }
    }
}
