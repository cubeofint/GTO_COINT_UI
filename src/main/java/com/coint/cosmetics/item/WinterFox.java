package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticPlacement;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Winter Fox: a small companion sitting on the player's right shoulder. The model is authored
 * in player-model coordinates, so it is attached to the player origin (PET placement) and does
 * not need an extra offset.
 */
public class WinterFox extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("FoxanimationIdle");

    public WinterFox(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.PET;
    }

    @Override
    public CosmeticPlacement placement() {
        // Anchored to the torso like the chest medals, so the fox inherits the crouch/lean
        // transform for free (a NONE anchor stays at the player origin and floats on sneak).
        // The torso origin is the neck, i.e. the same point as NONE while standing, so the
        // tuned offsets stay untouched. The entity renderer applies a 180-degree Z roll -
        // undo it or the fox is upside down.
        return new CosmeticPlacement(CosmeticAnchor.BODY,
                0.56F, 1.525F, -0.54F, 0.0F, 0.0F, 180.0F, 1.0F);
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
