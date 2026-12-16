package com.coint.ui.client.menu;

import com.coint.ui.client.UiSounds;
import com.coint.ui.client.mui.MuiAnim;
import com.coint.ui.client.mui.MuiFonts;
import com.coint.ui.client.mui.MuiUi;
import com.coint.ui.client.mui.VectorIcon;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.TextView;

/**
 * Title-screen action row: gradient panel, accent bar, hover glow and a sliding chevron.
 *
 * <p>Deliberately built from a plain {@link FrameLayout} instead of a vanilla button: it keeps the
 * exact COINT look, the hover spring and the "primary" variant without fighting Minecraft's
 * widget sprites.</p>
 */
public final class MenuButton extends FrameLayout {
    private static final int INK = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;

    private final GradientDrawable background;
    private final TextView label;
    private final TextView arrow;
    private final boolean primary;
    private final boolean danger;
    private final float s;

    private ValueAnimator hoverAnim;
    private float hover;

    public MenuButton(Context ctx, float scale, CharSequence text, boolean primary, boolean danger,
                      int iconKind, boolean hero, Runnable action) {
        this(ctx, scale, text, primary, danger, iconKind, null, hero, action);
    }

    public MenuButton(Context ctx, float scale, CharSequence text, String iconPath, Runnable action) {
        this(ctx, scale, text, false, false, VectorIcon.HEX, iconPath, false, action);
    }

    private MenuButton(Context ctx, float scale, CharSequence text, boolean primary, boolean danger,
                       int iconKind, String iconPath, boolean hero, Runnable action) {
        super(ctx);
        this.s = scale;
        this.primary = primary;
        this.danger = danger;
        setClickable(true);
        setFocusable(true);

        if (primary) {
            background = MuiUi.gradient(0xFF2570FF, 0xFF0A3E96, 14F * scale);
            background.setStroke(Math.max(1, Math.round(1.2F * scale)), 0xFF4C93FF);
        } else {
            background = MuiUi.gradient(0xF50A1424, 0xF5060A12, 14F * scale);
            background.setStroke(Math.max(1, Math.round(1F * scale)), 0xFF1C3A6C);
        }
        setBackground(background);

        float iconPx = (hero ? 28F : 23F) * scale;
        View icon;
        var image = iconPath == null ? null : IconButton.load(iconPath);
        if (image != null) {
            ImageView glyph = new ImageView(ctx);
            glyph.setImageDrawable(image);
            glyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon = glyph;
        } else {
            icon = new VectorIcon(ctx, iconKind, primary ? 0xFFFFFFFF : 0xFF8FB4FF, iconPx);
        }
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                Math.round(iconPx), Math.round(iconPx), Gravity.START | Gravity.CENTER_VERTICAL);
        iconLp.leftMargin = Math.round((hero ? 24F : 20F) * scale);
        addView(icon, iconLp);

        label = MuiUi.textFixed(ctx, text, (hero ? 23F : (primary ? 19F : 18F)) * scale,
                primary ? INK : 0xFFE6EEFF,
                MuiFonts.loadRaw("/assets/coint_ui/fonts/Tektur-SemiBold.ttf"));
        label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams labelLp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT,
                Gravity.START | Gravity.CENTER_VERTICAL);
        labelLp.leftMargin = Math.round((hero ? 64F : 54F) * scale);
        labelLp.rightMargin = Math.round(44F * scale);
        addView(label, labelLp);

        arrow = MuiUi.textFixed(ctx, "›", 26F * scale, MUTED,
                MuiFonts.loadRaw("/assets/coint_ui/fonts/Inter-SemiBold.ttf"));
        arrow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        arrow.setAlpha(0F);
        FrameLayout.LayoutParams arrowLp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT,
                Gravity.END | Gravity.CENTER_VERTICAL);
        arrowLp.rightMargin = Math.round(20F * scale);
        addView(arrow, arrowLp);

        setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            animateHover(in ? 1F : 0F);
            return false;
        });
        setOnTouchListener((v, event) -> {
            int touch = event.getActionMasked();
            if (touch == MotionEvent.ACTION_DOWN) {
                setScaleX(0.993F);
                setScaleY(0.993F);
            } else if (touch == MotionEvent.ACTION_UP || touch == MotionEvent.ACTION_CANCEL) {
                setScaleX(1F);
                setScaleY(1F);
            }
            return false;
        });
        setOnClickListener(v -> {
            // ModernUI dispatches clicks on its own UI thread; the action may open a vanilla
            // screen, so it has to run on the render thread.
            net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
            minecraft.execute(() -> {
                UiSounds.click();
                action.run();
            });
        });
    }

    private void animateHover(float target) {
        if (!com.coint.ui.client.ClientPrefs.motionFx()) {
            hover = target;
            applyHover();
            return;
        }
        if (hoverAnim != null) hoverAnim.cancel();
        hoverAnim = ValueAnimator.ofFloat(hover, target);
        hoverAnim.setDuration(170L);
        hoverAnim.setInterpolator(MuiAnim.EASE_OUT);
        hoverAnim.addUpdateListener(a -> {
            hover = (float) a.getAnimatedValue();
            applyHover();
        });
        hoverAnim.start();
    }

    private void applyHover() {
        int stroke;
        if (danger) {
            stroke = blend(0xFF17305C, 0xFFFF5A6E, hover);
        } else if (primary) {
            stroke = blend(0xFF3E8DFF, 0xFF8FE8FF, hover);
        } else {
            stroke = blend(0xFF17305C, 0xFF2F6BD8, hover);
        }
        background.setStroke(Math.max(1, Math.round((1.2F + 0.5F * hover) * s)), stroke);
        invalidate();

        arrow.setAlpha(0.15F + 0.85F * hover);
        arrow.setTranslationX(-4F * s * (1F - hover));
        label.setTranslationX(4F * s * hover);
    }

    private static int blend(int from, int to, float t) {
        t = Math.max(0F, Math.min(1F, t));
        int a = Math.round(((from >>> 24) & 255) + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * t);
        int r = Math.round(((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
        int g = Math.round(((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
