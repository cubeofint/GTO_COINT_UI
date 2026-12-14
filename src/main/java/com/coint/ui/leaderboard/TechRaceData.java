package com.coint.ui.leaderboard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent "tech race" history: when a player first reached their highest LuckPerms epoch.
 *
 * <p>Epoch is the position in the {@code TIERS} LuckPerms track (stone -> max); the group
 * {@code sg} (Stargate, finished the pack) ranks above max. {@code reachedSeconds} is the
 * player's playtime (from {@link LeaderboardData}) at the moment the epoch was first seen.</p>
 */
public final class TechRaceData extends SavedData {
    private static final String ID = "coint_tech_race";
    private static final int VERSION = 1;

    public static final class Entry {
        public String name = "";
        public int epoch = -1;
        public String epochName = "";
        public long reachedSeconds;
        public long updatedAt;
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static TechRaceData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(TechRaceData::load, TechRaceData::new, ID);
    }

    public static TechRaceData load(CompoundTag tag) {
        TechRaceData data = new TechRaceData();
        ListTag rows = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            try {
                Entry entry = new Entry();
                entry.name = row.getString("name");
                entry.epoch = row.getInt("epoch");
                entry.epochName = row.getString("epochName");
                entry.reachedSeconds = row.getLong("reachedSeconds");
                entry.updatedAt = row.getLong("updatedAt");
                data.entries.put(UUID.fromString(row.getString("uuid")), entry);
            } catch (Throwable ignored) {
                // skip malformed row
            }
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
            row.putInt("epoch", map.getValue().epoch);
            row.putString("epochName", map.getValue().epochName);
            row.putLong("reachedSeconds", map.getValue().reachedSeconds);
            row.putLong("updatedAt", map.getValue().updatedAt);
            rows.add(row);
        }
        tag.put("players", rows);
        return tag;
    }

    public Entry entry(UUID id) {
        return id == null ? null : entries.get(id);
    }

    public Map<UUID, Entry> entries() {
        return entries;
    }

    /**
     * Records a live observation. A player keeps the earliest time for their highest epoch;
     * demotions never erase the achievement.
     */
    public void observe(UUID id, String name, int epoch, String epochName,
                        long reachedSeconds, long now) {
        if (id == null || epoch < 0) return;
        Entry entry = entries.get(id);
        if (entry == null) {
            entry = new Entry();
            entry.epoch = epoch;
            entry.epochName = epochName == null ? "" : epochName;
            entry.reachedSeconds = Math.max(0L, reachedSeconds);
            entries.put(id, entry);
        } else if (epoch > entry.epoch) {
            entry.epoch = epoch;
            entry.epochName = epochName == null ? "" : epochName;
            entry.reachedSeconds = Math.max(0L, reachedSeconds);
        } else if (epoch == entry.epoch) {
            entry.reachedSeconds = Math.min(entry.reachedSeconds, Math.max(0L, reachedSeconds));
        }
        // A demotion must not rename the recorded peak epoch.
        entry.name = name == null ? "" : name;
        entry.updatedAt = now;
        setDirty();
    }
}
