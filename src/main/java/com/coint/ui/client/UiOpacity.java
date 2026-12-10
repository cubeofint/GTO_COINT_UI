package com.coint.ui.client;

import icyllis.modernui.graphics.drawable.Drawable;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;

/**
 * Fades every UI surface (cards, tabs, buttons, rows) with the panel opacity slider.
 *
 * <p>Only the background drawables are dimmed, so text and icons stay fully readable.
 * Each surface is a bit more opaque than the panel: {@code panel + 0.25}, clamped to 1.</p>
 */
public final class UiOpacity {
    private UiOpacity() {}

    public static void apply(View root, float panelOpacity) {
        if (root == null) return;
        int alpha = Math.round(255F * Math.min(1F, Math.max(0F, panelOpacity) + 0.25F));
        walk(root, alpha);
    }

    private static void walk(View view, int alpha) {
        // The cases tab is the one screen where transparency destroys readability:
        // its cards, buttons and drop rows must stay solid even with a low menu opacity.
        if (view instanceof com.coint.ui.client.mui.CasesTabView) return;
        Drawable bg = view.getBackground();
        if (bg != null) {
            bg.setAlpha(alpha);
            view.invalidate();
        }
        if (view instanceof com.coint.ui.client.mui.ShimmerView shimmer) {
            shimmer.setUiOpacity(alpha / 255F);
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                walk(group.getChildAt(i), alpha);
            }
        }
    }
}
