package com.coint.cosmetics.client.renderer;

import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player yaw smoothing for follower cosmetics (shoulder pets, drones).
 *
 * <p>The player model is rotated as a whole by {@code yBodyRot}. A cosmetic anchored to the body
 * therefore snaps around instantly whenever the player turns, which looks like the pet is
 * teleporting from one side of the head to the other. This helper keeps a lagged copy of the yaw
 * and returns it, so the renderer can rotate the model back by the difference and let it swing
 * after the player.</p>
 *
 * <p>State is client-only, per player and per cosmetic. Entries that have not been touched for a
 * while are dropped, so leaving a server or a big player list does not leak memory.</p>
 */
public final class PetYawLag {
    private static final long EXPIRE_NANOS = 10_000_000_000L; // 10 s

    private static final class State {
        float yaw;
        long lastNanos;
    }

    private static final Map<String, State> STATES = new HashMap<>();

    private PetYawLag() {
    }

    /**
     * Advances the lagged yaw of one follower and returns it.
     *
     * @param player   player UUID
     * @param cosmetic cosmetic registry path, so two pets do not share a phase
     * @param target   current interpolated yaw of the player model
     * @param lag      smoothing time constant in seconds
     * @return the lagged yaw (same units, degrees)
     */
    public static float smooth(UUID player, String cosmetic, float target, float lag) {
        String key = player + "|" + cosmetic;
        long now = System.nanoTime();
        State state = STATES.get(key);
        if (state == null) {
            state = new State();
            state.yaw = target;
            state.lastNanos = now;
            STATES.put(key, state);
            return target;
        }
        double deltaSeconds = (now - state.lastNanos) / 1_000_000_000.0;
        state.lastNanos = now;
        // Clamp after a pause / world load so the pet does not spin wildly on the first frame.
        deltaSeconds = Math.max(0.0, Math.min(deltaSeconds, 0.25));
        if (deltaSeconds > 0.0) {
            float difference = Mth.wrapDegrees(target - state.yaw);
            // Exponential approach: k = 1 - e^(-dt/tau), stable for any frame rate.
            float k = (float) (1.0 - Math.exp(-deltaSeconds / Math.max(0.01F, lag)));
            state.yaw += difference * k;
            // Keep the stored value bounded so repeated wraps never accumulate float error.
            state.yaw = Mth.wrapDegrees(state.yaw);
        }
        if (STATES.size() > 128) {
            prune(now);
        }
        return state.yaw;
    }

    private static void prune(long now) {
        Iterator<Map.Entry<String, State>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            if (now - it.next().getValue().lastNanos > EXPIRE_NANOS) {
                it.remove();
            }
        }
    }
}
