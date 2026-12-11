package com.coint.recipes;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * Third logical mod in the COINT jar: endgame resources and machines for the Stargate.
 *
 * <p>Like {@code coint_blocks}, this entry has no separate {@code @Mod} class: it is
 * initialised from {@code CointUiMod} and uses its own registry namespace.</p>
 */
public final class CointRecipesMod {
    public static final String MOD_ID = "coint_recipes";

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("items", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MOD_ID))
                    .icon(() -> new ItemStack(CointRecipeItems.PHOTONIC_LATTICE.get()))
                    .displayItems((params, output) -> {
                        for (RegistryObject<net.minecraft.world.item.Item> item
                                : CointRecipeItems.ORDER) {
                            output.accept(item.get());
                        }
                        output.accept(com.coint.blocks.stargate.StargateRegistry.CONTROLLER_ITEM.get());
                        output.accept(com.coint.blocks.stargate.StargateRegistry.CASING_ITEM.get());
                        var gate = com.coint.blocks.stargate.StargateRegistration.gate();
                        if (gate != null) {
                            output.accept(gate.asItem());
                        }
                    })
                    .build());

    private static boolean initialized;

    private CointRecipesMod() {}

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;
        CointRecipeItems.ITEMS.register(modBus);
        com.coint.blocks.stargate.StargateRegistry.init(modBus);
        com.coint.blocks.stargate.StargateRegistration.registerEventListeners(modBus);
        TABS.register(modBus);
    }
}
