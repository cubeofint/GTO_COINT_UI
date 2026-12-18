package com.coint.cosmetics.network;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.slot.CosmeticSlots;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class CosmeticNetwork {
    private static final String PROTOCOL = "4";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(CosmeticMod.MOD_ID, "main"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private CosmeticNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(S2CSyncCosmeticPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CSyncCosmeticPacket::encode)
                .decoder(S2CSyncCosmeticPacket::new)
                .consumerMainThread(S2CSyncCosmeticPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SUnequipPacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SUnequipPacket::encode)
                .decoder(C2SUnequipPacket::new)
                .consumerMainThread(C2SUnequipPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2COpenCosmeticMenuPacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2COpenCosmeticMenuPacket::encode)
                .decoder(S2COpenCosmeticMenuPacket::new)
                .consumerMainThread(S2COpenCosmeticMenuPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SSelectCosmeticPacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SSelectCosmeticPacket::encode)
                .decoder(C2SSelectCosmeticPacket::new)
                .consumerMainThread(C2SSelectCosmeticPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CTuneCosmeticPacket.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CTuneCosmeticPacket::encode)
                .decoder(S2CTuneCosmeticPacket::new)
                .consumerMainThread(S2CTuneCosmeticPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CSyncPlacementsPacket.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CSyncPlacementsPacket::encode)
                .decoder(S2CSyncPlacementsPacket::new)
                .consumerMainThread(S2CSyncPlacementsPacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CConfirmPlacementsRequestPacket.class, 6, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CConfirmPlacementsRequestPacket::encode)
                .decoder(S2CConfirmPlacementsRequestPacket::new)
                .consumerMainThread(S2CConfirmPlacementsRequestPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SConfirmPlacementsPacket.class, 7, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SConfirmPlacementsPacket::encode)
                .decoder(C2SConfirmPlacementsPacket::new)
                .consumerMainThread(C2SConfirmPlacementsPacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SRequestUsablePacket.class, 8, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SRequestUsablePacket::encode)
                .decoder(C2SRequestUsablePacket::new)
                .consumerMainThread(C2SRequestUsablePacket::handle)
                .add();

        CHANNEL.messageBuilder(S2CUsableUpdatePacket.class, 9, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(S2CUsableUpdatePacket::encode)
                .decoder(S2CUsableUpdatePacket::new)
                .consumerMainThread(S2CUsableUpdatePacket::handle)
                .add();

        CHANNEL.messageBuilder(C2SSetTrailPacket.class, 10, NetworkDirection.PLAY_TO_SERVER)
                .encoder(C2SSetTrailPacket::encode)
                .decoder(C2SSetTrailPacket::new)
                .consumerMainThread(C2SSetTrailPacket::handle)
                .add();
    }

    /** Sends the current state of {@code target} to every player that can see them, plus themself. */
    public static void broadcast(ServerPlayer target) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> target),
                new S2CSyncCosmeticPacket(target.getUUID(), CosmeticSlots.getAll(target)));
    }

    /** Sends the current state of {@code target} to a single player. */
    public static void sendTo(ServerPlayer receiver, ServerPlayer target) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> receiver),
                new S2CSyncCosmeticPacket(target.getUUID(), CosmeticSlots.getAll(target)));
    }

    /** Tells the player to open the cosmetic selection menu (via /cointcosmetics). */
    public static void sendOpenMenu(ServerPlayer player) {
        sendOpenMenu(player, false);
    }

    /** Opens the menu, optionally in the dev placement tuner mode. */
    public static void sendOpenMenu(ServerPlayer player, boolean tune) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                S2COpenCosmeticMenuPacket.forPlayer(player, tune));
    }

    /** Dev tuner: sends new placement values (or a clear request) to one client. */
    public static void sendTune(ServerPlayer player, S2CTuneCosmeticPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    /** Client: persist the wing-trail choice on the equipped stack so all viewers agree. */
    public static void sendTrail(String itemId, boolean enabled) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new C2SSetTrailPacket(itemId, enabled));
    }

    /** Sends the server-confirmed placements to one player. */
    public static void sendPlacements(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), S2CSyncPlacementsPacket.current());
    }

    /** Asks the client for its tuned placements (debug confirm). */
    public static void requestConfirm(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new S2CConfirmPlacementsRequestPacket());
    }

    /** Client reply for debug confirm. */
    public static void sendConfirm(C2SConfirmPlacementsPacket packet) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(packet);
    }

    /** Client: one-shot availability request (used when the menu was opened without the list). */
    public static void requestUsable() {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new C2SRequestUsablePacket());
    }

    /** Server: answer a one-shot availability request. */
    public static void sendUsable(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new S2CUsableUpdatePacket(S2COpenCosmeticMenuPacket.allowedMedalsFor(player),
                        S2COpenCosmeticMenuPacket.usableFor(player)));
    }

    /** Asks the server to wear the cosmetic with the given registry id. */
    public static void sendSelectCosmetic(ServerPlayer player, String itemId) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new C2SSelectCosmeticPacket(itemId, ""));
    }

    /** Sends a client to server selection request (from the /cointcosmetics menu). */
    public static void sendSelectCosmeticFromClient(C2SSelectCosmeticPacket packet) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.send(PacketDistributor.SERVER.noArg(), packet);
    }

    /** Asks the server to take off every worn cosmetic. */
    public static void requestUnequip() {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new C2SUnequipPacket((String) null));
    }

    /** Asks the server to take off the cosmetic of one category. */
    public static void requestUnequip(CosmeticCategory category) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new C2SUnequipPacket(category.id()));
    }
}
