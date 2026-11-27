package com.coint.ui.integration;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;

/**
 * Thin bridge to the COINT Cosmetics ownership API. The cosmetics mod owns the data and the
 * rules; the battle pass only calls {@code grant}/{@code revoke} when a reward is claimed.
 * No policy replacement, no reflection into private fields.
 */
public final class CosmeticGrants {
    private static final String NAMESPACE = "coint_cosmetics";

    private static Method grantMethod;
    private static Method revokeMethod;
    private static Method hasMethod;

    private CosmeticGrants() {}

    /** True if the Cosmetics mod is loaded (its API classes are present). */
    public static boolean available() {
        try {
            Class.forName("com.coint.cosmetics.api.CosmeticOwnership");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void unlock(ServerPlayer player, String id) {
        invoke("grant", player, id);
    }

    public static void revoke(ServerPlayer player, String id) {
        invoke("revoke", player, id);
    }

    public static boolean isUnlocked(ServerPlayer player, String id) {
        try {
            if (hasMethod == null) {
                hasMethod = Class.forName("com.coint.cosmetics.api.CosmeticOwnership")
                        .getMethod("has", ServerPlayer.class, String.class);
            }
            return Boolean.TRUE.equals(hasMethod.invoke(null, player, id));
        } catch (Throwable t) {
            return false;
        }
    }

    /** Registry path of an item if it belongs to the Cosmetics namespace, else null. */
    public static String cosmeticIdOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        var rl = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (rl == null || !NAMESPACE.equals(rl.getNamespace())) return null;
        return rl.getPath();
    }

    private static void invoke(String name, ServerPlayer player, String id) {
        try {
            Method method;
            if ("grant".equals(name)) {
                if (grantMethod == null) {
                    grantMethod = Class.forName("com.coint.cosmetics.api.CosmeticOwnership")
                            .getMethod("grant", ServerPlayer.class, String.class);
                }
                method = grantMethod;
            } else {
                if (revokeMethod == null) {
                    revokeMethod = Class.forName("com.coint.cosmetics.api.CosmeticOwnership")
                            .getMethod("revoke", ServerPlayer.class, String.class);
                }
                method = revokeMethod;
            }
            method.invoke(null, player, id);
        } catch (Throwable ignored) {
            // Cosmetics missing or API changed: the reward simply stays cosmetic-free.
        }
    }
}
