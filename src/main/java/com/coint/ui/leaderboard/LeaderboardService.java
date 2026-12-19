package com.coint.ui.leaderboard;

import com.coint.economy.economy.GluonMath;
import com.coint.economy.economy.GluonStore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Builds the three boards:
 * <ul>
 *   <li>{@code wealth} — gluon balance;</li>
 *   <li>{@code online} — hours played;</li>
 *   <li>{@code combined} — gluons + 1 000 rating points per played hour.</li>
 * </ul>
 * Only the combined board carries the Quark prizes (website currency).
 */
public final class LeaderboardService {
    public static final long POINTS_PER_HOUR = 1000L;
    /** Per-rank quark prizes for the top five of every board (paid on the website). */
    public static final long[] PRIZES = {5_000L, 4_000L, 3_000L, 2_000L, 1_000L};
    /** Legacy alias kept for old call sites. */
    public static final long[] QUARK_PRIZES = PRIZES;
    /** Staff groups that never appear in any leaderboard. */
    private static final Set<String> HIDDEN_GROUPS =
            Set.of("admin", "curator", "headmoderator");

    private LeaderboardService() {}

    /** One scored player, before the per-board presentation is applied. */
    private static final class Scored {
        final UUID id;
        final String name;
        final long score;

        Scored(UUID id, String name, long score) {
            this.id = id;
            this.name = name;
            this.score = score;
        }
    }

    /** A player's own place and score in each of the three boards. */
    public static final class Self {
        public int rankCombined;
        public int rankWealth;
        public int rankOnline;
        public long scoreCombined;
        public long scoreWealth;
        public long scoreOnline;
    }

    public static LeaderboardPayload buildAll(MinecraftServer server, int limit) {
        LeaderboardPayload payload = new LeaderboardPayload();
        payload.boards.put(LeaderboardPayload.COMBINED,
                build(server, LeaderboardPayload.COMBINED, limit));
        payload.boards.put(LeaderboardPayload.WEALTH,
                build(server, LeaderboardPayload.WEALTH, limit));
        payload.boards.put(LeaderboardPayload.ONLINE,
                build(server, LeaderboardPayload.ONLINE, limit));
        return payload;
    }

    public static LeaderboardPayload.Snapshot build(MinecraftServer server, String type, int limit) {
        if (LeaderboardPayload.COMBINED.equals(type)) {
            return buildTech(server, limit);
        }
        LeaderboardPayload.Snapshot snapshot = new LeaderboardPayload.Snapshot();
        snapshot.type = type;
        snapshot.title = titleOf(type);
        snapshot.updatedAt = 0L;

        List<Scored> rows = scored(server, type);
        int cap = Math.max(1, Math.min(25, limit));
        for (int i = 0; i < rows.size() && i < cap; i++) {
            Scored scored = rows.get(i);
            LeaderboardPayload.Row row = new LeaderboardPayload.Row();
            row.rank = i + 1;
            row.id = scored.id.toString();
            row.score = scored.score;
            row.name = scored.name;
            row.value = valueOf(type, scored.score);
            row.tier = tier(row.rank);
            row.reward = row.rank <= PRIZES.length
                    ? group(PRIZES[row.rank - 1]) + " кварков"
                    : "";
            snapshot.rows.add(row);
        }
        return snapshot;
    }

    /** Tech race: FTB Teams leaders, ranked by LuckPerms/FTB Ranks epoch then by time to reach it. */
    private static LeaderboardPayload.Snapshot buildTech(MinecraftServer server, int limit) {
        LeaderboardPayload.Snapshot snapshot = new LeaderboardPayload.Snapshot();
        snapshot.type = LeaderboardPayload.COMBINED;
        snapshot.title = "ГОНКА ТЕХНОЛОГИЙ";
        snapshot.updatedAt = 0L;

        List<TechRaceService.Leader> leaders = TechRaceService.leaders(server);
        int cap = Math.max(1, Math.min(25, limit));
        for (int i = 0; i < leaders.size() && i < cap; i++) {
            TechRaceService.Leader leader = leaders.get(i);
            LeaderboardPayload.Row row = new LeaderboardPayload.Row();
            row.rank = i + 1;
            row.id = leader.id().toString();
            row.name = leader.name();
            row.score = leader.seconds();
            row.value = leader.epochName() + " · " + formatRaceTime(leader.seconds());
            row.tier = "ЛИДЕР";
            // Tech race has no prize text: rewards are handled manually through the website.
            row.reward = "";
            snapshot.rows.add(row);
        }
        return snapshot;
    }

