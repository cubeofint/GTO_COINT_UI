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
     * Records a live observation. The current LuckPerms epoch always wins, including demotions
     * and a full removal of the era group; the earliest time for an unchanged epoch is kept.
     *
     * @return true when the displayed epoch/name changed (the board needs a refresh)
     */
    public boolean observe(UUID id, String name, int epoch, String epochName,
                           long reachedSeconds, long now) {
        if (id == null) return false;
        String cleanName = name == null ? "" : name;
        String cleanEpoch = epochName == null ? "" : epochName;
        long seconds = Math.max(0L, reachedSeconds);
        Entry entry = entries.get(id);
        if (epoch < 0) {
            if (entry == null) return false;
            boolean changed = entry.epoch >= 0 || !cleanName.equals(entry.name);
            entry.epoch = -1;
            entry.epochName = "";
            entry.reachedSeconds = 0L;
            entry.name = cleanName;
            entry.updatedAt = now;
            if (changed) setDirty();
            return changed;
        }
        if (entry == null) {
            entry = new Entry();
            entry.epoch = epoch;
            entry.epochName = cleanEpoch;
            entry.reachedSeconds = seconds;
            entry.name = cleanName;
            entry.updatedAt = now;
            entries.put(id, entry);
            setDirty();
            return true;
        }
        boolean changed = false;
        if (epoch != entry.epoch) {
            // Both promotions and demotions replace the recorded epoch with the live one.
            entry.epoch = epoch;
            entry.epochName = cleanEpoch;
            entry.reachedSeconds = seconds;
            changed = true;
        } else {
            long earliest = Math.min(entry.reachedSeconds, seconds);
            if (earliest != entry.reachedSeconds) {
                entry.reachedSeconds = earliest;
                changed = true;
            }
        }
        if (!cleanName.equals(entry.name)) {
            entry.name = cleanName;
            changed = true;
        }
        entry.updatedAt = now;
        if (changed) setDirty();
        return changed;
    }
}
