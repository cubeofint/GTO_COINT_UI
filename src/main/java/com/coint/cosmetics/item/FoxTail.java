package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Fox tail: a fluffy tail hanging from the belt, animated with a looping idle sway.
 * <p>
 * The geo is authored in player-model feet-up space (body pivot {@code [0, 24, 0]}, tail root at
 * the waist around {@code y = 13.4 px}). Anchored to the torso with the standard 1.5-block drop
 * and 180-degree Z roll like the other back/leg cosmetics; the tail sits behind the player
 * because the entity renderer's flip is cancelled by the Z roll.
 */
public class FoxTail extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    public FoxTail(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.LEGS;
    }

    @Override
    public CosmeticPlacement placement() {
        return new CosmeticPlacement(CosmeticAnchor.BODY,
                0.0F, 1.5F, 0.0F, 0.0F, 0.0F, 180.0F, 1.0F);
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
