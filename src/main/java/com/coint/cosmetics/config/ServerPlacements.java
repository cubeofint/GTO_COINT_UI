package com.coint.cosmetics.config;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticPlacement;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Server-wide cosmetic placements confirmed with {@code /cointcosmetics debug confirm}.
 * Stored in {@code config/coint_cosmetics_placements.json} and synced to every client, so a
 * tuned model is seen by all players without rebuilding the mod.
 * <p>
 * Values are {@code [offsetX, offsetY, offsetZ, rotX, rotY, rotZ, scale]}; the anchor comes
 * from the item itself.
 */
public final class ServerPlacements {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, float[]> PLACEMENTS = new HashMap<>();
    private static boolean loaded;

    private ServerPlacements() {
    }

    public static Map<String, float[]> all() {
        load();
        Map<String, float[]> copy = new HashMap<>();
        for (Map.Entry<String, float[]> entry : PLACEMENTS.entrySet()) {
            copy.put(entry.getKey(), entry.getValue().clone());
        }
        return copy;
    }

    public static void putAll(Map<String, float[]> values) {
        load();
        if (values == null) return;
        boolean changed = false;
        for (Map.Entry<String, float[]> entry : values.entrySet()) {
            if (!valid(entry.getKey(), entry.getValue())) continue;
            PLACEMENTS.put(entry.getKey(), entry.getValue().clone());
            changed = true;
        }
        if (changed) save();
    }

    private static boolean valid(String id, float[] values) {
        if (id == null || !id.matches("[a-z0-9_:.@-]{1,64}")) return false;
        if (values == null || values.length != 7) return false;
        for (float value : values) {
            if (!Float.isFinite(value)) return false;
        }
        return values[6] > 0.001F && values[6] <= 100F;
    }

    /** Applies the confirmed placement on top of the item's own values. */
    public static CosmeticPlacement apply(String itemId, CosmeticPlacement base) {
        load();
        float[] v = PLACEMENTS.get(itemId);
        if (v == null || v.length != 7) {
            return base;
        }
        return new CosmeticPlacement(base.anchor(), v[0], v[1], v[2], v[3], v[4], v[5], v[6]);
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_cosmetics_placements.json");
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = file();
        if (!Files.isRegularFile(path)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Map<String, float[]> parsed = GSON.fromJson(reader,
                    new TypeToken<Map<String, float[]>>() { }.getType());
            if (parsed != null) {
                for (Map.Entry<String, float[]> entry : parsed.entrySet()) {
                    if (valid(entry.getKey(), entry.getValue())) {
                        PLACEMENTS.put(entry.getKey(), entry.getValue().clone());
                    }
                }
            }
        } catch (Exception e) {
            CosmeticMod.LOGGER.warn("[Placements] Failed to read {}: {}", path, e.toString());
        }
    }

    private static void save() {
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(PLACEMENTS, writer);
            }
        } catch (Exception e) {
            CosmeticMod.LOGGER.warn("[Placements] Failed to write {}: {}", path, e.toString());
        }
    }
}
