package com.coint.ui.metrics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent server metrics for the admin {@code /coint metrics} screen:
 * battle-pass premium purchases, cases received and cases opened per player.
 */
public final class MetricsData extends SavedData {
    private static final String ID = "coint_metrics";
    private static final int VERSION = 1;

    public static final class Entry {
        public String name = "";
        public int premiumBought;
        public int casesBought;
        public int casesOpened;
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static MetricsData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(MetricsData::load, MetricsData::new, ID);
    }

    public static MetricsData load(CompoundTag tag) {
        MetricsData data = new MetricsData();
        ListTag rows = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            try {
                Entry entry = new Entry();
                entry.name = row.getString("name");
                entry.premiumBought = row.getInt("premium");
                entry.casesBought = row.getInt("bought");
                entry.casesOpened = row.getInt("opened");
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
            row.putString("name", map.getValue().name == null ? "" : map.getValue().name);
            row.putInt("premium", map.getValue().premiumBought);
            row.putInt("bought", map.getValue().casesBought);
            row.putInt("opened", map.getValue().casesOpened);
            rows.add(row);
        }
        tag.put("players", rows);
        return tag;
    }

    public Map<UUID, Entry> entries() {
        return entries;
    }

    private static Entry entry(MetricsData data, ServerPlayer player) {
        Entry entry = data.entries.get(player.getUUID());
        if (entry == null) {
            entry = new Entry();
            data.entries.put(player.getUUID(), entry);
        }
        entry.name = player.getScoreboardName();
        return entry;
    }

    /** Battle-pass premium purchased (false -> true). */
    public static void premiumBought(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        MetricsData data = get(player.getServer());
        entry(data, player).premiumBought++;
        data.setDirty();
    }

    /** Cases granted or bought; only positive deltas count. */
    public static void caseReceived(ServerPlayer player, int amount) {
        if (player == null || player.getServer() == null || amount <= 0) return;
        MetricsData data = get(player.getServer());
        entry(data, player).casesBought += amount;
        data.setDirty();
    }

    /** A case was actually opened (server accepted the roll). */
    public static void caseOpened(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        MetricsData data = get(player.getServer());
        entry(data, player).casesOpened++;
        data.setDirty();
    }

    /** Snapshot for the UI: totals plus a per-player list sorted by opened cases. */
    public static String toJson(MinecraftServer server) {
        MetricsData data = get(server);
        int premium = 0;
        int bought = 0;
        int opened = 0;
        List<Map.Entry<UUID, Entry>> rows = new ArrayList<>(data.entries.entrySet());
        for (Map.Entry<UUID, Entry> row : rows) {
            premium += row.getValue().premiumBought;
            bought += row.getValue().casesBought;
            opened += row.getValue().casesOpened;
        }
        rows.sort(Comparator
                .<Map.Entry<UUID, Entry>>comparingInt(e -> -e.getValue().casesOpened)
                .thenComparingInt(e -> -e.getValue().casesBought)
                .thenComparing(e -> e.getValue().name == null ? "" : e.getValue().name,
                        String.CASE_INSENSITIVE_ORDER));

        JsonObject root = new JsonObject();
        root.addProperty("premium", premium);
        root.addProperty("bought", bought);
        root.addProperty("opened", opened);
        JsonArray players = new JsonArray();
        for (Map.Entry<UUID, Entry> row : rows) {
            Entry entry = row.getValue();
            if (entry.premiumBought <= 0 && entry.casesBought <= 0 && entry.casesOpened <= 0) continue;
            JsonObject item = new JsonObject();
            item.addProperty("name", entry.name == null ? "" : entry.name);
            item.addProperty("premium", entry.premiumBought);
            item.addProperty("bought", entry.casesBought);
            item.addProperty("opened", entry.casesOpened);
            players.add(item);
        }
        root.add("players", players);
        return GSON.toJson(root);
    }

    private static final Gson GSON = new GsonBuilder().create();
}
