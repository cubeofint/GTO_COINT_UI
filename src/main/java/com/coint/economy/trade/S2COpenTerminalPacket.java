package com.coint.economy.trade;

import com.coint.economy.client.mui.ClientTerminalData;
import com.coint.economy.economy.GluonStore;
import com.coint.economy.network.EconomyNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server → client: the whole terminal state in one packet — the console that was opened, whether
 * the player may edit it, wallet, ME connection flags and the global catalog.
 *
 * <p>Two flags are deliberately separate: {@code meOnline} says the <b>opened</b> console is
 * powered and linked to its ME network (picker source), while {@code ownOnline} says the
 * <b>buyer's own</b> console can receive goods right now (purchase destination).</p>
 */
public record S2COpenTerminalPacket(BlockPos selfPos, String owner, boolean canEdit,
                                    boolean admin, boolean meOnline, BlockPos ownConsole,
                                    boolean ownOnline,
                                    long balance, int playerTier, int ownerTier, int maxLots,
                                    int meTypes, List<CatalogEntry> entries,
                                    List<BuyOrderEntry> buyOrders) {

    public S2COpenTerminalPacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readUtf(32), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean() ? buf.readBlockPos() : null, buf.readBoolean(),
                buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), readEntries(buf), readBuys(buf));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(selfPos);
        buf.writeUtf(owner == null ? "" : owner, 32);
        buf.writeBoolean(canEdit);
        buf.writeBoolean(admin);
        buf.writeBoolean(meOnline);
        buf.writeBoolean(ownConsole != null);
        if (ownConsole != null) {
            buf.writeBlockPos(ownConsole);
        }
        buf.writeBoolean(ownOnline);
        buf.writeVarLong(Math.max(0L, balance));
        buf.writeVarInt(playerTier);
        buf.writeVarInt(ownerTier);
        buf.writeVarInt(Math.max(0, maxLots));
        buf.writeVarInt(Math.max(0, meTypes));
        List<CatalogEntry> safeEntries = entries == null ? List.of() : entries;
        buf.writeVarInt(safeEntries.size());
        for (CatalogEntry entry : safeEntries) {
            entry.write(buf);
        }
        List<BuyOrderEntry> safeBuys = buyOrders == null ? List.of() : buyOrders;
        buf.writeVarInt(safeBuys.size());
        for (BuyOrderEntry order : safeBuys) {
            order.write(buf);
        }
    }

    private static List<BuyOrderEntry> readBuys(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(buf.readVarInt(), MarketCatalog.MAX_BUY_ROWS));
        List<BuyOrderEntry> orders = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            orders.add(BuyOrderEntry.read(buf));
        }
        return orders;
    }

    private static List<CatalogEntry> readEntries(FriendlyByteBuf buf) {
        int size = Math.max(0, Math.min(buf.readVarInt(), 1024));
        List<CatalogEntry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(CatalogEntry.read(buf));
        }
        return entries;
    }

    public static S2COpenTerminalPacket forPlayer(ServerPlayer player, ExchangerBlockEntity console) {
        console.ensureRegistered(player);
        MarketCatalog.Catalog catalog = MarketCatalog.build(player, console);
        List<BuyOrderEntry> buyOrders = MarketCatalog.buildBuyOrders(player, catalog.session());
        LotSessions.install(player.getUUID(), catalog.session());
        ConsoleRegistry.Entry own = ConsoleRegistry.get(player.serverLevel())
                .consoleOf(player.getUUID());
        BlockPos ownPos = own == null ? null : own.pos();
        return new S2COpenTerminalPacket(console.getBlockPos(),
                TradeText.clean(console.getOwnerName(), 24),
                console.canEdit(player),
                player.hasPermissions(2),
                console.meConnected() && console.storage() != null,
                ownPos,
                ownStorageOnline(player, own),
                GluonStore.balanceOf(player.getUUID()),
                TradeTiers.playerTier(player),
                ownerTier(player, console),
                TradeTiers.maxLots(player),
                catalog.meTypes(),
                catalog.entries(),
                buyOrders);
    }

    /** The console owner's era; offline owners have no permission context, so -1. */
    private static int ownerTier(ServerPlayer player, ExchangerBlockEntity console) {
        if (player.getServer() == null || console.getOwnerUuid() == null) {
            return -1;
        }
        ServerPlayer owner = player.getServer().getPlayerList()
                .getPlayer(console.getOwnerUuid());
        return owner == null ? -1 : TradeTiers.playerTier(owner);
    }

    private static boolean ownStorageOnline(ServerPlayer player, ConsoleRegistry.Entry own) {
        if (own == null || player.getServer() == null) {
            return false;
        }
        ServerLevel level = player.getServer().getLevel(
                ResourceKey.create(Registries.DIMENSION, own.dimension()));
        if (level == null || !level.hasChunkAt(own.pos())) {
            return false;
        }
        BlockEntity be = level.getBlockEntity(own.pos());
        return be instanceof ExchangerBlockEntity console
                && console.meConnected() && console.storage() != null;
    }

    /** Pushes the terminal state to one player; the client refreshes an open screen in place. */
    public static void refresh(ServerPlayer player, ExchangerBlockEntity console) {
        if (player == null || console == null) {
            return;
        }
        EconomyNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                forPlayer(player, console));
    }

    public static void handle(S2COpenTerminalPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                ClientTerminalData.set(packet);
                com.coint.economy.client.mui.TerminalDashboard.openIfClosed();
            }
        });
        context.setPacketHandled(true);
    }
}
