package com.coint.recipes;

import com.lowdragmc.lowdraglib.client.model.custommodel.ICTMPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

/** GT-style casing blocks for the three COINT multiblocks. */
public final class CointRecipeBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, CointRecipesMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CointRecipesMod.MOD_ID);

    public static final RegistryObject<Block> PHOTONIC_LOOM_CASING = BLOCKS.register(
            "photonic_loom_casing",
            () -> new CtmCasingBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(8F, 12F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops(),
                    () -> CointRecipeMachines.photonicLoom().get()));
    public static final RegistryObject<Item> PHOTONIC_LOOM_CASING_ITEM = ITEMS.register(
            "photonic_loom_casing",
            () -> new BlockItem(PHOTONIC_LOOM_CASING.get(), new Item.Properties()));

    public static final RegistryObject<Block> SPACETIME_COMPRESSION_CASING = BLOCKS.register(
            "spacetime_compression_casing",
            () -> new CtmCasingBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(50F, 1200F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops(),
                    () -> CointRecipeMachines.spacetimeCompressionChamber().get()));
    public static final RegistryObject<Item> SPACETIME_COMPRESSION_CASING_ITEM = ITEMS.register(
            "spacetime_compression_casing",
            () -> new BlockItem(SPACETIME_COMPRESSION_CASING.get(), new Item.Properties()));

    public static final RegistryObject<Block> STARGATE_FOUNDRY_CASING = BLOCKS.register(
            "stargate_foundry_casing",
            () -> new CtmCasingBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5F, 6F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops(),
                    () -> CointRecipeMachines.stargateFoundry().get()));
    public static final RegistryObject<Item> STARGATE_FOUNDRY_CASING_ITEM = ITEMS.register(
            "stargate_foundry_casing",
            () -> new BlockItem(STARGATE_FOUNDRY_CASING.get(), new Item.Properties()));

    /**
     * Casing that also connects its CTM edges to the matching controller block,
     * so the controller does not draw a frame against the wall.
     */
    public static final class CtmCasingBlock extends Block implements ICTMPredicate {
        private final Supplier<Block> controller;

        CtmCasingBlock(BlockBehaviour.Properties properties, Supplier<Block> controller) {
            super(properties);
            this.controller = controller;
        }

        @Override
        public boolean isConnected(BlockAndTintGetter level, BlockState state, BlockPos pos,
                                   BlockState neighborState, BlockPos neighborPos, Direction face) {
            Block ctrl = controller.get();
            return neighborState.is(this) || (ctrl != null && neighborState.is(ctrl));
        }
    }

    private static boolean initialized;

    private CointRecipeBlocks() {}

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }
}
