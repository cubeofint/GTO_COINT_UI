package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * Valera-1: a small welding drone that hovers next to the player's head, slightly behind.
 * <p>
 * PET category but anchored to the torso, so it follows crouching and body lean instead of
 * hanging in the air like a NONE-anchored prop would.
 */
public class RobotValera extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animationValera1Idle");

    public RobotValera(Properties properties) {
        super(properties, true); // donate cosmetic
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.PET;
    }

    /**
     * The drone is not bolted to the shoulder: it hovers and turns after the player, so a quick
     * turn does not teleport it from one side of the head to the other.
     */
    @Override
    public float followLag() {
        return 0.4F;
    }

    @Override
    public CosmeticPlacement placement() {
        // Drone geo is authored standing on the ground (y 1..18 px) and already faces the same
        // way as the player model, so only the entity renderer's Z roll has to be undone.
        //
        // NONE anchor on purpose: the torso part gets the vanilla crouch lean and the arm-swing
        // twitch (HumanoidModel rotates the body on attack), which used to shake the drone on
        // every hit. NONE sits at the same neck origin but skips the body transform.
        return new CosmeticPlacement(CosmeticAnchor.NONE,
                -0.532F, -0.005F, -0.629F, 0.0F, 0.0F, 180.0F, 1.0F);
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
