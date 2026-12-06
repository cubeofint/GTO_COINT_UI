package com.coint.ui.data;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.coint.economy.api.GluonApi;
import com.coint.economy.api.WalletEntry;
import com.coint.economy.economy.EconomyPersistence;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.CointNetwork;

public final class Wallet {

    public static final int HISTORY_LIMIT = 50;

    private Wallet() {}

    public static void pushBalance(EntityPlayerMP player) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("balance", GluonApi.balance(player.getUniqueID()));
        CointNetwork.send(player, "balance", tag);
    }

    public static void sendState(EntityPlayerMP player) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("available", EconomyPersistence.loaded());
        tag.setLong("balance", GluonApi.balance(player.getUniqueID()));
        NBTTagList entries = new NBTTagList();
        for (WalletEntry entry : GluonApi.history(player.getUniqueID(), HISTORY_LIMIT)) {
            NBTTagCompound row = new NBTTagCompound();
            row.setLong("time", entry.time());
            row.setString("type", entry.type());
            row.setString("direction", entry.direction());
            row.setString("counterparty", entry.counterparty());
            row.setLong("amount", entry.amount());
            row.setString("reason", entry.reason());
            entries.appendTag(row);
        }
        tag.setTag("entries", entries);
        CointNetwork.send(player, "wallet", tag);
    }

    public static void transfer(EntityPlayerMP player, String target, long amount) {
        int result = GluonApi.pay(player, target, amount);
        if (result != 0) BpNetwork.notice(player, switch (result) {
            case 1 -> "Нельзя перевести глюоны себе.";
            case 2 -> "Игрок не в сети.";
            case 3 -> "Недостаточно глюонов или превышен лимит кошелька.";
            case 4 -> "Некорректная сумма.";
            default -> "Экономика недоступна.";
        });
    }
}
