package com.coint.ui.client;

import com.coint.ui.client.leaderboard.BoardFonts;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Font list for the title editor: vanilla, the bundled COINT UI / Tektur faces and the system
 * families loaded by ModernUI. Custom faces are registered with ModernUI's in-world font
 * manager exactly like {@link BoardFonts} does for Tektur.
 */
public final class TitleFonts {
    public record Option(String id, String label) {}

    private static final String[][] BUNDLED = {
            {"/assets/coint_ui/fonts/Tektur-Regular.ttf", "Tektur"},
            {"/assets/coint_ui/fonts/Tektur-SemiBold.ttf", "Tektur SemiBold"},
            {"/assets/coint_ui/fonts/Inter-Regular.ttf", "Inter"},
            {"/assets/coint_ui/fonts/Inter-SemiBold.ttf", "Inter SemiBold"},
            {"/assets/coint_ui/fonts/AlumniSans-Medium.ttf", "Alumni Sans"},
            {"/assets/coint_ui/fonts/BarlowCondensed-Regular.ttf", "Barlow Condensed"},
            {"/assets/coint_ui/fonts/PaluiSPDemo-Bold.otf", "Palui SP"},
    };

    private static final String[] MODERNUI_SYSTEM = {
            "Roboto", "Segoe UI", "Arial", "Tahoma", "Verdana", "Calibri"
    };

    private static List<Option> cached;

    private TitleFonts() {}

    public static synchronized List<Option> options() {
        if (cached != null) return cached;
        List<Option> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        add(out, seen, "", "Tektur (по умолчанию)");
        add(out, seen, "minecraft:default", "Minecraft");

        Object manager = modernUiManager();
        Object fontFamilyClass = null;
        if (manager != null) {
            try {
                fontFamilyClass = Class.forName("icyllis.modernui.graphics.text.FontFamily");
            } catch (Throwable ignored) {
                manager = null;
            }
        }

        if (manager != null && fontFamilyClass != null) {
            Class<?> ffClass = (Class<?>) fontFamilyClass;
            for (String[] entry : BUNDLED) {
                registerBundled(out, seen, manager, ffClass, entry[0], entry[1]);
            }
            registerSystem(out, seen, manager, ffClass);
        }
        cached = out;
        return cached;
    }

    public static Style styleFor(String fontId) {
        if (fontId == null || fontId.isBlank()) return BoardFonts.body();
        if ("minecraft:default".equals(fontId)) return Style.EMPTY;
        try {
            ResourceLocation id = ResourceLocation.tryParse(fontId);
            if (id != null) return Style.EMPTY.withFont(id);
        } catch (Throwable ignored) {
            // fall back to default
        }
        return BoardFonts.body();
    }

    public static String labelFor(String fontId) {
        String id = fontId == null ? "" : fontId;
        for (Option o : options()) {
            if (o.id().equals(id)) return o.label();
        }
        return id.isEmpty() ? "Tektur (по умолчанию)" : id;
    }

    private static void add(List<Option> out, Set<String> seen, String id, String label) {
        if (seen.add(id)) out.add(new Option(id, label));
    }

    private static Object modernUiManager() {
        try {
            Class<?> mc = Class.forName("icyllis.modernui.mc.FontResourceManager", false,
                    TitleFonts.class.getClassLoader());
            return mc.getMethod("getInstance").invoke(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void registerBundled(List<Option> out, Set<String> seen, Object manager,
                                        Class<?> ffClass, String path, String label) {
        try (InputStream in = TitleFonts.class.getResourceAsStream(path)) {
            if (in == null) return;
            Object family = createFamily(ffClass, in);
            if (family == null) return;
            String id = register(manager, ffClass, family);
            if (id != null) add(out, seen, id, label);
        } catch (Throwable ignored) {
            // this face is simply not offered
        }
    }

    @SuppressWarnings("unchecked")
    private static void registerSystem(List<Option> out, Set<String> seen, Object manager,
                                       Class<?> ffClass) {
        try {
            Method getMap = ffClass.getMethod("getSystemFontMap");
            Object obj = getMap.invoke(null);
            if (!(obj instanceof Map<?, ?> map)) return;
            for (String name : MODERNUI_SYSTEM) {
                Object family = map.get(name);
                if (family == null) continue;
                try {
                    Method hasGlyph = ffClass.getMethod("hasGlyph", int.class);
                    boolean cyr = (boolean) hasGlyph.invoke(family, (int) '?');
                    if (!cyr) continue;
                    String id = register(manager, ffClass, family);
                    if (id != null) add(out, seen, id, name);
                } catch (Throwable ignored) {
                    // skip this family
                }
            }
        } catch (Throwable ignored) {
            // no ModernUI system fonts
        }
    }

    private static Object createFamily(Class<?> ffClass, InputStream in) {
        try {
            Method m = ffClass.getMethod("createFamily", InputStream.class, boolean.class);
            return m.invoke(null, in, false);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String register(Object manager, Class<?> ffClass, Object family) {
        try {
            Method onFontRegistered = manager.getClass().getMethod("onFontRegistered", ffClass);
            onFontRegistered.invoke(manager, family);
            String name = (String) ffClass.getMethod("getFamilyName").invoke(family);
            if (name == null || name.isBlank()) return null;
            String id = "modernui:" + name.toLowerCase(Locale.ROOT)
                    .replace(' ', '-').replaceAll("[^a-z0-9_.-]", "");
            if (id.equals("modernui:")) return null;
            return id;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
