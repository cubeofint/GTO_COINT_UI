package com.coint.ui.client.radio;

import com.coint.ui.client.ClientPrefs;

import java.awt.Font;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * AWT faces for the radio textures (Java2D baking), following the font picked in COINT settings.
 *
 * <p>The widget and the panel are not drawn through ModernUI, so they cannot use
 * {@code MuiFonts.body()}; this mirrors the same family list and width factor so the radio looks
 * like the rest of the interface.</p>
 */
public final class RadioFonts {
    private static final Map<String, Font> FILE_CACHE = new HashMap<>();
    private static String cachedId;
    private static Font cachedRegular;
    private static Font cachedBold;
    private static float cachedFactor = 1F;

    private RadioFonts() {
    }

    /** Body face at the requested pixel size, already width-corrected for wide families. */
    public static Font regular(float px) {
        sync();
        return cachedRegular.deriveFont(px * cachedFactor);
    }

    /** Heading face at the requested pixel size, already width-corrected for wide families. */
    public static Font bold(float px) {
        sync();
        return cachedBold.deriveFont(px * cachedFactor);
    }

    /** Raw family (no width correction), for callers that derive their own sizes. */
    static Font family(boolean bold) {
        sync();
        return bold ? cachedBold : cachedRegular;
    }

    static float factor() {
        sync();
        return cachedFactor;
    }

    /** Changes whenever the user picks another font, so texture caches can be invalidated. */
    public static String signature() {
        sync();
        return cachedId;
    }

    private static void sync() {
        String fontId = ClientPrefs.font();
        if (fontId == null) fontId = "coint:alumni";
        String sig = fontId + ":" + ClientPrefs.textSize();
        if (sig.equals(cachedId) && cachedRegular != null) return;

        cachedId = sig;
        cachedFactor = factorOf(fontId) * sizeFactor();
        cachedRegular = resolve(fontId, false);
        cachedBold = resolve(fontId, true);
    }

    private static float sizeFactor() {
        return switch (ClientPrefs.textSize()) {
            case 0 -> 0.90F;
            case 2 -> 1.10F;
            default -> 1F;
        };
    }

    private static float factorOf(String id) {
        if ("coint:tektur".equals(id)) return 0.86F;
        if ("coint:inter".equals(id)) return 0.92F;
        if (id.startsWith("sys:")) return 0.92F;
        return 1F;   // Alumni Sans, Barlow Condensed
    }

    private static Font resolve(String id, boolean bold) {
        if ("coint:inter".equals(id)) {
            return load(bold ? "/assets/coint_ui/fonts/Inter-SemiBold.ttf"
                    : "/assets/coint_ui/fonts/Inter-Regular.ttf");
        }
        if ("coint:barlow".equals(id)) {
            return load("/assets/coint_ui/fonts/BarlowCondensed-Regular.ttf");
        }
        if ("coint:tektur".equals(id)) {
            return load(bold ? "/assets/coint_ui/fonts/Tektur-SemiBold.ttf"
                    : "/assets/coint_ui/fonts/Tektur-Regular.ttf");
        }
        if (id.startsWith("sys:")) {
            String name = id.substring(4);
            Font system = new Font(name, bold ? Font.BOLD : Font.PLAIN, 16);
            if (system.canDisplay('А')) return system;
        }
        return load(bold ? "/assets/coint_ui/fonts/AlumniSans-SemiBold.ttf"
                : "/assets/coint_ui/fonts/AlumniSans-Medium.ttf");
    }

    private static Font load(String path) {
        Font cached = FILE_CACHE.get(path);
        if (cached != null) return cached;
        try (InputStream in = RadioFonts.class.getResourceAsStream(path)) {
            if (in != null) {
                Font font = Font.createFont(Font.TRUETYPE_FONT, in);
                FILE_CACHE.put(path, font);
                return font;
            }
        } catch (Throwable ignored) {
        }
        Font fallback = new Font("SansSerif", Font.PLAIN, 16);
        FILE_CACHE.put(path, fallback);
        return fallback;
    }
}
