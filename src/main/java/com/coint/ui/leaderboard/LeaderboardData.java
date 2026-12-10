package com.coint.ui.leaderboard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Playtime and name cache for the leaderboards. Balances are read live from the economy store;
 * only data that cannot be queried later (hours played) is persisted here.
 */
public final class LeaderboardData extends SavedData {
    private static final String ID = "coint_leaderboards";
    private static final int VERSION = 1;

    public static final class Entry {
        public String name = "";
        public long playSeconds;
        public long lastSeen;
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static LeaderboardData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(LeaderboardData::load, LeaderboardData::new, ID);
    }

    public static LeaderboardData load(CompoundTag tag) {
        LeaderboardData data = new LeaderboardData();
        ListTag rows = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            try {
                Entry entry = new Entry();
                entry.name = row.getString("name");
                entry.playSeconds = row.getLong("playSeconds");
                entry.lastSeen = row.getLong("lastSeen");
                data.entries.put(UUID.fromString(row.getString("uuid")), entry);
            } catch (Throwable ignored) { }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("dataVersion", VERSION);
        ListTag rows = new ListTag();
        for (Map.Entry<UUID, Entry> map : entries.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putString("uuid", map.getKey().toString());
            row.putString("name", map.getValue().name);
            row.putLong("playSeconds", map.getValue().playSeconds);
            row.putLong("lastSeen", map.getValue().lastSeen);
            rows.add(row);
        }
        tag.put("players", rows);
        return tag;
    }

    public Entry entry(UUID id) {
        return id == null ? null : entries.get(id);
    }

    public String name(UUID id) {
        Entry entry = entry(id);
        return entry == null || entry.name == null ? "" : entry.name;
    }

    public long playSeconds(UUID id) {
        Entry entry = entry(id);
        return entry == null ? 0L : entry.playSeconds;
    }

    public Map<UUID, Entry> entries() {
        return entries;
    }

    /** Called once a second; imports vanilla playtime the first time a player is seen. */
    public static void tick(MinecraftServer server) {
        if (server == null) return;
        LeaderboardData data = get(server);
        long now = System.currentTimeMillis();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            try {
                UUID id = player.getUUID();
                Entry entry = data.entries.get(id);
                if (entry == null) {
                    entry = new Entry();
                    entry.playSeconds = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 20L;
                    data.entries.put(id, entry);
                }
                entry.name = player.getScoreboardName();
                entry.playSeconds++;
                entry.lastSeen = now;
            } catch (Throwable ignored) { }
        }
        data.setDirty();
    }

    public List<Map.Entry<UUID, Entry>> sortedByPlaytime() {
        List<Map.Entry<UUID, Entry>> out = new ArrayList<>(entries.entrySet());
        out.sort(Comparator.<Map.Entry<UUID, Entry>>comparingLong(e -> e.getValue().playSeconds)
                .reversed().thenComparing(e -> e.getValue().name));
        return out;
    }
}
