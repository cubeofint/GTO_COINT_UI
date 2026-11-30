package com.coint.ui.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.widget.TextView;

import java.util.Map;
import java.util.function.IntFunction;

/**
 * Counts a TextView from its previous number to the new one.
 *
 * <p>Used for levels, XP and other big numbers: the value visibly rolls instead of just swapping.</p>
 */
public final class MuiNumbers {
    private static final Map<TextView, Integer> LAST =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final Map<TextView, ValueAnimator> RUNNING =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private MuiNumbers() {}

    public static void to(TextView view, int value) {
        to(view, value, String::valueOf, 420L);
    }

    public static void to(TextView view, int value, IntFunction<String> format) {
        to(view, value, format, 420L);
    }

    public static void to(TextView view, int value, IntFunction<String> format, long duration) {
        if (view == null) return;
        Integer previous = LAST.put(view, value);
        int from = previous == null ? value : previous;

        ValueAnimator running = RUNNING.remove(view);
        if (running != null) running.cancel();

        if (from == value || !com.coint.ui.client.ClientPrefs.motionFx() || duration <= 0L) {
            view.setText(format.apply(value));
            view.setTranslationY(0F);
            view.setAlpha(1F);
            return;
        }

        view.setTranslationY(0F);
        view.setAlpha(1F);
        ValueAnimator anim = MuiAnim.spring(ValueAnimator.ofFloat(0F, 1F));
        anim.setDuration(duration);
        anim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            int current = Math.round(from + (value - from) * p);
            view.setText(format.apply(current));
        });
        anim.start();
        RUNNING.put(view, anim);
    }
}
