package com.coint.cosmetics.network;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.slot.CosmeticSlots;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client to server: the player wants to take off a cosmetic.
 *
 * @param categoryId category to empty, or {@code null} to take off everything
 *                   (sneak + right-click with an empty hand)
 */
public record C2SUnequipPacket(String categoryId) {
    public C2SUnequipPacket(FriendlyByteBuf buf) {
        this(buf.readBoolean() ? buf.readUtf(32) : null);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(this.categoryId != null);
        if (this.categoryId != null) {
            buf.writeUtf(this.categoryId, 32);
        }
    }

    public static void handle(C2SUnequipPacket packet, Supplier<NetworkEvent.Context> ctx) {
        com.coint.ui.CointUiMod.LOGGER.info("[COS] server got unequip packet");

        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();
        if (player != null) {
            CosmeticCategory category = packet.categoryId() == null ? null : CosmeticCategory.byId(packet.categoryId());
            boolean changed = category == null ? CosmeticSlots.unequip(player) : CosmeticSlots.unequip(player, category);
            if (changed) {
                CosmeticNetwork.broadcast(player);
            }
        }
        context.setPacketHandled(true);
    }
}
