package com.coint.ui.npc;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;
import net.minecraftforge.oredict.OreDictionary;

import com.coint.economy.api.GluonApi;
import com.coint.ui.data.Achievements;
import com.coint.ui.data.BpData;
import com.coint.ui.data.Quests;
import com.coint.ui.data.Wallet;
import com.coint.ui.discord.DiscordLog;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.forge.PlayerData;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.CointNetwork;

public final class NpcQuests {

    private static final String KEY = "coint_npc_contracts";
    private static final int SLOTS = 5;

    private NpcQuests() {}

    private static int picks(EntityPlayerMP player) {
        return BpData.isPremium(player) ? 5 : 3;
    }

    public static GtnhNpc find(EntityPlayerMP player, int entityId) {
        Entity entity = player.worldObj.getEntityByID(entityId);
        return entity instanceof GtnhNpc npc && !npc.isDead && npc.isBoard() && player.getDistanceSqToEntity(npc) <= 64D
            ? npc
            : null;
    }

    private static NBTTagCompound board(EntityPlayerMP player, String id) {
        String key = NpcKind.key(id);
        NBTTagCompound root = PlayerData.section(player, KEY);
        NBTTagCompound board = root.getCompoundTag(key);
        String day = Quests.dayKey();
        if (day.equals(board.getString("day"))) return board;
        int salt = root.getInteger("salt");
        board = new NBTTagCompound();
        board.setString("day", day);
        int era = NpcTiers.of(player);
        List<ContractDef> choices = new ArrayList<>(ContractStore.offers(id, era));
        if (choices.isEmpty()) choices = new ArrayList<>(ContractStore.offers(id, 0));
        NBTTagList list = new NBTTagList();
        Random random = new Random(
            player.getUniqueID()
                .getLeastSignificantBits() ^ (long) (day + key + salt).hashCode() << 32);
        while (list.tagCount() < SLOTS && !choices.isEmpty()) {
            int total = choices.stream()
                .mapToInt(def -> def.weight)
                .sum();
            int index = random.nextInt(total);
            for (int i = 0; i < choices.size(); i++) {
                index -= choices.get(i).weight;
                if (index >= 0) continue;
                list.appendTag(new NBTTagString(choices.remove(i).id));
                break;
            }
        }
        board.setTag("deck", list);
        root.setTag(key, board);
        return board;
    }

    public static void reset(EntityPlayerMP player, String id) {
        NBTTagCompound root = PlayerData.section(player, KEY);
        int salt = root.getInteger("salt") + 1;
        if (id == null) {
            PlayerData.persisted(player)
                .removeTag(KEY);
            root = PlayerData.section(player, KEY);
        } else {
            root.removeTag(NpcKind.key(id));
        }
        root.setInteger("salt", salt);
    }

    public static void send(EntityPlayerMP player, GtnhNpc npc) {
        NBTTagCompound board = board(player, npc.board());
        int revealed = board.getInteger("revealed");
        int done = board.getInteger("done");
        NBTTagList ids = board.getTagList("deck", 8);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("entity", npc.getEntityId());
        tag.setString("npc", npc.board());
        tag.setString("tier", NpcTiers.name(NpcTiers.of(player)));
        tag.setInteger("left", Math.max(0, picks(player) - Integer.bitCount(revealed)));
        NBTTagList rows = new NBTTagList();
        for (int i = 0; i < ids.tagCount(); i++) {
            NBTTagCompound row = new NBTTagCompound();
            row.setInteger("slot", i);
            boolean open = (revealed & 1 << i) != 0;
            row.setBoolean("revealed", open);
            row.setBoolean("done", (done & 1 << i) != 0);
            ContractDef def = open ? ContractStore.get(ids.getStringTagAt(i)) : null;
            if (def != null) {
                row.setString("title", def.title);
                row.setString("description", def.description);
                row.setString("tier", def.minEra);
                row.setInteger("xp", def.xp);
                row.setInteger("gluons", def.gluons);
                NBTTagList requirements = new NBTTagList();
                for (ContractDef.Requirement req : def.requirements) {
                    NBTTagCompound line = new NBTTagCompound();
                    ItemStack stack = ContractStore.parseStack(req.stack);
                    line.setString(
                        "title",
                        ContractStore.isFluid(req) ? req.fluid + " (mB)"
                            : stack == null ? req.stack : stack.getDisplayName());
                    line.setInteger("need", req.amount);
                    line.setInteger("have", count(player.inventory.mainInventory, req));
                    requirements.appendTag(line);
                }
                row.setTag("requirements", requirements);
            }
            rows.appendTag(row);
        }
        tag.setTag("entries", rows);
        CointNetwork.send(player, "npc", tag);
    }

