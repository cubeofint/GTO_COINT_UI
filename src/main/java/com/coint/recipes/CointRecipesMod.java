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
                        output.accept(CointRecipeBlocks.PHOTONIC_LOOM_CASING_ITEM.get());
                        output.accept(CointRecipeBlocks.SPACETIME_COMPRESSION_CASING_ITEM.get());
                        output.accept(CointRecipeBlocks.STARGATE_FOUNDRY_CASING_ITEM.get());
                        var loom = CointRecipeMachines.photonicLoom();
                        if (loom != null) output.accept(loom.asItem());
                        var chamber = CointRecipeMachines.spacetimeCompressionChamber();
                        if (chamber != null) output.accept(chamber.asItem());
                        var foundry = CointRecipeMachines.stargateFoundry();
                        if (foundry != null) output.accept(foundry.asItem());
                        var infusion = CointRecipeMachines.infusionChamber();
                        if (infusion != null) output.accept(infusion.asItem());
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
        CointRecipeTypes.init();
        CointRecipeItems.ITEMS.register(modBus);
        CointRecipeBlocks.init(modBus);
        CointRecipeMachines.registerEventListeners(modBus);
        com.coint.blocks.stargate.StargateRegistry.init(modBus);
        com.coint.blocks.stargate.StargateRegistration.registerEventListeners(modBus);
        TABS.register(modBus);
    }
}
