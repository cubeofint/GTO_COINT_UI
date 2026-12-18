package com.coint.cosmetics.client.mui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads the shared COINT UI preferences ({@code config/coint_ui-client.json}) so the cosmetics
 * menu uses the same artboard scale and panel opacity as the rest of the interface.
 * Falls back to 100% when the file or keys are missing.
 */
public final class UiPrefs {
    private UiPrefs() {
    }

    /** 40..200 %, canvas 1920x1080 == 100 %. Matches the COINT UI default (125 %). */
    public static int uiScalePct() {
        return clamp(readInt("uiScalePct", 125), 40, 200);
    }

    public static float uiScale() {
        return uiScalePct() / 100F;
    }

    /** 20..100 %, panel opacity (100 % = fully opaque). */
    public static int opacityPct() {
        return clamp(readInt("opacityPct", 100), 20, 100);
    }

    public static float menuOpacity() {
        return opacityPct() / 100F;
    }

    /** Font id chosen in COINT UI: "coint:tektur", "coint:alumni", "coint:inter", "coint:barlow" or "sys:&lt;family&gt;". */
    public static String font() {
        return readString("font", "coint:tektur");
    }

    /** Text size preset chosen in COINT UI: 0 = small, 1 = medium, 2 = large. */
    public static int textSize() {
        return clamp(readInt("textSize", 1), 0, 2);
    }

    /** Decorative motion (stagger, glow, wave, pulse) — same toggle as COINT UI. */
    public static boolean motionFx() {
        return readBoolean("motionFx", true);
    }

    /** Slow "living background" blobs inside the panel. */
    public static boolean ambientFx() {
        return readBoolean("ambientFx", true);
    }

    /** Page/card entrance cascade. */
    public static boolean pageAnimation() {
        return readBoolean("pageAnimation", true);
    }

    private static boolean readBoolean(String key, boolean fallback) {
        Path path = FMLPaths.CONFIGDIR.get().resolve("coint_ui-client.json");
        try {
            if (!Files.isRegularFile(path)) {
                return fallback;
            }
            String json = Files.readString(path, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (root.has(key) && root.get(key).isJsonPrimitive()) {
                return root.get(key).getAsBoolean();
            }
        } catch (Throwable ignored) {
            // broken/absent file: defaults
        }
        return fallback;
    }

    private static String readString(String key, String fallback) {
        Path path = FMLPaths.CONFIGDIR.get().resolve("coint_ui-client.json");
        try {
            if (!Files.isRegularFile(path)) {
                return fallback;
            }
            String json = Files.readString(path, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (root.has(key) && root.get(key).isJsonPrimitive()) {
                String value = root.get(key).getAsString();
                return value == null || value.isBlank() ? fallback : value;
            }
        } catch (Throwable ignored) {
            // broken/absent file: defaults
        }
        return fallback;
    }

    private static int readInt(String key, int fallback) {        Path path = FMLPaths.CONFIGDIR.get().resolve("coint_ui-client.json");
        try {
            if (!Files.isRegularFile(path)) {
                return fallback;
            }
            String json = Files.readString(path, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (root.has(key) && root.get(key).isJsonPrimitive()) {
                return root.get(key).getAsInt();
            }
        } catch (Throwable ignored) {
            // broken/absent file: defaults
        }
        return fallback;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
