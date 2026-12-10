package com.coint.economy.client.mui;

import com.coint.economy.trade.S2CSaleNotificationPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** Shows a sale as a vanilla toast plus a chat line. Client-only. */
public final class SaleToasts {
    private SaleToasts() {
    }

    public static void show(S2CSaleNotificationPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        Component title = Component.translatable("coint_economy.sale.title");
        Component body = S2CSaleNotificationPacket.line(packet.item(), packet.amount(),
                packet.total(), packet.buyer());
        try {
            mc.getToasts().addToast(new SystemToast(
                    SystemToast.SystemToastIds.TUTORIAL_HINT, title, body));
        } catch (Throwable ignored) {
            // a broken toast must never break the game
        }
    }
}
