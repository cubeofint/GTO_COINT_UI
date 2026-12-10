package com.coint.economy.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.Drawable;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.util.ColorStateList;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;

import java.io.InputStream;

/**
 * Palette + font helpers for the Economy ModernUI screens — same pattern as
 * {@code com.coint.ui.client.mui.MuiUi}. Sizes are in layout pixels (1 unit = 1 MC GUI pixel).
 *
 * <p>Fonts are the real ones from the COINT canon: Palui for the wordmark, Barlow Condensed
 * for headings/numbers, Inter for body text. Every loader falls back to the system sans-serif,
 * so a packaging mistake can never blank the dashboard.</p>
 */
public final class EcoUi {
    private static Typeface brand;
    private static Typeface condensed;
    private static Typeface body;
    private static Typeface bodyBold;

    private EcoUi() {}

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

    public static GradientDrawable card(int cardTop, int cardBottom, float radius, float strokeWidth, int strokeColor) {
        GradientDrawable d = gradient(cardTop, cardBottom, radius);
        if (strokeWidth > 0F) d.setStroke(Math.max(1, Math.round(strokeWidth)), strokeColor);
        return d;
    }

    public static Drawable ripple(int color, Drawable content) {
        return new icyllis.modernui.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(color), content, null);
    }

    /* ------------------------------------------------------------------ text */

    public static TextView text(Context ctx, CharSequence value, float px, int color) {
        return text(ctx, value, px, color, body());
    }

    public static TextView text(Context ctx, CharSequence value, float px, int color, Typeface face) {
        TextView tv = new TextView(ctx);
        tv.setText(value);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(1F, px));
        tv.setTextColor(color);
        tv.setTypeface(face);
        tv.setIncludeFontPadding(false);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        return tv;
    }

    /** Barlow Condensed — used for all headings, labels and big numbers. */
    public static TextView heading(Context ctx, CharSequence value, float px, int color) {
        return text(ctx, value, px, color, condensed());
    }

    /** Inter SemiBold — emphasised body text, names, amounts. */
    public static TextView strong(Context ctx, CharSequence value, float px, int color) {
        return text(ctx, value, px, color, bodyBold());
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

    /** Fixed-width spacer for flex gaps. */
    public static View gap(Context ctx, float w) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(Math.max(0, Math.round(w)), 0));
        return v;
    }

    /* ------------------------------------------------------------------ fonts */

    /** Display wordmark face: Palui, Latin only (Cyrillic text must not use it). */
    public static Typeface brand() {
        if (brand == null) brand = loadRaw("/assets/coint_economy/fonts/PaluiSPDemo-Bold.otf");
        return brand;
    }

    /** Heading face: Barlow Condensed. */
    public static Typeface condensed() {
        if (condensed == null) condensed = loadRaw("/assets/coint_economy/fonts/BarlowCondensed-Regular.ttf");
        return condensed;
    }

    public static Typeface body() {
        if (body == null) body = load("/assets/coint_economy/fonts/Inter-Regular.ttf");
        return body;
    }

    public static Typeface bodyBold() {
        if (bodyBold == null) bodyBold = load("/assets/coint_economy/fonts/Inter-SemiBold.ttf");
        return bodyBold;
    }

    /** Loads a bundled TTF/OTF; requires Cyrillic support, else falls back to sans-serif. */
    public static Typeface load(String path) {
        try (InputStream in = EcoUi.class.getResourceAsStream(path)) {
            if (in != null) {
                FontFamily family = FontFamily.createFamily(in, false);
                if (family != null && family.hasGlyph('А')) return Typeface.createTypeface(family);
            }
        } catch (Throwable ignored) {
            // fonts are optional; system sans-serif renders the fallback fine
        }
        return Typeface.SANS_SERIF;
    }

    /** Same as {@link #load} without the Cyrillic check — for Latin-only display faces. */
    public static Typeface loadRaw(String path) {
        try (InputStream in = EcoUi.class.getResourceAsStream(path)) {
            if (in != null) {
                FontFamily family = FontFamily.createFamily(in, false);
                if (family != null) return Typeface.createTypeface(family);
            }
        } catch (Throwable ignored) {
            // fall through
        }
        return Typeface.SANS_SERIF;
    }
}
