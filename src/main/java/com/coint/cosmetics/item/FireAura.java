package com.coint.cosmetics.item;

import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticMotion;
import com.coint.cosmetics.api.CosmeticPreviewState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Arcana Lite fire aura: flames and embers around the player. Plays {@code idle} while standing
 * (and in the menu preview) and switches to the taller, faster {@code run} clip while running.
 * Stopping lets the current 1.8 s run cycle finish before cross-fading back into {@code idle}.
 * Anchored with the default AURA placement (world-aligned at the feet, like {@link SnowAura}).
 */
public class FireAura extends CosmeticItemBase {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");

    /** {@code run} animation_length = 1.8 s = 36 ticks. */
    private static final double RUN_TICKS = 1.8D * 20.0D;
    /** Frames between idle and run: 10 ticks = 0.5 s cross-fade. */
    private static final int TRANSITION_TICKS = 10;

    private static final Map<Integer, Motion> MOTIONS = new ConcurrentHashMap<>();

    public FireAura(Properties properties) {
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
        controllers.add(new AnimationController<>(this, "fire", TRANSITION_TICKS, this::fireState));
    }

    private PlayState fireState(
            software.bernie.geckolib.core.animation.AnimationState<FireAura> state) {
        Entity wearer = state.getData(DataTickets.ENTITY);
        Object rawTick = state.getData(DataTickets.TICK);
        double tick = rawTick instanceof Number n ? n.doubleValue() : 0.0D;
        boolean running = !CosmeticPreviewState.PREVIEWING
                && wearer instanceof Player player
                && CosmeticMotion.running(player);
        if (CosmeticPreviewState.PREVIEWING || wearer == null) {
            state.setAnimation(IDLE);
            return PlayState.CONTINUE;
        }
        if (MOTIONS.size() > 256) MOTIONS.clear();
        Motion motion = MOTIONS.computeIfAbsent(wearer.getId(), id -> new Motion());
        state.setAnimation(motion.update(tick, running) ? RUN : IDLE);
        return PlayState.CONTINUE;
    }

    /** Per-wearer state: waits for the current run cycle to finish before returning to idle. */
    private static final class Motion {
        private boolean inRun;
        private double runStartedAt;
        private double finishAt = -1.0D;

        boolean update(double tick, boolean running) {
            if (running) {
                finishAt = -1.0D;
                if (!inRun) {
                    inRun = true;
                    runStartedAt = tick;
                }
                return true;
            }
            if (!inRun) return false;
            if (finishAt < 0.0D) {
                double elapsed = Math.max(0.0D, tick - runStartedAt);
                double cyclePos = elapsed % RUN_TICKS;
                finishAt = tick + (RUN_TICKS - cyclePos);
            }
            if (tick >= finishAt) {
                inRun = false;
                finishAt = -1.0D;
                return false;
            }
            return true;
        }
    }
}
