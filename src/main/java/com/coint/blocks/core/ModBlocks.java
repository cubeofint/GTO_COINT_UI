package com.coint.blocks.core;

import com.coint.blocks.base.PropBlock;
import com.coint.blocks.drill.ElectricDrillBlock;
import com.coint.blocks.drill.ElectricDrillBlockEntity;
import com.coint.blocks.newyear.StockingBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** Block and item registry for the decoration module. */
public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, CointBlocksMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CointBlocksMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, CointBlocksMod.MOD_ID);

    public static final List<RegistryObject<Item>> ITEM_ORDER = new ArrayList<>();

    private ModBlocks() {}


    // --- New Year decor: solid full-cube blocks ---------------------------

    public static final RegistryObject<Block> GIFT_WRAP_RED = register("gift_wrap_red",
            () -> new Block(props()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(0.5F)
                    .sound(SoundType.WOOL)));

    public static final RegistryObject<Block> GIFT_WRAP_GREEN = register("gift_wrap_green",
            () -> new Block(props()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(0.5F)
                    .sound(SoundType.WOOL)));

    public static final RegistryObject<Block> GIFT_WRAP_GOLD = register("gift_wrap_gold",
            () -> new Block(props()
                    .mapColor(MapColor.GOLD)
                    .strength(0.5F)
                    .sound(SoundType.WOOL)));

    public static final RegistryObject<Block> GINGERBREAD = register("gingerbread",
            () -> new Block(props()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(0.6F)
                    .sound(SoundType.WOOD)));

    public static final RegistryObject<Block> KNIT_SWEATER = register("knit_sweater",
            () -> new Block(props()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(0.4F)
                    .sound(SoundType.WOOL)));

    public static final RegistryObject<Block> FESTIVE_LIGHTS = register("festive_lights",
            () -> new Block(props()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(0.4F)
                    .sound(SoundType.GLASS)
                    .lightLevel(state -> 15)));

    public static final RegistryObject<Block> FROSTED_ICE = register("frosted_ice",
            () -> new Block(props()
                    .mapColor(MapColor.ICE)
                    .strength(0.4F)
                    .sound(SoundType.GLASS)
                    .friction(0.98F)));

    // --- New Year decor: small 3D props -----------------------------------

    public static final RegistryObject<Block> SNOW_GLOBE = register("snow_globe",
            () -> new PropBlock(props()
                    .mapColor(MapColor.ICE)
                    .strength(0.3F)
                    .sound(SoundType.GLASS)
                    .noOcclusion(),
                    Block.box(3.5D, 0.0D, 3.5D, 12.5D, 11.0D, 12.5D)));

    public static final RegistryObject<Block> CANDLE = register("candle",
            () -> new PropBlock(props()
                    .mapColor(MapColor.GOLD)
                    .strength(0.2F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 14)
                    .noOcclusion(),
                    Block.box(5.5D, 0.0D, 5.5D, 10.5D, 11.0D, 10.5D)));

    public static final RegistryObject<Block> STOCKING = register("stocking",
            () -> new StockingBlock(props()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(0.3F)
                    .sound(SoundType.WOOL)
                    .noOcclusion()));

    // --- Animated props ----------------------------------------------------

    public static final RegistryObject<Block> ELECTRIC_DRILL = register("electric_drill",
            () -> new ElectricDrillBlock(props()
                    .mapColor(MapColor.METAL)
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()));

    public static final RegistryObject<BlockEntityType<ElectricDrillBlockEntity>> ELECTRIC_DRILL_BE =
            BLOCK_ENTITIES.register("electric_drill",
                    () -> BlockEntityType.Builder.of(ElectricDrillBlockEntity::new, ELECTRIC_DRILL.get())
                            .build(null));

    private static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of();
    }

    private static RegistryObject<Block> register(String name, Supplier<Block> supplier) {
        return register(name, supplier, block -> new BlockItem(block, new Item.Properties()));
    }

    private static RegistryObject<Block> register(String name, Supplier<Block> supplier,
                                                  Function<Block, Item> itemFactory) {
        RegistryObject<Block> block = BLOCKS.register(name, supplier);
        RegistryObject<Item> item = ITEMS.register(name, () -> itemFactory.apply(block.get()));
        ITEM_ORDER.add(item);
        return block;
    }
}
