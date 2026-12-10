package com.coint.cosmetics.api;

import net.minecraft.world.entity.player.Player;

/**
 * Wearer-state helpers shared by animation controllers and client effects.
 *
 * <p>Creative flight is not synced for remote players, so the renderer cannot trust
 * {@code getAbilities().flying} on another client. Airborne movement is used as a fallback,
 * which is enough for trails and the faster wing flap.</p>
 */
public final class CosmeticMotion {
    private CosmeticMotion() {}

    /** Running/walking hard enough for the "run" clips. Flight contributes nothing here. */
    public static boolean running(Player player) {
        return player != null && player.walkAnimation.speed() > 0.05F;
    }

    /** Flying (creative or elytra) on the local or a remote client. */
    public static boolean flying(Player player) {
        if (player == null) return false;
        if (player.isFallFlying()) return true;
        if (player.getAbilities().flying) return true;
        // Creative flight is client-local; another client only knows that the player is airborne.
        // Treating airborne as flying also covers hovering in place.
        return !player.onGround() && !player.isPassenger();
    }
}
