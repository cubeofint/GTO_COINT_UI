package com.coint.economy.trade;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server → client: the purchase/sale card shown inside the terminal (no HUD toast). */
public record S2CPurchasePopupPacket(ItemStack item, int amount, long totalPrice, boolean sale) {

    public S2CPurchasePopupPacket(FriendlyByteBuf buf) {
        this(buf.readItem(), buf.readVarInt(), buf.readVarLong(), buf.readBoolean());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeItem(item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1));
        buf.writeVarInt(Math.max(0, amount));
        buf.writeVarLong(Math.max(0L, totalPrice));
        buf.writeBoolean(sale);
    }

    public static void handle(S2CPurchasePopupPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                com.coint.economy.client.mui.ClientPurchasePopup.set(
                        new com.coint.economy.client.mui.ClientPurchasePopup.Purchase(
                                packet.item(), packet.amount(), packet.totalPrice(),
                                packet.sale(), System.currentTimeMillis()));
            }
        });
        context.setPacketHandled(true);
    }
}
