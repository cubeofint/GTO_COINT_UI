package com.coint.ui.event;

import com.coint.economy.api.GluonApi;
import com.coint.economy.economy.GluonMath;
import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.cases.CaseInventory;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.CaseNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Online-time rewards: 15 gluons per full hour, and one Scrap case per 3 hours of daily play.
 * Daily counters reset at 00:00 MSK (Europe/Moscow), independent of the host time zone.
 */
public final class PlayRewards extends SavedData {
    private static final String ID = "coint_play_rewards";
    private static final int VERSION = 1;
    public static final int HOURLY_SECONDS = 3600;
    public static final int HOURLY_GLUONS = 15;
    /** Battle-pass XP paid together with the hourly gluons (daily cap lives in BpData). */
    public static final int HOURLY_XP = 30;
    public static final int CASE_SECONDS = 3 * 3600;
    public static final int MAX_CASES = 1;
    private static final String DEFAULT_CASE = "scrap";
    /** Daily rollover is tied to Moscow time, matching the UI label and chat clock. */
    private static final ZoneId MSK = ZoneId.of("Europe/Moscow");

    public static final class Entry {
        public String name = "";
        public long day;
        public int hourSeconds;
        public int dailySeconds;
        public int cases;
        public boolean claimed;
    }

    public record Snapshot(int hourSeconds, int hourTotal, int dailySeconds, int cases,
                           boolean claimed, int maxCases, String caseId, String caseName,
                           int hourReward) {
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public static PlayRewards get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(PlayRewards::load, PlayRewards::new, ID);
    }

    public static PlayRewards load(net.minecraft.nbt.CompoundTag tag) {
        PlayRewards data = new PlayRewards();
        var rows = tag.getList("players", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i);
            try {
                Entry entry = new Entry();
                entry.name = row.getString("name");
                entry.day = row.getLong("day");
                entry.hourSeconds = row.getInt("hourSeconds");
                entry.dailySeconds = row.getInt("dailySeconds");
                entry.cases = row.getInt("cases");
                entry.claimed = row.getBoolean("claimed");
                data.entries.put(UUID.fromString(row.getString("uuid")), entry);
            } catch (Throwable ignored) {
                // skip malformed row
            }
        }
        return data;
    }

    @Override
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag) {
        tag.putInt("dataVersion", VERSION);
        var rows = new net.minecraft.nbt.ListTag();
        for (Map.Entry<UUID, Entry> map : entries.entrySet()) {
            var row = new net.minecraft.nbt.CompoundTag();
            row.putString("uuid", map.getKey().toString());
            row.putString("name", map.getValue().name);
            row.putLong("day", map.getValue().day);
            row.putInt("hourSeconds", map.getValue().hourSeconds);
            row.putInt("dailySeconds", map.getValue().dailySeconds);
            row.putInt("cases", map.getValue().cases);
            row.putBoolean("claimed", map.getValue().claimed);
            rows.add(row);
        }
        tag.put("players", rows);
        return tag;
    }

    public static String caseId() {
        CaseDefinition def = CaseCatalog.byId(DEFAULT_CASE);
        if (def != null) return def.id;
        var all = CaseCatalog.all();
        return all.isEmpty() ? DEFAULT_CASE : all.get(0).id;
    }

    public static String caseName() {
        CaseDefinition def = CaseCatalog.byId(caseId());
        return def == null ? "SCRAP" : def.name;
    }

    public static Snapshot snapshot(MinecraftServer server, UUID playerId) {
        PlayRewards data = get(server);
        Entry entry = data.entries.get(playerId);
        if (entry == null) entry = new Entry();
        return new Snapshot(entry.hourSeconds, HOURLY_SECONDS, entry.dailySeconds, entry.cases,
                entry.claimed, MAX_CASES, caseId(), caseName(), HOURLY_GLUONS);
    }

    /** Grants a claimable daily case without touching the case inventory. */
    public static void giveDaily(MinecraftServer server, UUID playerId) {
        if (server == null) return;
        PlayRewards data = get(server);
        Entry entry = data.entries.get(playerId);
        if (entry == null) {
            entry = new Entry();
            data.entries.put(playerId, entry);
        }
        entry.cases = Math.max(1, entry.cases);
        entry.claimed = false;
        data.setDirty();
    }

    /** Full daily reset: hour progress, case progress and the earned case. */
    public static void resetDaily(MinecraftServer server, UUID playerId) {
        if (server == null) return;
        PlayRewards data = get(server);
        Entry entry = data.entries.get(playerId);
        if (entry == null) return;
        entry.hourSeconds = 0;
        entry.dailySeconds = 0;
        entry.cases = 0;
        entry.claimed = false;
        data.setDirty();
    }

    /** Player clicked the daily case in the pause menu: move it into the case inventory. */
    public static boolean claim(MinecraftServer server, UUID playerId) {
        if (server == null) return false;
        PlayRewards data = get(server);
        Entry entry = data.entries.get(playerId);
        if (entry == null || entry.cases <= 0 || entry.claimed) return false;
        entry.claimed = true;
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player != null) {
            CaseInventory.add(player, caseId(), 1);
            CaseNetwork.sync(player);
            BpNetwork.notifySilent(player, "Получен кейс " + caseName(), BpNetwork.NOTIFY_REWARD);
        }
        data.setDirty();
        return true;
    }

    /** Called once a second for every online player. */
    public static void tick(MinecraftServer server) {
        if (server == null) return;
        PlayRewards data = get(server);
        long today = LocalDate.now(MSK).toEpochDay();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            try {
                UUID id = player.getUUID();
                Entry entry = data.entries.get(id);
                if (entry == null) {
                    entry = new Entry();
                    data.entries.put(id, entry);
                }
                entry.name = player.getScoreboardName();
                if (entry.day != today) {
                    entry.day = today;
                    entry.dailySeconds = 0;
                    entry.cases = 0;
                    entry.claimed = false;
                    entry.hourSeconds = Math.floorMod(entry.hourSeconds, HOURLY_SECONDS);
                }

                entry.hourSeconds++;
                if (entry.hourSeconds >= HOURLY_SECONDS) {
                    entry.hourSeconds -= HOURLY_SECONDS;
                    creditHour(player);
                }

                if (entry.cases < MAX_CASES) {
                    entry.dailySeconds++;
                    if (entry.dailySeconds >= CASE_SECONDS) {
                        entry.dailySeconds = Math.min(entry.dailySeconds, CASE_SECONDS);
                        entry.cases++;
                        entry.claimed = false;
                        BpNetwork.notifySilent(player,
                                "Ежедневный кейс готов: забери его в меню (ESC)",
                                BpNetwork.NOTIFY_REWARD);
                    }
                }
            } catch (Throwable ignored) {
                // one player must never stop the reward loop
            }
        }
        data.setDirty();
    }

    private static void creditHour(ServerPlayer player) {
        long units = HOURLY_GLUONS * GluonMath.UNITS_PER_GLUON;
        if (GluonApi.credit(player.getUUID(), units, "online hour")) {
            // Passive pass XP rides along with the hourly gluons; BpData caps it per day.
            com.coint.ui.data.BpData.addXp(player, HOURLY_XP, com.coint.ui.data.BpData.Source.PASSIVE);
            BpNetwork.notifySilent(player,
                    "Онлайн-награда: +" + HOURLY_GLUONS + " G, +" + HOURLY_XP + " XP",
                    BpNetwork.NOTIFY_REWARD);
        }
    }
}
