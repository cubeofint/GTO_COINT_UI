package com.coint.economy.client.mui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shared COINT UI preferences for the ModernUI terminal: the same file COINT UI and
 * COINT Cosmetics read ({@code config/coint_ui-client.json}), so scale, opacity, font and
 * text size never diverge between menus.
 */
public final class TerminalPrefs {
    private TerminalPrefs() {
    }

    public static int uiScalePct() {
        return clamp(readInt("uiScalePct", 125), 40, 200);
    }

    public static float uiScale() {
        return uiScalePct() / 100F;
    }

    public static int opacityPct() {
        return clamp(readInt("opacityPct", 100), 20, 100);
    }

    public static float opacity() {
        return opacityPct() / 100F;
    }

    /** Font id from COINT UI: {@code coint:tektur}, {@code coint:alumni}, {@code coint:inter}, {@code coint:barlow}, {@code sys:<family>}. */
    public static String font() {
        return readString("font", "coint:tektur");
    }

    /** Shared COINT UI motion switches. */
    public static boolean motionFx() {
        return readBool("motionFx", true);
    }

    public static boolean clicks() {
        return readBool("clicks", true);
    }

    public static boolean notices() {
        return readBool("notices", true);
    }

    public static boolean pageAnimation() {
        return readBool("pageAnimation", true);
    }

    /** Text size preset: 0 = small, 1 = medium, 2 = large. */
    public static int textSize() {
        return clamp(readInt("textSize", 1), 0, 2);
    }

    public static float fontScale() {
        return switch (textSize()) {
            case 0 -> 0.90F;
            case 2 -> 1.12F;
            default -> 1.0F;
        };
    }

    private static int readInt(String key, int fallback) {
        try {
            JsonObject root = root();
            if (root != null && root.has(key) && root.get(key).isJsonPrimitive()) {
                return root.get(key).getAsInt();
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static boolean readBool(String key, boolean fallback) {
        try {
            JsonObject root = root();
            if (root != null && root.has(key) && root.get(key).isJsonPrimitive()) {
                return root.get(key).getAsBoolean();
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static String readString(String key, String fallback) {
        try {
            JsonObject root = root();
            if (root != null && root.has(key) && root.get(key).isJsonPrimitive()) {
                String value = root.get(key).getAsString();
                if (value != null && !value.isBlank()) {
                    return value;
                }
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static JsonObject root() throws Exception {
        Path path = FMLPaths.CONFIGDIR.get().resolve("coint_ui-client.json");
        if (!Files.isRegularFile(path)) {
            return null;
        }
        // Re-read only when the file actually changed: text() calls this hundreds of times
        // per rebuild, and parsing the JSON every time made the terminal stutter.
        long modified = Files.getLastModifiedTime(path).toMillis();
        if (cached != null && modified == cachedAt) {
            return cached;
        }
        cached = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8))
                .getAsJsonObject();
        cachedAt = modified;
        return cached;
    }

    private static JsonObject cached;
    private static long cachedAt = -1L;

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
