package com.coint.economy.trade;

import com.coint.economy.economy.GluonMath;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server → client: one of your lots was sold. Shows a toast and a chat line. */
public record S2CSaleNotificationPacket(ItemStack item, int amount, long total, String buyer) {

    public S2CSaleNotificationPacket(FriendlyByteBuf buf) {
        this(buf.readItem(), buf.readVarInt(), buf.readVarLong(), buf.readUtf(32));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeItem(item == null ? ItemStack.EMPTY : item.copyWithCount(1));
        buf.writeVarInt(Math.max(0, amount));
        buf.writeVarLong(Math.max(0L, total));
        buf.writeUtf(buyer == null ? "" : buyer, 32);
    }

    public static void handle(S2CSaleNotificationPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                com.coint.economy.client.mui.SaleToasts.show(packet);
            }
        });
        context.setPacketHandled(true);
    }

    /** Chat line: two rows, the amount in bold. */
    public static Component line(ItemStack item, int amount, long total, String buyer) {
        Component sold = Component.translatable("coint_economy.sale.sold", amount,
                item == null ? Component.empty() : ItemNames.component(item));
        Component money = Component.literal(GluonMath.format(total) + " G")
                .withStyle(net.minecraft.ChatFormatting.BOLD);
        Component who = Component.translatable("coint_economy.sale.buyer",
                buyer == null || buyer.isBlank() ? "—" : TradeText.clean(buyer, 24));
        return Component.empty().append(sold).append(" ").append(money)
                .append("\n").append(who);
    }

    /**
     * Same text for the COINT UI card: explicit newline plus {@code §l} around the amount
     * (NotificationToast understands both).
     */
    public static String markup(ItemStack item, int amount, long total, String buyer) {
        String sold = Component.translatable("coint_economy.sale.sold", amount,
                item == null ? Component.empty() : ItemNames.component(item)).getString();
        String who = Component.translatable("coint_economy.sale.buyer",
                buyer == null || buyer.isBlank() ? "—" : TradeText.clean(buyer, 24)).getString();
        return sold + " §l" + GluonMath.format(total) + " G§r\n" + who;
    }
}
