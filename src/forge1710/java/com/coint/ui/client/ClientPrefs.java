package com.coint.ui.client;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.radio.RadioCustomStation;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public final class ClientPrefs {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();

    private static final class Settings {

        boolean hud = true;
        boolean toasts = true;
        boolean prices = true;
        boolean radioOverlay = true;
        Map<String, Boolean> interfaceOptions = new HashMap<>();
        Map<String, Integer> cosmeticSpeeds = new HashMap<>();
        int menuScale = 130;
        int menuOpacity = 100;
        String menuLanguage = "auto";
        String menuFont = "Tektur";
        String radio = "lofi";
        int volume = 50;
        List<RadioCustomStation> stations = new ArrayList<>();
    }

    private static Settings settings = new Settings();
    private static int radioRevision;

    private ClientPrefs() {}

    private static Path file() {
        return CointUiMod.configDir()
            .resolve("coint_ui/client_gtnh.json");
    }

    public static void load() {
        try {
            if (Files.isRegularFile(file())) {
                Settings loaded = GSON.fromJson(Files.readString(file()), Settings.class);
                if (loaded != null && loaded.stations != null) {
                    if (loaded.interfaceOptions == null) loaded.interfaceOptions = new HashMap<>();
                    if (loaded.cosmeticSpeeds == null) loaded.cosmeticSpeeds = new HashMap<>();
                    settings = loaded;
                }
            }
        } catch (IOException | RuntimeException e) {
            CointUiMod.LOGGER.warn("Cannot load COINT client preferences", e);
        }
    }

    private static void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(settings));
        } catch (IOException e) {
            CointUiMod.LOGGER.warn("Cannot save COINT client preferences", e);
        }
    }

    public static boolean hud() {
        return settings.hud;
    }

    public static boolean toasts() {
        return settings.toasts;
    }

    public static boolean prices() {
        return settings.prices;
    }

    public static boolean radioOverlay() {
        return settings.radioOverlay;
    }

    public static int volume() {
        return Math.max(0, Math.min(100, settings.volume));
    }

    public static String radio() {
        return settings.radio;
    }

    static int menuScale() {
        return Math.max(85, Math.min(160, settings.menuScale));
    }

    static int menuOpacity() {
        return Math.max(35, Math.min(100, settings.menuOpacity));
    }

    static void menuScale(int scale) {
        settings.menuScale = Math.max(85, Math.min(160, scale));
    }

    static void menuOpacity(int opacity) {
        settings.menuOpacity = Math.max(35, Math.min(100, opacity));
    }

    static void saveInterface() {
        save();
    }

    static String menuLanguage() {
        return settings.menuLanguage == null ? "auto" : settings.menuLanguage;
    }

    static void menuLanguage(String language) {
        settings.menuLanguage = language;
        save();
    }

    static String menuFont() {
        return settings.menuFont == null ? "Tektur" : settings.menuFont;
    }

    static void menuFont(String font) {
        settings.menuFont = font;
        save();
    }

    static boolean option(String key) {
        return switch (key) {
            case "hud" -> settings.hud;
            case "toasts" -> settings.toasts;
            case "prices" -> settings.prices;
            case "radio" -> settings.radioOverlay;
            case "dnd", "hideCosmetics" -> settings.interfaceOptions.getOrDefault(key, false);
            default -> settings.interfaceOptions.getOrDefault(key, true);
        };
    }

    static void resetInterface() {
        Settings fresh = new Settings();
        fresh.stations = settings.stations;
        fresh.radio = settings.radio;
        settings = fresh;
        save();
    }

    public static void toggle(String option) {
        switch (option) {
            case "hud" -> settings.hud = !settings.hud;
            case "toasts" -> settings.toasts = !settings.toasts;
            case "prices" -> settings.prices = !settings.prices;
            case "radio" -> settings.radioOverlay = !settings.radioOverlay;
            default -> settings.interfaceOptions.put(option, !option(option));
        }
        save();
    }

    public static void volume(int value) {
        previewVolume(value);
        save();
    }

    static void previewVolume(int value) {
        settings.volume = Math.max(0, Math.min(100, value));
    }

    static int cosmeticSpeed(String id) {
        return Math.max(25, Math.min(200, settings.cosmeticSpeeds.getOrDefault(id, 100)));
    }

    static void cosmeticSpeed(String id, int value) {
        settings.cosmeticSpeeds.put(id, Math.max(25, Math.min(200, value)));
        save();
    }

    public static void radio(String id) {
        settings.radio = id;
        save();
    }

    public static int radioCustomRevision() {
        return radioRevision;
    }

    public static List<RadioCustomStation> radioCustomStations() {
        return List.copyOf(settings.stations);
    }

    public static boolean addStation(String name, String address) {
        if (settings.stations.size() >= 32 || name.isBlank() || name.length() > 48 || address.length() > 240)
            return false;
        try {
            URI uri = URI.create(address);
            if (uri.getHost() == null || uri.getRawUserInfo() != null
                || !("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))) return false;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
        RadioCustomStation station = new RadioCustomStation();
        station.id = "custom_" + UUID.randomUUID()
            .toString()
            .substring(0, 8);
        station.name = name;
        station.url = address;
        settings.stations.add(station);
        radioRevision++;
        save();
        return true;
    }
}
