package com.coint.ui.network;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.stats.StatList;

import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.economy.pricecalc.GtnhPrices;
import com.coint.economy.trade.GtnhAeStock;
import com.coint.economy.trade.GtnhMarket;
import com.coint.ui.cases.CaseService;
import com.coint.ui.data.BpData;
import com.coint.ui.data.Quests;
import com.coint.ui.data.TradeRequests;
import com.coint.ui.data.TradeSessions;
import com.coint.ui.data.Wallet;
import com.coint.ui.forge.LegacyServer;
import com.coint.ui.npc.GtnhNpc;
import com.coint.ui.npc.NpcQuests;
import com.coint.ui.npc.NpcTiers;

public final class ServerActions {

    private static final Map<UUID, Long> NEXT_VIEW = new HashMap<>();
    private static final Map<UUID, Long> NEXT_REQUEST = new HashMap<>();

    private ServerActions() {}

    public static void clear() {
        NEXT_VIEW.clear();
        NEXT_REQUEST.clear();
    }

    public static void forget(EntityPlayerMP player) {
        NEXT_VIEW.remove(player.getUniqueID());
        NEXT_REQUEST.remove(player.getUniqueID());
    }

    private static boolean throttle(EntityPlayerMP player, Map<UUID, Long> map, long delay) {
        UUID id = player.getUniqueID();
        long now = System.nanoTime();
        Long next = map.get(id);
        if (next != null && now - next < 0) return true;
        map.put(id, now + delay);
        return false;
    }

    static void execute(EntityPlayerMP player, CointNetwork.Action action) {
        String text = action.text;
        long value = action.value;
        int[] args = action.args;
        switch (action.verb) {
            case "view" -> {
                if (!throttle(player, NEXT_VIEW, 100_000_000L)) view(player, text);
            }
            case "claim" -> {
                if (args.length == 2) BpNetwork.claim(player, args[0], args[1] == 1);
            }
            case "claimAll" -> BpNetwork.claimAll(player);
            case "caseOpen" -> CaseService.open(player, text);
            case "caseClaim" -> CaseService.claim(player);
            case "pay" -> Wallet.transfer(player, text, value);
            case "tradeRequest" -> {
                if (!throttle(player, NEXT_REQUEST, 2_000_000_000L)) TradeRequests.request(player, text);
            }
            case "tradeAccept" -> TradeRequests.answer(player, text, true);
            case "tradeDecline" -> TradeRequests.answer(player, text, false);
            case "tradeChat" -> TradeSessions.chat(player, text);
            case "tradeConfirm" -> TradeSessions.confirm(player);
            case "tradeCancel" -> TradeSessions.cancel(player);
            case "tradeOffer" -> {
                if (args.length % 2 != 0) return;
                int[] slots = new int[args.length / 2];
                int[] counts = new int[slots.length];
                for (int i = 0; i < slots.length; i++) {
                    slots[i] = args[i * 2];
                    counts[i] = args[i * 2 + 1];
                }
                TradeSessions.offer(player, slots, counts, value, action.revision);
            }
            case "market" -> {
                if (args.length == 2 && !throttle(player, NEXT_VIEW, 200_000_000L)) {
                    GtnhMarket.send(player, text, args[0], args[1] == 1);
                }
            }
            case "marketList" -> {
                if (args.length == 3) GtnhMarket.list(player, args[0], args[1], value, args[2] == 1, text);
            }
            case "marketDeal" -> GtnhMarket.deal(player, value);
            case "marketWithdraw" -> GtnhMarket.withdraw(player, value);
            case "marketCollect" -> GtnhMarket.collect(player);
            case "me" -> {
                if (args.length == 1 && !throttle(player, NEXT_VIEW, 250_000_000L))
                    GtnhAeStock.send(player, text, args[0]);
            }
            case "meList" -> {
                if (args.length == 2) GtnhAeStock.list(player, args[0], args[1], value, action.revision, text);
            }
            case "cosmetic" -> {
                if (args.length == 2) CosmeticOwnership.select(player, text, args[0], args[1] == 1);
            }
            case "cosmeticReset" -> CosmeticOwnership.clearEquipment(player);
            case "npc", "npcReveal", "npcClaim" -> {
                if (args.length == 0) return;
                GtnhNpc npc = NpcQuests.find(player, args[0]);
                if (npc == null) return;
                if (action.verb.equals("npc")) NpcQuests.send(player, npc);
                else if (args.length == 2) NpcQuests.select(player, npc, args[1], action.verb.equals("npcClaim"));
            }
            case "prices" -> {
                if (args.length == 1 && !throttle(player, NEXT_VIEW, 400_000_000L))
                    GtnhPrices.send(player, text, args[0]);
            }
            default -> {}
        }
    }

    public static void view(EntityPlayerMP player, String pane) {
        switch (pane) {
            case "profile" -> profile(player);
            case "pass" -> {
                BpNetwork.sync(player);
                BpNetwork.sendRewards(player);
            }
            case "quests" -> BpNetwork.sendQuests(player);
            case "achievements" -> BpNetwork.sendAchievements(player);
            case "cases" -> CaseService.send(player);
            case "wallet" -> Wallet.sendState(player);
            case "market" -> GtnhMarket.send(player, "", 0, false);
            case "cosmetics" -> CosmeticOwnership.send(player);
            case "economy" -> GtnhPrices.sendEconomy(player);
            case "prices" -> GtnhPrices.send(player, "", 0);
            case "trade" -> {
                NBTTagCompound list = new NBTTagCompound();
                NBTTagList names = new NBTTagList();
                for (EntityPlayerMP other : LegacyServer.players()) if (other != player) {
                    names.appendTag(new NBTTagString(other.getCommandSenderName()));
                }
                list.setTag("entries", names);
                CointNetwork.send(player, "online", list);
            }
            default -> {}
        }
    }

    private static void profile(EntityPlayerMP player) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("name", player.getCommandSenderName());
        tag.setString("tier", NpcTiers.name(NpcTiers.of(player)));
        tag.setString("day", Quests.dayKey());
        tag.setInteger("dimension", player.dimension);
        tag.setLong("joined", BpData.ensureFirstJoin(player));
        tag.setBoolean("admin", player.canCommandSenderUseCommand(2, "coint"));
        var stats = player.func_147099_x();
        tag.setInteger("kills", stats.writeStat(StatList.mobKillsStat) + stats.writeStat(StatList.playerKillsStat));
        tag.setInteger("deaths", stats.writeStat(StatList.deathsStat));
        tag.setInteger("playTicks", stats.writeStat(StatList.minutesPlayedStat));
        CointNetwork.send(player, "profile", tag);
        BpNetwork.sendAchievements(player);
    }
}
