package com.coint.economy.economy;

import net.minecraft.entity.player.EntityPlayerMP;

import com.coint.ui.data.Wallet;
import com.coint.ui.discord.DiscordLog;
import com.coint.ui.forge.LegacyServer;

public final class Payments {

    public enum Result {
        OK,
        SELF,
        OFFLINE,
        NO_FUNDS,
        BAD_AMOUNT,
        DISABLED
    }

    private Payments() {}

    public static Result pay(EntityPlayerMP from, EntityPlayerMP to, long units, String reason) {
        if (!EconomyPersistence.loaded()) return Result.DISABLED;
        if (from == null || to == null) return Result.OFFLINE;
        if (from.getUniqueID()
            .equals(to.getUniqueID())) return Result.SELF;
        if (units <= 0L || units > GluonStore.MAX_BALANCE) return Result.BAD_AMOUNT;
        if (!GluonStore.transfer(from.getUniqueID(), to.getUniqueID(), units, reason)) return Result.NO_FUNDS;

        String amount = GluonMath.format(units);
        LegacyServer.tell(from, "§6Переведено " + amount + " G игроку " + to.getCommandSenderName());
        LegacyServer.tell(to, "§6" + from.getCommandSenderName() + " перевёл вам " + amount + " G");
        Wallet.sendState(from);
        Wallet.sendState(to);
        DiscordLog.economy(
            "Перевод глюонов",
            from.getCommandSenderName() + " → " + to.getCommandSenderName() + "\nСумма: **" + amount + " G**");
        return Result.OK;
    }
}
