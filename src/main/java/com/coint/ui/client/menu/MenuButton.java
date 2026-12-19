package com.coint.ui.client.menu;

import com.coint.ui.client.UiSounds;
import com.coint.ui.client.mui.MuiAnim;
import com.coint.ui.client.mui.MuiFonts;
import com.coint.ui.client.mui.MuiUi;
import com.coint.ui.client.mui.VectorIcon;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.LinearLayout;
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
    private final boolean news;
    private final float s;

    private ValueAnimator hoverAnim;
    private float hover;

    public MenuButton(Context ctx, float scale, CharSequence text, boolean primary, boolean danger,
                      int iconKind, boolean hero, Runnable action) {
        this(ctx, scale, text, primary, danger, iconKind, null, hero, false, action);
    }

    public MenuButton(Context ctx, float scale, CharSequence text, String iconPath, Runnable action) {
        this(ctx, scale, text, false, false, VectorIcon.HEX, iconPath, false, false, action);
    }

    static MenuButton title(Context ctx, float scale, String text, int iconKind, String path, Runnable action) {
        boolean play = iconKind == VectorIcon.PLAY;
        return new MenuButton(ctx, scale, text, play, iconKind == VectorIcon.EXIT, iconKind, path, play, true, action);
    }

    static MenuButton route(Context ctx, float scale, String text, boolean mirror, Runnable action) {
        MenuButton button = title(ctx, scale, text, mirror ? VectorIcon.SWAP : VectorIcon.RADIO, null, action);
        button.label.setPadding(0, 0, 0, Math.round(40F * scale));
        button.label.setTextColor(mirror ? 0xFF76E5F8 : 0xFF90BBFF);
        return button;
    }

    private MenuButton(Context ctx, float scale, CharSequence text, boolean primary, boolean danger,
                       int iconKind, String iconPath, boolean hero, boolean title, Runnable action) {
        super(ctx);
        this.s = scale;
        this.primary = primary;
        this.danger = danger;
        this.news = title && iconKind == VectorIcon.BELL;
        setClickable(true);
        setFocusable(true);

        if (primary) {
            background = MuiUi.gradient(0xFF2570FF, 0xFF0A3E96, 14F * scale);
            background.setStroke(Math.max(1, Math.round(1.2F * scale)), 0xFF4C93FF);
        } else if (title && danger) {
            background = MuiUi.gradient(0xF2491220, 0xF422060D, 14F * scale);
        } else {
            background = MuiUi.gradient(0xF50A1424, 0xF5060A12, 14F * scale);
            background.setStroke(Math.max(1, Math.round(1F * scale)), 0xFF1C3A6C);
        }
        if (title) {
            int stroke = primary ? 0xFF8ECDFF : danger ? 0xFFA32B49 : 0xFF3666AD;
            background.setStroke(Math.max(1, Math.round(1.35F * scale)), stroke);
        }
        setBackground(background);

        float iconPx = (title ? 40F : hero ? 28F : 23F) * scale;
        View icon;
        var image = iconPath == null ? null : IconButton.load(iconPath);
        if (title && primary) {
            icon = new View(ctx) {
                private final Paint fill = new Paint();
                @Override protected void onDraw(Canvas c) {
                    fill.setColor(0xFFFFFFFF);
                    float h = getHeight(), w = getWidth();
                    for (int y = 0; y < h; y++) {
                        float width = 0.81F - 1.65F * Math.abs((y + 0.5F) / h - 0.5F);
                        if (width > 0) c.drawRect(0.1F * w, y, (0.1F + width) * w, y + 1F, fill);
                    }
                }
            };
        } else if (image != null) {
            ImageView glyph = new ImageView(ctx);
            glyph.setImageDrawable(image);
            glyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon = glyph;
        } else {
            icon = new VectorIcon(ctx, iconKind, primary || title ? 0xFFF2F7FF : 0xFF8FB4FF, iconPx);
        }
        float font = title ? (primary ? 36F : 24F) : hero ? 23F : primary ? 19F : 18F;
        label = MuiUi.textFixed(ctx, text, font * scale,
                primary ? INK : 0xFFE6EEFF,
                MuiFonts.loadRaw("/assets/coint_ui/fonts/Tektur-SemiBold.ttf"));
        label.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        arrow = MuiUi.textFixed(ctx, "›", 26F * scale, MUTED,
                MuiFonts.loadRaw("/assets/coint_ui/fonts/Inter-SemiBold.ttf"));
        arrow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        arrow.setAlpha(news ? 1F : 0F);
        if (title && (primary || news)) {
            if (news) label.setTextColor(0xFF72D8FF);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(Math.round(iconPx), Math.round(iconPx)));
            label.setPadding(Math.round((news ? 10F : 26F) * scale), 0, 0, 0);
            row.addView(label, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
            if (news) {
                // The permanent chevron belongs to the centered group, unlike the hover hint.
                arrow.setPadding(Math.round(22F * scale), 0, Math.round(8F * scale), 0);
                row.addView(arrow, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT));
            }
            addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            int gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            LayoutParams iconLp = new LayoutParams(Math.round(iconPx), Math.round(iconPx), gravity);
            iconLp.leftMargin = Math.round((title ? 30F : hero ? 24F : 20F) * scale);
            addView(icon, iconLp);
            LayoutParams labelLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, gravity);
            labelLp.leftMargin = Math.round((title ? 92F : hero ? 64F : 54F) * scale);
            labelLp.rightMargin = Math.round(44F * scale);
            if (title) MuiUi.fitToWidth(label, 256F * scale);
            addView(label, labelLp);
        }

        if (!news) {
            LayoutParams arrowLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT,
                    Gravity.END | Gravity.CENTER_VERTICAL);
            arrowLp.rightMargin = Math.round(20F * scale);
            addView(arrow, arrowLp);
        }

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

        if (!news) {
            arrow.setAlpha(0.15F + 0.85F * hover);
            arrow.setTranslationX(-4F * s * (1F - hover));
            label.setTranslationX(4F * s * hover);
        }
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
