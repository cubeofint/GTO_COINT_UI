package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Valkyrie wings: white feathered wings with gilded fittings worn on the back.
 * <p>
 * The geo is authored from the feet plane (y up, harness around y 21 px, feathers at
 * z 1.9..6.4 px behind the torso), so the BODY anchor only drops the model to the feet plane
 * (1.453 blocks down from the neck) and applies the usual 180-degree Z roll to undo the entity
 * renderer flip. X/Z need no extra offset because the model is already centred behind the back.
 */
public class ValkyrieWings extends CosmeticItemBase {
    private static final RawAnimation IDLE =
            RawAnimation.begin().thenLoop("animation.valkyrie_wings.idle");

    public ValkyrieWings(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.BACK;
    }

    /** Temporarily hidden from the cosmetics menu; the item/assets stay registered. */
    @Override
    public boolean hiddenFromMenu() {
        return true;
    }

    @Override
    public CosmeticPlacement placement() {
        return new CosmeticPlacement(CosmeticAnchor.BODY,
                0.0F, 1.453F, 0.0F, 0.0F, 0.0F, 180.0F, 1.0F);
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
