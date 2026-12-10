package com.coint.blocks.client;

import com.coint.blocks.core.ModBlocks;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Render layers for COINT Blocks. Cutout is required for models that use alpha
 * pixels (tree needles, wreath branches, the snow globe's glass dome); without it
 * the client renders them with the solid layer and the transparent pixels go black.
 */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BlocksClientSetup {
    private BlocksClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // Blocks are gated for the menu-only builds: their registry objects do not exist yet.
        if (!com.coint.blocks.core.CointBlocksMod.ENABLED) return;
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.CHRISTMAS_TREE.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.WREATH.get(), RenderType.cutout());
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.SNOW_GLOBE.get(), RenderType.cutout());
        });
    }
}
