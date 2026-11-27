package com.coint.economy.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Opaque lot ids for one terminal session.
 *
 * <p>The catalog is rebuilt on every open and the ids are re-assigned; the client only ever sees
 * {@code lotId}. Buy / admin-remove resolve the real console position here, so coordinates never
 * leave the server.</p>
 */
public final class LotSessions {
    private static final AtomicLong NEXT = new AtomicLong();
    private static final Map<UUID, Map<Long, Ref>> SESSIONS = new ConcurrentHashMap<>();

    public record Ref(ResourceLocation dimension, BlockPos pos, int index, ItemStack item,
                      boolean buyOrder) {
    }

    private LotSessions() {
    }

    public static Map<Long, Ref> newSession() {
        return new HashMap<>();
    }

    public static long add(Map<Long, Ref> session, ResourceLocation dimension, BlockPos pos,
                           int index, ItemStack item) {
        long id = NEXT.incrementAndGet();
        session.put(id, new Ref(dimension, pos.immutable(), index, item.copyWithCount(1), false));
        return id;
    }

    /** Same opaque id scheme for buy orders; the flag keeps the two actions apart. */
    public static long addBuy(Map<Long, Ref> session, ResourceLocation dimension, BlockPos pos,
                              int index, ItemStack item) {
        long id = NEXT.incrementAndGet();
        session.put(id, new Ref(dimension, pos.immutable(), index, item.copyWithCount(1), true));
        return id;
    }

    public static void install(UUID viewer, Map<Long, Ref> session) {
        if (viewer != null && session != null) {
            SESSIONS.put(viewer, session);
        }
    }

    public static Ref get(UUID viewer, long id) {
        Map<Long, Ref> session = viewer == null ? null : SESSIONS.get(viewer);
        return session == null ? null : session.get(id);
    }

    public static void clear(UUID viewer) {
        if (viewer != null) {
            SESSIONS.remove(viewer);
        }
    }
}
