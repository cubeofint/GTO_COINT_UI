package com.coint.economy.client.mui;

import icyllis.modernui.animation.TimeInterpolator;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.view.View;

/**
 * Motion helpers shared with COINT UI's canon (see {@code docs/DESIGN_SYSTEM.md}):
 * one spring curve, a cascading list entrance and a short page fade. Gated by the shared
 * {@code motionFx} / {@code pageAnimation} switches in {@code coint_ui-client.json}.
 */
public final class EcoAnim {
    /** Fast start, tiny overshoot, clean landing — the same curve as COINT UI. */
    public static final TimeInterpolator SPRING = t -> {
        if (t <= 0F) return 0F;
        if (t >= 1F) return 1F;
        return (float) (1D - Math.exp(-5.5D * t) * Math.cos(7.5D * t));
    };

    public static final TimeInterpolator EASE_OUT = t -> 1F - (float) Math.pow(1F - t, 3D);

    private EcoAnim() {
    }

    public static ValueAnimator spring(ValueAnimator anim) {
        anim.setInterpolator(SPRING);
        return anim;
    }

    /** Screen/page entrance: 180 ms fade-in. */
    public static void fadeIn(View view, long duration) {
        if (view == null) {
            return;
        }
        if (!TerminalPrefs.pageAnimation()) {
            view.setAlpha(1F);
            return;
        }
        view.setAlpha(0F);
        ValueAnimator anim = spring(ValueAnimator.ofFloat(0F, 1F));
        anim.setDuration(duration);
        anim.addUpdateListener(a -> view.setAlpha((float) a.getAnimatedValue()));
        anim.start();
    }

    public static void fadeOut(View view, long duration, Runnable end) {
        if (view == null) {
            return;
        }
        ValueAnimator anim = spring(ValueAnimator.ofFloat(view.getAlpha(), 0F));
        anim.setDuration(duration);
        anim.addUpdateListener(a -> view.setAlpha((float) a.getAnimatedValue()));
        anim.start();
        if (end != null) {
            view.postDelayed(end, duration + 20L);
        }
    }

    /** List entrance: fade + slide up, delayed by index so rows cascade (26 ms step). */
    public static void staggerIn(View view, int index, float risePx) {
        if (view == null) {
            return;
        }
        if (!TerminalPrefs.motionFx()) {
            view.setAlpha(1F);
            view.setTranslationY(0F);
            return;
        }
        view.setAlpha(0F);
        view.setTranslationY(risePx);
        view.postDelayed(() -> {
            ValueAnimator anim = spring(ValueAnimator.ofFloat(0F, 1F));
            anim.setDuration(240L);
            anim.addUpdateListener(a -> {
                float p = (float) a.getAnimatedValue();
                view.setAlpha(Math.min(1F, p * 1.6F));
                view.setTranslationY(risePx * (1F - p));
            });
            anim.start();
        }, Math.max(0L, index * 26L));
    }
}
