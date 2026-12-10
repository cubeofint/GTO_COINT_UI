package com.coint.cosmetics.client.particle;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.particle.CosmeticParticles;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CosmeticParticleProviders {
    private CosmeticParticleProviders() {
    }

    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(CosmeticParticles.LEAF.get(), LeafParticle.Provider::new);
        event.registerSpriteSet(CosmeticParticles.LEAF_RED_WHITE.get(), LeafParticle.Provider::new);
        event.registerSpriteSet(CosmeticParticles.LEAF_BLACK_TEAL.get(), LeafParticle.Provider::new);
    }
}
