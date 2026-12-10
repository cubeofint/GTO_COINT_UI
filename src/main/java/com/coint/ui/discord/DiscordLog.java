package com.coint.ui.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fire-and-forget audit events to the configured Discord webhooks.
 *
 * <p>All network work runs on one daemon thread, so a slow Discord response can never stall the
 * server tick. URLs are secrets and are never printed here.</p>
 */
public final class DiscordLog {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "COINT-Discord-Log");
        thread.setDaemon(true);
        return thread;
    });

    private static final int GOLD = 0xFFD166;
    private static final int GREEN = 0x2FE18A;
    private static final int CYAN = 0x62D7FF;
    private static final int ORANGE = 0xFFB347;
    private static final int VIOLET = 0xBB63FF;

    private DiscordLog() {}

    public static void economy(String title, String description) {
        send("economy", title, description, GOLD);
    }

    public static void trade(String title, String description) {
        trade(title, description, 0, java.util.List.of());
    }

    public static void trade(String title, String description, int riskScore,
                             java.util.List<String> reasons) {
        trade(title, description, riskScore, reasons, 0);
    }

    public static void trade(String title, String description, int riskScore,
                             java.util.List<String> reasons, int unpriced) {
        String body = description == null ? "" : description;
        int color = GREEN;
        if (riskScore > 0 && reasons != null && !reasons.isEmpty()) {
            StringBuilder extra = new StringBuilder();
            extra.append("\n\n**")
                    .append(riskScore >= 40 ? "⚠ " : "")
                    .append("Риск: ").append(riskScore).append("/100**\n");
            for (String reason : reasons) {
                extra.append("• ").append(reason).append('\n');
            }
            if (unpriced > 0) {
                extra.append("• без цены: ").append(unpriced).append(" поз. — оценка неполная\n");
            }
            body += extra;
            color = riskScore >= 70 ? 0xFFFF5C5C : riskScore >= 40 ? 0xFFFFB347 : 0xFF8FA4C8;
        } else {
            body += "\n\nРиск: **0/100**";
            if (unpriced > 0) {
                body += " · без цены: " + unpriced + " поз. (оценка неполная)";
            } else {
                body += " · сигналов нет";
            }
        }
        send("trade", title, body, color);
    }

    public static void quests(String title, String description) {
        send("quests", title, description, CYAN);
    }

    public static void admin(String title, String description) {
        send("admin", title, description, ORANGE);
    }

    public static void cosmetic(String title, String description) {
        send("cosmetic", title, description, VIOLET);
    }

    /** Queues one embed; silently does nothing when that webhook is not configured. */
    public static void send(String hookId, String title, String description, int color) {
        WebhookStore.Hook hook = WebhookStore.get(hookId);
        if (hook == null || !hook.configured()) return;
        deliver(hook, title, description, color);
    }

    /** Risk alerts go to the existing trade channel; no extra log channel is created. */
    public static void risk(String title, String description) {
        send("trade", title, description, 0xFFFF5C5C);
    }

    private static void deliver(WebhookStore.Hook hook, String title, String description,
                                int color) {
        JsonObject payload = new JsonObject();
        payload.addProperty("username", "COINT Logs");

        JsonObject embed = new JsonObject();
        embed.addProperty("title", title == null ? "COINT" : title);
        embed.addProperty("description", description == null ? "" : description);
        embed.addProperty("color", color);
        embed.addProperty("timestamp", Instant.now().toString());

        JsonArray embeds = new JsonArray();
        embeds.add(embed);
        payload.add("embeds", embeds);

        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray());
        payload.add("allowed_mentions", mentions);

        String url = hook.url();
        EXECUTOR.execute(() -> DiscordNotifier.send(url, payload));
    }
}
