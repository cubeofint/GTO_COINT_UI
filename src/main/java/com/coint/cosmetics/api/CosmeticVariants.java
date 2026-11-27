package com.coint.cosmetics.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

/**
 * NBT helpers for {@link PaletteCosmetic} variants, plus the id mapping for colour variants that
 * used to be separate items before the palette mechanic (winter wings).
 */
public final class CosmeticVariants {
    /** Item-stack tag that stores the chosen variant id. */
    public static final String TAG = "CosmeticVariant";

    /** legacy item id -> {canonical item id, variant id} */
    private static final Map<String, String[]> LEGACY = Map.of(
            "winter_wings_krasnoe_i_beloe", new String[]{"winter_wings", "red_white"},
            "winter_wings_black_and_teal", new String[]{"winter_wings", "black_teal"});

    private CosmeticVariants() {
    }

    /** Registry path of an item, or an empty string if it is not registered. */
    public static String idOf(Item item) {
        var key = ForgeRegistries.ITEMS.getKey(item);
        return key == null ? "" : key.getPath();
    }

    /** Canonical palette item id for a legacy standalone item, else {@code null}. */
    public static String canonicalId(String legacyId) {
        String[] entry = LEGACY.get(legacyId);
        return entry == null ? null : entry[0];
    }

    /** Variant id a legacy standalone item stands for, else {@code null}. */
    public static String legacyVariantId(String legacyId) {
        String[] entry = LEGACY.get(legacyId);
        return entry == null ? null : entry[1];
    }

    public static boolean isLegacy(String id) {
        return LEGACY.containsKey(id);
    }

    /** Variant id stored on the stack, or {@code null}. */
    public static String variantOf(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG)) {
            return null;
        }
        String value = tag.getString(TAG);
        return value.isEmpty() ? null : value;
    }

    /** Writes (or clears) the variant tag on the given stack. */
    public static ItemStack setVariant(ItemStack stack, String variantId) {
        if (variantId == null || variantId.isEmpty()) {
            stack.removeTagKey(TAG);
        } else {
            stack.getOrCreateTag().putString(TAG, variantId);
        }
        return stack;
    }

    /** Resolves a variant id against a palette, falling back to the default. */
    public static PaletteCosmetic.Variant resolve(PaletteCosmetic palette, String variantId) {
        if (variantId != null) {
            for (PaletteCosmetic.Variant variant : palette.palette()) {
                if (variant.id().equals(variantId)) {
                    return variant;
                }
            }
        }
        return palette.defaultVariant();
    }

    /**
     * The variant a stack should render with: its NBT tag first, then the legacy item mapping
     * (for old separate items that were not migrated yet), then the palette default.
     */
    public static PaletteCosmetic.Variant variantOfStack(ItemStack stack, PaletteCosmetic palette) {
        String id = variantOf(stack);
        if (id == null) {
            id = legacyVariantId(idOf(stack.getItem()));
        }
        return resolve(palette, id);
    }
}
