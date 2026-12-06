package com.coint.ui.event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockLog;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.IBossDisplayData;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.server.MinecraftServer;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.MathHelper;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerUseItemEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.oredict.OreDictionary;

import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.economy.pricecalc.GtnhPrices;
import com.coint.economy.trade.GtnhAeStock;
import com.coint.economy.trade.GtnhMarket;
import com.coint.ui.cases.CaseService;
import com.coint.ui.data.Achievements;
import com.coint.ui.data.BpData;
import com.coint.ui.data.Quests;
import com.coint.ui.data.Quests.Metric;
import com.coint.ui.data.TradeRequests;
import com.coint.ui.data.TradeSessions;
import com.coint.ui.data.Wallet;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.forge.LegacyServer;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.CointNetwork;
import com.coint.ui.network.ServerActions;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class CointEvents {

    private record Sample(int dimension, double x, double z, int fish) {}

    private static final Map<UUID, Sample> PREVIOUS = new HashMap<>();
    private static int ticker;

    public static void clear() {
        PREVIOUS.clear();
        ticker = 0;
        TradeRequests.clear();
        TradeSessions.clear();
        GtnhAeStock.clear();
        ServerActions.clear();
        Quests.takeDirty();
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP player)) return;
        BpData.ensureFirstJoin(player);
        BpNetwork.sync(player);
        BpNetwork.sendRewards(player);
        BpNetwork.sendQuests(player);
        Wallet.pushBalance(player);
        CaseService.send(player);
        GtnhPrices.sendPublic(player);
        CosmeticOwnership.send(player);
        equipment(player);
    }

    @SubscribeEvent
    public void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP player) {
            PREVIOUS.remove(player.getUniqueID());
            BpNetwork.sync(player);
            equipment(player);
        }
    }

    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.player instanceof EntityPlayerMP player) {
            PREVIOUS.remove(player.getUniqueID());
            BpNetwork.sync(player);
            Wallet.pushBalance(player);
            equipment(player);
        }
    }

    private void equipment(EntityPlayerMP player) {
        for (EntityPlayerMP other : LegacyServer.players()) {
            if (other.dimension != player.dimension) continue;
            CosmeticOwnership.sendEquipment(player, other);
            if (player != other) CosmeticOwnership.sendEquipment(other, player);
        }
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.player instanceof EntityPlayerMP player)) return;
        PREVIOUS.remove(player.getUniqueID());
        TradeSessions.abort(player, "Игрок вышел. Обмен отменён.");
        GtnhMarket.forget(player);
        GtnhAeStock.forget(player);
        ServerActions.forget(player);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) return;
        CointNetwork.drain();
        TradeSessions.tick(server);
        GtnhPrices.tick();
        ticker = (ticker + 1) % 600;
        if (ticker % 20 != 0) return;
        TradeRequests.tick(server);
        for (EntityPlayerMP player : LegacyServer.players()) {
            if (ticker % 60 == 0 && !(player instanceof FakePlayer)) {
                if (BpData.addXp(player, 100) > 0) player.playSound("random.levelup", 1f, 1f);
                BpNetwork.sync(player);
            }
            if (!eligible(player)) continue;
            sample(player);
            Achievements.tick(player);
            for (Quests.Done reward : Quests.payout(player)) {
                BpNetwork.notice(player, Quests.metricName(reward.metric()) + ": +" + reward.xp() + " XP");
                BpNetwork.sync(player);
            }
        }
        for (UUID id : Quests.takeDirty()) {
            EntityPlayerMP player = LegacyServer.player(id);
            if (player != null) BpNetwork.sendQuests(player);
        }
    }

    private static boolean eligible(EntityPlayerMP player) {
        return !(player instanceof FakePlayer) && !player.capabilities.isCreativeMode && player.isEntityAlive();
    }

    private static void both(EntityPlayerMP player, Metric metric, int amount) {
        if (amount > 0 && eligible(player)) {
            Quests.add(player, metric, amount);
            Achievements.add(player, metric, amount);
        }
    }

    private static void sample(EntityPlayerMP player) {
        int x = MathHelper.floor_double(player.posX);
        int z = MathHelper.floor_double(player.posZ);
        Quests.biome(player, player.dimension + ":" + player.worldObj.getBiomeGenForCoords(x, z).biomeID);
        if (player.posY < Quests.DEEP_Y) both(player, Metric.DEPTH, 1);
        if (player.dimension == -1) both(player, Metric.NETHER_TIME, 1);
        if (player.ridingEntity != null) both(player, Metric.MOUNTED, 1);
        int fish = player.func_147099_x()
            .writeStat(StatList.fishCaughtStat);
        Sample old = PREVIOUS.put(player.getUniqueID(), new Sample(player.dimension, player.posX, player.posZ, fish));
        if (old == null) return;
        if (fish > old.fish) both(player, Metric.FISH, fish - old.fish);
        if (old.dimension == player.dimension && player.ridingEntity == null) {
            double distance = Math.hypot(player.posX - old.x, player.posZ - old.z);
            if (distance < 12.0D) both(player, Metric.RUN, (int) Math.round(distance));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void broke(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof EntityPlayerMP player)) return;
        both(player, Metric.BLOCKS, 1);
        String id = Block.blockRegistry.getNameForObject(event.block);
        if (id == null) id = "";
        ItemStack stack = new ItemStack(event.block, 1, event.blockMetadata);
        boolean ore = id.toLowerCase(java.util.Locale.ROOT)
            .contains("ore");
        if (!LegacyItems.empty(stack)) for (int type : OreDictionary.getOreIDs(stack)) {
            ore |= OreDictionary.getOreName(type)
                .startsWith("ore");
        }
        if (ore) both(player, Metric.ORES, 1);
        if (ore && id.startsWith("gregtech:")) both(player, Metric.GT_ORES, 1);
        if (event.block instanceof BlockLog) both(player, Metric.WOOD, 1);
        if (event.block instanceof BlockCrops && event.blockMetadata >= 7) both(player, Metric.HARVEST, 1);
        if (id.equals("minecraft:diamond_ore")) both(player, Metric.DIAMOND, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void placed(BlockEvent.PlaceEvent event) {
        if (!(event.player instanceof EntityPlayerMP player)) return;
        both(player, Metric.PLACED, 1);
        if (event.placedBlock instanceof BlockCrops) both(player, Metric.PLANT, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void death(LivingDeathEvent event) {
        if (event.entityLiving instanceof EntityPlayerMP victim) {
            PREVIOUS.remove(victim.getUniqueID());
            TradeSessions.abort(victim, "Игрок погиб. Обмен отменён.");
            Achievements.death(victim, event.source);
        }
        Entity attacker = event.source.getEntity();
        EntityLivingBase victim = event.entityLiving;
        if (!(attacker instanceof EntityPlayerMP player) || victim instanceof EntityPlayerMP) return;
        both(player, Metric.KILLS, 1);
        if (victim instanceof IMob) both(player, Metric.HOSTILE, 1);
        if (victim instanceof IBossDisplayData) both(player, Metric.BOSS, 1);
        if (victim instanceof EntityAnimal) both(player, Metric.ANIMALS, 1);
        if (victim instanceof EntityZombie) both(player, Metric.ZOMBIE, 1);
        if (victim instanceof EntitySkeleton) both(player, Metric.SKELETON, 1);
        if (victim instanceof EntityCreeper) both(player, Metric.CREEPER, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void used(PlayerUseItemEvent.Finish event) {
        if (!(event.entityPlayer instanceof EntityPlayerMP player) || LegacyItems.empty(event.item)) return;
        if (event.item.getItem() instanceof ItemFood) both(player, Metric.EATEN, 1);
        if (event.item.getItem() instanceof ItemPotion) both(player, Metric.DRUNK, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void repaired(AnvilRepairEvent event) {
        if (event.entityPlayer instanceof EntityPlayerMP player) both(player, Metric.REPAIR, 1);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void pickedBlock(PlayerInteractEvent event) {
        if (!(event.entityPlayer instanceof EntityPlayerMP player)) return;
        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK
            && event.world.getTileEntity(event.x, event.y, event.z) instanceof TileEntityChest) {
            both(player, Metric.CHESTS, 1);
        }
    }

    @SubscribeEvent
    public void crafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack stack = event.crafting;
        if (!(event.player instanceof EntityPlayerMP player) || LegacyItems.empty(stack)) return;
        both(player, Metric.CRAFT, stack.stackSize);
        if (stack.getItem() instanceof ItemFood) both(player, Metric.FOOD, stack.stackSize);
        if (stack.getItem() instanceof ItemArmor) both(player, Metric.ARMOR, stack.stackSize);
        if (stack.getItem() instanceof ItemSword || stack.getItem() instanceof ItemTool
            || stack.getItem() instanceof ItemHoe
            || stack.getItem() instanceof ItemShears) {
            both(player, Metric.TOOLS, stack.stackSize);
        }
        if (stack.getItem() instanceof ItemPotion) both(player, Metric.POTIONS, stack.stackSize);
        if (LegacyItems.id(stack)
            .startsWith("gregtech:gt.blockmachines")) both(player, Metric.MACHINES, stack.stackSize);
        for (int id : OreDictionary.getOreIDs(stack)) {
            if (OreDictionary.getOreName(id)
                .startsWith("plate")) {
                both(player, Metric.PLATES, stack.stackSize);
                break;
            }
        }
    }

    @SubscribeEvent
    public void smelted(PlayerEvent.ItemSmeltedEvent event) {
        if (!(event.player instanceof EntityPlayerMP player) || LegacyItems.empty(event.smelting)) return;
        both(player, Metric.SMELT, event.smelting.stackSize);
        for (int id : OreDictionary.getOreIDs(event.smelting)) {
            if (OreDictionary.getOreName(id)
                .startsWith("ingot")) {
                both(player, Metric.INGOTS, event.smelting.stackSize);
                break;
            }
        }
    }
}
