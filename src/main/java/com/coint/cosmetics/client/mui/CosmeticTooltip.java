package com.coint.cosmetics.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.view.MeasureSpec;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/**
 * Styled hover card, same visual language as the COINT UI tooltips: dark navy gradient, blue
 * border, cyan-to-blue accent bar on the left, title + muted body, 150 ms dwell and a small
 * spring scale/fade-in. Follows the cursor and flips to stay inside the menu.
 * <p>
 * Display-only: {@link #dispatchHoverEvent} and {@link #dispatchTouchEvent} always return false,
 * so it never steals hover or clicks from the menu underneath.
 */
public final class CosmeticTooltip extends AbsoluteLayout {
    private static final long DELAY_MS = 150L;
    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF9FB4D6;

    private final AbsoluteLayout panel;
    private final LinearLayout content;
    private final View accent;
    private final float scale;
    private final List<TextView> lineViews = new ArrayList<>();

    private boolean showing;
    private String pendingTitle;
    private String pendingBody;

    private final Runnable reveal = this::revealNow;
    private final Runnable follow = this::followCursor;

    public CosmeticTooltip(Context context, float scale) {
        super(context);
        this.scale = Math.max(0.01F, scale);
        setClickable(false);
        setFocusable(false);

        panel = new AbsoluteLayout(context);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF0101E34, 0xF00A1526});
        bg.setCornerRadius(px(10F));
        bg.setStroke(Math.max(1, Math.round(px(1F))), 0xFF2F6BD8);
        panel.setBackground(bg);
        addView(panel, new AbsoluteLayout.LayoutParams(0, 0, 0, 0));
        panel.setVisibility(View.GONE);

        accent = new View(context);
        GradientDrawable accentBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF62D7FF, 0xFF2F6BD8});
        accentBg.setCornerRadius(px(2F));
        accent.setBackground(accentBg);
        panel.addView(accent, new AbsoluteLayout.LayoutParams(0, 0, 0, 0));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        panel.addView(content, new AbsoluteLayout.LayoutParams(0, 0, 0, 0));

        setVisibility(View.GONE);
    }

    /** Shows (after the dwell delay) a title line plus a muted description line. */
    public void show(String title, String body) {
        String t = title == null ? "" : title;
        String b = body == null ? "" : body;
        if (t.isEmpty() && b.isEmpty()) {
            hide();
            return;
        }
        if (showing && t.equals(pendingTitle) && b.equals(pendingBody)) {
            return;
        }
        pendingTitle = t;
        pendingBody = b;
        removeCallbacks(reveal);
        postDelayed(reveal, DELAY_MS);
    }

    public void hide() {
        removeCallbacks(reveal);
        removeCallbacks(follow);
        pendingTitle = null;
        pendingBody = null;
        showing = false;
        panel.setVisibility(View.GONE);
        setVisibility(View.GONE);
    }

    private void revealNow() {
        if (pendingTitle == null && pendingBody == null) {
            return;
        }
        build();
        showing = true;
        setVisibility(View.VISIBLE);
        panel.setVisibility(View.VISIBLE);
        panel.setAlpha(0F);
        panel.setScaleX(0.94F);
        panel.setScaleY(0.94F);
        var anim = MuiAnim.spring(icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F));
        anim.setDuration(180L);
        anim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            panel.setAlpha(Math.min(1F, p * 1.5F));
            float s = 0.94F + 0.06F * p;
            panel.setScaleX(s);
            panel.setScaleY(s);
        });
        anim.start();
        for (int i = 0; i < lineViews.size(); i++) {
            TextView line = lineViews.get(i);
            line.setAlpha(0F);
            line.setTranslationY(px(3F));
            line.postDelayed(() -> {
                var fade = MuiAnim.spring(icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F));
                fade.setDuration(160L);
                fade.addUpdateListener(a -> {
                    float p = (float) a.getAnimatedValue();
                    line.setAlpha(Math.min(1F, p * 1.5F));
                    line.setTranslationY(px(3F) * (1F - p));
                });
                fade.start();
            }, 40L + i * 35L);
        }
        removeCallbacks(follow);
        postOnAnimation(follow);
    }

    private void build() {
        content.removeAllViews();
        lineViews.clear();
        float maxW = px(300F);
        if (pendingTitle != null && !pendingTitle.isEmpty()) {
            lineViews.add(line(pendingTitle, 17F, TEXT));
        }
        if (pendingBody != null && !pendingBody.isEmpty()) {
            lineViews.add(line(pendingBody, 16F, MUTED));
        }

        int padH = Math.round(px(13F));
        int padV = Math.round(px(10F));
        int specW = MeasureSpec.makeMeasureSpec(Math.round(maxW), MeasureSpec.AT_MOST);
        int specH = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        content.measure(specW, specH);
        int contentW = Math.max(1, content.getMeasuredWidth());
        int contentH = Math.max(1, content.getMeasuredHeight());

        int accentW = Math.max(2, Math.round(px(3.4F)));
        int panelW = contentW + padH * 2 + accentW;
        int panelH = contentH + padV * 2;

        content.setLayoutParams(new AbsoluteLayout.LayoutParams(
                contentW, contentH, padH + accentW, padV));
        accent.setLayoutParams(new AbsoluteLayout.LayoutParams(
                accentW, Math.max(4, panelH - padV * 2), padH - Math.round(px(3F)), padV));
        panel.setLayoutParams(new AbsoluteLayout.LayoutParams(panelW, panelH, 0, 0));
    }

    private TextView line(String text, float size, int color) {
        TextView tv = CosmeticsDesign.text(getContext(), text, size * scale, color,
                CosmeticsDesign.alumni());
        tv.setPadding(0, Math.round(px(1.5F)), 0, Math.round(px(1.5F)));
        tv.setAlpha(0F);
        content.addView(tv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return tv;
    }

    private void followCursor() {
        if (!showing) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        double guiScale = mc.getWindow().getGuiScale();
        float gs = guiScale <= 0D ? 1F : (float) guiScale;
        int[] loc = new int[2];
        getLocationInWindow(loc);
        float mx = (float) (mc.mouseHandler.xpos() / gs) - loc[0] / gs;
        float my = (float) (mc.mouseHandler.ypos() / gs) - loc[1] / gs;

        int pw = panel.getLayoutParams().width;
        int ph = panel.getLayoutParams().height;
        float x = mx + px(10F);
        float y = my + px(12F);
        if (x + pw > getWidth() - px(6F)) {
            x = mx - pw - px(9F);
        }
        if (y + ph > getHeight() - px(6F)) {
            y = my - ph - px(9F);
        }
        x = Math.max(px(4F), x);
        y = Math.max(px(4F), y);

        panel.setX(x);
        panel.setY(y);
        // Without a repaint the previous position leaves a ghost trail.
        invalidate();
        postOnAnimation(follow);
    }

    private float px(float design) {
        return design * this.scale;
    }

    /** Never steal hover or clicks from the menu underneath. */
    @Override
    protected boolean dispatchHoverEvent(icyllis.modernui.view.MotionEvent event) {
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(icyllis.modernui.view.MotionEvent event) {
        return false;
    }
}
