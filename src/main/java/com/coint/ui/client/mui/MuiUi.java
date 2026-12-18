package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.Drawable;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.RippleDrawable;
import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.text.TextPaint;
import icyllis.modernui.util.ColorStateList;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;

import java.io.InputStream;

/**
 * Palette, fonts and small drawable helpers for the ModernUI dashboard.
 * All sizes are in layout pixels (1 unit = 1 Minecraft GUI pixel).
 */
public final class MuiUi {
    /* palette (same values as styles.css) */
    public static final int BG = 0xFF080D1B;
    public static final int PANEL_TOP = 0xFF0B1424;
    public static final int PANEL_BOTTOM = 0xFF060A12;
    public static final int CARD_TOP = 0xFF111D35;
    public static final int CARD_BOTTOM = 0xFF0B1424;
    public static final int SLOT = 0xFF0D1A31;
    public static final int LINE = 0xFF1C3768;
    public static final int LINE_SOFT = 0xFF1A315A;
    public static final int BLUE = 0xFF4169F5;
    public static final int BLUE_DARK = 0xFF2449CB;
    public static final int CYAN = 0xFF62D7FF;
    public static final int TEXT = 0xFFEAF0FF;
    public static final int MUTED = 0xFF8FA4C8;
    public static final int DIM = 0xFFA9BEE2;
    public static final int GREEN = 0xFF2FE18A;
    public static final int GOLD = 0xFFFFD166;
    public static final int ORANGE = 0xFFFFA500;
    public static final int TRACK = 0xFF14254A;

    private static Typeface title;
    private static Typeface condensed;
    private static Typeface brand;
    private static Typeface brandLight;
    private static TooltipSurface sharedTooltip;

    private MuiUi() {}

    /**
     * One tooltip surface shared by the dashboard and its pre-built tab views. It is created on
     * the ModernUI UI thread and moved between menu roots in {@code DesignFragment.rebuild}.
     */
    public static TooltipSurface sharedTooltip(Context ctx) {
        if (sharedTooltip == null) sharedTooltip = new TooltipSurface(ctx);
        return sharedTooltip;
    }

    /** Loads every face once so the first menu frame does not pay for font parsing. */
    public static void preload() {
        try {
            regular();
            medium();
            semibold();
            title();
            condensed();
            alumni();
            alumniBold();
            // Raw faces used by MenuButton / pause / singleplayer / title: parsed once at startup
            // so opening a screen never parses a TTF on the render thread.
            MuiFonts.loadRaw("/assets/coint_ui/fonts/Tektur-Regular.ttf");
            MuiFonts.loadRaw("/assets/coint_ui/fonts/Tektur-SemiBold.ttf");
            MuiFonts.loadRaw("/assets/coint_ui/fonts/Inter-Regular.ttf");
            MuiFonts.loadRaw("/assets/coint_ui/fonts/Inter-SemiBold.ttf");
            MuiFonts.loadRaw("/assets/coint_ui/font/PaluiSPDemo-Bold.ttf");
            MuiFonts.loadRaw("/assets/coint_ui/fonts/AlumniSans-Brand.ttf");
        } catch (Throwable ignored) {
            // ModernUI missing: the menu falls back to the flat renderer anyway.
        }
    }

    /* ----------------------------------------------------------------- fonts */

    /** All body faces follow the user-selected family ({@link MuiFonts}). */
    public static Typeface regular() {
        return MuiFonts.body();
    }

    public static Typeface medium() {
        return MuiFonts.body();
    }

    public static Typeface semibold() {
        return MuiFonts.bodyBold();
    }

    /** Display face used by the Pixso design for the brand title. */
    public static Typeface title() {
        if (title == null) title = load("/assets/coint_ui/fonts/PaluiSPDemo-Bold.otf", 700);
        return title;
    }

    /** Narrow face used for the brand subtitle. */
    public static Typeface condensed() {
        if (condensed == null) condensed = load("/assets/coint_ui/fonts/BarlowCondensed-Regular.ttf", 400);
        return condensed;
    }

    /** Body face, following the font chosen in the settings. */
    public static Typeface alumni() {
        return MuiFonts.body();
    }

    /** Heavier body face for numbers and headings. */
    public static Typeface alumniBold() {
        return MuiFonts.bodyBold();
    }

    /** Tektur (regular) from this mod's assets: stable tech display face for other COINT modules. */
    public static Typeface tektur() {
        return MuiFonts.load("/assets/coint_ui/fonts/Tektur-Regular.ttf");
    }

    /** Tektur SemiBold: headings, numbers, badges. */
    public static Typeface tekturBold() {
        return MuiFonts.load("/assets/coint_ui/fonts/Tektur-SemiBold.ttf");
    }

    private static Typeface load(String path, int weight) {
        return MuiFonts.load(path);
    }

    /* -------------------------------------------------------------- drawables */

