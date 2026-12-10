package com.coint.ui.reputation;

import com.coint.ui.CointUiMod;
import com.coint.ui.network.BpNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Trade reputation: players rate a completed trade with a clickable chat button.
 *
 * <p>Counters are world-scoped ({@code world/data/coint_reputation.dat}). A rating token is issued
 * per trade direction, valid for 30 minutes and single-use; the same pair cannot be rated more
 * than once every six hours, which keeps "you rate me, I rate you" loops down.</p>
 */
public final class Reputation extends SavedData {
    private static final String ID = "coint_reputation";
    private static final int VERSION = 1;

    private static final long TOKEN_TTL_MS = 30L * 60_000L;
    private static final long PAIR_COOLDOWN_MS = 6L * 60L * 60_000L;

    /** One issued "rate this trade" token. */
    private record Pending(UUID rater, UUID target, String raterName, String targetName,
                           long expires) {}

    /** One row of the public leaderboard. */
    public record Row(UUID id, String name, int up, int down) {
        public int score() {
            return up - down;
        }
    }

    private final Map<UUID, int[]> scores = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<String, Pending> pending = new HashMap<>();
    private final Map<String, Long> lastIssued = new HashMap<>();

    public static Reputation get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(Reputation::load, Reputation::new, ID);
    }

    public static Reputation load(CompoundTag tag) {
        Reputation data = new Reputation();
        CompoundTag scored = tag.getCompound("scores");
        for (String key : scored.getAllKeys()) {
            try {
                CompoundTag row = scored.getCompound(key);
                data.scores.put(UUID.fromString(key),
                        new int[]{row.getInt("up"), row.getInt("down")});
            } catch (Throwable ignored) { }
        }
        CompoundTag named = tag.getCompound("names");
        for (String key : named.getAllKeys()) {
            try {
                data.names.put(UUID.fromString(key), named.getString(key));
            } catch (Throwable ignored) { }
        }
        ListTag tokens = tag.getList("pending", Tag.TAG_COMPOUND);
        for (int i = 0; i < tokens.size(); i++) {
            CompoundTag row = tokens.getCompound(i);
            try {
                data.pending.put(row.getString("token"), new Pending(
                        UUID.fromString(row.getString("rater")),
                        UUID.fromString(row.getString("target")),
                        row.getString("raterName"), row.getString("targetName"),
                        row.getLong("expires")));
            } catch (Throwable ignored) { }
        }
        ListTag issued = tag.getList("issued", Tag.TAG_COMPOUND);
        for (int i = 0; i < issued.size(); i++) {
            CompoundTag row = issued.getCompound(i);
            data.lastIssued.put(row.getString("pair"), row.getLong("time"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("dataVersion", VERSION);

        CompoundTag scored = new CompoundTag();
        for (Map.Entry<UUID, int[]> entry : scores.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putInt("up", entry.getValue()[0]);
            row.putInt("down", entry.getValue()[1]);
            scored.put(entry.getKey().toString(), row);
        }
        tag.put("scores", scored);

        CompoundTag named = new CompoundTag();
        for (Map.Entry<UUID, String> entry : names.entrySet()) {
            named.putString(entry.getKey().toString(),
                    entry.getValue() == null ? "" : entry.getValue());
        }
        tag.put("names", named);

        ListTag tokens = new ListTag();
        for (Map.Entry<String, Pending> entry : pending.entrySet()) {
            Pending p = entry.getValue();
            CompoundTag row = new CompoundTag();
            row.putString("token", entry.getKey());
            row.putString("rater", p.rater().toString());
            row.putString("target", p.target().toString());
            row.putString("raterName", p.raterName());
            row.putString("targetName", p.targetName());
            row.putLong("expires", p.expires());
            tokens.add(row);
        }
        tag.put("pending", tokens);

        ListTag issued = new ListTag();
        for (Map.Entry<String, Long> entry : lastIssued.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putString("pair", entry.getKey());
            row.putLong("time", entry.getValue());
            issued.add(row);
        }
        tag.put("issued", issued);
        return tag;
    }

    /* -------------------------------------------------------------------- reads */

    public int[] scores(UUID player) {
        int[] value = player == null ? null : scores.get(player);
        return value == null ? new int[]{0, 0} : new int[]{value[0], value[1]};
    }

    public String name(UUID player) {
        String value = player == null ? null : names.get(player);
        return value == null || value.isBlank() ? "?" : value;
    }

    public List<Row> top(int limit) {
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<UUID, int[]> entry : scores.entrySet()) {
            int[] value = entry.getValue();
            if (value[0] + value[1] <= 0) continue;
            rows.add(new Row(entry.getKey(), name(entry.getKey()), value[0], value[1]));
        }
        rows.sort(Comparator.comparingInt(Row::score).reversed()
                .thenComparing(Row::name));
        return rows.size() > limit ? new ArrayList<>(rows.subList(0, limit)) : rows;
    }

    /* ------------------------------------------------------------------ issuing */

    /** Sends one clickable rating card per direction after a successful trade. */
    public static void onTradeComplete(ServerPlayer a, ServerPlayer b) {
        try {
            if (a == null || b == null || a.getServer() == null) return;
            Reputation data = get(a.getServer());
            long now = System.currentTimeMillis();
            data.prune(now);
            data.issue(a, b, now);
            data.issue(b, a, now);
            data.setDirty();
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Rep] cannot issue rating tokens: {}", throwable.toString());
        }
    }

    private void issue(ServerPlayer rater, ServerPlayer target, long now) {
        String pair = rater.getUUID() + ">" + target.getUUID();
        Long last = lastIssued.get(pair);
        if (last != null && now - last < PAIR_COOLDOWN_MS) return;
        for (Pending p : pending.values()) {
            if (p.rater().equals(rater.getUUID()) && p.target().equals(target.getUUID())
                    && p.expires() > now) {
                return;
            }
        }
        String token = "t" + Long.toString(
                ThreadLocalRandom.current().nextLong() & Long.MAX_VALUE, 36);
        pending.put(token, new Pending(rater.getUUID(), target.getUUID(),
                rater.getScoreboardName(), target.getScoreboardName(),
                now + TOKEN_TTL_MS));
        lastIssued.put(pair, now);
        names.put(rater.getUUID(), rater.getScoreboardName());
        names.put(target.getUUID(), target.getScoreboardName());

        Component message = Component.literal("✦ Обмен с ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(target.getScoreboardName())
                        .withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" завершён. Оцените сделку: ")
                        .withStyle(ChatFormatting.GRAY))
                .append(button(" ХОРОШО ", token, true))
                .append(Component.literal("  "))
                .append(button(" ПЛОХО ", token, false));
        rater.sendSystemMessage(message);
        BpNetwork.notify(rater, "Сделка с " + target.getScoreboardName()
                + " завершена. Оцените её кнопками в чате.", BpNetwork.NOTIFY_TRADE);
    }

    private static Component button(String label, String token, boolean positive) {
        ChatFormatting color = positive ? ChatFormatting.GREEN : ChatFormatting.RED;
        String command = "/trade rate " + token + (positive ? " up" : " down");
        String hint = positive
                ? "Положительная оценка сделки"
                : "Отрицательная оценка сделки";
        return Component.literal(label).withStyle(style -> style
                .withColor(color)
                .withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.literal(hint))));
    }

    /* ------------------------------------------------------------------ rating */

    /** @return 0 ok, 1 unknown token, 2 token belongs to another player, 3 expired */
    public static int rate(ServerPlayer player, String token, boolean positive) {
        if (player == null || player.getServer() == null || token == null) return 1;
        Reputation data = get(player.getServer());
        long now = System.currentTimeMillis();
        data.prune(now);
        Pending p = data.pending.get(token);
        if (p == null) return 1;
        if (!p.rater().equals(player.getUUID())) return 2;
        if (p.expires() <= now) {
            data.pending.remove(token);
            data.setDirty();
            return 3;
        }
        int[] target = data.scores.computeIfAbsent(p.target(), key -> new int[]{0, 0});
        if (positive) target[0]++;
        else target[1]++;
        data.names.put(p.rater(), p.raterName());
        data.names.put(p.target(), p.targetName());
        data.pending.remove(token);
        data.setDirty();

        BpNetwork.sendReputation(player);
        ServerPlayer other = player.getServer().getPlayerList().getPlayer(p.target());
        if (other != null) BpNetwork.sendReputation(other);
        return 0;
    }

    public void reset(UUID id) {
        if (id == null) return;
        scores.remove(id);
        pending.entrySet().removeIf(entry ->
                entry.getValue().rater().equals(id) || entry.getValue().target().equals(id));
        setDirty();
    }

    private void prune(long now) {
        boolean changed = pending.entrySet().removeIf(entry -> entry.getValue().expires() <= now);
        changed |= lastIssued.entrySet().removeIf(entry -> now - entry.getValue() > 7L * 24L * 3600_000L);
        if (changed) setDirty();
    }
}
