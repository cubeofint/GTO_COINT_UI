package com.coint.blocks.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * COINT Blocks: seasonal decoration, shipped inside the COINT UI jar with its own
 * {@code coint_blocks} namespace (same pattern as coint_cosmetics / coint_economy).
 */
public final class CointBlocksMod {
    public static final String MOD_ID = "coint_blocks";

    /**
     * Decorative blocks are enabled together with their own creative tab (no recipes are
     * registered: the blocks are creative-only decor until a recipe pass is approved).
     */
    public static final boolean ENABLED = true;

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("decor", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MOD_ID))
                    .icon(() -> new ItemStack(ModBlocks.SNOW_GLOBE.get()))
                    .displayItems((params, output) -> {
                        for (RegistryObject<net.minecraft.world.item.Item> item
                                : ModBlocks.ITEM_ORDER) {
                            output.accept(item.get());
                        }
                    })
                    .build());

    private CointBlocksMod() {}

    public static void init(IEventBus modBus) {
        if (!ENABLED || initialized) return;
        initialized = true;
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.ITEMS.register(modBus);
        ModBlocks.BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        com.coint.blocks.crafting.CraftingRegistry.init(modBus);
        com.coint.blocks.crafting.WorkbenchPatternNetwork.register();
    }

    private static boolean initialized;
}
