package com.coint.cosmetics.client.renderer;

import com.coint.cosmetics.api.CosmeticCategory;

import java.util.EnumMap;
import java.util.Map;

/**
 * Registry of cosmetic renderers by category. Every category gets the generic GeckoLib
 * renderer automatically; register a custom one only when a category needs special drawing.
 */
public final class CosmeticRenderers {
    private static final Map<CosmeticCategory, CosmeticRenderer> RENDERERS = new EnumMap<>(CosmeticCategory.class);

    static {
        for (CosmeticCategory category : CosmeticCategory.values()) {
            RENDERERS.put(category, new GeoCosmeticRenderer(category));
        }
    }

    private CosmeticRenderers() {
    }

    public static void register(CosmeticCategory category, CosmeticRenderer renderer) {
        RENDERERS.put(category, renderer);
    }

    public static CosmeticRenderer get(CosmeticCategory category) {
        return RENDERERS.get(category);
    }
}
