package com.coint.ui.discord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.coint.ui.CointUiMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Server-only storage for Discord webhooks.
 *
 * <p>
 * The file lives in {@code <server>/config/coint/discord.json} and is never read on the
 * client, never sent over the network and never written to a jar. The jar only knows the empty
 * skeleton that is created on the first server start.
 * </p>
 */
public final class WebhookStore {

    public static final List<String> KNOWN_IDS = List.of("economy", "trade", "cosmetic", "quests", "admin");

    private static final Pattern URL_PATTERN = Pattern.compile(
        "^https://(?:canary\\.|ptb\\.)?discord(?:app)?\\.com/api/webhooks/(\\d{5,25})/([A-Za-z0-9_\\-]{20,})$");

    private static final Pattern ID_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]{1,31}$");

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();

    private static final Object LOCK = new Object();

    private static JsonObject root;

    private static Path file;

    private WebhookStore() {}

    /** A configured hook. {@code url} is the only secret in this object; never print it. */
    public record Hook(String url, String id, String tail, String name, String channelId) {

        public boolean configured() {
            return url != null && !url.isBlank();
        }

        public String masked() {
            return "…/" + id + "/…" + tail;
        }

        public String label() {
            return name == null || name.isBlank() ? "без имени" : name;
        }
    }

    /** Result of a metadata lookup; {@code null} fields mean "Discord did not answer". */
    public record Meta(String name, String channelId) {}

    public static Path path() {
        if (file == null) {
            file = CointUiMod.configDir()
                .resolve("coint")
                .resolve("discord.json");
        }
        return file;
    }

    public static void ensureLoaded() {
        synchronized (LOCK) {
            if (root != null) {
                return;
            }
            Path p = path();
            try {
                if (Files.notExists(p)) {
                    root = skeleton();
                    write();
                    return;
                }
                String json = Files.readString(p, StandardCharsets.UTF_8);
                JsonElement parsed = new JsonParser().parse(json);
                root = parsed.isJsonObject() ? parsed.getAsJsonObject() : skeleton();
            } catch (Exception ignored) {
                root = skeleton();
            }
            if (!root.has("webhooks") || !root.get("webhooks")
                .isJsonObject()) {
                root.add("webhooks", new JsonObject());
            }
            if (!root.has("pingUserIds") || !root.get("pingUserIds")
                .isJsonArray()) {
                root.add("pingUserIds", new JsonArray());
            }
        }
    }

    public static List<String> pingUserIds() {
        ensureLoaded();
        synchronized (LOCK) {
            List<String> ids = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("pingUserIds")) {
                String value = element.getAsString();
                if (!value.isBlank()) {
                    ids.add(value);
                }
            }
            return ids;
        }
    }

    public static Hook get(String rawId) {
        ensureLoaded();
        synchronized (LOCK) {
            JsonObject hooks = root.getAsJsonObject("webhooks");
            if (!hooks.has(rawId) || !hooks.get(rawId)
                .isJsonObject()) {
                return new Hook("", "", "", "", "");
            }
            return hook(rawId, hooks.getAsJsonObject(rawId));
        }
    }

    public static List<String> configuredIds() {
        ensureLoaded();
        synchronized (LOCK) {
            Set<String> ids = new LinkedHashSet<>();
            JsonObject hooks = root.getAsJsonObject("webhooks");
            for (var entry : hooks.entrySet()) {
                String key = entry.getKey();
                if (hooks.get(key)
                    .isJsonObject()) {
                    ids.add(key);
                }
            }
            return new ArrayList<>(ids);
        }
    }

    public static Hook set(String rawId, String rawUrl) {
        String id = normalizeId(rawId);
        String url = rawUrl == null ? "" : rawUrl.trim();
        Matcher matcher = URL_PATTERN.matcher(url);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("это не похоже на ссылку вебхука Discord");
        }

        String hookId = matcher.group(1);
        String tail = tail(matcher.group(2));

        ensureLoaded();
        synchronized (LOCK) {
            JsonObject hook = new JsonObject();
            hook.addProperty("url", url);
            hook.addProperty("id", hookId);
            hook.addProperty("tail", tail);
            hook.addProperty("name", "");
            hook.addProperty("channelId", "");
            root.getAsJsonObject("webhooks")
                .add(id, hook);
            write();
        }
        return get(id);
    }

    public static Hook updateMeta(String rawId, Meta meta) {
        String id = normalizeId(rawId);
        ensureLoaded();
        synchronized (LOCK) {
            JsonObject hooks = root.getAsJsonObject("webhooks");
            if (!hooks.has(id) || !hooks.get(id)
                .isJsonObject()) {
                return new Hook("", "", "", "", "");
            }
            JsonObject hook = hooks.getAsJsonObject(id);
            if (meta != null) {
                if (meta.name() != null) {
                    hook.addProperty("name", meta.name());
                }
                if (meta.channelId() != null) {
                    hook.addProperty("channelId", meta.channelId());
                }
            }
            write();
            return hook(id, hook);
        }
    }

    public static boolean remove(String rawId) {
        String id = normalizeId(rawId);
        ensureLoaded();
        synchronized (LOCK) {
            JsonObject hooks = root.getAsJsonObject("webhooks");
            if (!hooks.has(id)) {
                return false;
            }
            hooks.remove(id);
            write();
            return true;
        }
    }

    /** Turns a token into a short, non-reversible-looking tail used for visual matching. */
    public static String tail(String token) {
        if (token == null || token.isBlank()) {
            return "";
        }
        return token.length() <= 6 ? token : token.substring(token.length() - 6);
    }

    /** Masks any webhook URL: {@code https://.../webhooks/123/abcdef → …/123/…abcdef}. */
    public static String maskUrl(String url) {
        if (url == null || url.isBlank()) {
            return "…";
        }
        Matcher matcher = URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            return "…";
        }
        return "…/" + matcher.group(1) + "/…" + tail(matcher.group(2));
    }

    public static String normalizeId(String rawId) {
        String id = rawId == null ? ""
            : rawId.trim()
                .toLowerCase(Locale.ROOT);
        if (!ID_PATTERN.matcher(id)
            .matches()) {
            throw new IllegalArgumentException("id должен быть из букв, цифр, _ и - (2-32 символа)");
        }
        return id;
    }

    private static Hook hook(String id, JsonObject node) {
        return new Hook(
            string(node, "url"),
            string(node, "id"),
            string(node, "tail"),
            string(node, "name"),
            string(node, "channelId"));
    }

    private static String string(JsonObject node, String key) {
        return node.has(key) && !node.get(key)
            .isJsonNull() ? node.get(key)
                .getAsString() : "";
    }

    private static JsonObject skeleton() {
        JsonObject root = new JsonObject();
        JsonObject hooks = new JsonObject();
        for (String id : KNOWN_IDS) {
            JsonObject hook = new JsonObject();
            hook.addProperty("url", "");
            hook.addProperty("id", "");
            hook.addProperty("tail", "");
            hook.addProperty("name", "");
            hook.addProperty("channelId", "");
            hooks.add(id, hook);
        }
        root.add("webhooks", hooks);
        root.add("pingUserIds", new JsonArray());
        root.addProperty("pingCooldownSeconds", 60);
        return root;
    }

    private static void write() {
        Path p = path();
        try {
            Files.createDirectories(p.getParent());
            Path tmp = p.resolveSibling("discord.json.tmp");
            Files.writeString(tmp, GSON.toJson(root), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, p, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.setPosixFilePermissions(p, PosixFilePermissions.fromString("rw-------"));
            } catch (UnsupportedOperationException | IOException ignored) {
                // Windows: permissions are inherited from the server directory.
            }
        } catch (IOException e) {
            throw new IllegalStateException(
                "не удалось записать discord.json: " + e.getClass()
                    .getSimpleName());
        }
    }
}
