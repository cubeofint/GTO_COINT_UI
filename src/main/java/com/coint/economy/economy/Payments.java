package com.coint.economy.economy;

import com.coint.economy.network.EconomyNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Player-to-player payments. The single implementation behind both {@code /pay} and the
 * COINT_UI wallet, so chat feedback, balance sync and validation cannot drift apart.
 */
public final class Payments {
    public enum Result {
        OK, SELF, OFFLINE, NO_FUNDS, BAD_AMOUNT, DISABLED
    }

    private Payments() {}

    /** Transfers {@code units} and notifies both players. Never call from the client. */
    public static Result pay(ServerPlayer from, ServerPlayer to, long units, String reason) {
        if (from == null || to == null) return Result.OFFLINE;
        if (from.getUUID().equals(to.getUUID())) return Result.SELF;
        if (units <= 0L || units > GluonStore.MAX_BALANCE) return Result.BAD_AMOUNT;
        if (!GluonStore.transfer(from.getUUID(), to.getUUID(), units, reason)) {
            return Result.NO_FUNDS;
        }

        EconomyNetwork.syncBalance(from);
        EconomyNetwork.syncBalance(to);

        String amount = GluonMath.format(units);
        com.coint.ui.discord.DiscordLog.economy("Перевод глюонов",
                from.getGameProfile().getName() + " → " + to.getGameProfile().getName()
                        + "\nСумма: **" + amount + " G**\nПричина: `" + reason + "`");
        from.sendSystemMessage(Component.literal(
                        "Переведено " + amount + " глюонов игроку " + to.getGameProfile().getName())
                .withStyle(ChatFormatting.GOLD));
        to.sendSystemMessage(Component.literal(
                        from.getGameProfile().getName() + " перевёл вам " + amount + " глюонов")
                .withStyle(ChatFormatting.GOLD));
        return Result.OK;
    }
}
