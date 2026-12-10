package com.coint.economy.client.mui;

import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.text.Typeface;

import java.io.InputStream;

/**
 * Typefaces of the terminal, driven by the shared COINT UI font preference.
 *
 * <p>The brand face (Palui) never changes; body/condensed text follows the user's choice:
 * Alumni Sans (default), Inter, Barlow Condensed, or a system sans fallback.</p>
 */
public final class TerminalFonts {
    private static String cachedId;
    private static Typeface body;
    private static Typeface bold;
    private static Typeface condensed;
    private static Typeface brand;
    private static float scale = 1F;

    private TerminalFonts() {
    }

    private static void ensure() {
        String id = TerminalPrefs.font();
        if (id.equals(cachedId) && body != null) {
            return;
        }
        cachedId = id;
        String lower = id.toLowerCase(java.util.Locale.ROOT);
        scale = 1F;
        if (lower.contains("inter")) {
            body = load("/assets/coint_economy/fonts/Inter-Regular.ttf");
            bold = load("/assets/coint_economy/fonts/Inter-SemiBold.ttf");
            condensed = body;
        } else if (lower.contains("tektur")) {
            body = load("/assets/coint_economy/fonts/Tektur-Regular.ttf");
            bold = load("/assets/coint_economy/fonts/Tektur-SemiBold.ttf");
            condensed = body;
            // Tektur is much wider than Alumni at the same px; COINT UI shrinks it the same way.
            scale = 0.86F;
        } else if (lower.contains("barlow")) {
            body = load("/assets/coint_economy/fonts/BarlowCondensed-Regular.ttf");
            bold = body;
            condensed = body;
        } else if (lower.startsWith("sys:")) {
            Typeface system = Typeface.getSystemFont(id.substring(4));
            body = system != null ? system : Typeface.SANS_SERIF;
            bold = body;
            condensed = body;
        } else {
            body = load("/assets/coint_economy/fonts/AlumniSans-Medium.ttf");
            bold = load("/assets/coint_economy/fonts/AlumniSans-SemiBold.ttf");
            condensed = body;
        }
    }

    /** Extra size factor for wide faces such as Tektur (same 0.86 as COINT UI). */
    public static float sizeScale() {
        ensure();
        return scale;
    }

    public static Typeface body() {
        ensure();
        return body;
    }

    public static Typeface bold() {
        ensure();
        return bold;
    }

    public static Typeface condensed() {
        ensure();
        return condensed;
    }

    /** Brand face — always Palui, independent of the user's font preference. */
    public static Typeface brand() {
        if (brand == null) {
            brand = load("/assets/coint_economy/fonts/PaluiSPDemo-Bold.otf");
        }
        return brand;
    }

    private static Typeface load(String path) {
        try (InputStream in = TerminalFonts.class.getResourceAsStream(path)) {
            if (in != null) {
                FontFamily family = FontFamily.createFamily(in, false);
                if (family != null) {
                    return Typeface.createTypeface(family);
                }
            }
        } catch (Throwable ignored) {
        }
        return Typeface.SANS_SERIF;
    }
}
