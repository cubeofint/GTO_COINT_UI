package com.coint.ui.integration;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;

/**
 * Temporarily hides worn cosmetics while we render the profile avatar.
 * Uses the public {@code ClientCosmeticCache} get/set API via reflection (no Cosmetics edits):
 * we snapshot the player's worn map, clear it for the duration of our render call, then restore.
 */
public final class CosmeticPreview {
    private static boolean resolved = false;
    private static Method getAll;
    private static Method set;

    private CosmeticPreview() {}

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> cache = Class.forName("com.coint.cosmetics.client.ClientCosmeticCache");
            getAll = cache.getMethod("getAll", UUID.class);
            set = cache.getMethod("set", UUID.class, Map.class);
        } catch (Throwable ignored) {
            getAll = null;
            set = null;
        }
    }

    /** Snapshot + clear the worn cosmetics; returns a token for {@link #end}. */
    public static Object begin(UUID playerId) {
        resolve();
        if (getAll == null || set == null) return null;
        try {
            Object snapshot = getAll.invoke(null, playerId);
            set.invoke(null, playerId, Map.of());
            return snapshot;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Restore the worn cosmetics captured by {@link #begin}. */
    public static void end(UUID playerId, Object snapshot) {
        if (snapshot == null || set == null) return;
        try {
            //noinspection unchecked
            set.invoke(null, playerId, (Map<Object, Object>) snapshot);
        } catch (Throwable ignored) {
            // nothing else we can do
        }
    }
}
