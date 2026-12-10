package com.coint.cosmetics.client;

import com.coint.cosmetics.api.CosmeticPlacement;

import java.util.HashMap;
import java.util.Map;

/**
 * Placements confirmed on the server ({@code /cointcosmetics debug confirm}), synced to every
 * client. They override the values baked into the item classes, so tuned models are visible to
 * everyone. The personal debug tuner ({@link ClientOffsetOverrides}) still wins on this client.
 */
public final class ClientPlacementSync {
    private static final Map<String, float[]> PLACEMENTS = new HashMap<>();

    private ClientPlacementSync() {
    }

    public static void setAll(Map<String, float[]> values) {
        PLACEMENTS.clear();
        PLACEMENTS.putAll(values);
    }

    public static Map<String, float[]> all() {
        return new HashMap<>(PLACEMENTS);
    }

    /** Applies the confirmed placement on top of the item's baked placement. */
    public static CosmeticPlacement apply(String itemId, CosmeticPlacement base) {
        float[] v = PLACEMENTS.get(itemId);
        if (v == null || v.length != 7) {
            return base;
        }
        // Offsets and scale only: rotations stay with the class, otherwise a confirmed value from
        // an older build would keep an outdated orientation forever.
        return new CosmeticPlacement(base.anchor(), v[0], v[1], v[2],
                base.rotationX(), base.rotationY(), base.rotationZ(), v[6]);
    }
}
