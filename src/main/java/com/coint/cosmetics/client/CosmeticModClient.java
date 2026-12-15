package com.coint.cosmetics.client;

import com.coint.cosmetics.CosmeticMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CosmeticModClient {
    private static final Logger LOGGER = LoggerFactory.getLogger("COINT:Cosmetics");

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        LOGGER.info("COINT Cosmetics client setup");
        // Force-register cosmetic textures from the jar: modpacks like GTO can fail to expose
        // added PNGs through mod_resources, which renders them black/magenta.
        // Must run on the render thread: TextureManager.register uploads the image through
        // RenderSystem, and FMLClientSetupEvent itself fires on a mod-loading worker thread
        // ("Rendersystem called from wrong thread" for every file).
        event.enqueueWork(CosmeticTextures::registerAll);
        event.enqueueWork(() -> {
            var rm = Minecraft.getInstance().getResourceManager();
            boolean model = rm.getResource(
                    new ResourceLocation(CosmeticMod.MOD_ID, "models/item/medal_trainee.json")).isPresent();
            boolean geo = rm.getResource(
                    new ResourceLocation(CosmeticMod.MOD_ID, "geo/medal_trainee.geo.json")).isPresent();
            boolean texture = rm.getResource(
                    new ResourceLocation(CosmeticMod.MOD_ID, "textures/models/medal_trainee.png")).isPresent();
            LOGGER.info("COINT Cosmetics assets: model={} geo={} texture={}", model, geo, texture);
        });
    }
}
