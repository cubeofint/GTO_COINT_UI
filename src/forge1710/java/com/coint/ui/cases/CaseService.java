package com.coint.ui.cases;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.coint.ui.data.BpReward;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.forge.PlayerData;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.CointNetwork;

public final class CaseService {

    public static final int REEL_SIZE = 45;
    public static final int RESULT_INDEX = 40;
    private static final String PENDING = "coint_case_pending";

    private CaseService() {}

    public static void send(EntityPlayerMP player) {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList list = new NBTTagList();
        for (CaseDefinition def : CaseCatalog.all()) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("id", def.id);
            row.setString("name", def.name);
            row.setString("grade", def.grade);
            row.setString("art", CaseCatalog.artFile(def));
            row.setInteger("count", CaseInventory.count(player, def.id));
            row.setTag("item", LegacyItems.write(CaseCatalog.icon(def)));
            list.appendTag(row);
        }
        tag.setTag("entries", list);
        tag.setTag("pending", pending(player));
        CointNetwork.send(player, "cases", tag);
    }

    public static void open(EntityPlayerMP player, String id) {
        CaseDefinition def = CaseCatalog.byId(id);
        if (def == null || CaseInventory.count(player, id) <= 0) {
            BpNetwork.notice(player, "Такого кейса нет в коллекции.");
            return;
        }
        if (pending(player).hasKey("id")) {
            BpNetwork.notice(player, "Сначала заберите предыдущую награду.");
            return;
        }
        List<CaseDefinition.Reward> available = new ArrayList<>();
        for (CaseDefinition.Reward reward : def.pool) {
            if (reward != null && reward.weight > 0 && !LegacyItems.empty(CaseCatalog.stack(reward.item, 1))) {
                available.add(reward);
            }
        }
        if (available.isEmpty()) {
            BpNetwork.notice(player, "В пуле кейса нет доступных предметов.");
            return;
        }
        CaseDefinition pool = new CaseDefinition();
        pool.pool = available;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        CaseDefinition.Reward selected = pool.pick(random);
        if (selected == null) return;
        ItemStack result = CaseCatalog.stack(selected.item, pool.amountFor(selected, random));
        if (!LegacyItems.canGive(player, result)) {
            BpNetwork.notice(player, "Освободите место в инвентаре перед открытием кейса.");
            return;
        }
        if (!CaseInventory.consume(player, id)) return;
        NBTTagCompound ticket = LegacyItems.write(result);
        ticket.setString("case", id);
        ticket.setLong("ready", System.currentTimeMillis() + 3_000L);
        PlayerData.persisted(player)
            .setTag(PENDING, ticket);

        NBTTagCompound roll = (NBTTagCompound) ticket.copy();
        NBTTagList reel = new NBTTagList();
        for (int i = 0; i < REEL_SIZE; i++) {
            CaseDefinition.Reward decoy = pool.pick(random);
            ItemStack stack = i == RESULT_INDEX || decoy == null ? result
                : CaseCatalog.stack(decoy.item, pool.amountFor(decoy, random));
            reel.appendTag(LegacyItems.write(stack));
        }
        roll.setTag("reel", reel);
        roll.setInteger("resultIndex", RESULT_INDEX);
        roll.setInteger("color", CaseCatalog.rewardColor(CaseCatalog.rewardRarity(selected, pool.totalWeight())));
        CointNetwork.send(player, "caseRoll", roll);
        send(player);
    }

    public static void claim(EntityPlayerMP player) {
        NBTTagCompound ticket = pending(player);
        if (!ticket.hasKey("id") || System.currentTimeMillis() < ticket.getLong("ready")) return;
        ItemStack stack = LegacyItems.read(ticket);
        if (LegacyItems.empty(stack)) {
            BpNetwork.notice(player, "Предмет награды отсутствует в реестре. Награда сохранена.");
            return;
        }
        if (!LegacyItems.give(player, stack)) {
            BpNetwork.notice(player, "Освободите место для награды кейса.");
            return;
        }
        PlayerData.persisted(player)
            .removeTag(PENDING);
        BpNetwork.notice(
            player,
            "Кейс: " + BpReward.item(stack)
                .display());
        send(player);
    }

    private static NBTTagCompound pending(EntityPlayerMP player) {
        return PlayerData.persisted(player)
            .getCompoundTag(PENDING);
    }
}
