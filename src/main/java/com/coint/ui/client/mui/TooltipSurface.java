package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.text.SpannableStringBuilder;
import icyllis.modernui.text.Spanned;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.text.style.ForegroundColorSpan;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MeasureSpec;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/**
 * Unified tooltip overlay: one component for items and plain text.
 *
 * <p>A rounded card with an accent bar, appearing after a 200 ms dwell with a small
 * scale/fade-in, following the cursor while visible. It replaces vanilla {@code renderTooltip},
 * so every tooltip in the menu looks the same.</p>
 */
public final class TooltipSurface extends AbsoluteLayout {
    private static final long DELAY_MS = 200L;
    private static final int PANEL_BG = 0xF00A1526;
    private static final int PANEL_EDGE = 0xFF2F6BD8;
    private static final int TEXT = 0xFFEAF0FF;

    private final AbsoluteLayout panel;
    private final LinearLayout content;
    private final View accent;
    private final List<TextView> lineViews = new ArrayList<>();

    private boolean showing;
    private float uiScale = 1F;

    /**
     * True while any tooltip card is on screen. 3D item surfaces are GL overlays composited after
     * the whole view tree, so they would paint over the tooltip; they check this flag and yield
     * the pixels instead, which is the only way to keep the tooltip on top.
     */
    private static volatile boolean visibleAnywhere;

    public static boolean visibleAnywhere() {
        return visibleAnywhere;
    }

    /** Screen rect of the visible card in view pixels: {x, y, w, h}, or {@code null}. */
    private static volatile float[] shownRect;

    /** @return {x, y, w, h} in view pixels while a tooltip is visible, else {@code null} */
    public static float[] shownRect() {
        return visibleAnywhere ? shownRect : null;
    }

    private ItemStack pendingStack = ItemStack.EMPTY;
    private List<Component> pendingLines;
    private ItemStack currentStack = ItemStack.EMPTY;
    private List<Component> currentLines = List.of();

    /**
     * Cursor position in this view's own coordinates, captured from the hover events ModernUI
     * already dispatches. This avoids any framebuffer/display-scale/GUI-scale conversions, so it
     * stays exact on 1080p, 2K and 4K monitors alike.
     */
    private float hoverX;
    private float hoverY;
    private boolean hasHover;

    private final Runnable reveal = this::revealNow;
    private final Runnable follow = this::followCursor;

    public TooltipSurface(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);

