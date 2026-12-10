package com.coint.ui.leaderboard;

import com.coint.economy.economy.EconomyConfig;
import com.coint.ui.integration.LuckPermsBridge;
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

    /** Highest LuckPerms track position for a player; -1 when they have no tier group. */
    public static int epochOf(UUID id) {
        Set<String> groups = new HashSet<>(LuckPermsBridge.groups(id));
        groups.addAll(LuckPermsBridge.inheritedGroups(id));
        if (groups.isEmpty()) return -1;
        boolean stargate = false;
        for (String group : groups) {
            if (STARGATE_GROUP.equalsIgnoreCase(group)) {
                stargate = true;
                break;
            }
        }
        int best = -1;
        List<String> tiers = EconomyConfig.tradeTiers();
        for (String group : groups) {
            for (int i = 0; i < tiers.size(); i++) {
                if (tiers.get(i).equalsIgnoreCase(group) && i > best) {
                    best = i;
                }
            }
        }
        if (stargate) return stargateEpoch();
        return best;
    }

    /** Called once a second after {@link LeaderboardData#tick}; records online leaders' epochs. */
    public static void tick(MinecraftServer server) {
        if (server == null) return;
        TechRaceData data = TechRaceData.get(server);
        LeaderboardData playtime = LeaderboardData.get(server);
        long now = System.currentTimeMillis();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            try {
                UUID id = player.getUUID();
                int epoch = epochOf(id);
                if (epoch < 0) continue;
                TechRaceData.Entry previous = data.entry(id);
                if (previous == null || epoch > previous.epoch) {
                    com.coint.ui.CointUiMod.LOGGER.info(
                            "[TechRace] {} reached {} (epoch {}) after {} h",
                            player.getScoreboardName(), epochName(epoch), epoch,
                            playtime.playSeconds(id) / 3600L);
                }
                data.observe(id, player.getScoreboardName(), epoch, epochName(epoch),
                        playtime.playSeconds(id), now);
            } catch (Throwable ignored) {
                // one player must not stop the whole board
            }
        }
    }

    /**
     * Leaders at the current global maximum epoch, sorted by the least playtime taken to reach
     * it. FTB Teams owners only; if FTB Teams is absent, every player counts.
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
            all.add(new Leader(id, entry.name, entry.epoch, entry.epochName,
                    entry.reachedSeconds));
        }
        if (all.isEmpty()) return all;
        int highest = all.stream().mapToInt(Leader::epoch).max().orElse(-1);
        all.removeIf(leader -> leader.epoch() != highest);
        all.sort(Comparator.comparingLong(Leader::seconds)
                .thenComparing(Leader::name, String.CASE_INSENSITIVE_ORDER));
        return all;
    }
}
