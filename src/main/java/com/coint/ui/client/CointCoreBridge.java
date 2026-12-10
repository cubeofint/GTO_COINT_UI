package com.coint.ui.client;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Server addresses owned by CointCoreGTO. COINT UI never stores IPs itself: it reads
 * {@code config/cointcoregto-servers.properties} (written by CointCore) and falls back to a
 * reflective CointCore API when that class is present.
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
        return value("mirror");
    }

    public static String hub() {
        return value("hub");
    }

    /** Forces a re-read (e.g. after the player edits the CointCore file). */
    public static void reload() {
        cache = null;
    }

    private static String value(String key) {
        Properties props = load();
        String fromFile = props.getProperty(key, "").trim();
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
