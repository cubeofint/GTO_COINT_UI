package com.coint.ui.leaderboard;

import com.coint.economy.economy.EconomyConfig;
import com.coint.integration.LuckPermsBridge;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Tech race: LuckPerms {@code TIERS} track position per player, restricted to FTB Teams leaders.
 *
 * <p>Epoch 0 is {@code stone}, then the order from {@link EconomyConfig#tradeTiers()}.
 * The {@code sg} group (Stargate - finished the pack) ranks above the last tier.</p>
 */
public final class TechRaceService {
    public static final String STARGATE_GROUP = "sg";

    public record Leader(UUID id, String name, int epoch, String epochName, long seconds) {
    }

    private TechRaceService() {}

    /** Number of real tiers; Stargate is {@code tiers().size()} (above MAX). */
    public static int stargateEpoch() {
        return EconomyConfig.tradeTiers().size();
    }

    public static String epochName(int epoch) {
        List<String> tiers = EconomyConfig.tradeTiers();
        if (epoch >= tiers.size()) return "SG";
        if (epoch < 0 || epoch >= tiers.size()) return "—";
        return tiers.get(epoch).toUpperCase(Locale.ROOT);
    }

    /** Highest LuckPerms/FTB Ranks track position for a player; -1 when they have no tier group. */
    public static int epochOf(java.util.UUID id) {
        Set<String> groups = new HashSet<>(LuckPermsBridge.groups(id));
        groups.addAll(LuckPermsBridge.inheritedGroups(id));
        int best = -1;
        for (String group : groups) {
            best = Math.max(best, epochIndex(group));
        }
        return best;
    }

    /** Same as {@link #epochOf(java.util.UUID)} but also reads FTB Ranks (proxy LuckPerms is invisible here). */
    public static int epochOf(ServerPlayer player) {
        if (player == null) return -1;
        int best = epochOf(player.getUUID());
        for (String key : FtbRanksBridge.keys(player)) {
            best = Math.max(best, epochIndex(key));
        }
        return best;
    }

    /** Position of one group/rank name in the configured tier track; -1 when unknown. */
    private static int epochIndex(String group) {
        if (group == null || group.isBlank()) return -1;
        if (STARGATE_GROUP.equalsIgnoreCase(group)) return stargateEpoch();
        List<String> tiers = EconomyConfig.tradeTiers();
        for (int i = 0; i < tiers.size(); i++) {
            if (tiers.get(i).equalsIgnoreCase(group)) return i;
        }
        return -1;
    }

    /** Called once a second after {@link LeaderboardData#tick}; records online leaders' epochs. */
    public static void tick(MinecraftServer server) {
        if (server == null) return;
        TechRaceData data = TechRaceData.get(server);
        LeaderboardData playtime = LeaderboardData.get(server);
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            try {
                UUID id = player.getUUID();
                int epoch = epochOf(player);
                TechRaceData.Entry previous = data.entry(id);
                int previousEpoch = previous == null ? -1 : previous.epoch;
                if (previous == null || epoch != previous.epoch) {
                    if (epoch >= 0) {
                        com.coint.ui.CointUiMod.LOGGER.info(
                                "[TechRace] {} epoch {} -> {} after {} h",
                                player.getScoreboardName(), previousEpoch, epoch,
                                playtime.playSeconds(id) / 3600L);
                    } else if (previous != null && previous.epoch >= 0) {
                        com.coint.ui.CointUiMod.LOGGER.info(
                                "[TechRace] {} epoch cleared (was {} / epoch {})",
                                player.getScoreboardName(), epochName(previous.epoch), previous.epoch);
                    }
                }
                if (data.observe(id, player.getScoreboardName(), epoch, epochName(epoch),
                        playtime.playSeconds(id), now)) {
                    changed = true;
                }
            } catch (Throwable ignored) {
                // one player must not stop the whole board
            }
        }
        if (changed) {
            LeaderboardScreenEntity.refreshAll(server);
        }
    }

    /**
     * Leaders at the current global maximum epoch, sorted by the least playtime taken to reach
     * it. FTB Teams owners only; if FTB Teams is absent, every player counts.
     */
    /**
     * Every FTB Teams leader with a tracked epoch, ranked by epoch (highest first) and then by
     * the least playtime it took to reach it. Players below the top epoch stay on the board:
     * the race shows the whole ladder, not only the current leader.
     */
    public static List<Leader> leaders(MinecraftServer server) {
        if (server == null) return List.of();
        TechRaceData data = TechRaceData.get(server);
        List<Leader> all = new ArrayList<>();
        for (var e : data.entries().entrySet()) {
            UUID id = e.getKey();
            TechRaceData.Entry entry = e.getValue();
            if (entry == null || entry.epoch < 0) continue;
            if (LeaderboardService.isStaffHidden(id)) continue;
            UUID owner = FTBTeamsBridge.ownerOf(id);
            if (owner != null && !owner.equals(id)) continue;
            all.add(new Leader(id, entry.name, entry.epoch, epochName(entry.epoch),
                    entry.reachedSeconds));
        }
        all.sort(Comparator.comparingInt(Leader::epoch).reversed()
                .thenComparingLong(Leader::seconds)
                .thenComparing(Leader::name, String.CASE_INSENSITIVE_ORDER));
        return all;
    }
}
