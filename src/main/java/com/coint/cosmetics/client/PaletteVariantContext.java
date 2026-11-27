package com.coint.cosmetics.client;

/**
 * The palette variant of the cosmetic being drawn right now.
 * <p>
 * GeckoLib resolves the texture from the shared item instance, while the variant lives on the
 * worn {@code ItemStack}. {@code CosmeticLayer} sets this once per cosmetic before rendering
 * (render thread only), and {@code CosmeticItemModel} reads it.
 */
public final class PaletteVariantContext {
    private static String variant;

    private PaletteVariantContext() {
    }

    public static void set(String variantId) {
        variant = variantId;
    }

    public static String get() {
        return variant;
    }

    public static void clear() {
        variant = null;
    }
}
