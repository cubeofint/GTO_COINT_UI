package com.coint.ui.client.mui;

import com.coint.ui.client.ClientPrefs;
import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.text.Typeface;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Central font registry for the dashboard.
 *
 * <p>Three families ship inside the jar (Alumni Sans, Inter, Barlow Condensed); on top of that the
 * Windows/OS families that ModernUI can load are offered when they cover Cyrillic. The selected id
 * lives in {@link ClientPrefs}, so switching the font only needs a menu rebuild.</p>
 */
public final class MuiFonts {
    public static final String ALUMNI = "coint:alumni";
    public static final String INTER = "coint:inter";
    public static final String BARLOW = "coint:barlow";
    public static final String TEKTUR = "coint:tektur";

    /** System families we are willing to show, in order of preference. */
    private static final String[] SYSTEM_CANDIDATES = {
            "Roboto", "Segoe UI", "Arial", "Tahoma", "Verdana", "Calibri"
    };

    public record Option(String id, String label) {}

    private static final Map<String, Typeface> CACHE = new HashMap<>();
    /** Parsed TTF/OTF files by resource path: font parsing is expensive, so do it once. */
    private static final Map<String, Typeface> FILE_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static List<Option> options;

    private MuiFonts() {}

    /** Fonts offered in the settings dropdown (built once per session). */
    public static List<Option> options() {
        if (options == null) {
            List<Option> list = new ArrayList<>();
            list.add(new Option(ALUMNI, "Alumni Sans"));
            list.add(new Option(INTER, "Inter"));
            list.add(new Option(BARLOW, "Barlow Condensed"));
            list.add(new Option(TEKTUR, "Tektur"));
            try {
                Map<String, FontFamily> system = FontFamily.getSystemFontMap();
                for (String name : SYSTEM_CANDIDATES) {
                    if (list.size() >= 6) break;
                    FontFamily family = system.get(name);
                    // Only families with Cyrillic glyphs; otherwise RU labels turn into tofu.
                    if (family != null && family.hasGlyph('А')) {
                        list.add(new Option("sys:" + name, name));
                    }
                }
            } catch (Throwable ignored) {
                // headless / no AWT fonts: the bundled three are still enough
            }
            options = list;
            com.coint.ui.CointUiMod.LOGGER.info("[MUI] font options: {}", list);
        }
        return options;
    }

    public static String current() {
        String id = ClientPrefs.font();
        for (Option option : options()) {
            if (option.id().equals(id)) return id;
        }
        return ALUMNI;
    }

    public static String currentLabel() {
        String id = current();
        for (Option option : options()) {
            if (option.id().equals(id)) return option.label();
        }
        return "Alumni Sans";
    }

    public static void select(String id) {
        ClientPrefs.setFont(id);
    }

    /** Body face for regular text. */
    public static Typeface body() {
        return face(false);
    }

    /** Heavier body face for headings and numbers. */
    public static Typeface bodyBold() {
        return face(true);
    }

    /** Extra multiplier so a wider family does not overflow the fixed design boxes. */
    public static float familyFactor() {
        String id = current();
        // Alumni has a taller/denser caps height than the display faces; 1.0 looked oversized.
        if (ALUMNI.equals(id)) return 0.88F;
        if (BARLOW.equals(id)) return 0.94F;
        // Tektur is a wide tech display face: ~1.5x the width of Alumni at the same px, so the
        // whole menu steps down instead of wrapping every label into two lines.
        if (TEKTUR.equals(id)) return 0.86F;
        return 0.92F;   // Inter and most system sans are noticeably wider than Alumni
    }

    public static float sizeFactor() {
        return switch (ClientPrefs.textSize()) {
            case 0 -> 0.90F;
            case 2 -> 1.10F;
            default -> 1F;
        };
    }

    /** Multiplier applied to every text size in the menu. */
    public static float textScale() {
        return sizeFactor() * familyFactor();
    }

    private static Typeface face(boolean bold) {
        return face(current(), bold);
    }

    /** Face of any option id, used to preview the list in its own typeface. */
    public static Typeface preview(String id) {
        return face(id, false);
    }

    private static Typeface face(String id, boolean bold) {
        String key = id + (bold ? ":bold" : ":regular");
        Typeface cached = CACHE.get(key);
        if (cached != null) return cached;
        Typeface face = resolve(id, bold);
        CACHE.put(key, face);
        return face;
    }

    private static Typeface resolve(String id, boolean bold) {
        if (INTER.equals(id)) {
            return load(bold ? "/assets/coint_ui/fonts/Inter-SemiBold.ttf"
                    : "/assets/coint_ui/fonts/Inter-Regular.ttf");
        }
        if (BARLOW.equals(id)) {
            return load("/assets/coint_ui/fonts/BarlowCondensed-Regular.ttf");
        }
        if (TEKTUR.equals(id)) {
            return load(bold ? "/assets/coint_ui/fonts/Tektur-SemiBold.ttf"
                    : "/assets/coint_ui/fonts/Tektur-Regular.ttf");
        }
        if (id != null && id.startsWith("sys:")) {
            try {
                Typeface system = Typeface.getSystemFont(id.substring(4));
                if (system != null) return system;
            } catch (Throwable ignored) {
                // fall through to the bundled family
            }
            return load(bold ? "/assets/coint_ui/fonts/AlumniSans-SemiBold.ttf"
                    : "/assets/coint_ui/fonts/AlumniSans-Medium.ttf");
        }
        return load(bold ? "/assets/coint_ui/fonts/AlumniSans-SemiBold.ttf"
                : "/assets/coint_ui/fonts/AlumniSans-Medium.ttf");
    }

    /** Loads a bundled ttf; falls back to ModernUI's default face. */
    public static Typeface load(String path) {
        Typeface cached = FILE_CACHE.get("ui:" + path);
        if (cached != null) return cached;
        Typeface face = loadUncached(path, true);
        FILE_CACHE.put("ui:" + path, face);
        return face;
    }

    private static Typeface loadUncached(String path, boolean requireCyrillic) {
        try (InputStream in = MuiFonts.class.getResourceAsStream(path)) {
            if (in != null) {
                FontFamily family = FontFamily.createFamily(in, false);
                if (family != null && (!requireCyrillic || family.hasGlyph('А'))) {
                    return Typeface.createTypeface(family);
                }
            }
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] font {} unavailable: {}", path, t.toString());
        }
        return Typeface.SANS_SERIF;
    }

    /**
     * Same as {@link #load} but without the Cyrillic check - used for display faces that only
     * ever render Latin text (Palui, light wordmark weights).
     */
    public static Typeface loadRaw(String path) {
        Typeface cached = FILE_CACHE.get("raw:" + path);
        if (cached != null) return cached;
        Typeface face = loadUncached(path, false);
        FILE_CACHE.put("raw:" + path, face);
        return face;
    }
}
