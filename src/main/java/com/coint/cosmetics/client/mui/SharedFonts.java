package com.coint.cosmetics.client.mui;

import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.text.Typeface;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Typography of the cosmetics menu, mirroring the choice made in COINT UI.
 *
 * <p>The font id and the text-size preset live in {@code config/coint_ui-client.json} (see
 * {@link UiPrefs}), so both menus look the same without a shared mod dependency. Families are
 * loaded from this mod's own assets; system families come from ModernUI/AWT.</p>
 */
public final class SharedFonts {
    public static final String ALUMNI = "coint:alumni";
    public static final String INTER = "coint:inter";
    public static final String BARLOW = "coint:barlow";
    public static final String TEKTUR = "coint:tektur";

    private static final Map<String, Typeface> CACHE = new HashMap<>();

    private SharedFonts() {}

    public static String current() {
        String id = UiPrefs.font();
        if (id == null || id.isBlank()) return TEKTUR;
        if (ALUMNI.equals(id) || INTER.equals(id) || BARLOW.equals(id) || TEKTUR.equals(id)) return id;
        if (id.startsWith("sys:")) return id;
        return TEKTUR;
    }

    /** Body face for regular text. */
    public static Typeface body() {
        return face(false);
    }

    /** Heavier body face for headings and numbers. */
    public static Typeface bodyBold() {
        return face(true);
    }

    /** Extra multiplier so wider families do not overflow the fixed artboard boxes. */
    public static float familyFactor() {
        String id = current();
        // Must match MuiFonts.familyFactor() in COINT UI so the cosmetics artboard scales
        // identically to the rest of the menu on a clean client.
        if (ALUMNI.equals(id)) return 0.88F;
        if (BARLOW.equals(id)) return 0.94F;
        if (TEKTUR.equals(id)) return 0.86F;   // ~1.5x wider than Alumni at the same px
        return 0.92F;
    }

    public static float sizeFactor() {
        return switch (UiPrefs.textSize()) {
            case 0 -> 0.90F;
            case 2 -> 1.10F;
            default -> 1F;
        };
    }

    public static float textScale() {
        return sizeFactor() * familyFactor();
    }

    private static Typeface face(boolean bold) {
        String id = current();
        String key = id + (bold ? ":bold" : ":regular");
        Typeface cached = CACHE.get(key);
        if (cached != null) return cached;
        Typeface face = resolve(id, bold);
        CACHE.put(key, face);
        return face;
    }

    private static Typeface resolve(String id, boolean bold) {
        if (ALUMNI.equals(id)) {
            return load(bold ? "/assets/coint_cosmetics/fonts/AlumniSans-SemiBold.ttf"
                    : "/assets/coint_cosmetics/fonts/AlumniSans-Medium.ttf");
        }
        if (INTER.equals(id)) {
            return load(bold ? "/assets/coint_cosmetics/fonts/Inter-SemiBold.ttf"
                    : "/assets/coint_cosmetics/fonts/Inter-Regular.ttf");
        }
        if (BARLOW.equals(id)) {
            return load("/assets/coint_cosmetics/fonts/BarlowCondensed-Regular.ttf");
        }
        if (TEKTUR.equals(id)) {
            return load(bold ? "/assets/coint_cosmetics/fonts/Tektur-SemiBold.ttf"
                    : "/assets/coint_cosmetics/fonts/Tektur-Regular.ttf");
        }
        if (id != null && id.startsWith("sys:")) {
            try {
                Typeface system = Typeface.getSystemFont(id.substring(4));
                if (system != null) return system;
            } catch (Throwable ignored) {
                // fall through to the bundled family
            }
        }
        // Unknown/disabled preference: the COINT default is Tektur, not Alumni.
        return load(bold ? "/assets/coint_cosmetics/fonts/Tektur-SemiBold.ttf"
                : "/assets/coint_cosmetics/fonts/Tektur-Regular.ttf");
    }

    /** Loads a bundled ttf; falls back to ModernUI's default face. */
    public static Typeface load(String path) {
        try (InputStream in = SharedFonts.class.getResourceAsStream(path)) {
            if (in != null) {
                FontFamily family = FontFamily.createFamily(in, false);
                if (family != null) return Typeface.createTypeface(family);
            }
            com.coint.cosmetics.CosmeticMod.LOGGER.warn("[MUI] font missing: {}", path);
        } catch (Throwable t) {
            com.coint.cosmetics.CosmeticMod.LOGGER.warn("[MUI] font {} failed: {}", path, t.toString());
        }
        return Typeface.SANS_SERIF;
    }
}