    /**
     * Formats the tech-race "time to reach the epoch" value: whole minutes below an hour and
     * {@code N ч MM мин} above it (never truncate to a misleading {@code 0 ч}).
     */
    public static String formatRaceTime(long seconds) {
        long s = Math.max(0L, seconds);
        if (s < 60L) return "<1 мин";
        long hours = s / 3600L;
        long minutes = (s % 3600L) / 60L;
        if (hours > 0L) return hours + " ч " + (minutes < 10L ? "0" : "") + minutes + " мин";
        return minutes + " мин";
    }

    /** Ranks and scores of every player in all three boards, built in one pass. */
    public static Map<UUID, Self> selfStats(MinecraftServer server) {
        Map<UUID, Self> out = new HashMap<>();
        applyRanks(out, scored(server, LeaderboardPayload.COMBINED), 0);
        applyRanks(out, scored(server, LeaderboardPayload.WEALTH), 1);
        applyRanks(out, scored(server, LeaderboardPayload.ONLINE), 2);
        return out;
    }

    private static void applyRanks(Map<UUID, Self> out, List<Scored> rows, int kind) {
        for (int i = 0; i < rows.size(); i++) {
            Scored scored = rows.get(i);
            Self self = out.computeIfAbsent(scored.id, id -> new Self());
            int rank = i + 1;
            switch (kind) {
                case 0 -> {
                    self.rankCombined = rank;
                    self.scoreCombined = scored.score;
                }
                case 1 -> {
                    self.rankWealth = rank;
                    self.scoreWealth = scored.score;
                }
                default -> {
                    self.rankOnline = rank;
                    self.scoreOnline = scored.score;
                }
            }
        }
    }

    private static List<Scored> scored(MinecraftServer server, String type) {
        List<Scored> rows = new ArrayList<>();
        if (server == null) return rows;

        if (LeaderboardPayload.COMBINED.equals(type)) {
            for (TechRaceService.Leader leader : TechRaceService.leaders(server)) {
                rows.add(new Scored(leader.id(), leader.name(), leader.seconds()));
            }
            return rows;
        }

        LeaderboardData data = LeaderboardData.get(server);
        Map<UUID, Long> balances = GluonStore.allBalances();
        Set<UUID> players = new HashSet<>(balances.keySet());
        players.addAll(data.entries().keySet());

        for (UUID id : players) {
            if (isStaffHidden(id)) continue;
            long wealth = Math.max(0L, balances.getOrDefault(id, 0L)
                    / Math.max(1L, GluonMath.UNITS_PER_GLUON));
            long seconds = data.playSeconds(id);
            if (wealth <= 0L && seconds <= 0L) continue;

            long score = switch (type) {
                case LeaderboardPayload.WEALTH -> wealth;
                case LeaderboardPayload.ONLINE -> seconds;
                default -> wealth + seconds * POINTS_PER_HOUR / 3600L;
            };
            rows.add(new Scored(id, nameOf(server, data, id), score));
        }

        rows.sort((a, b) -> {
            int byScore = Long.compare(b.score, a.score);
            return byScore != 0 ? byScore : a.name.compareToIgnoreCase(b.name);
        });
        return rows;
    }

    /** True when the player belongs to a staff group that must be hidden from all boards. */
    public static boolean isStaffHidden(UUID id) {
        Set<String> groups = new HashSet<>(
                com.coint.integration.LuckPermsBridge.groups(id));
        groups.addAll(com.coint.integration.LuckPermsBridge.inheritedGroups(id));
        for (String group : groups) {
            if (group != null && HIDDEN_GROUPS.contains(group.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static String titleOf(String type) {
        return switch (type) {
            case LeaderboardPayload.WEALTH -> "ЛИДЕРЫ ЭКОНОМИКИ";
            case LeaderboardPayload.ONLINE -> "ТОП ОНЛАЙНА";
            default -> "ГОНКА ТЕХНОЛОГИЙ";
        };
    }

    private static String valueOf(String type, long score) {
        return switch (type) {
            case LeaderboardPayload.WEALTH -> group(score) + " G";
            case LeaderboardPayload.ONLINE -> (score / 3600L) + " ч";
            default -> group(score) + " очков";
        };
    }

    private static String nameOf(MinecraftServer server, LeaderboardData data, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) return online.getScoreboardName();
        String cached = data.name(id);
        if (cached != null && !cached.isBlank()) return cached;
        try {
            var profile = server.getProfileCache().get(id);
            if (profile.isPresent() && profile.get().getName() != null) {
                return profile.get().getName();
            }
        } catch (Throwable ignored) { }
        return id.toString().substring(0, 8);
    }

    public static String tier(int rank) {
        if (rank == 1) return "МАГНАТ";
        if (rank <= 3) return "ОЛИГАРХ";
        if (rank <= 5) return "ИНВЕСТОР";
        if (rank <= 10) return "ПРОМЫШЛЕННИК";
        if (rank <= 25) return "ИНЖЕНЕР";
        return "РАБОТЯГА";
    }

    public static String group(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }
}
