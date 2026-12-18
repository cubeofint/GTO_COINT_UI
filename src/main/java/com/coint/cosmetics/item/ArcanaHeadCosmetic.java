package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Arcana Lite head cosmetics (demon horns, halo, ice crown, golden crown).
 * Geometry/animation/texture follow the item-id convention; the models use the standard
 * 32-unit player scale with the root {@code head} bone at [0, 24, 0], same as the fox ears.
 */
public class ArcanaHeadCosmetic extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    public ArcanaHeadCosmetic(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.HEAD;
    }

    @Override
    public CosmeticPlacement placement() {
        return new CosmeticPlacement(CosmeticAnchor.HEAD,
                0.0F, 1.5F, 0.0F, 0.0F, 0.0F, 180.0F, 1.0F);
    }

    @Override
    public boolean hasGlowMask() {
        return true;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", 0,
                state -> {
                    state.setAnimation(IDLE);
                    return PlayState.CONTINUE;
                }));
    }
}
