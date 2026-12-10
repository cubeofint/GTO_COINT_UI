package com.coint.blocks.stargate;

import com.coint.blocks.core.CointBlocksMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Block / item / block-entity registry for the Stargate controller. */
public final class StargateRegistry {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, CointBlocksMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CointBlocksMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, CointBlocksMod.MOD_ID);

    public static final RegistryObject<Block> CONTROLLER = BLOCKS.register("stargate",
            () -> new StargateControllerBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)
                    .strength(5F, 6F)
                    .noOcclusion()
                    .isViewBlocking((state, level, pos) -> false)));

    public static final RegistryObject<Item> CONTROLLER_ITEM = ITEMS.register("stargate",
            () -> new BlockItem(CONTROLLER.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<?>> CONTROLLER_BE = BLOCK_ENTITIES.register(
            "stargate",
            () -> BlockEntityType.Builder.of(StargateControllerBlockEntity::new, CONTROLLER.get())
                    .build(null));

    /** Invisible collision shell that replaces the structure while the gate is assembled. */
    public static final RegistryObject<Block> SHELL = BLOCKS.register("stargate_shell",
            () -> new StargateShellBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)
                    .strength(2F, 6F)
                    .noOcclusion()
                    .noLootTable()));

    public static final RegistryObject<BlockEntityType<?>> SHELL_BE = BLOCK_ENTITIES.register(
            "stargate_shell",
            () -> BlockEntityType.Builder.of(StargateShellBlockEntity::new, SHELL.get())
                    .build(null));

    private static boolean registered;

    private StargateRegistry() {}

    public static synchronized void init(IEventBus modBus) {
        if (registered) return;
        registered = true;
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
