package com.coint.recipes;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** GT-style casing blocks for the three COINT multiblocks. */
public final class CointRecipeBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, CointRecipesMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CointRecipesMod.MOD_ID);

    public static final RegistryObject<Block> PHOTONIC_LOOM_CASING = BLOCKS.register(
            "photonic_loom_casing",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(8F, 12F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> PHOTONIC_LOOM_CASING_ITEM = ITEMS.register(
            "photonic_loom_casing",
            () -> new BlockItem(PHOTONIC_LOOM_CASING.get(), new Item.Properties()));

    public static final RegistryObject<Block> SPACETIME_COMPRESSION_CASING = BLOCKS.register(
            "spacetime_compression_casing",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(50F, 1200F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> SPACETIME_COMPRESSION_CASING_ITEM = ITEMS.register(
            "spacetime_compression_casing",
            () -> new BlockItem(SPACETIME_COMPRESSION_CASING.get(), new Item.Properties()));

    public static final RegistryObject<Block> STARGATE_FOUNDRY_CASING = BLOCKS.register(
            "stargate_foundry_casing",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5F, 6F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Item> STARGATE_FOUNDRY_CASING_ITEM = ITEMS.register(
            "stargate_foundry_casing",
            () -> new BlockItem(STARGATE_FOUNDRY_CASING.get(), new Item.Properties()));

    private static boolean initialized;

    private CointRecipeBlocks() {}

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }
}
