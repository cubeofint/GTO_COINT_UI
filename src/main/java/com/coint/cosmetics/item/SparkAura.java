package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticCategory;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Arcana Lite spark aura: lightning bolts and sparks around the player, looping {@code idle}.
 * Anchored with the default AURA placement (world-aligned at the feet, like {@link SnowAura}).
 */
public class SparkAura extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    public SparkAura(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.AURA;
    }

    @Override
    public boolean hasGlowMask() {
        return true;
    }

    @Override
    public boolean hasSettings() {
        return true;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "spark", 0,
                state -> {
                    state.setAnimation(IDLE);
                    return PlayState.CONTINUE;
                }));
    }
}