    public static void select(EntityPlayerMP player, GtnhNpc npc, int slot, boolean claim) {
        NBTTagCompound board = board(player, npc.board());
        NBTTagList ids = board.getTagList("deck", 8);
        if (slot < 0 || slot >= ids.tagCount() || slot >= SLOTS) return;
        int flag = 1 << slot;
        int revealed = board.getInteger("revealed");
        if (!claim && (revealed & flag) == 0) {
            if (Integer.bitCount(revealed) >= picks(player)) {
                BpNetwork.notice(player, "На сегодня все открытия использованы.");
            } else {
                board.setInteger("revealed", revealed | flag);
            }
        } else if (claim && (revealed & flag) != 0 && (board.getInteger("done") & flag) == 0) {
            ContractDef def = ContractStore.get(ids.getStringTagAt(slot));
            if (def != null && NpcTiers.index(def.minEra) <= NpcTiers.of(player)) {
                String error = award(player, def);
                if (error == null) {
                    board.setInteger("done", board.getInteger("done") | flag);
                    BpNetwork.notice(player, "Контракт выполнен: " + def.title);
                } else {
                    BpNetwork.notice(player, error);
                }
            }
        }
        send(player, npc);
    }

    private static String award(EntityPlayerMP player, ContractDef def) {
        ItemStack[] next = LegacyItems.inventory(player);
        for (ContractDef.Requirement req : def.requirements) {
            if (!consume(next, req)) return "Не хватает предметов или подходящих ёмкостей.";
        }
        for (String reward : def.rewardItems) {
            if (!LegacyItems.insert(next, ContractStore.parseStack(reward))) return "Инвентарь заполнен.";
        }
        if (def.gluons > 0 && !GluonApi.credit(player.getUniqueID(), 1000L * def.gluons, "contract")) {
            return "Не удалось начислить награду на кошелёк.";
        }
        LegacyItems.setInventory(player, next);
        BpData.addXp(player, def.xp);
        Achievements.add(player, Quests.Metric.CONTRACTS, 1);
        BpNetwork.sync(player);
        Wallet.pushBalance(player);
        DiscordLog.quests(
            "Контракт выполнен",
            player.getCommandSenderName() + ": " + def.title + "\nXP: " + def.xp + " · Глюоны: " + def.gluons);
        return null;
    }

    private static boolean consume(ItemStack[] next, ContractDef.Requirement req) {
        int left = req.amount;
        if (!ContractStore.isFluid(req)) {
            for (int i = 0; i < next.length && left > 0; i++) {
                if (!matches(next[i], req.stack)) continue;
                int taken = Math.min(next[i].stackSize, left);
                next[i] = LegacyItems.copy(next[i], next[i].stackSize - taken);
                left -= taken;
            }
            return left == 0;
        }
        Fluid wanted = fluid(req.fluid);
        if (wanted == null) return false;
        List<ItemStack> leftovers = new ArrayList<>();
        for (int i = 0; i < next.length && left > 0; i++) {
            while (!LegacyItems.empty(next[i]) && left > 0) {
                ItemStack one = LegacyItems.copy(next[i], 1);
                FluidStack stored = contained(one);
                if (stored == null || stored.getFluid() != wanted || stored.amount <= 0) break;
                if (one.getItem() instanceof IFluidContainerItem tank) {
                    FluidStack removed = tank.drain(one, left, true);
                    if (removed == null || removed.getFluid() != wanted || removed.amount <= 0) break;
                    left -= removed.amount;
                    if (!LegacyItems.empty(one)) leftovers.add(one);
                } else {
                    if (stored.amount > left) break;
                    ItemStack drained = FluidContainerRegistry.drainFluidContainer(one);
                    if (!LegacyItems.empty(drained)) leftovers.add(drained);
                    left -= stored.amount;
                }
                next[i] = LegacyItems.copy(next[i], next[i].stackSize - 1);
            }
        }
        if (left != 0) return false;
        for (ItemStack stack : leftovers) if (!LegacyItems.insert(next, stack)) return false;
        return true;
    }

    private static int count(ItemStack[] slots, ContractDef.Requirement req) {
        long total = 0;
        for (ItemStack stack : slots) {
            if (LegacyItems.empty(stack)) continue;
            if (ContractStore.isFluid(req)) {
                FluidStack stored = contained(LegacyItems.copy(stack, 1));
                if (stored != null && stored.getFluid() == fluid(req.fluid))
                    total += (long) stored.amount * stack.stackSize;
            } else if (matches(stack, req.stack)) {
                total += stack.stackSize;
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    private static boolean matches(ItemStack stack, String requirement) {
        if (LegacyItems.empty(stack)) return false;
        if (ContractStore.isOre(requirement)) {
            String wanted = requirement.substring(4);
            for (int id : OreDictionary.getOreIDs(stack)) if (wanted.equals(OreDictionary.getOreName(id))) return true;
            return false;
        }
        return LegacyItems.matches(stack, ContractStore.parseStack(requirement));
    }

    static Fluid fluid(String id) {
        if (id == null || id.isBlank()) return null;
        Fluid exact = FluidRegistry.getFluid(id);
        return exact != null || !id.contains(":") ? exact : FluidRegistry.getFluid(id.substring(id.indexOf(':') + 1));
    }

    private static FluidStack contained(ItemStack stack) {
        if (stack.getItem() instanceof IFluidContainerItem tank) return tank.getFluid(stack);
        return FluidContainerRegistry.getFluidForFilledItem(stack);
    }
}
