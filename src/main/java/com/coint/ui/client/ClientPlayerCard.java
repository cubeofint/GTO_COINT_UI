package com.coint.ui.client;

import com.coint.ui.playerinfo.PlayerCardData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;

/** Client-side state of the compact player card shown next to the chat. */
public final class ClientPlayerCard {
    private ClientPlayerCard() {}

    /** Currently pinned card, drawn over the open chat. */
    public static volatile PlayerCardData pinned;
    /** Timestamp of the pin, used for the open animation. */
    public static volatile long pinnedAt;

    public static void receive(PlayerCardData card) {
        Minecraft mc = Minecraft.getInstance();
        if (card == null) {
            if (mc.player != null) {
                mc.player.displayClientMessage(
                        Component.literal("§c[COINT] Игрок не найден."), false);
            }
            return;
        }
        PlayerCardData current = pinned;
        if (current != null && current.sameAs(card) && mc.screen instanceof ChatScreen) {
            // Same card already open: no redraw, no re-bake.
            return;
        }
        pinned = card;
        pinnedAt = System.currentTimeMillis();
        if (mc.screen == null) {
            // The card lives next to the chat, so open it when nothing is on screen.
            mc.setScreen(new ChatScreen(""));
            // Opening a fresh chat clears the pin, so re-arm it afterwards.
            pinned = card;
        }
    }
}
