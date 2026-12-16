package com.coint.blocks.crafting.client;

import com.coint.blocks.crafting.CraftingRegistry;
import com.coint.ui.CointUiMod;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Registers the workbench screen. Kept client-only so the common registry stays safe on servers. */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SynthesisClientSetup {
    private SynthesisClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(CraftingRegistry.WORKBENCH_MENU.get(),
                    SynthesisWorkbenchScreen::new);
            // ME auto-workbenches have a transparent glass window in the frame texture.
            ItemBlockRenderTypes.setRenderLayer(CraftingRegistry.ME_PHOTONIC_WORKBENCH.get(),
                    RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(CraftingRegistry.ME_SPACETIME_WORKBENCH.get(),
                    RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(CraftingRegistry.ME_CONTINUUM_WORKBENCH.get(),
                    RenderType.cutout());
        });
    }
}
