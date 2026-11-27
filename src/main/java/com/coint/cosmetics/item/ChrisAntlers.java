package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * New Year antlers: a fir-branch headband with snowflakes and little ornaments.
 * <p>
 * The geo is authored in player-model space on top of a 32-pixel-tall player head, so a plain
 * HEAD anchor without any offset puts the band exactly around the skull.
 */
public class ChrisAntlers extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("chris_antlersIdle");

    public ChrisAntlers(Properties properties) {
        super(properties);
    }

    @Override
    public CosmeticCategory category() {
        // Separate head slot so the antlers can be worn together with a visor.
        return CosmeticCategory.HEAD_EXTRA;
    }

    @Override
    public CosmeticPlacement placement() {
        // Authored directly on the head in feet-up space. The BODY/HEAD anchor sits at the neck
        // (24 pixels up), so a plain 1.5-block drop re-aligns the band with the skull; without it
        // the antlers float above the head. Z roll 180 undoes the entity renderer's flip.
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
