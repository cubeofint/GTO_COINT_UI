package com.coint.ui.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.IllegalFormatException;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.resources.I18n;

final class CointMenuText {

    private static final Map<String, Map<String, String>> LOCALES = new HashMap<>();

    private CointMenuText() {}

    static String translate(String key, Object... args) {
        String locale = switch (ClientPrefs.menuLanguage()) {
            case "ru" -> "ru_RU";
            case "en" -> "en_US";
            default -> "";
        };
        if (locale.isEmpty()) return I18n.format(key, args);
        String value = LOCALES.computeIfAbsent(locale, CointMenuText::read)
            .get(key);
        if (value == null) return I18n.format(key, args);
        try {
            return args.length == 0 ? value : String.format(Locale.ROOT, value, args);
        } catch (IllegalFormatException ignored) {
            return value;
        }
    }

    private static Map<String, String> read(String locale) {
        Map<String, String> translations = new HashMap<>();
        for (String domain : new String[] { "coint_ui", "coint_economy", "coint_cosmetics" }) {
            String path = "/assets/" + domain + "/lang/" + locale + ".lang";
            try (InputStream input = CointMenuText.class.getResourceAsStream(path)) {
                if (input == null) continue;
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        int separator = line.indexOf('=');
                        if (separator > 0 && !line.startsWith("#")) {
                            translations.put(line.substring(0, separator), line.substring(separator + 1));
                        }
                    }
                }
            } catch (IOException ignored) {}
        }
        return translations;
    }
}
