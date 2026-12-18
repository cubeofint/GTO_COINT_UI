package com.coint.cosmetics.api;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * A cosmetic with several colour variants ("palettes") shown as swatches in the menu.
 * <p>
 * The chosen variant is stored in the worn {@link net.minecraft.world.item.ItemStack}'s NBT
 * ({@code CosmeticVariant}), so it travels to every client with the normal cosmetic sync packet
 * and survives restarts — no extra registry items and no extra cards.
 * <p>
 * Legacy colour variants that used to be separate items implement
 * {@link #legacyVariantId()} / {@link #canonicalId()} so they can be migrated into the palette
 * item on login.
 */
public interface PaletteCosmetic {
    /** All variants, default first. Must not be empty. */
    List<Variant> palette();

    /** Variant used when nothing (or an unknown id) is stored. */
    default Variant defaultVariant() {
        List<Variant> all = palette();
        return all.isEmpty() ? null : all.get(0);
    }

    /** Menu label language key for the swatch row ("COLOR" by default, pets use "SEAT"). */
    default String menuLabelKey() {
        return "coint_cosmetics.menu.color";
    }

    /**
     * Render the variants as labelled buttons instead of colour dots. Used by pets whose
     * palette is a seat choice (Left shoulder / Head / Right shoulder).
     */
    default boolean variantsAsButtons() {
        return false;
    }

    /** Variant this legacy standalone item stands for, or {@code null} for the canonical item. */
    default String legacyVariantId() {
        return null;
    }

    /** Canonical palette item id this legacy item was merged into, or {@code null}. */
    default String canonicalId() {
        return null;
    }

    /**
     * One colour scheme.
     *
     * @param id      stable id stored in NBT, e.g. {@code blue}
     * @param nameKey language key for the swatch tooltip
     * @param texture model texture for this variant
     * @param swatch  ARGB colour of the menu dot
     */
    record Variant(String id, String nameKey, ResourceLocation texture, int swatch) {
    }
}
