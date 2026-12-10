package com.coint.ui.stargate;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Blocks of the Stargate multiblock.
 *
 * <p>The ring itself is built from {@link #CASING}; when the structure forms every casing switches
 * to {@code formed=true} and stops rendering, so the GeckoLib gate model can take its place.</p>
 */
public final class StargateBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, "coint_ui");
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, "coint_ui");

    public static final RegistryObject<Block> CASING = BLOCKS.register("stargate_casing",
            () -> new StargateCasingBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)
                    .strength(5F, 6F)
                    .noOcclusion()
                    .isViewBlocking((state, level, pos) -> false)));

    public static final RegistryObject<Item> CASING_ITEM = ITEMS.register("stargate_casing",
            () -> new BlockItem(CASING.get(), new Item.Properties()));

    private static boolean registered;

    private StargateBlocks() {}

    public static synchronized void register(IEventBus modBus) {
        if (registered) return;
        registered = true;
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }
}
