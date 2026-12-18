package com.coint.cosmetics.api;

/**
 * Key used by placement overrides / server placements so palette variants (for example a pet's
 * seat: {@code head}, {@code left}, {@code right}) can each have their own tuned placement.
 * <p>
 * Non-palette cosmetics keep the plain item id. Palette cosmetics use {@code itemId@variantId}.
 */
public final class CosmeticPlacementKey {
    public static final char SEPARATOR = '@';

    private CosmeticPlacementKey() {
    }

    public static String of(String itemId, String variantId) {
        if (itemId == null || itemId.isEmpty()) {
            return itemId == null ? "" : itemId;
        }
        if (variantId == null || variantId.isEmpty()) {
            return itemId;
        }
        return itemId + SEPARATOR + variantId;
    }

    public static String itemId(String key) {
        if (key == null) {
            return "";
        }
        int idx = key.indexOf(SEPARATOR);
        return idx < 0 ? key : key.substring(0, idx);
    }

    public static String variantId(String key) {
        if (key == null) {
            return "";
        }
        int idx = key.indexOf(SEPARATOR);
        return idx < 0 ? "" : key.substring(idx + 1);
    }
}
