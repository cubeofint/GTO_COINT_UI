package com.coint.ui.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Client-only preferences (sounds, animations). Stored in {@code config/coint_ui-client.json}
 * so they survive updates and are easy to reset.
 */
public final class ClientPrefs {
    public enum Sound { LEVEL_UP, QUESTS, PREMIUM, NOTICES, CLICKS }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data = new Data();
    private static boolean loaded;

    private static final class Data {
        boolean master = true;
        boolean levelUp = true;
        boolean quests = true;
        boolean premium = true;
        boolean notices = true;
        boolean clicks = true;
        boolean pageAnimation = true;
        boolean hudToasts = true;
        /** Decorative motion: stagger, spotlight, magnetic buttons, hover tick, claim fly-out. */
        boolean motionFx = true;
        /** Slow "lava lamp" blobs inside the panel. */
        boolean ambientFx = true;
        int uiScalePct = 100;     // 40..200, canvas 1920x1080 == 100%
        int opacityPct = 100;     // 20..100
        String font = "coint:alumni"; // see MuiFonts options
        int textSize = 1;         // 0 = small, 1 = medium, 2 = large
        String language = "auto"; // auto | ru_ru | en_us
        String site = "https://cubeofinterest.ru";
        String forum = "https://cubeofinterest.ru/forum";
        String guides = "https://cubeofinterest.ru/forum/gro-guides";
        String discord = "https://discord.gg/n3DJ9rczfX";
        String support = "https://discord.com/channels/1405246836092043294/1485671418233487541";
    }

    private ClientPrefs() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("coint_ui-client.json");
    }

    private static void ensure() {
        if (loaded) return;
        loaded = true;
        try {
            Path path = file();
            if (Files.exists(path)) {
                String json = Files.readString(path, StandardCharsets.UTF_8);
                Data read = GSON.fromJson(json, Data.class);
                if (read != null) data = read;
            }
        } catch (Throwable ignored) {
            // broken file: fall back to defaults
        }
    }

    public static void save() {
        ensure();
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            // nothing we can do; settings simply stay in memory
        }
    }

    /* ------------------------------------------------------------------ sound */

    public static boolean soundMaster() {
        ensure();
        return data.master;
    }

    public static void setSoundMaster(boolean on) {
        ensure();
        data.master = on;
        save();
    }

    public static boolean sound(Sound kind) {
        ensure();
        if (!data.master) return false;
        return soundSetting(kind);
    }

    /** Stored per-category value, ignoring the global mute (for the settings switches). */
    public static boolean soundSetting(Sound kind) {
        ensure();
        return switch (kind) {
            case LEVEL_UP -> data.levelUp;
            case QUESTS -> data.quests;
            case PREMIUM -> data.premium;
            case NOTICES -> data.notices;
            case CLICKS -> data.clicks;
        };
    }

    /** Global sound switch: mirrors the value into every category and saves once. */
    public static void setAllSounds(boolean on) {
        ensure();
        data.master = on;
        data.levelUp = on;
        data.quests = on;
        data.premium = on;
        data.notices = on;
        data.clicks = on;
        save();
    }

    public static void setSound(Sound kind, boolean on) {
        ensure();
        switch (kind) {
            case LEVEL_UP -> data.levelUp = on;
            case QUESTS -> data.quests = on;
            case PREMIUM -> data.premium = on;
            case NOTICES -> data.notices = on;
            case CLICKS -> data.clicks = on;
        }
        save();
    }

    /* -------------------------------------------------------------------- ui */

    public static boolean pageAnimation() {
        ensure();
        return data.pageAnimation;
    }

    public static void setPageAnimation(boolean on) {
        ensure();
        data.pageAnimation = on;
        save();
    }

    public static boolean hudToasts() {
        ensure();
        return data.hudToasts;
    }

    public static void setHudToasts(boolean on) {
        ensure();
        data.hudToasts = on;
        save();
    }

    /** Decorative motion (spring, stagger, spotlight, magnetic hover, claim fly-out). */
    public static boolean motionFx() {
        ensure();
        return data.motionFx;
    }

    public static void setMotionFx(boolean on) {
        ensure();
        data.motionFx = on;
        save();
    }

    /** Slow ambient blobs inside the panel ("живой фон"). */
    public static boolean ambientFx() {
        ensure();
        return data.ambientFx;
    }

    public static void setAmbientFx(boolean on) {
        ensure();
        data.ambientFx = on;
        save();
    }

    /* ------------------------------------------------------------- typography */

    /** Font id ("coint:alumni", "coint:inter", "coint:barlow" or "sys:&lt;family&gt;"). */
    public static String font() {
        ensure();
        return data.font == null || data.font.isBlank() ? "coint:alumni" : data.font;
    }

    public static void setFont(String id) {
        ensure();
        data.font = id == null || id.isBlank() ? "coint:alumni" : id;
        save();
    }

    /** 0 = small, 1 = medium, 2 = large. */
    public static int textSize() {
        ensure();
        return Math.max(0, Math.min(2, data.textSize));
    }

    public static void setTextSize(int size) {
        ensure();
        data.textSize = Math.max(0, Math.min(2, size));
        save();
    }

    /* ------------------------------------------------------------ ui scale */

    public static int uiScalePct() {
        ensure();
        return Math.max(40, Math.min(200, data.uiScalePct));
    }

    public static float uiScale() {
        return uiScalePct() / 100F;
    }

    public static void setUiScalePct(int pct) {
        ensure();
        data.uiScalePct = Math.max(40, Math.min(200, pct));
        save();
    }

    /* ------------------------------------------------------------- opacity */

    public static int menuOpacityPct() {
        ensure();
        return Math.max(20, Math.min(100, data.opacityPct));
    }

    public static float menuOpacity() {
        return menuOpacityPct() / 100F;
    }

    public static void setMenuOpacityPct(int pct) {
        ensure();
        data.opacityPct = Math.max(20, Math.min(100, pct));
        save();
    }

    /* ----------------------------------------------------------------- links */

    /** Configured URL for one of the profile buttons; blank values fall back to defaults. */
    public static String link(String key) {
        ensure();
        return switch (key) {
            case "site" -> fallback(data.site, "https://cubeofinterest.ru");
            case "forum" -> fallback(data.forum, "https://cubeofinterest.ru/forum");
            case "guides" -> fallback(data.guides, "https://cubeofinterest.ru/forum/gro-guides");
            case "discord" -> fallback(data.discord, "https://discord.gg/n3DJ9rczfX");
            case "support" -> fallback(data.support,
                    "https://discord.com/channels/1405246836092043294/1485671418233487541");
            default -> "";
        };
    }

    private static String fallback(String value, String def) {
        return value == null || value.isBlank() ? def : value.trim();
    }

    /* ------------------------------------------------------------ language */

    /** "auto", "ru_ru" or "en_us". */
    public static String language() {
        ensure();
        return data.language == null ? "auto" : data.language;
    }

    public static void cycleLanguage() {
        ensure();
        data.language = switch (language()) {
            case "auto" -> "ru_ru";
            case "ru_ru" -> "en_us";
            default -> "auto";
        };
        save();
    }

    public static void reset() {
        data = new Data();
        save();
    }
}
