package com.coint.ui.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Localization helper.
 * <p>
 * GTO/ModernFix sometimes fails to serve mod lang files through the vanilla resource pack
 * pipeline, so we read {@code /assets/coint_ui/lang/<locale>.json} straight from the jar via
 * the class loader and fall back to {@code en_us}. Re-resolves when the client language changes.
 */
public final class L10n {
    private static Map<String, String> map = new HashMap<>();
    private static String loadedCode = null;

    private L10n() {}

    private static void ensure() {
        String code = ClientPrefs.language();
        if ("auto".equals(code)) {
            try {
                code = Minecraft.getInstance().options.languageCode;
            } catch (Throwable t) {
                code = "en_us";
            }
        }
        if (code == null) code = "en_us";
        if (code.equals(loadedCode)) return;
        loadedCode = code;

        Map<String, String> loaded = load(code);
        if (loaded.isEmpty() && !"en_us".equals(code)) {
            loaded = load("en_us");
        }
        map = loaded;
    }

    private static Map<String, String> load(String locale) {
        String path = "/assets/coint_ui/lang/" + locale + ".json";
        try (InputStream in = L10n.class.getResourceAsStream(path)) {
            if (in == null) return new HashMap<>();
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                // Parse into a JsonObject first: unlike Map, it tolerates duplicate keys
                // (last one wins). A single duplicate used to blank the whole dictionary.
                JsonObject object = JsonParser.parseReader(reader).getAsJsonObject();
                Map<String, String> parsed = new HashMap<>();
                for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                    JsonElement value = entry.getValue();
                    if (value != null && value.isJsonPrimitive()) {
                        parsed.put(entry.getKey(), value.getAsString());
                    }
                }
                return parsed;
            }
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[L10n] cannot load {}: {}", path, t.toString());
            return new HashMap<>();
        }
    }

    /** Loads the active language dictionary ahead of the first menu frame. */
    public static void warm() {
        try {
            ensure();
        } catch (Throwable ignored) {
            // a broken lang file must never prevent startup
        }
    }

    /** Resolve a key (returns the key itself when missing). */
    public static String tr(String key) {
        ensure();
        String value = map.get(key);
        return value == null ? key : value;
    }

    /** Resolve a key and apply {@link String#format} with the given args (e.g. %s). */
    public static String tr(String key, Object... args) {
        String value = tr(key);
        if (args.length == 0) return value;
        try {
            return String.format(Locale.ROOT, value, args);
        } catch (Throwable t) {
            return value;
        }
    }
}
