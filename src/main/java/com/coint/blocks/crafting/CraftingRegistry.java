package com.coint.blocks.crafting;

import com.coint.blocks.core.CointBlocksMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Registration for the Synthesis Horizon workbenches.
 *
 * <p>Everything lives in the {@code coint_blocks} namespace and is attached to the
 * shared mod bus from {@link CointBlocksMod#init(IEventBus)}, so no extra mod entry
 * or {@code mods.toml} edit is required.</p>
 */
public final class CraftingRegistry {
    public static final String MOD_ID = CointBlocksMod.MOD_ID;

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MOD_ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);

    public static final List<RegistryObject<Item>> WORKBENCH_ITEMS = new ArrayList<>();
    public static final List<RegistryObject<Item>> AUTO_WORKBENCH_ITEMS = new ArrayList<>();

    public static final RegistryObject<Block> PHOTONIC_WORKBENCH =
            workbench("photonic_workbench", 9, MapColor.COLOR_CYAN, 3);
    public static final RegistryObject<Block> SPACETIME_WORKBENCH =
            workbench("spacetime_workbench", 11, MapColor.COLOR_PURPLE, 5);
    public static final RegistryObject<Block> CONTINUUM_WORKBENCH =
            workbench("continuum_workbench", 13, MapColor.GOLD, 7);

    public static final RegistryObject<Item> PHOTONIC_WORKBENCH_ITEM = WORKBENCH_ITEMS.get(0);
    public static final RegistryObject<Item> SPACETIME_WORKBENCH_ITEM = WORKBENCH_ITEMS.get(1);
    public static final RegistryObject<Item> CONTINUUM_WORKBENCH_ITEM = WORKBENCH_ITEMS.get(2);

    // AE2-connected auto-workbenches: one dedicated block per workbench tier.
    public static final RegistryObject<Block> ME_PHOTONIC_WORKBENCH =
            meWorkbench("me_photonic_workbench", 9, MapColor.COLOR_CYAN, 3);
    public static final RegistryObject<Block> ME_SPACETIME_WORKBENCH =
            meWorkbench("me_spacetime_workbench", 11, MapColor.COLOR_PURPLE, 5);
    public static final RegistryObject<Block> ME_CONTINUUM_WORKBENCH =
            meWorkbench("me_continuum_workbench", 13, MapColor.GOLD, 7);

    public static final RegistryObject<Item> ME_PHOTONIC_WORKBENCH_ITEM = AUTO_WORKBENCH_ITEMS.get(0);
    public static final RegistryObject<Item> ME_SPACETIME_WORKBENCH_ITEM = AUTO_WORKBENCH_ITEMS.get(1);
    public static final RegistryObject<Item> ME_CONTINUUM_WORKBENCH_ITEM = AUTO_WORKBENCH_ITEMS.get(2);

    public static final RegistryObject<Item> WORKBENCH_PATTERN_ITEM = ITEMS.register(
            "workbench_pattern",
            () -> new WorkbenchPatternItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<BlockEntityType<MEAtomicWorkbenchBlockEntity>> ME_WORKBENCH_BE =
            BLOCK_ENTITIES.register("me_workbench", () -> BlockEntityType.Builder.of(
                    MEAtomicWorkbenchBlockEntity::new,
                    ME_PHOTONIC_WORKBENCH.get(),
                    ME_SPACETIME_WORKBENCH.get(),
                    ME_CONTINUUM_WORKBENCH.get()).build(null));

    public static final RegistryObject<MenuType<SynthesisWorkbenchMenu>> WORKBENCH_MENU =
            MENUS.register("synthesis_workbench", () -> IForgeMenuType.create(
                    (windowId, inventory, data) -> new SynthesisWorkbenchMenu(
                            windowId, inventory, data.readVarInt(), data.readBlockPos())));

    public static final RegistryObject<RecipeType<?>> EXTREME_CRAFTING =
            RECIPE_TYPES.register("extreme_crafting", () -> new RecipeType<>() {
                @Override
                public String toString() {
                    return MOD_ID + ":extreme_crafting";
                }
            });

    public static final RegistryObject<RecipeSerializer<?>> EXTREME_SHAPED_SERIALIZER =
            RECIPE_SERIALIZERS.register("extreme_shaped", SynthesisShapedRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<?>> EXTREME_SHAPELESS_SERIALIZER =
            RECIPE_SERIALIZERS.register("extreme_shapeless", SynthesisShapelessRecipe.Serializer::new);

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("synthesis", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.coint_blocks.synthesis"))
                    .icon(() -> new ItemStack(PHOTONIC_WORKBENCH_ITEM.get()))
                    .displayItems((params, output) -> {
                        for (RegistryObject<Item> item : WORKBENCH_ITEMS) {
                            output.accept(item.get());
                        }
                        for (RegistryObject<Item> item : AUTO_WORKBENCH_ITEMS) {
                            output.accept(item.get());
                        }
                        output.accept(WORKBENCH_PATTERN_ITEM.get());
                    })
                    .build());

    private static boolean initialized;

    private CraftingRegistry() {}

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;

        // Recipes larger than 3x3 are parsed by the vanilla shaped/shapeless serializers
        // used by our wrappers. Forge's default cap is 3; raise it before recipe loading.
        // This only raises the limit, so ordinary 3x3 crafting is unaffected.
        ShapedRecipe.setCraftingSize(13, 13);

        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
        MENUS.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    @SuppressWarnings("unchecked")
    public static RecipeType<CraftingRecipe> craftingType() {
        return (RecipeType<CraftingRecipe>) EXTREME_CRAFTING.get();
    }

    private static RegistryObject<Block> workbench(String name, int tier, MapColor color, int light) {
        RegistryObject<Block> block = BLOCKS.register(name,
                () -> new SynthesisWorkbenchBlock(tier, name,
                        BlockBehaviour.Properties.of()
                                .mapColor(color)
                                .strength(6.0F, 12.0F)
                                .sound(SoundType.METAL)
                                .lightLevel(state -> light)));
        RegistryObject<Item> item = ITEMS.register(name,
                () -> new BlockItem(block.get(), new Item.Properties()));
        WORKBENCH_ITEMS.add(item);
        return block;
    }

    private static RegistryObject<Block> meWorkbench(String name, int tier, MapColor color, int light) {
        RegistryObject<Block> block = BLOCKS.register(name,
                () -> new MEAtomicWorkbenchBlock(tier, name,
                        BlockBehaviour.Properties.of()
                                .mapColor(color)
                                .strength(8.0F, 16.0F)
                                .sound(SoundType.METAL)
                                .lightLevel(state -> light)));
        RegistryObject<Item> item = ITEMS.register(name,
                () -> new MEAtomicWorkbenchItem(block.get(), new Item.Properties(), tier));
        AUTO_WORKBENCH_ITEMS.add(item);
        return block;
    }

    public static String blockIdForTier(int tier) {
        return switch (tier) {
            case 9 -> "photonic_workbench";
            case 11 -> "spacetime_workbench";
            case 13 -> "continuum_workbench";
            default -> throw new IllegalArgumentException("Unknown workbench tier: " + tier);
        };
    }
}
