package com.coint.cosmetics.client.mui;

import icyllis.modernui.graphics.drawable.Drawable;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;

/**
 * Fades every UI surface (panel, cards, tabs, buttons) with the panel opacity slider.
 * Only background drawables are dimmed, so text and icons stay fully readable.
 * Each surface is a bit more opaque than the panel: {@code panel + 0.25}, clamped to 1.
 */
public final class UiOpacity {
    private UiOpacity() {
    }

    public static void apply(View root, float panelOpacity) {
        if (root == null) {
            return;
        }
        // COINT UI uses the slider value directly (clamped 20..100 %), no extra boost.
        float opacity = Math.min(1F, Math.max(0.2F, panelOpacity));
        int alpha = Math.round(255F * opacity);
        walk(root, alpha);
    }

    private static void walk(View view, int alpha) {
        Drawable bg = view.getBackground();
        if (bg != null) {
            bg.setAlpha(alpha);
            view.invalidate();
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                walk(group.getChildAt(i), alpha);
            }
        }
    }
}
