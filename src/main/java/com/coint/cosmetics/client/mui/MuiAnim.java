package com.coint.cosmetics.client.mui;

import icyllis.modernui.animation.TimeInterpolator;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.view.View;

/**
 * Motion helpers, mirrored from COINT UI ({@code MuiAnim}): one spring curve for the whole menu
 * plus a stagger helper, so every entrance feels like the same product.
 * <p>
 * Everything here obeys {@link UiPrefs#motionFx()} and {@link UiPrefs#pageAnimation()}.
 */
public final class MuiAnim {
    /** Critically-damped-ish spring: fast start, tiny overshoot, clean landing. */
    public static final TimeInterpolator SPRING = t -> {
        if (t <= 0F) return 0F;
        if (t >= 1F) return 1F;
        return (float) (1D - Math.exp(-5.5D * t) * Math.cos(7.5D * t));
    };

    public static final TimeInterpolator EASE_OUT = t -> 1F - (float) Math.pow(1F - t, 3D);

    private MuiAnim() {
    }

    public static ValueAnimator spring(ValueAnimator anim) {
        anim.setInterpolator(SPRING);
        return anim;
    }

    /**
     * Card/tab entrance: fade + slide up, delayed by its index so the list cascades.
     * No-op (instantly visible) when the user turned motion or page animation off.
     */
    public static void staggerIn(View view, int index, float risePx) {
        if (!UiPrefs.motionFx() || !UiPrefs.pageAnimation()) {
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

    /**
     * Page swap entrance: fade + horizontal slide from the travel direction, with a small
     * stagger per card. No-op when motion or page animation is disabled in settings.
     */
    public static void pageIn(View view, int index, float slideX) {
        if (!UiPrefs.motionFx() || !UiPrefs.pageAnimation()) {
            view.setAlpha(1F);
            view.setTranslationX(0F);
            return;
        }
        view.setAlpha(0F);
        view.setTranslationX(slideX);
        view.postDelayed(() -> {
            ValueAnimator anim = spring(ValueAnimator.ofFloat(0F, 1F));
            anim.setDuration(260L);
            anim.addUpdateListener(a -> {
                float p = (float) a.getAnimatedValue();
                view.setAlpha(Math.min(1F, p * 1.8F));
                view.setTranslationX(slideX * (1F - p));
            });
            anim.start();
        }, Math.max(0L, index * 22L));
    }
}
