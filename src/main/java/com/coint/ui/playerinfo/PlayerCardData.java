package com.coint.ui.playerinfo;

import com.coint.economy.economy.GluonMath;
import com.coint.economy.economy.GluonStore;
import com.coint.ui.data.BpData;
import com.coint.ui.leaderboard.LeaderboardData;
import com.coint.ui.leaderboard.LeaderboardService;
import com.coint.ui.reputation.Reputation;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;

/** Everything a compact player card shows about one person. */
public final class PlayerCardData {
    public String uuid = "";
    public String name = "";
    public boolean online;
    public boolean premium;
    public int level;
    public long firstJoin;
    public long playSeconds;
    public long gluons;
    public int repUp;
    public int repDown;
    public String privilege = "Игрок";
    public int privilegeColor = 0xFF7C8AA1;
    public int rankCombined;
    public int rankWealth;
    public int rankOnline;
    public long scoreCombined;
    public long scoreWealth;
    public long scoreOnline;

    /** True when both cards would render identically (no re-bake needed). */
    public boolean sameAs(PlayerCardData other) {
        return other != null
                && uuid.equals(other.uuid)
                && name.equals(other.name)
                && online == other.online
                && premium == other.premium
                && level == other.level
                && gluons == other.gluons
                && repUp == other.repUp
                && repDown == other.repDown
                && privilege.equals(other.privilege)
                && rankCombined == other.rankCombined
                && scoreCombined == other.scoreCombined
                && rankWealth == other.rankWealth
                && scoreWealth == other.scoreWealth
                && rankOnline == other.rankOnline
                && scoreOnline == other.scoreOnline;
    }

    public static PlayerCardData build(MinecraftServer server, String query) {        if (server == null || query == null || query.isBlank()) return null;
        String name = query.trim();

        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        UUID id;
        if (online != null) {
            id = online.getUUID();
            name = online.getScoreboardName();
        } else {
            Optional<GameProfile> cached;
            try {
                cached = server.getProfileCache() == null
                        ? Optional.empty() : server.getProfileCache().get(name);
            } catch (Throwable ignored) {
                cached = Optional.empty();
            }
            if (cached.isEmpty() || cached.get().getId() == null) return null;
            id = cached.get().getId();
            String resolved = cached.get().getName();
            if (resolved != null && !resolved.isBlank()) name = resolved;
        }

        PlayerCardData card = new PlayerCardData();
        card.uuid = id.toString();
        card.name = name;
        card.online = online != null;
        card.gluons = GluonStore.balanceOf(id) / Math.max(1L, GluonMath.UNITS_PER_GLUON);
        card.playSeconds = LeaderboardData.get(server).playSeconds(id);

        LeaderboardService.Self self = LeaderboardService.selfStats(server).get(id);
        if (self != null) {
            card.rankCombined = self.rankCombined;
            card.scoreCombined = self.scoreCombined;
            card.rankWealth = self.rankWealth;
            card.scoreWealth = self.scoreWealth;
            card.rankOnline = self.rankOnline;
            card.scoreOnline = self.scoreOnline;
        }

        int[] rep = Reputation.get(server).scores(id);
        card.repUp = rep[0];
        card.repDown = rep[1];

        String override = PrivilegeOverrides.get(server).group(id);
        Privilege privilege = override != null && !override.isBlank()
                ? Privilege.of(override)
                : Privilege.best(com.coint.ui.integration.LuckPermsBridge.groups(id));

        if (online != null) {
            card.level = BpData.getLevel(online);
            card.premium = BpData.isPremium(online);
            card.firstJoin = BpData.getFirstJoin(online);
        }
        if (privilege == Privilege.PLAYER && card.premium) privilege = Privilege.PREMIUM;
        card.privilege = privilege.label;
        card.privilegeColor = privilege.color;
        return card;
    }
}
