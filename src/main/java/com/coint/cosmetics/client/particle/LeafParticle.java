package com.coint.cosmetics.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Falling leaf particle; the sprite set contains the pink and blue variants. */
public final class LeafParticle extends TextureSheetParticle {
    private LeafParticle(ClientLevel level, double x, double y, double z,
                         double vx, double vy, double vz, SpriteSet sprites) {
        super(level, x, y, z);
        this.setSprite(sprites.get(this.random));
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = 60 + this.random.nextInt(40);
        this.quadSize = 0.10F + this.random.nextFloat() * 0.06F;
        this.gravity = 0.012F;
        this.friction = 0.98F;
        this.hasPhysics = false;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        super.tick();
        int fade = 12;
        if (this.age > this.lifetime - fade) {
            this.setAlpha((this.lifetime - this.age) / (float) fade);
        }
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new LeafParticle(level, x, y, z, vx, vy, vz, this.sprites);
        }
    }
}
