package com.coint.ui.client.menu;

import com.coint.ui.client.UiSounds;
import com.coint.ui.client.mui.MuiUi;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Square social/action button: glass tile + a white SVG-derived icon. */
public final class IconButton extends FrameLayout {
    private static final Map<String, ImageDrawable> CACHE = new HashMap<>();

    private final GradientDrawable background;
    private final ImageView icon;
    private final boolean danger;
    private final float s;

    public IconButton(Context ctx, float scale, String iconName, boolean danger, Runnable action) {
        this(ctx, scale, iconName, danger, null, action);
    }

    public IconButton(Context ctx, float scale, String iconName, boolean danger,
                      CharSequence tooltip, Runnable action) {
        super(ctx);
        this.s = scale;
        this.danger = danger;
        setClickable(true);
        setFocusable(true);
        if (tooltip != null && tooltip.length() > 0) {
            setTooltipText(tooltip);
        }

        background = danger
                ? MuiUi.gradient(0xF2491220, 0xF422060D, 12F * scale)
                : MuiUi.gradient(0xF20A1424, 0xF4060A12, 12F * scale);
        background.setStroke(Math.max(1, Math.round(1F * scale)),
                danger ? 0xFFA32B49 : 0xFF1C3A6C);
        setBackground(background);

        ImageDrawable drawable = load("/assets/coint_ui/textures/gui/menu/icons/" + iconName);
        icon = new ImageView(ctx);
        if (drawable != null) icon.setImageDrawable(drawable);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setAlpha(0.9F);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.round(36F * scale), Math.round(36F * scale), Gravity.CENTER);
        addView(icon, lp);
        // Tiles are not all the same size (square in the title screen, wider in the pause card):
        // keep the glyph at ~52% of the shorter side so it fills the tile consistently.
        addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int side = Math.round(Math.min(r - l, b - t) * 0.52F);
            if (side <= 0) return;
            FrameLayout.LayoutParams current = (FrameLayout.LayoutParams) icon.getLayoutParams();
            if (current != null && current.width == side && current.height == side) return;
            // Never call setLayoutParams from a layout callback: it requests another layout while
            // the current one is still running. Defer to the next UI-thread message instead.
            if (!v.post(() -> {
                if (icon.getParent() != v) return;
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) icon.getLayoutParams();
                if (params == null || (params.width == side && params.height == side)) return;
                params.width = side;
                params.height = side;
                icon.setLayoutParams(params);
            })) {
                // view is not attached yet; the next layout pass will schedule it again
            }
        });

        setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            background.setStroke(Math.max(1, Math.round(1.3F * scale)),
                    in ? (danger ? 0xFFFF5A6E : 0xFF3E8DFF)
                       : (danger ? 0xFFA32B49 : 0xFF1C3A6C));
            icon.setAlpha(in ? 1F : 0.9F);
            icon.setScaleX(in ? 1.08F : 1F);
            icon.setScaleY(in ? 1.08F : 1F);
            invalidate();
            return false;
        });
        setOnTouchListener((v, event) -> {
            int touch = event.getActionMasked();
            if (touch == MotionEvent.ACTION_DOWN) {
                setScaleX(0.95F);
                setScaleY(0.95F);
            } else if (touch == MotionEvent.ACTION_UP || touch == MotionEvent.ACTION_CANCEL) {
                setScaleX(1F);
                setScaleY(1F);
            }
            return false;
        });
        setOnClickListener(v -> {
            UiSounds.click();
            action.run();
        });
    }

    static ImageDrawable load(String path) {
        ImageDrawable cached = CACHE.get(path);
        if (cached != null) return cached;
        try (InputStream in = IconButton.class.getResourceAsStream(path)) {
            if (in == null) return null;
            ImageDrawable drawable = new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
            CACHE.put(path, drawable);
            return drawable;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MENU] icon {} unavailable: {}", path, t.toString());
            return null;
        }
    }
}
