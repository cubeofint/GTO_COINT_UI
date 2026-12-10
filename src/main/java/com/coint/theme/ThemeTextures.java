package com.coint.theme;

import net.minecraft.resources.ResourceLocation;

/** Maps vanilla container textures to the COINT retheme while the theme is enabled. */
public final class ThemeTextures {
    private static final String THEME_NS = "coint_theme";
    private static final String CONTAINER = "textures/gui/container/";

    private ThemeTextures() {}

    public static ResourceLocation map(ResourceLocation original) {
        if (original == null || !VanillaSkin.enabled()) return original;
        if (!"minecraft".equals(original.getNamespace())) return original;
        if (!original.getPath().startsWith(CONTAINER)) return original;
        return new ResourceLocation(THEME_NS, original.getPath());
    }
}
