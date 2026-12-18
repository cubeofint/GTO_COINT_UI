package com.coint.cosmetics.client;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticPlacement;
import com.coint.cosmetics.api.CosmeticPlacementKey;
import com.coint.cosmetics.api.PaletteCosmetic;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Per-item placement overrides edited by the in-game offset tuner (the "XYZ" button in the
 * cosmetic menu). Values are stored client-side in {@code config/coint_cosmetics_offsets.json}
 * so they survive restarts; the tuner copies a ready-to-paste Java placement into the clipboard.
 */
public final class ClientOffsetOverrides {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, float[]> OVERRIDES = new HashMap<>();
    private static boolean loaded;

    /**
     * Tuning key currently active ({@code itemId} or {@code itemId@variantId} for palette
     * cosmetics such as pet seats); draws the XYZ axes.
     */
    public static String debugItem;

    private ClientOffsetOverrides() {
    }

    /** Applies a stored override on top of the item's own placement. */
    public static CosmeticPlacement apply(String itemId, CosmeticPlacement base) {
        load();
        float[] v = OVERRIDES.get(itemId);
        if (v == null) {
            return base;
        }
        // Only the offsets and scale are tunable: rotations always come from the class, so an old
        // override can never mask an orientation fix shipped in a new build.
        return new CosmeticPlacement(base.anchor(), v[0], v[1], v[2],
                base.rotationX(), base.rotationY(), base.rotationZ(), v[6]);
    }

    public static boolean has(String itemId) {
        load();
        return OVERRIDES.containsKey(itemId);
    }

    public static void set(String itemId, CosmeticPlacement placement) {
        load();
        OVERRIDES.put(itemId, new float[]{
                placement.offsetX(), placement.offsetY(), placement.offsetZ(),
                placement.rotationX(), placement.rotationY(), placement.rotationZ(),
                placement.scale()});
        save();
    }

    public static void reset(String itemId) {
        load();
        if (OVERRIDES.remove(itemId) != null) {
            save();
        }
    }

    /**
     * Dev tuner entry point: keeps the item's anchor and rotations and only replaces the
     * offsets + scale, so the debug workflow never breaks the model orientation.
     */
    public static void setRaw(String itemId, float x, float y, float z, float scale) {
        load();
        CosmeticPlacement base = basePlacement(itemId);
        set(itemId, new CosmeticPlacement(base.anchor(), x, y, z,
                base.rotationX(), base.rotationY(), base.rotationZ(), scale));
    }

    /** All tuned values, ready to be confirmed on the server. */
    public static Map<String, float[]> export() {
        load();
        Map<String, float[]> copy = new HashMap<>();
        for (Map.Entry<String, float[]> entry : OVERRIDES.entrySet()) {
            copy.put(entry.getKey(), entry.getValue().clone());
        }
        return copy;
    }

    /** Effective placement of an item, with the override (if any) already applied. */    public static CosmeticPlacement current(String itemId) {
        load();
        return apply(itemId, basePlacement(itemId));
    }

    /** Replaces only the offsets, keeping the rotation/scale the item declares. */
    public static void setOffsets(String itemId, float x, float y, float z) {
        load();
        CosmeticPlacement base = basePlacement(itemId);
        set(itemId, new CosmeticPlacement(base.anchor(), x, y, z,
                base.rotationX(), base.rotationY(), base.rotationZ(), current(itemId).scale()));
    }

    /** Prints the effective placement of an item into the chat (dev tuner feedback). */    public static void printCurrent(String itemId) {
        CosmeticPlacement p = apply(itemId, basePlacement(itemId));
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        minecraft.player.displayClientMessage(Component.literal(String.format(java.util.Locale.ROOT,
                "[XYZ] %s  x=%.3f  y=%.3f  z=%.3f  scale=%.2f%naxes: X=red  Y=green  Z=blue",
                itemId, p.offsetX(), p.offsetY(), p.offsetZ(), p.scale()))
                .withStyle(ChatFormatting.AQUA), false);
    }

    private static CosmeticPlacement basePlacement(String key) {
        String itemId = CosmeticPlacementKey.itemId(key);
        String variantId = CosmeticPlacementKey.variantId(key);
        return CosmeticMod.getCosmeticById(itemId)
                .filter(item -> item instanceof CosmeticItem)
                .map(item -> {
                    CosmeticItem cosmetic = (CosmeticItem) item;
                    if (!variantId.isEmpty()) {
                        return cosmetic.placementForVariant(variantId);
                    }
                    if (cosmetic instanceof PaletteCosmetic palette) {
                        PaletteCosmetic.Variant def = palette.defaultVariant();
                        if (def != null) {
                            return cosmetic.placementForVariant(def.id());
                        }
                    }
                    return cosmetic.placement();
                })
                .orElse(CosmeticPlacement.NONE);
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_cosmetics_offsets.json");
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
                OVERRIDES.putAll(parsed);
            }
        } catch (Exception e) {
            CosmeticMod.LOGGER.warn("[Offsets] Failed to read {}: {}", path, e.toString());
        }
    }

    private static void save() {
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(OVERRIDES, writer);
            }
        } catch (Exception e) {
            CosmeticMod.LOGGER.warn("[Offsets] Failed to write {}: {}", path, e.toString());
        }
    }
}
