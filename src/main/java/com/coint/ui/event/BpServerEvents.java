package com.coint.ui.event;

import com.coint.ui.data.BpData;
import com.coint.ui.data.Quests;
import com.coint.ui.network.BpNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.UUID;

/** Server side: login snapshot, passive battle-pass XP and quest flushing. */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class BpServerEvents {
    /** Passive XP: +XP_PER_INTERVAL every XP_INTERVAL_TICKS. */
    private static final int XP_INTERVAL_TICKS = 600;   // unused: passive XP is paid hourly
    private static final int XP_PER_INTERVAL = 0;   // see PlayRewards.creditHour (120 XP/h)

    /** Quest snapshots are pushed once a second; a full resync lands every 10 s. */
    private static final int SECOND_TICKS = 20;
    private static final int HEARTBEAT_SECONDS = 10;

    private static int ticker;
    private static int beat;
    /** Seconds since the last board rebuild (kept separate: ticker wraps every 30 s). */
    private static int boardSeconds;
    /** Screens are rebuilt only every 5 minutes and by the OP `/coint board refresh` command. */
    private static final int BOARD_REFRESH_SECONDS = 300;

    private BpServerEvents() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            BpData.ensureFirstJoin(sp);
            com.coint.ui.metrics.MetricsData.bpChanged(sp);
            BpNetwork.sync(sp);
            BpNetwork.sendRewards(sp);
            Quests.ensurePeriod(sp);
            BpNetwork.sendQuests(sp);
            BpNetwork.sendStats(sp);
            BpNetwork.sendAchievements(sp);
            BpNetwork.sendReputation(sp);
            BpNetwork.sendHolograms(sp);
            com.coint.ui.network.PollNetwork.sendList(sp);
            if (sp.getServer() != null) {
                BpNetwork.sendOnline(sp, com.coint.economy.trade.TradeRequests.onlineNames(sp.getServer()));
            }
            com.coint.economy.trade.Wallet.pushBalance(sp);
            com.coint.economy.trade.TradeRequests.tick(sp.getServer());
        }
    }

    /** Respawn/portal: the new entity must keep the very first join date. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        BpData.copyFirstJoin(event.getOriginal(), event.getEntity());
    }

    /**
     * Death closes the trade immediately, before Corpse (or any grave mod) touches the inventory.     * Without this the countdown could theoretically finish in the same tick as the death and
     * interact with a grave mod's item handling.
     */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            com.coint.economy.trade.TradeSessions.abort(sp, "Игрок погиб — обмен отменён");
            com.coint.ui.data.Achievements.death(sp, event.getSource());
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        ticker++;

        // trades need a per-tick loop: offers and their broadcasts are coalesced there
        com.coint.economy.trade.TradeSessions.tick(server);

        if (ticker % SECOND_TICKS == 0) {
            // Playtime first, so a player joining this second is already in LeaderboardData
            // when the join-triggered rebuild below builds the payload.
            com.coint.ui.leaderboard.LeaderboardData.tick(server);
            com.coint.ui.leaderboard.TechRaceService.tick(server);

            // Screens: refresh only every 5 minutes (and on the OP refresh command).
            // (ticker wraps at 600 ticks, so the old ticker % 6000 check never fired.)
            boardSeconds++;
            if (boardSeconds >= BOARD_REFRESH_SECONDS) {
                boardSeconds = 0;
                com.coint.ui.leaderboard.LeaderboardScreenEntity.refreshAll(server);
            }
            // quests: roll over the period and pay finished quests
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Quests.ensurePeriod(player);
                java.util.List<Quests.Done> finished = Quests.payout(player);
                if (!finished.isEmpty()) {
                    for (Quests.Done done : finished) BpNetwork.questDone(player, done);
                    BpNetwork.sync(player);
                }
                com.coint.ui.data.Achievements.tick(player);
            }
            // push snapshots for everyone who made progress
            for (UUID id : Quests.takeDirty()) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null) BpNetwork.sendQuests(player);
            }
            com.coint.economy.trade.TradeRequests.tick(server);
            com.coint.ui.polls.Polls.tick(server);
            com.coint.ui.event.PlayRewards.tick(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                BpNetwork.sendPlayRewards(player,
                        com.coint.ui.event.PlayRewards.snapshot(server, player.getUUID()));
            }

            // guaranteed resync so a client can never drift
            if (++beat >= HEARTBEAT_SECONDS) {
                beat = 0;
                var online = com.coint.economy.trade.TradeRequests.onlineNames(server);
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    BpNetwork.sendQuests(player);
                    BpNetwork.sendStats(player);
                    BpNetwork.sendAchievements(player);
                    BpNetwork.sendOnline(player, online);
                    com.coint.economy.trade.Wallet.pushBalance(player);
                }
            }
        }

        if (ticker % XP_INTERVAL_TICKS == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                int gained = BpData.addXp(player, XP_PER_INTERVAL, BpData.Source.PASSIVE);
                BpNetwork.sync(player);
                if (gained > 0) {
                    BpNetwork.fx(player, BpNetwork.FX_LEVEL_UP);
                }
            }
        }

        if (ticker >= 600) ticker = 0;
    }
}
