package com.coint.economy.trade;

import com.coint.economy.network.EconomyNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * Feedback that is visible <b>inside</b> the terminal, not only in chat.
 *
 * <p>Chat is hidden behind the ModernUI screen, so every failure and confirmation is also sent
 * as {@link S2CNoticePacket}; the terminal shows it as a bar at the bottom. Chat stays as a log
 * for players who keep it open.</p>
 */
public final class Notices {
    private Notices() {
    }

    public static void error(ServerPlayer player, String message) {
        send(player, message, true);
    }

    public static void info(ServerPlayer player, String message) {
        send(player, message, false);
    }

    private static void send(ServerPlayer player, String message, boolean error) {
        if (player == null || message == null || message.isBlank()) {
            return;
        }
        String clean = TradeText.clean(message, 200);
        player.sendSystemMessage(Component.literal(clean)
                .withStyle(error ? ChatFormatting.RED : ChatFormatting.GOLD));
        EconomyNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new S2CNoticePacket(clean, error));
    }
}
