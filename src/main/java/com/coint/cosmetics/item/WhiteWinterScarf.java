package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticAnchor;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticPlacement;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * White winter scarf: a knitted scarf around the neck. Plays a calm idle sway and switches to
 * a fluttering "run" clip while the wearer is moving.
 */
public class WhiteWinterScarf extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animationScarfIdle");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animationScarfRun");

    public WhiteWinterScarf(Properties properties) {
        super(properties);
    }

    @Override
    public CosmeticCategory category() {
        return CosmeticCategory.NECK;
    }

    @Override
    public CosmeticPlacement placement() {
        // The geo is authored in player-model space (Y up, offset from the model origin), so the
        // entity renderer's 180-degree Z roll has to be undone or the scarf hangs upside down.
        return new CosmeticPlacement(CosmeticAnchor.BODY,
                0.50F, 1.504F, -0.55F,
                0.0F, 0.0F, 180.0F, 1.0F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "scarf", 4,
                state -> {
                    // Read the wearer from this frame's animation state: the item is a shared
                    // singleton, so a field on it would leak one player's sprint to everyone.
                    state.setAnimation(isMoving(state.getData(DataTickets.ENTITY)) ? RUN : IDLE);
                    return PlayState.CONTINUE;
                }));
    }

    private static boolean isMoving(Entity entity) {
        if (!(entity instanceof Player player)) return false;
        // Running only. Flight must not make the scarf flutter, and walkAnimation is maintained
        // for remote players on the client as well.
        return com.coint.cosmetics.api.CosmeticMotion.running(player);
    }
}
