package com.coint.theme;

import dev.emi.emi.runtime.EmiDrawContext;

/**
 * EMI draws its own panels with {@link EmiDrawContext#fill}. Recolouring those fills (only inside
 * the panel/widget render passes) themes EMI without touching item icons or text.
 */
public final class EmiSkin {
    private EmiSkin() {}

    public static void fill(EmiDrawContext ctx, int x1, int y1, int x2, int y2, int color) {
        if (VanillaSkin.enabled()) {
            color = retheme(color);
        }
        ctx.fill(x1, y1, x2, y2, color);
    }

    /** Pulls grey panels/borders towards the COINT navy, keeps saturated state colors intact. */
    private static int retheme(int color) {
        int a = (color >>> 24) & 0xFF;
        if (a == 0) return color;
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        // Red/green/blue status highlights stay recognisable.
        if (max - min > 70) return color;
        int nr = Math.round(r * 0.40F + 10 * 0.60F);
        int ng = Math.round(g * 0.40F + 26 * 0.60F);
        int nb = Math.round(b * 0.40F + 51 * 0.60F);
        return (a << 24) | (nr << 16) | (ng << 8) | nb;
    }
}
