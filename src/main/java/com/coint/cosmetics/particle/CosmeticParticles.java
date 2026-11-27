package com.coint.cosmetics.particle;

import com.coint.cosmetics.CosmeticMod;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Custom particles used by cosmetics (falling leaves for the wings trails, one per palette). */
public final class CosmeticParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, CosmeticMod.MOD_ID);

    /** Base winter wings: pink/blue leaves. */
    public static final RegistryObject<SimpleParticleType> LEAF =
            PARTICLES.register("leaf", () -> new SimpleParticleType(false));

    /** Red & white wings. */
    public static final RegistryObject<SimpleParticleType> LEAF_RED_WHITE =
            PARTICLES.register("leaf_red_white", () -> new SimpleParticleType(false));

    /** Black & teal wings. */
    public static final RegistryObject<SimpleParticleType> LEAF_BLACK_TEAL =
            PARTICLES.register("leaf_black_teal", () -> new SimpleParticleType(false));

    private CosmeticParticles() {
    }
}
