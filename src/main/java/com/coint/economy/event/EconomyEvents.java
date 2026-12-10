package com.coint.economy.event;

import com.coint.economy.economy.EconomyPersistence;
import com.coint.economy.economy.PriceImporter;
import com.coint.economy.network.EconomyNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server lifecycle hooks for the economy.
 *
 * <p>On start the world file is loaded (balances + ledger), then prices are imported. On login
 * the client gets a fresh balance snapshot. On stop the saved data is marked dirty so the final
 * world save includes the latest transactions.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class EconomyEvents {
    private EconomyEvents() {}

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            EconomyNetwork.syncBalance(player);
            com.coint.economy.pricecalc.PriceCalcNetwork.syncPublicPrices(player);
            deliverPendingSales(player);
        }
    }

    /** Sales made while the seller was away: chat for all, toasts for the last few. */
    private static void deliverPendingSales(ServerPlayer player) {
        java.util.List<com.coint.economy.trade.SaleNotifications.Sale> pending =
                com.coint.economy.trade.SaleNotifications.get(player.serverLevel())
                        .drain(player.getUUID());
        if (pending.isEmpty()) {
            return;
        }
        int toastFrom = Math.max(0, pending.size() - 3);
        for (int i = 0; i < pending.size(); i++) {
            var sale = pending.get(i);
            var line = com.coint.economy.trade.S2CSaleNotificationPacket.line(
                    sale.item(), sale.amount(), sale.total(), sale.buyer());
            player.sendSystemMessage(line.copy().withStyle(net.minecraft.ChatFormatting.GOLD));
            if (i >= toastFrom
                    && !com.coint.economy.trade.CointUiNotify.send(player,
                    com.coint.economy.trade.S2CSaleNotificationPacket.markup(
                            sale.item(), sale.amount(), sale.total(), sale.buyer()))) {
                EconomyNetwork.CHANNEL.send(
                        net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                        new com.coint.economy.trade.S2CSaleNotificationPacket(
                                sale.item(), sale.amount(), sale.total(), sale.buyer()));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.coint.economy.trade.LotSessions.clear(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        EconomyPersistence.load(event.getServer());
        PriceImporter.reload();
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        EconomyPersistence.flush();
        EconomyPersistence.unload();
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            PriceImporter.tick();
        }
    }
}