        panel = new AbsoluteLayout(context);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF0101E34, PANEL_BG});
        bg.setCornerRadius(px(10F));
        bg.setStroke(Math.max(1, Math.round(px(1F))), PANEL_EDGE);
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
        // Stay VISIBLE (but empty and transparent) while idle so hover events keep feeding the
        // cursor position. Touch and hover dispatch both return false, so the menu underneath
        // receives every event as before.
    }

    /** Item tooltip: converted to the same styled card. */
    public void setStack(ItemStack stack) {
        ItemStack next = stack == null ? ItemStack.EMPTY : stack;
        if (next.isEmpty()) {
            hideNow();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        List<Component> lines = new ArrayList<>(
                next.getTooltipLines(mc.player, TooltipFlag.Default.NORMAL));
        // GT adds a recipe hint line ("Ingot (Blast Smelting)") that is noise in our card
        lines.removeIf(line -> line.getString().toLowerCase(java.util.Locale.ROOT)
                .contains("blast smelting"));
        if (next.getCount() > 1) {
            lines.add(Component.literal("×" + next.getCount()));
        }
        schedule(next, lines);
    }

    /** Plain text tooltip. */
    public void setText(List<Component> lines) {
        if (lines == null || lines.isEmpty()) {
            hideNow();
            return;
        }
        schedule(ItemStack.EMPTY, lines);
    }

    private void schedule(ItemStack stack, List<Component> lines) {
        if (showing) {
            // do not restart the delay/animation while the same tooltip is already on screen
            if (!stack.isEmpty() && ItemStack.isSameItemSameTags(stack, currentStack)) return;
            if (stack.isEmpty() && lines.equals(currentLines)) return;
        }
        this.pendingStack = stack;
        this.pendingLines = lines;
        removeCallbacks(reveal);
        postDelayed(reveal, DELAY_MS);
    }

    private void revealNow() {
        if (pendingLines == null || pendingLines.isEmpty()) return;
        currentStack = pendingStack;
        currentLines = pendingLines;
        build(pendingLines);
        pendingLines = null;
        pendingStack = ItemStack.EMPTY;
        showing = true;
        visibleAnywhere = true;
        panel.setVisibility(View.VISIBLE);
        panel.setAlpha(0F);
        panel.setScaleX(0.94F);
        panel.setScaleY(0.94F);
        var anim = MuiAnim.spring(icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F));
        anim.setDuration(180L);
        anim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            panel.setAlpha(Math.min(1F, p * 1.5F));
            float scale = 0.94F + 0.06F * p;
            panel.setScaleX(scale);
            panel.setScaleY(scale);
        });
        anim.start();
        // lines cascade in, 35 ms apart
        for (int i = 0; i < lineViews.size(); i++) {
            TextView line = lineViews.get(i);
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

    private void hideNow() {
        removeCallbacks(reveal);
        removeCallbacks(follow);
        pendingStack = ItemStack.EMPTY;
        pendingLines = null;
        showing = false;
        visibleAnywhere = false;
        shownRect = null;
        panel.setVisibility(View.GONE);
    }

    /** Rebuilds the content and sizes the card to fit it. */
    private void build(List<Component> lines) {
        content.removeAllViews();
        lineViews.clear();
        float maxW = px(302F);
        for (Component line : lines) {
            CharSequence styled = styled(line);
            if (styled.length() == 0) continue;
            TextView tv = MuiUi.text(getContext(), "", px(16.5F), TEXT, MuiUi.alumni());
            tv.setText(styled);
            tv.setMaxWidth(Math.round(maxW));
            tv.setPadding(0, Math.round(px(1F)), 0, Math.round(px(1F)));
            tv.setAlpha(0F);
            tv.setTranslationY(px(3F));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            content.addView(tv, lp);
            lineViews.add(tv);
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

    private void followCursor() {
        if (!showing) return;
        float mx = hasHover ? hoverX : getWidth() * 0.5F;
        float my = hasHover ? hoverY : getHeight() * 0.5F;

        AbsoluteLayout.LayoutParams lp = (AbsoluteLayout.LayoutParams) panel.getLayoutParams();
        int pw = lp.width;
        int ph = lp.height;
        // One fixed anchor: a bit right/below the cursor, flipped only to stay on screen.
        float x = mx + px(10F);
        float y = my + px(12F);
        if (x + pw > getWidth() - px(6F)) x = mx - pw - px(9F);
        if (y + ph > getHeight() - px(6F)) y = my - ph - px(9F);
        x = Math.max(px(4F), x);
        y = Math.max(px(4F), y);

        // Move the panel via layout coordinates, not setX/setY: ModernUI 3.12 applies
        // RenderNode translations twice, which made the tooltip land at 2x the cursor.
        int left = Math.round(x);
        int top = Math.round(y);
        if (lp.x != left || lp.y != top) {
            lp.x = left;
            lp.y = top;
            panel.layout(left, top, left + pw, top + ph);
        }
        // Rect for 3D item surfaces, in this overlay's view pixels.
        shownRect = new float[]{left, top, pw, ph};
        // the overlay must be repainted or the previous position leaves a ghost trail
        invalidate();
        postOnAnimation(follow);
    }

    /**
     * Turns one tooltip line into a spanned string, so every segment keeps its own colour.
     *
     * <p>The old "one colour per line" approach dropped the medal colours (bronze/silver/gold,
     * plus the "Шахтёр · бронза" suffix): those come from a child component's {@code Style} and
     * never appear as literal {@code §} codes, so the plain {@code getString()} text had none.</p>
     */
    private static CharSequence styled(Component line) {
        int fallback = colorOf(line);
        SpannableStringBuilder out = new SpannableStringBuilder();
        line.visit((style, text) -> {
            appendRun(out, text, styleColor(style, fallback), fallback);
            return java.util.Optional.<Object>empty();
        }, Style.EMPTY);
        return out;
    }

    private static int styleColor(Style style, int fallback) {
        try {
            var tc = style.getColor();
            if (tc != null) return 0xFF000000 | tc.getValue();
        } catch (Throwable ignored) {
            // no colour on this segment: inherit the line colour
        }
        return fallback;
    }

    /** Appends {@code text} with a colour span, honouring legacy {@code §x} codes inside it. */
    private static void appendRun(SpannableStringBuilder out, String text, int color, int reset) {
        int current = color;
        int start = out.length();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                int mapped = code == 'r' ? reset : legacyColor(code);
                if (mapped != 0) {
                    paint(out, start, current);
                    current = mapped;
                    start = out.length();
                }
                i++;
                continue;   // formatting codes (k-o) are swallowed
            }
            out.append(ch);
        }
        paint(out, start, current);
    }

    private static void paint(SpannableStringBuilder out, int start, int color) {
        int end = out.length();
        if (end <= start) return;
        out.setSpan(new ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static int legacyColor(char code) {
        return switch (code) {
            case '0' -> 0xFF000000;
            case '1' -> 0xFF0000AA;
            case '2' -> 0xFF00AA00;
            case '3' -> 0xFF00AAAA;
            case '4' -> 0xFFAA0000;
            case '5' -> 0xFFAA00AA;
            case '6' -> 0xFFFFAA00;
            case '7' -> 0xFFAAAAAA;
            case '8' -> 0xFF555555;
            case '9' -> 0xFF5555FF;
            case 'a' -> 0xFF55FF55;
            case 'b' -> 0xFF55FFFF;
            case 'c' -> 0xFFFF5555;
            case 'd' -> 0xFFFF55FF;
            case 'e' -> 0xFFFFFF55;
            case 'f' -> 0xFFFFFFFF;
            default -> 0;
        };
    }

    private float px(float design) {
        return design * uiScale;
    }

    private static int colorOf(Component line) {
        try {
            var tc = line.getStyle().getColor();
            if (tc != null) return 0xFF000000 | tc.getValue();
        } catch (Throwable ignored) {
            // no explicit colour on this line
        }
        return TEXT;
    }

    /** Tooltips are display-only: never steal hover or clicks from the menu underneath. */
    @Override
    protected boolean dispatchHoverEvent(icyllis.modernui.view.MotionEvent event) {
        int action = event.getActionMasked();
        if (action == icyllis.modernui.view.MotionEvent.ACTION_HOVER_ENTER
                || action == icyllis.modernui.view.MotionEvent.ACTION_HOVER_MOVE) {
            hoverX = event.getX();
            hoverY = event.getY();
            hasHover = true;
        }
        return false;
    }

    @Override
    public boolean dispatchTouchEvent(icyllis.modernui.view.MotionEvent event) {
        return false;
    }

    /** Tooltips follow the "масштаб интерфейса" slider like the rest of the menu. */
    public void setUiScale(float scale) {
        if (scale > 0F) uiScale = scale;
    }

    /** Kept for API compatibility with the old surface-based tooltip. */
    public void setTypeface(Typeface face) {
    }
}
