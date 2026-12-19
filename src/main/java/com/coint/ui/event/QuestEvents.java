package com.coint.ui.event;

import com.coint.ui.data.Quests;
import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.tags.BlockTags;
import net.minecraftforge.common.Tags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.event.entity.living.AnimalTameEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Counts everything the quests ask for. Server side only. */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class QuestEvents {
    private static final Map<UUID, Double> RUN_BUFFER = new HashMap<>();
    /** Last known position per player: xOld/yOld can be unreliable for server players. */
    private static final Map<UUID, double[]> LAST_POS = new HashMap<>();
    private static final Map<UUID, Long> CHEST_COOLDOWN = new HashMap<>();

    private QuestEvents() {}

    /** Quest progress and lifetime achievement progress always move together. */
    private static void both(ServerPlayer player, Quests.Metric metric, int amount) {
        Quests.add(player, metric, amount);
        com.coint.ui.data.Achievements.add(player, metric, amount);
    }

    private static boolean gtLikeNamespace(String ns) {
        return !"minecraft".equals(ns) && (ns.contains("gt") || ns.contains("greg"));
    }

    /** Drums can be emptied and recrafted in a loop; they must not feed craft/master counters. */
    private static boolean isRecraftableDrum(ResourceLocation key) {
        if (key == null || !gtLikeNamespace(key.getNamespace())) return false;
        return key.getPath().contains("drum");
    }

    private static boolean isNonMachineGtBlock(ResourceLocation key, String hoverName) {
        String path = key.getPath();
        if (path.contains("casing") || path.contains("hull") || path.contains("drum")
                || path.contains("crate") || path.contains("barrel") || path.contains("hatch")
                || path.contains("bus") || path.contains("pipe") || path.contains("cable")
                || path.contains("wire") || path.contains("cover")) {
            return true;
        }
        if (hoverName == null) return false;
        String name = hoverName.toLowerCase(Locale.ROOT);
        return name.contains("casing") || name.contains("hull") || name.contains("drum")
                || name.contains("корпус") || name.contains("оболочк") || name.contains("бочк")
                || name.contains("ящик");
    }

    /**
     * Counts only actual GregTech machines, not every block from a GT namespace
     * (drums, casings, hulls, cables, etc.). GTCEu/GTOCore machines use MetaMachineBlock;
     * the id/name checks cover addon machine blocks that do not extend it.
     */
    private static boolean isGregTechMachine(ItemStack stack, ResourceLocation key) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) return false;
        if (!gtLikeNamespace(key.getNamespace())) return false;
        String hoverName = stack.getHoverName().getString();
        if (isNonMachineGtBlock(key, hoverName)) return false;
        if (blockItem.getBlock() instanceof MetaMachineBlock) return true;
        if (key.getPath().contains("machine")) return true;
        String name = hoverName.toLowerCase(Locale.ROOT);
        return name.contains("machine") || name.contains("mechanism")
                || name.contains("машин") || name.contains("механизм");
    }

    /* ------------------------------------------------------------- gathering */

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (player.isCreative()) return;

        BlockState state = event.getState();
        both(player, Quests.Metric.BLOCKS, 1);

        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        String path = key == null ? "" : key.getPath();
        boolean ore = state.is(Tags.Blocks.ORES) || path.contains("ore");
        if (ore) {
            both(player, Quests.Metric.ORES, 1);
            if (key != null && !"minecraft".equals(key.getNamespace())) {
                both(player, Quests.Metric.GT_ORES, 1);
            }
        }
        if (state.is(BlockTags.LOGS)) both(player, Quests.Metric.WOOD, 1);
        // GT diamonds drop raw diamond from gtceu diamond ore; accept any *diamond*ore* block id.
        if (path.contains("diamond") && path.contains("ore")) both(player, Quests.Metric.DIAMOND, 1);
        if (state.getBlock() instanceof CropBlock) both(player, Quests.Metric.HARVEST, 1);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative()) return;
        both(player, Quests.Metric.PLACED, 1);
        if (event.getPlacedBlock().getBlock() instanceof CropBlock) {
            both(player, Quests.Metric.PLANT, 1);
        }
    }

    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getItem();
        if (stack.isEmpty()) return;
        if (stack.getItem() instanceof PotionItem) {
            both(player, Quests.Metric.DRUNK, 1);
        } else if (stack.isEdible()) {
            both(player, Quests.Metric.EATEN, 1);
        }
    }

    @SubscribeEvent
    public static void onTame(AnimalTameEvent event) {
        if (event.getTamer() instanceof ServerPlayer player) {
            both(player, Quests.Metric.TAME, 1);
        }
    }

    @SubscribeEvent
    public static void onRepair(AnvilRepairEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            both(player, Quests.Metric.REPAIR, 1);
        }
    }

    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            both(player, Quests.Metric.TRADE, 1);
        }
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        var victim = event.getEntity();
        if (victim instanceof Player) return;

        both(player, Quests.Metric.KILLS, 1);
        if (victim instanceof Monster) both(player, Quests.Metric.HOSTILE, 1);
        if (victim instanceof Animal) both(player, Quests.Metric.ANIMALS, 1);
        if (victim instanceof Zombie) both(player, Quests.Metric.ZOMBIE, 1);
        if (victim instanceof Skeleton) both(player, Quests.Metric.SKELETON, 1);
        if (victim instanceof Creeper) both(player, Quests.Metric.CREEPER, 1);
        if (victim.getMaxHealth() >= 50F) both(player, Quests.Metric.BOSS, 1);
    }

    @SubscribeEvent
    public static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getCrafting();
        if (stack.isEmpty()) return;
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key != null && isRecraftableDrum(key)) return;
        int count = Math.max(1, stack.getCount());

        both(player, Quests.Metric.CRAFT, count);

        if (key == null) return;
        String ns = key.getNamespace();
        String path = key.getPath();

        if ("gtmthings".equals(ns) && "creative_laser_hatch".equals(path)) {
            com.coint.ui.data.Achievements.graduated(player);
        }

        if (isGregTechMachine(stack, key)) {
            both(player, Quests.Metric.MACHINES, count);
        }
        if (path.contains("plate") || path.contains("wire")) {
            both(player, Quests.Metric.PLATES, count);
        }
        var item = stack.getItem();
        if (stack.is(Tags.Items.TOOLS) || item instanceof DiggerItem || item instanceof SwordItem
                || item instanceof HoeItem || item instanceof ShearsItem) {
            both(player, Quests.Metric.TOOLS, count);
        }
        if (item instanceof ArmorItem) {
            both(player, Quests.Metric.ARMOR, count);
        }
        if (item instanceof PotionItem) {
            both(player, Quests.Metric.POTIONS, count);
        }
    }

    @SubscribeEvent
    public static void onSmelt(PlayerEvent.ItemSmeltedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getSmelting();
        if (stack.isEmpty()) return;
        both(player, Quests.Metric.SMELT, 1);
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key != null && key.getPath().endsWith("_ingot")) {
            both(player, Quests.Metric.INGOTS, 1);
        }
    }

    @SubscribeEvent
    public static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getStack();
        if (!stack.isEmpty() && stack.isEdible()) {
            both(player, Quests.Metric.FOOD, Math.max(1, stack.getCount()));
        }
    }

    /** Only real storage counts: opening a GT machine must not farm the quest. */
    @SubscribeEvent
    public static void onChest(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getLevel().isClientSide()) return;
        var be = event.getLevel().getBlockEntity(event.getPos());
        if (!(be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity
                || be instanceof ShulkerBoxBlockEntity)) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = CHEST_COOLDOWN.get(player.getUUID());
        if (last != null && now - last < 3000L) return;
        CHEST_COOLDOWN.put(player.getUUID(), now);
        both(player, Quests.Metric.CHESTS, 1);
    }

    @SubscribeEvent
    public static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        both(player, Quests.Metric.FISH, 1);
    }

    /* ------------------------------------------------------------------ ticks */

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        if (player.level().isClientSide()) return;

        // distance: compare against our own last position, teleports ignored
        UUID id = player.getUUID();
        double px = player.getX();
        double pz = player.getZ();
        double[] last = LAST_POS.get(id);
        if (last == null) {
            LAST_POS.put(id, new double[]{px, pz});
        } else {
            double dx = px - last[0];
            double dz = pz - last[1];
            double d = Math.sqrt(dx * dx + dz * dz);
            last[0] = px;
            last[1] = pz;
            if (d > 0.005D && d < 32D) {
                double buf = RUN_BUFFER.getOrDefault(id, 0D) + d;
                int whole = (int) buf;
                if (whole > 0) {
                    if (player.getVehicle() != null) {
                        both(player, Quests.Metric.MOUNTED, whole);
                    } else {
                        both(player, Quests.Metric.RUN, whole);
                    }
                    buf -= whole;
                }
                RUN_BUFFER.put(id, buf);
            }
        }

        // depth and biomes are cheap enough on a 1 s / 2 s cadence
        if (player.tickCount % 20 == 0 && player.getY() <= Quests.DEEP_Y) {
            both(player, Quests.Metric.DEPTH, 1);
        }
        if (player.tickCount % 20 == 0
                && player.level().dimension() == net.minecraft.world.level.Level.NETHER) {
            both(player, Quests.Metric.NETHER_TIME, 1);
        }
        if (player.tickCount % 40 == 0) {
            player.level().getBiome(player.blockPosition()).unwrapKey()
                    .ifPresent(key -> Quests.biome(player, key.location().toString()));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        RUN_BUFFER.remove(event.getEntity().getUUID());
        LAST_POS.remove(event.getEntity().getUUID());
        CHEST_COOLDOWN.remove(event.getEntity().getUUID());
    }
}