    public static GradientDrawable gradient(int top, int bottom, float radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bottom});
        d.setCornerRadius(Math.max(0F, radius));
        return d;
    }

    public static GradientDrawable solid(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(Math.max(0F, radius));
        return d;
    }

    public static GradientDrawable card(float radius, float strokeWidth) {
        GradientDrawable d = gradient(CARD_TOP, CARD_BOTTOM, radius);
        if (strokeWidth > 0F) d.setStroke(Math.max(1, Math.round(strokeWidth)), LINE);
        return d;
    }

    public static Drawable ripple(int color, Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(color), content, null);
    }

    /* ------------------------------------------------------------------ text */

    public static TextView text(Context ctx, CharSequence value, float px, int color, Typeface face) {
        // Global typography scale: the size preset and a per-family compensation.
        return textFixed(ctx, value, px * MuiFonts.textScale(), color, face);
    }

    /** Stable wordmark face (Palui display): never follows the font/size selected in settings. */
    public static Typeface brand() {
        if (brand == null) brand = MuiFonts.loadRaw("/assets/coint_ui/font/PaluiSPDemo-Bold.ttf");
        return brand;
    }

    /** Light brand face for the "CUBE OF INTEREST" line: Alumni Sans at wght 400, also fixed. */
    public static Typeface brandLight() {
        if (brandLight == null) {
            brandLight = MuiFonts.loadRaw("/assets/coint_ui/fonts/AlumniSans-Brand.ttf");
        }
        return brandLight;
    }

    /** Same as {@link #text} but ignores the user typography scale (wordmark, HUD-like labels). */
    public static TextView textFixed(Context ctx, CharSequence value, float px, int color, Typeface face) {
        TextView tv = new TextView(ctx);
        tv.setText(value);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(1F, px));
        tv.setTextColor(color);
        tv.setTypeface(face);
        tv.setIncludeFontPadding(false);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        return tv;
    }

    /**
     * Sets a text size in design pixels, like {@link #text} does.
     *
     * <p>{@code TextView#setTextSize(float)} interprets the value as SP and multiplies it by the
     * display density, so the same field looked bigger on a 2K monitor than on 1080p. Every input
     * box must go through this method to keep the menu scale consistent.</p>
     */
    public static void textSizePx(TextView tv, float px) {
        if (tv == null) return;
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(1F, px * MuiFonts.textScale()));
    }

    /**
     * Shrinks the text size until the whole string fits into {@code availPx}. Wider families
     * (Inter, Arial, ...) would otherwise run over the neighbouring blocks in fixed design boxes.
     */
    public static void fitToWidth(TextView tv, float availPx) {
        CharSequence text = tv.getText();
        if (text == null || text.length() == 0 || availPx <= 1F) return;
        if (text.toString().indexOf('\n') >= 0) return;   // multi-line labels are laid out by hand
        tv.setSingleLine(true);                           // never wrap into the next block
        TextPaint paint = tv.getPaint();
        float size = tv.getTextSize();
        if (fitsWidth(text, paint, availPx)) return;
        float lo = Math.max(6F, size * 0.55F);
        float hi = size;
        paint.setTextSize(lo);
        if (!fitsWidth(text, paint, availPx)) {
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, lo);
            return;
        }
        for (int i = 0; i < 8; i++) {
            float mid = (lo + hi) * 0.5F;
            paint.setTextSize(mid);
            if (fitsWidth(text, paint, availPx)) lo = mid;
            else hi = mid;
        }
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, lo);
    }

    /**
     * Width the current text wants, in px. ModernUI's {@link TextPaint} has no public
     * {@code measureText}, so the view is measured instead (same trick as the tooltip builder).
     */
    public static int textWidth(TextView tv) {
        if (tv == null) return 0;
        int spec = icyllis.modernui.view.MeasureSpec.makeMeasureSpec(
                0, icyllis.modernui.view.MeasureSpec.UNSPECIFIED);
        tv.measure(spec, spec);
        return tv.getMeasuredWidth();
    }

    private static boolean fitsWidth(CharSequence text, TextPaint paint, float availPx) {        try {
            CharSequence cut = icyllis.modernui.text.TextUtils.ellipsize(
                    text, paint, Math.max(1F, availPx),
                    icyllis.modernui.text.TextUtils.TruncateAt.END);
            return cut.toString().contentEquals(text);
        } catch (Throwable t) {
            return true;   // measuring failed: never shrink blindly
        }
    }

    /* ----------------------------------------------------------------- layout */

    public static LinearLayout vbox(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout hbox(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static void margins(LinearLayout.LayoutParams lp, float l, float t, float r, float b) {
        lp.setMargins(Math.round(l), Math.round(t), Math.round(r), Math.round(b));
    }

    /** Fixed-width spacer for flex gaps. */
    public static icyllis.modernui.view.View gap(Context ctx, float w) {
        icyllis.modernui.view.View v = new icyllis.modernui.view.View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(Math.max(0, Math.round(w)), 0));
        return v;
    }
}
