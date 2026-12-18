package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Fox ears: fluffy ears worn on top of the head, with a looping idle ear twitch.
 * <p>
 * The geo is authored in player-model space on top of a 32-pixel-tall head (head pivot
 * {@code [0, 24, 0]}), so the standard head placement (1.5-block drop from the neck anchor and
 * a 180-degree Z roll to undo the entity renderer flip) puts them straight on the skull.
 * They use the {@code HEAD_EXTRA} slot so they can be worn together with a visor and respirator.
 */
public class FoxEars extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    public FoxEars(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.HEAD_EXTRA;
    }

    @Override
    public CosmeticPlacement placement() {
        return new CosmeticPlacement(CosmeticAnchor.HEAD,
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
