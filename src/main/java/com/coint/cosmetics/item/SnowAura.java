package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticCategory;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Snowfall aura: 18 falling snowflakes animated by {@code animation.snow_aura.fall}.
 */
public class SnowAura extends CosmeticItemBase {
    private static final RawAnimation FALL = RawAnimation.begin().thenLoop("animation.snow_aura.fall");

    public SnowAura(Properties properties) {
        super(properties);
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.AURA;
    }

    @Override
    public boolean isPremium() {
        return true; // Donate-only.
    }

    @Override
    public boolean hasSettings() {
        return true;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SnowAura> controller = new AnimationController<>(this, "fall", 0,
                state -> {
                    state.setAnimation(FALL);
                    return PlayState.CONTINUE;
                });
        // Half speed: the source animation is 4 seconds, the aura falls over 8 seconds.
        controller.setAnimationSpeed(0.5);
        controllers.add(controller);
    }
}
