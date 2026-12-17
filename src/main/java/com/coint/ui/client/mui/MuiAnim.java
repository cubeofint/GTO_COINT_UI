package com.coint.ui.client.mui;

import icyllis.modernui.animation.TimeInterpolator;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;

/**
 * Motion helpers: one spring curve for the whole interface plus a small stagger helper.
 * Keeping it in one place makes every animation feel like the same product.
 */
public final class MuiAnim {
    /** Critically-damped-ish spring: fast start, tiny overshoot, clean landing. */
    public static final TimeInterpolator SPRING = t -> {
        if (t <= 0F) return 0F;
        if (t >= 1F) return 1F;
        return (float) (1D - Math.exp(-5.5D * t) * Math.cos(7.5D * t));
    };

    public static final TimeInterpolator EASE_OUT = t -> 1F - (float) Math.pow(1F - t, 3D);

    private MuiAnim() {}

    /** Applies the spring curve to an animator. */
    public static ValueAnimator spring(ValueAnimator anim) {
        anim.setInterpolator(SPRING);
        return anim;
    }

    /** Card/tab entrance: fade + slide up, delayed by its index so the list cascades. */
    public static void staggerIn(View view, int index, float risePx) {
        if (!com.coint.ui.client.ClientPrefs.motionFx()) {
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

    /** Subtle press feedback: the view compresses on mouse-down and springs back on release. */
    public static void press(View view) {
        if (view == null) return;
        view.setOnTouchListener((v, event) -> {
            if (!com.coint.ui.client.ClientPrefs.motionFx()) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN ->
                        animateScale(v, 0.955F, 90L, EASE_OUT);
                case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        animateScale(v, 1F, 180L, SPRING);
                default -> { }
            }
            return false;
        });
    }

    private static void animateScale(View view, float target, long duration,
                                     TimeInterpolator interpolator) {
        ValueAnimator anim = ValueAnimator.ofFloat(view.getScaleX(), target);
        anim.setDuration(duration);
        anim.setInterpolator(interpolator);
        anim.addUpdateListener(a -> {
            float s = (float) a.getAnimatedValue();
            view.setScaleX(s);
            view.setScaleY(s);
        });
        anim.start();
    }
}
