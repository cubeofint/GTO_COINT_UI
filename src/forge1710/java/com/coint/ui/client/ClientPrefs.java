package com.coint.ui.client;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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
                if (loaded != null && loaded.stations != null) settings = loaded;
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

    public static void toggle(String option) {
        switch (option) {
            case "hud" -> settings.hud = !settings.hud;
            case "toasts" -> settings.toasts = !settings.toasts;
            case "prices" -> settings.prices = !settings.prices;
            case "radio" -> settings.radioOverlay = !settings.radioOverlay;
            default -> {
                return;
            }
        }
        save();
    }

    public static void volume(int value) {
        settings.volume = Math.max(0, Math.min(100, value));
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
