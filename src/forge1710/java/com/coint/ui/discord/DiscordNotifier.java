package com.coint.ui.discord;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Minimal Discord webhook client.
 *
 * <p>
 * Never logs or echoes the webhook URL: callers pass the secret, this class only reports
 * status codes. A 429 is retried after {@code retry_after}; a 5xx is retried once.
 * </p>
 */
public final class DiscordNotifier {

    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build();

    private static final String USER_AGENT = "COINT (https://github.com/Admiralovv, 1.0)";

    private DiscordNotifier() {}

    /** Outcome of one delivery attempt. {@code detail} never contains the URL. */
    public record Result(boolean ok, int status, String detail) {}

    public static Result test(String url, String id) {
        JsonObject payload = new JsonObject();
        payload.addProperty("username", "COINT");
        payload.addProperty("content", "✅ вебхук `" + id + "` подключён");

        JsonObject embed = new JsonObject();
        embed.addProperty("title", "COINT webhook test");
        embed.addProperty("description", "Канал получает логи. Это тестовое сообщение, ничего делать не нужно.");
        embed.addProperty("color", 5763719);
        embed.addProperty(
            "timestamp",
            Instant.now()
                .toString());

        JsonArray embeds = new JsonArray();
        embeds.add(embed);
        payload.add("embeds", embeds);

        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray());
        payload.add("allowed_mentions", mentions);

        return send(url, payload);
    }

    public static Result send(String url, JsonObject payload) {
        if (url == null || url.isBlank()) {
            return new Result(false, 0, "url не задан");
        }

        String body = payload.toString();
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", USER_AGENT)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();

                HttpResponse<String> response = CLIENT
                    .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int status = response.statusCode();

                if (status >= 200 && status < 300) {
                    return new Result(true, status, "ok");
                }
                if (status == 429 && attempt < 2) {
                    sleepSeconds(retryAfter(response.body()));
                    continue;
                }
                if (status >= 500 && attempt < 2) {
                    sleepMilliseconds(500);
                    continue;
                }
                return new Result(false, status, describe(status));
            } catch (InterruptedException e) {
                Thread.currentThread()
                    .interrupt();
                return new Result(false, 0, "прервано");
            } catch (Exception e) {
                if (attempt < 2) {
                    sleepMilliseconds(500);
                    continue;
                }
                return new Result(
                    false,
                    0,
                    e.getClass()
                        .getSimpleName());
            }
        }
        return new Result(false, 0, "не доставлено");
    }

    /** Reads the webhook name and channel id. Returns {@code null} when Discord does not answer. */
    public static WebhookStore.Meta info(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(6))
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();
            HttpResponse<String> response = CLIENT
                .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return null;
            }
            JsonElement parsed = new JsonParser().parse(response.body());
            if (!parsed.isJsonObject()) {
                return null;
            }
            JsonObject json = parsed.getAsJsonObject();
            String name = json.has("name") && !json.get("name")
                .isJsonNull() ? json.get("name")
                    .getAsString() : null;
            String channelId = json.has("channel_id") && !json.get("channel_id")
                .isJsonNull() ? json.get("channel_id")
                    .getAsString() : null;
            return new WebhookStore.Meta(name, channelId);
        } catch (Exception e) {
            return null;
        }
    }

    private static double retryAfter(String body) {
        try {
            JsonElement parsed = new JsonParser().parse(body);
            if (parsed.isJsonObject() && parsed.getAsJsonObject()
                .has("retry_after")) {
                return Math.min(
                    5.0,
                    parsed.getAsJsonObject()
                        .get("retry_after")
                        .getAsDouble());
            }
        } catch (Exception ignored) {}
        return 1.0;
    }

    private static String describe(int status) {
        return switch (status) {
            case 400 -> "400 неверный запрос";
            case 401 -> "401 токен недействителен";
            case 403 -> "403 нет доступа";
            case 404 -> "404 вебхук не найден (удалён?)";
            case 429 -> "429 слишком много запросов";
            default -> status + " ошибка Discord";
        };
    }

    private static void sleepSeconds(double seconds) {
        sleepMilliseconds((long) (seconds * 1000));
    }

    private static void sleepMilliseconds(long millis) {
        try {
            Thread.sleep(Math.max(0, Math.min(5000, millis)));
        } catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
        }
    }
}
