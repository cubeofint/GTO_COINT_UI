package com.coint.ui.network;

import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.economy.api.GluonApi;
import com.coint.ui.data.Achievements;
import com.coint.ui.data.BpData;
import com.coint.ui.data.BpReward;
import com.coint.ui.data.Quests;
import com.coint.ui.data.RewardPools;
import com.coint.ui.data.Wallet;
import com.coint.ui.discord.DiscordLog;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.forge.LegacyServer;

/** Battle pass payouts and client snapshots. UI state never grants a reward. */
public final class BpNetwork {

    private BpNetwork() {}

    public static void sync(EntityPlayerMP player) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("level", BpData.getLevel(player));
        tag.setInteger("xp", BpData.getXp(player));
        tag.setInteger("needed", BpData.xpForLevel(BpData.getLevel(player)));
        tag.setInteger("max", BpData.maxLevel());
        tag.setBoolean("premium", BpData.isPremium(player));
        tag.setIntArray("free", BpData.getClaimedTiers(player, false));
        tag.setIntArray("premiumClaimed", BpData.getClaimedTiers(player, true));
        CointNetwork.send(player, "bp", tag);
    }

    public static void sendRewards(EntityPlayerMP player) {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList rows = new NBTTagList();
        for (int tier = 1; tier <= BpData.maxLevel(); tier++) {
            NBTTagCompound row = new NBTTagCompound();
            for (boolean premium : new boolean[] { false, true }) {
                BpReward reward = RewardPools.reward(tier, premium);
                NBTTagCompound slot = LegacyItems.write(reward.stack());
                if (reward.isGluons()) slot.setLong("gluons", reward.units());
                row.setTag(premium ? "premium" : "free", slot);
            }
            rows.appendTag(row);
        }
        tag.setTag("entries", rows);
        CointNetwork.send(player, "rewards", tag);
    }

    public static boolean grantTier(EntityPlayerMP player, int tier, boolean premium, boolean force) {
        if (tier < 1 || tier > BpData.maxLevel() || !force && BpData.isClaimed(player, tier, premium)) return false;
        BpReward reward = RewardPools.reward(tier, premium);
        if (reward.isEmpty()) return false;
        String reason = "Боевой пропуск: " + tier + " (" + (premium ? "premium" : "free") + ")";
        if (reward.isGluons()) {
            if (!GluonApi.credit(player.getUniqueID(), reward.units(), reason)) return false;
            Wallet.pushBalance(player);
            DiscordLog.economy(reason, player.getCommandSenderName() + " получил " + reward.display());
        } else {
            ItemStack stack = reward.stack();
            String cosmetic = CosmeticOwnership.idOf(stack);
            if (cosmetic != null) {
                CosmeticOwnership.grant(player, cosmetic, reason);
            } else if (!LegacyItems.give(player, stack)) {
                return false;
            }
        }
        BpData.setClaimed(player, tier, premium);
        return true;
    }

    public static void claim(EntityPlayerMP player, int tier, boolean premium) {
        if (tier > BpData.getLevel(player) || premium && !BpData.isPremium(player)) return;
        if (grantTier(player, tier, premium, false)) {
            sync(player);
            player.playSound("random.orb", 1f, 1f);
        } else {
            notice(player, "Награда недоступна. Проверьте уровень, отметку получения и свободное место.");
        }
    }

    public static void claimAll(EntityPlayerMP player) {
        int awarded = 0;
        for (int level = 1; level <= BpData.getLevel(player); level++) {
            if (grantTier(player, level, false, false)) awarded++;
            if (BpData.isPremium(player) && grantTier(player, level, true, false)) awarded++;
        }
        sync(player);
        if (awarded > 0) player.playSound("random.orb", 1f, 1f);
        notice(player, "Наград получено: " + awarded);
    }

    public static void sendQuests(EntityPlayerMP player) {
        Quests.Snapshot snapshot = Quests.snapshot(player);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("dailySeconds", snapshot.dailySeconds());
        tag.setInteger("weeklySeconds", snapshot.weeklySeconds());
        tag.setTag("daily", questRows(snapshot.daily()));
        tag.setTag("weekly", questRows(snapshot.weekly()));
        CointNetwork.send(player, "quests", tag);
    }

    private static NBTTagList questRows(List<Quests.Entry> entries) {
        NBTTagList rows = new NBTTagList();
        for (Quests.Entry entry : entries) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("id", entry.id());
            row.setString("metric", entry.metric());
            row.setInteger("target", entry.target());
            row.setInteger("progress", entry.progress());
            row.setBoolean("done", entry.done());
            rows.appendTag(row);
        }
        return rows;
    }

    public static void sendAchievements(EntityPlayerMP player) {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList list = new NBTTagList();
        for (Achievements.Entry entry : Achievements.snapshot(player)) {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("id", entry.id());
            row.setInteger("value", entry.value());
            row.setInteger("tier", entry.tier());
            list.appendTag(row);
        }
        tag.setTag("entries", list);
        CointNetwork.send(player, "achievements", tag);
    }

    public static void achievement(EntityPlayerMP player, String id, int tier) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("key", "coint_ui.ach." + id + ".title");
        tag.setInteger("tier", tier);
        CointNetwork.send(player, "achieved", tag);
    }

    public static void notice(EntityPlayerMP player, String text) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("text", text);
        CointNetwork.send(player, "notice", tag);
        LegacyServer.tell(player, "§6[COINT] §f" + text);
    }

    public static void open(EntityPlayerMP player, String tab) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("tab", tab);
        CointNetwork.send(player, "open", tag);
    }

    public static void tradeResult(EntityPlayerMP player, String text, boolean success) {
        if (!success) CointNetwork.send(player, "tradeSent", new NBTTagCompound());
        notice(player, text);
    }

    public static void tradeIncoming(EntityPlayerMP player, String from) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("from", from);
        CointNetwork.send(player, "tradeIncoming", tag);
    }

    public static void tradeSent(EntityPlayerMP player, String to, int seconds) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("to", to);
        tag.setInteger("seconds", seconds);
        CointNetwork.send(player, "tradeSent", tag);
        notice(player, "Запрос отправлен: " + to + " (" + seconds + " сек.)");
    }

    public static void tradeOpen(EntityPlayerMP player, String other) {
        open(player, "trade");
    }

    public static void tradeChat(EntityPlayerMP player, String sender, String line) {
        LegacyServer.tell(player, "§6[Обмен] §f" + (sender.isEmpty() ? "" : sender + ": ") + line);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("text", (sender.isEmpty() ? "" : sender + ": ") + line);
        CointNetwork.send(player, "tradeChat", tag);
    }

    public static void tradeClosed(EntityPlayerMP player, String reason, boolean success) {
        CointNetwork.send(player, "tradeClosed", new NBTTagCompound());
        notice(player, reason);
    }

    public static void tradeState(EntityPlayerMP player, String self, String other, ItemStack[] own, ItemStack[] their,
        boolean ownConfirmed, boolean theirConfirmed, int remaining, long ownCoins, long theirCoins, long revision,
        int[] slots, int[] counts) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("self", self);
        tag.setString("other", other);
        tag.setTag("own", stacks(own));
        tag.setTag("their", stacks(their));
        tag.setBoolean("ownReady", ownConfirmed);
        tag.setBoolean("theirReady", theirConfirmed);
        tag.setInteger("remaining", remaining);
        tag.setLong("ownCoins", ownCoins);
        tag.setLong("theirCoins", theirCoins);
        tag.setLong("revision", revision);
        tag.setIntArray("slots", slots);
        tag.setIntArray("counts", counts);
        CointNetwork.send(player, "trade", tag);
    }

    public static NBTTagList stacks(ItemStack[] stacks) {
        NBTTagList result = new NBTTagList();
        for (ItemStack stack : stacks) result.appendTag(LegacyItems.write(stack));
        return result;
    }
}
