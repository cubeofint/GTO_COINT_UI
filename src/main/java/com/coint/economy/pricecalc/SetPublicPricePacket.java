package com.coint.economy.pricecalc;

import com.coint.economy.economy.PriceImporter;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S: set the public "minimum" unit price from the in-game price prompt.
 *
 * <p>The server re-checks permission level 2, writes the base price and immediately
 * re-broadcasts public prices to every connected client.</p>
 */
public record SetPublicPricePacket(String id, boolean fluid, double price, boolean keepComputed) {

    public SetPublicPricePacket(String id, boolean fluid, double price) {
        this(id, fluid, price, false);
    }

    public static void encode(SetPublicPricePacket packet, FriendlyByteBuf buf) {
        buf.writeUtf(packet.id(), 200);
        buf.writeBoolean(packet.fluid());
        buf.writeDouble(packet.price());
        buf.writeBoolean(packet.keepComputed());
    }

    public static SetPublicPricePacket decode(FriendlyByteBuf buf) {
        return new SetPublicPricePacket(buf.readUtf(200), buf.readBoolean(),
                buf.readDouble(), buf.readBoolean());
    }

    public static void handle(SetPublicPricePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !player.hasPermissions(2)) return;
            ResourceLocation id = ResourceLocation.tryParse(packet.id());
            if (id == null || !Double.isFinite(packet.price()) || packet.price() <= 0D) {
                player.displayClientMessage(Component.literal(
                        "Некорректная цена.").withStyle(ChatFormatting.RED), false);
                return;
            }
            try {
                if (packet.fluid()) {
                    if (packet.keepComputed()) {
                        PriceCalcStorage.setFluidUnitPriceKeepComputed(id.toString(), packet.price());
                    } else {
                        PriceCalcStorage.setFluidUnitPrice(id.toString(), packet.price());
                    }
                } else {
                    if (packet.keepComputed()) {
                        PriceCalcStorage.setItemUnitPriceKeepComputed(id.toString(), packet.price());
                    } else {
                        PriceCalcStorage.setItemUnitPrice(id.toString(), packet.price());
                    }
                }
                PriceImporter.reload();
                PriceCalcNetwork.broadcastPublicPrices();
                player.displayClientMessage(Component.literal(
                        "Минимальная цена " + id + " = " + packet.price() + " G")
                        .withStyle(ChatFormatting.GREEN), false);
            } catch (Exception exception) {
                player.displayClientMessage(Component.literal(
                        "Не удалось сохранить цену: " + exception.getMessage())
                        .withStyle(ChatFormatting.RED), false);
            }
        });
        context.setPacketHandled(true);
    }
}
