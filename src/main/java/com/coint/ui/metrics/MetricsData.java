package com.coint.ui.metrics;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.data.BpData;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent server metrics for the admin {@code /coint metrics} screen:
 * battle-pass premium purchases, case purchases/receipts/openings per case type and player,
 * and each player's battle-pass level/XP/premium state.
 *
 * <p>Website case purchases are delivered by CointCoreGTO's {@code HubCases.deliver} through
 * {@code CaseInventory.add(Player, String, int)} (reflection). Other additions are battle-pass
 * rewards, the daily play-reward case and admin grants; they count as received, not purchased.</p>
 */
public final class MetricsData extends SavedData {
    private static final String ID = "coint_metrics";
    private static final int VERSION = 2;

    public static final class Entry {
        public String name = "";
        public int premiumBought;
        /** Legacy name: total cases received (all positive CaseInventory additions). */
        public int casesBought;
        public int casesPurchased;
        public int casesOpened;
        public final Map<String, Integer> purchasedByCase = new LinkedHashMap<>();
        public final Map<String, Integer> receivedByCase = new LinkedHashMap<>();
        public final Map<String, Integer> openedByCase = new LinkedHashMap<>();
        public int bpLevel;
        public int bpXp;
        public int bpMax;
        public boolean bpPremium;
        public long bpUpdatedAt;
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
                entry.casesPurchased = row.getInt("purchased");
                entry.casesOpened = row.getInt("opened");
                readCounts(row, "caseBought", entry.purchasedByCase);
                readCounts(row, "caseReceived", entry.receivedByCase);
                readCounts(row, "caseOpened", entry.openedByCase);
                entry.bpLevel = row.getInt("bpLevel");
                entry.bpXp = row.getInt("bpXp");
                entry.bpMax = row.getInt("bpMax");
                entry.bpPremium = row.getBoolean("bpPremium");
                entry.bpUpdatedAt = row.getLong("bpUpdatedAt");
                data.entries.put(UUID.fromString(row.getString("uuid")), entry);
            } catch (Throwable ignored) {
                // skip malformed row
            }
        }
        return data;
    }

    private static void readCounts(CompoundTag row, String key, Map<String, Integer> out) {
        if (!row.contains(key, Tag.TAG_COMPOUND)) return;
        CompoundTag counts = row.getCompound(key);
        for (String id : counts.getAllKeys()) {
            int value = counts.getInt(id);
            if (value > 0) out.put(id, value);
        }
    }

    private static CompoundTag writeCounts(Map<String, Integer> counts) {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<String, Integer> map : counts.entrySet()) {
            if (map.getKey() != null && map.getValue() != null && map.getValue() > 0) {
                tag.putInt(map.getKey(), map.getValue());
            }
        }
        return tag;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("dataVersion", VERSION);
        ListTag rows = new ListTag();
        for (Map.Entry<UUID, Entry> map : entries.entrySet()) {
            Entry entry = map.getValue();
            CompoundTag row = new CompoundTag();
            row.putString("uuid", map.getKey().toString());
            row.putString("name", entry.name == null ? "" : entry.name);
            row.putInt("premium", entry.premiumBought);
            row.putInt("bought", entry.casesBought);
            row.putInt("purchased", entry.casesPurchased);
            row.putInt("opened", entry.casesOpened);
            row.put("caseBought", writeCounts(entry.purchasedByCase));
            row.put("caseReceived", writeCounts(entry.receivedByCase));
            row.put("caseOpened", writeCounts(entry.openedByCase));
            row.putInt("bpLevel", entry.bpLevel);
            row.putInt("bpXp", entry.bpXp);
            row.putInt("bpMax", entry.bpMax);
            row.putBoolean("bpPremium", entry.bpPremium);
            row.putLong("bpUpdatedAt", entry.bpUpdatedAt);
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

    /**
     * Cases added to the player's case inventory. Positive deltas only. Website deliveries
     * ({@code HubCases.deliver}) are also counted as purchased, broken down by case id.
     */
    public static void caseReceived(ServerPlayer player, String caseId, int amount) {
        if (player == null || player.getServer() == null || amount <= 0) return;
        MetricsData data = get(player.getServer());
        Entry entry = entry(data, player);
        String id = caseId == null ? "" : caseId.trim();
        entry.casesBought += amount;
        if (!id.isEmpty()) entry.receivedByCase.merge(id, amount, Integer::sum);
        if (isWebsitePurchase()) {
            entry.casesPurchased += amount;
            if (!id.isEmpty()) entry.purchasedByCase.merge(id, amount, Integer::sum);
        }
        data.setDirty();
    }

    /** A case was actually opened (server accepted the roll). */
    public static void caseOpened(ServerPlayer player, String caseId) {
        if (player == null || player.getServer() == null) return;
        MetricsData data = get(player.getServer());
        Entry entry = entry(data, player);
        entry.casesOpened++;
        String id = caseId == null ? "" : caseId.trim();
        if (!id.isEmpty()) entry.openedByCase.merge(id, 1, Integer::sum);
        data.setDirty();
    }

    /** Refreshes the player's battle-pass level/XP/premium in the metrics cache. */
    public static void bpChanged(ServerPlayer player) {
        if (player == null || player.getServer() == null) return;
        MetricsData data = get(player.getServer());
        Entry entry = entry(data, player);
        if (applyBp(entry, player)) data.setDirty();
    }

    private static boolean applyBp(Entry entry, ServerPlayer player) {
        try {
            int level = BpData.getLevel(player);
            int xp = BpData.getXp(player);
            int max = BpData.maxLevel();
            boolean premium = BpData.isPremium(player);
            boolean changed = entry.bpLevel != level || entry.bpXp != xp
                    || entry.bpMax != max || entry.bpPremium != premium;
            if (changed) {
                entry.bpLevel = level;
                entry.bpXp = xp;
                entry.bpMax = max;
                entry.bpPremium = premium;
                entry.bpUpdatedAt = System.currentTimeMillis();
            }
            return changed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * True when the current call arrives from CointCoreGTO's website purchase delivery
     * ({@code Crazer.cubeofinterest.cointcoregto.HubCases.deliver}). It calls
     * {@code CaseInventory.add} reflectively, so the stack is the only source marker.
     */
    private static boolean isWebsitePurchase() {
        try {
            return StackWalker.getInstance().walk(frames -> frames.limit(24)
                    .anyMatch(frame -> {
                        String cls = frame.getClassName();
                        return cls.startsWith("Crazer.cubeofinterest.cointcoregto.HubCases");
                    }));
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Snapshot for the UI: totals, per-case breakdown and per-player rows. */
    public static String toJson(MinecraftServer server) {
        if (server == null) return "{}";
        MetricsData data = get(server);

        // Pull fresh battle-pass values for everyone online (also creates entries for them).
        boolean dirty = false;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            try {
                Entry entry = entry(data, player);
                if (applyBp(entry, player)) dirty = true;
            } catch (Throwable ignored) {
            }
        }
        if (dirty) data.setDirty();

        int premium = 0;
        int received = 0;
        int purchased = 0;
        int opened = 0;
        long levelSum = 0L;
        int levelCount = 0;
        int maxLevel = 1;
        try {
            maxLevel = BpData.maxLevel();
        } catch (Throwable ignored) {
        }

        // Aggregate per-case counters; seed with the live catalog so zero stats are visible too.
        Map<String, int[]> caseTotals = new LinkedHashMap<>();
        Map<String, String[]> caseMeta = new LinkedHashMap<>();
        try {
            for (CaseDefinition def : CaseCatalog.all()) {
                if (def == null || def.id == null || def.id.isBlank()) continue;
                caseTotals.putIfAbsent(def.id, new int[3]);
                caseMeta.put(def.id, new String[]{
                        def.name == null || def.name.isBlank() ? def.id : def.name,
                        def.grade == null ? "" : def.grade});
            }
        } catch (Throwable ignored) {
            // catalog unavailable: still report ids collected from entries
        }

        for (Entry entry : data.entries.values()) {
            if (entry == null) continue;
            premium += entry.premiumBought;
            received += entry.casesBought;
            purchased += entry.casesPurchased;
            opened += entry.casesOpened;
            if (entry.bpLevel > 0) {
                levelSum += entry.bpLevel;
                levelCount++;
            }
            accumulateCase(caseTotals, entry.purchasedByCase, 0);
            accumulateCase(caseTotals, entry.receivedByCase, 1);
            accumulateCase(caseTotals, entry.openedByCase, 2);
        }

        JsonObject root = new JsonObject();
        root.addProperty("premium", premium);
        root.addProperty("bought", received);
        root.addProperty("purchased", purchased);
        root.addProperty("opened", opened);
        root.addProperty("maxLevel", maxLevel);
        double avg = levelCount > 0 ? (double) levelSum / (double) levelCount : 0.0D;
        root.addProperty("avgLevel", Math.round(avg * 10.0D) / 10.0D);

        List<Map.Entry<String, int[]>> caseRows = new ArrayList<>(caseTotals.entrySet());
        caseRows.sort((a, b) -> {
            int[] x = a.getValue();
            int[] y = b.getValue();
            int c = Integer.compare(y[0], x[0]);
            if (c != 0) return c;
            c = Integer.compare(y[1], x[1]);
            if (c != 0) return c;
            return Integer.compare(y[2], x[2]);
        });
        JsonArray cases = new JsonArray();
        for (Map.Entry<String, int[]> row : caseRows) {
            String id = row.getKey();
            String[] meta = caseMeta.get(id);
            JsonObject item = new JsonObject();
            item.addProperty("id", id);
            item.addProperty("name", meta == null ? id : meta[0]);
            item.addProperty("grade", meta == null ? "" : meta[1]);
            item.addProperty("purchased", row.getValue()[0]);
            item.addProperty("received", row.getValue()[1]);
            item.addProperty("opened", row.getValue()[2]);
            cases.add(item);
        }
        root.add("caseStats", cases);

        List<Map.Entry<UUID, Entry>> rows = new ArrayList<>(data.entries.entrySet());
        rows.sort(Comparator
                .<Map.Entry<UUID, Entry>>comparingInt(e -> -e.getValue().bpLevel)
                .thenComparingInt(e -> -e.getValue().casesOpened)
                .thenComparingInt(e -> -e.getValue().casesPurchased)
                .thenComparingInt(e -> -e.getValue().casesBought)
                .thenComparing(e -> e.getValue().name == null ? "" : e.getValue().name,
                        String.CASE_INSENSITIVE_ORDER));
        JsonArray players = new JsonArray();
        for (Map.Entry<UUID, Entry> row : rows) {
            Entry entry = row.getValue();
            if (entry == null) continue;
            boolean active = entry.bpLevel > 0 || entry.casesBought > 0 || entry.casesPurchased > 0
                    || entry.casesOpened > 0 || entry.premiumBought > 0;
            if (!active) continue;
            JsonObject item = new JsonObject();
            item.addProperty("name", entry.name == null ? "" : entry.name);
            item.addProperty("premium", entry.premiumBought);
            item.addProperty("premiumActive", entry.bpPremium || entry.premiumBought > 0);
            item.addProperty("bpLevel", entry.bpLevel);
            item.addProperty("bpXp", entry.bpXp);
            item.addProperty("bpMax", entry.bpMax > 0 ? entry.bpMax : maxLevel);
            item.addProperty("bought", entry.casesBought);
            item.addProperty("purchased", entry.casesPurchased);
            item.addProperty("opened", entry.casesOpened);
            item.add("casePurchased", countsJson(entry.purchasedByCase));
            players.add(item);
        }
        root.add("players", players);
        return GSON.toJson(root);
    }

    private static void accumulateCase(Map<String, int[]> totals, Map<String, Integer> source, int slot) {
        if (source == null) return;
        for (Map.Entry<String, Integer> map : source.entrySet()) {
            if (map.getKey() == null || map.getKey().isBlank()
                    || map.getValue() == null || map.getValue() <= 0) continue;
            totals.computeIfAbsent(map.getKey(), key -> new int[3])[slot] += map.getValue();
        }
    }

    private static JsonObject countsJson(Map<String, Integer> counts) {
        JsonObject out = new JsonObject();
        if (counts == null) return out;
        for (Map.Entry<String, Integer> map : counts.entrySet()) {
            if (map.getKey() != null && map.getValue() != null && map.getValue() > 0) {
                out.addProperty(map.getKey(), map.getValue());
            }
        }
        return out;
    }

    private static final Gson GSON = new GsonBuilder().create();
}
