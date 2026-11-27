package com.coint.cosmetics.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.HashMap;
import java.util.Map;

/**
 * Per-cosmetic, client-side appearance settings (aura speed, wing trail). These only affect
 * visuals on this client and are stored under {@code config/coint_cosmetics_client.json}.
 */
public final class ClientCosmeticSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, Float> AURA_SPEED = new HashMap<>();
    private static final Map<String, Boolean> WING_TRAIL = new HashMap<>();
    /** Last palette variant picked per cosmetic id (used for the preview before equipping). */
    private static final Map<String, String> VARIANT = new HashMap<>();
    private static boolean loaded;

    private ClientCosmeticSettings() {
    }

    public static float auraSpeed(String id) {
        load();
        return AURA_SPEED.getOrDefault(id, 1.0F);
    }

    public static void setAuraSpeed(String id, float value) {
        load();
        AURA_SPEED.put(id, Math.max(0.5F, Math.min(2.0F, value)));
        save();
    }

    public static boolean wingTrail(String id) {
        load();
        return WING_TRAIL.getOrDefault(id, true);
    }

    public static void setWingTrail(String id, boolean value) {
        load();
        WING_TRAIL.put(id, value);
        save();
    }

    /** Last palette variant picked for this cosmetic (empty string = default). */
    public static String variant(String id) {
        load();
        return VARIANT.getOrDefault(id, "");
    }

    public static void setVariant(String id, String variant) {
        load();
        if (variant == null || variant.isEmpty()) {
            VARIANT.remove(id);
        } else {
            VARIANT.put(id, variant);
        }
        save();
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        File file = file();
        if (!file.exists()) {
            return;
        }
        try (FileReader reader = new FileReader(file)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            if (root == null) {
                return;
            }
            JsonObject speeds = root.getAsJsonObject("auraSpeed");
            if (speeds != null) {
                for (String key : speeds.keySet()) {
                    AURA_SPEED.put(key, speeds.get(key).getAsFloat());
                }
            }
            JsonObject trails = root.getAsJsonObject("wingTrail");
            if (trails != null) {
                for (String key : trails.keySet()) {
                    WING_TRAIL.put(key, trails.get(key).getAsBoolean());
                }
            }
            JsonObject variants = root.getAsJsonObject("variants");
            if (variants != null) {
                for (String key : variants.keySet()) {
                    VARIANT.put(key, variants.get(key).getAsString());
                }
            }
        } catch (Exception ignored) {
            // Bad config — defaults are fine.
        }
    }

    private static void save() {
        JsonObject root = new JsonObject();
        JsonObject speeds = new JsonObject();
        AURA_SPEED.forEach(speeds::addProperty);
        root.add("auraSpeed", speeds);
        JsonObject trails = new JsonObject();
        WING_TRAIL.forEach(trails::addProperty);
        root.add("wingTrail", trails);
        JsonObject variants = new JsonObject();
        VARIANT.forEach(variants::addProperty);
        root.add("variants", variants);

        File file = file();
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return;
        }
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(root, writer);
        } catch (Exception ignored) {
            // Best effort.
        }
    }

    private static File file() {
        return new File(Minecraft.getInstance().gameDirectory, "config/coint_cosmetics_client.json");
    }
}
