package com.coint.cosmetics.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.widget.TextView;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Design tokens of the unified COINT artboard for the cosmetics menu.
 * <p>
 * Mirrors {@code COINT_UI/docs/DESIGN_GUIDE.md}: 1920x1080 canvas, panel #030D1D with an
 * edge gradient, cards #0A1A33 -> #061020, Alumni Sans / Barlow Condensed / Palui.
 */
public final class CosmeticsDesign {
    /* palette */
    public static final int WHITE = 0xFFFFFFFF;
    public static final int TEXT = 0xFFEAF0FF;
    public static final int MUTED = 0xFF8FA4C8;
    public static final int DIM = 0xFFA9BEE2;
    public static final int CYAN = 0xFF62D7FF;
    public static final int BLUE = 0xFF4169F5;
    public static final int BLUE_DARK = 0xFF2449CB;
    public static final int GREEN = 0xFF2FE18A;
    public static final int GOLD = 0xFFFFD166;
    public static final int ORANGE = 0xFFFFA500;
    public static final int TRACK = 0xFF14254A;
    public static final int LINE = 0xFF1C3768;

    /* panel / surfaces */
    public static final int PANEL_FILL = 0xFF030D1D;
    public static final int PANEL_EDGE_TOP = 0xFF21428F;
    public static final int PANEL_EDGE_BOTTOM = 0xFF13264E;
    public static final int CARD_TOP = 0xFF0A1A33;
    public static final int CARD_BOTTOM = 0xFF061020;
    public static final int CARD_EDGE = 0xFF13264E;
    /** Rim of a card the player can equip right now (available / unlocked). */
    public static final int CARD_AVAILABLE_EDGE = 0xFF2FE18A;
    public static final int CARD_INNER = 0xFF04101F;
    public static final int TAB_ACTIVE = 0xFF175CFF;
    public static final int TAB_ACTIVE_HOVER_EDGE = 0xFF8FC5FF;
    public static final int TAB_IDLE_FILL = 0xFF041332;
    public static final int TAB_IDLE_EDGE = 0xFF06183B;
    public static final int HOVER_EDGE = 0xFF2F6BD8;

    /* buttons (handoff p.2: solid fill, border-only hover) */
    public static final int BUTTON_FILL = 0xFF041332;
    public static final int BUTTON_EDGE = 0xFF06183B;
    public static final int BUTTON_DISABLED_FILL = 0xFF0B1830;
    public static final int BUTTON_DISABLED_EDGE = 0xFF1C3768;

    /* shimmer presets (handoff p.3) */
    public static final int[] SHIMMER_BLUE = {0xFF2168FF, 0xFF0B47A8, 0xFF175CFF, 0xFF0A3A8F};
    public static final int SHIMMER_BLUE_HIGHLIGHT = 0x55FFFFFF;
    public static final int[] SHIMMER_GOLD = {0xFFFFD166, 0xFFFFA500, 0xFFFFE08A, 0xFFF59E0B};
    public static final int SHIMMER_GOLD_HIGHLIGHT = 0x88FFFFFF;

    /* rarity accents */
    public static final int FREE_TOP = 0xFF6C7690;
    public static final int FREE_BOTTOM = 0xFF3B4356;
    public static final int DONATE_TOP = 0xFFD6A62B;
    public static final int DONATE_BOTTOM = 0xFF7A5200;
    public static final int STAFF_TOP = 0xFFC41E2E;
    public static final int STAFF_BOTTOM = 0xFF56060F;

    /* tab accents (DESIGN_SYSTEM §2.5): the accent only drives glows / wave / wash, never text */
    public static final int ACCENT_CYAN = 0xFF62D7FF;
    public static final int ACCENT_MINT = 0xFF54E0B0;
    public static final int ACCENT_GOLD = 0xFFFFD166;
    public static final int ACCENT_VIOLET = 0xFFBB63FF;
    public static final int ACCENT_GREEN = 0xFF2FE18A;
    public static final int ACCENT_BLUE = 0xFF7A9BFF;
    public static final int ACCENT_STEEL = 0xFF8FA4C8;

    /** Accent of the category, mirroring the COINT UI tab accents. */
    public static int accentFor(com.coint.cosmetics.api.CosmeticCategory category) {
        return switch (category) {
            case HEAD, HEAD_EXTRA, HEAD_FACE, HEAD_VISOR -> ACCENT_CYAN;
            case NECK -> ACCENT_MINT;
            case BODY, MEDAL_ANCHOR, BODY_ANCHOR_1, BODY_ANCHOR_2, BODY_ANCHOR_3 -> ACCENT_GOLD;
            case BACK -> ACCENT_VIOLET;
            case LEGS -> ACCENT_GREEN;
            case PET -> ACCENT_BLUE;
            case AURA -> ACCENT_STEEL;
        };
    }

    private static Typeface condensed;
    private static Typeface title;

    private static final Map<String, ImageDrawable> IMAGES = new HashMap<>();

    private CosmeticsDesign() {
    }

    /* -------------------------------------------------------------- typefaces */

    /** Body face: follows the font chosen in COINT UI settings. */
    public static Typeface alumni() {
        return SharedFonts.body();
    }

    /** Heavier body face, same family. */
    public static Typeface alumniBold() {
        return SharedFonts.bodyBold();
    }

    public static Typeface condensed() {
        if (condensed == null) condensed = load("/assets/coint_cosmetics/fonts/BarlowCondensed-Regular.ttf");
        return condensed;
    }

    /** Display wordmark face (fixed, never follows the settings). */
    public static Typeface title() {
        if (title == null) title = load("/assets/coint_cosmetics/font/PaluiSPDemo-Bold.ttf");
        return title;
    }

    public static Typeface regular() {
        return SharedFonts.body();
    }

    private static Typeface load(String path) {
        try (InputStream in = CosmeticsDesign.class.getResourceAsStream(path)) {
            if (in != null) {
                FontFamily family = FontFamily.createFamily(in, false);
                if (family != null) {
                    return Typeface.createTypeface(family);
                }
            }
            com.coint.cosmetics.CosmeticMod.LOGGER.warn("[MUI] font missing: {}", path);
        } catch (Throwable t) {
            com.coint.cosmetics.CosmeticMod.LOGGER.warn("[MUI] font {} failed: {}", path, t.toString());
        }
        return Typeface.SANS_SERIF;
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

    public static GradientDrawable card(float radius, float strokeWidth, int strokeColor) {
        GradientDrawable d = gradient(CARD_TOP, CARD_BOTTOM, radius);
        if (strokeWidth > 0F) {
            d.setStroke(Math.max(1, Math.round(strokeWidth)), strokeColor);
        }
        return d;
    }

    /** PNG from assets/coint_cosmetics (cached per path). */
    public static ImageDrawable image(String path) {
        ImageDrawable cached = IMAGES.get(path);
        if (cached != null) {
            return cached;
        }
        try (InputStream in = CosmeticsDesign.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            ImageDrawable drawable = new ImageDrawable(in);
            IMAGES.put(path, drawable);
            return drawable;
        } catch (Throwable t) {
            return null;
        }
    }

    /* -------------------------------------------------------------- text */

    public static TextView text(Context ctx, CharSequence value, float px, int color, Typeface face) {
        TextView tv = new TextView(ctx);
        tv.setText(value);
        // Shared typography scale: size preset + compensation for wider families.
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(1F, px * SharedFonts.textScale()));
        tv.setTextColor(color);
        tv.setTypeface(face);
        tv.setIncludeFontPadding(false);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        return tv;
    }
}
