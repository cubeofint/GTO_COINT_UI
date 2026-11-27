package com.coint.economy.client;

import com.coint.economy.economy.EconomySnapshot;

/**
 * Client-side mirror of server-authoritative economy data: the local player's gluon balance
 * and the latest dashboard aggregate. Read-only — the server always decides.
 */
public final class ClientEconomyCache {
    private static volatile long balance;
    private static volatile EconomySnapshot snapshot;

    private ClientEconomyCache() {}

    public static void update(long value) {
        balance = value;
    }

    public static long getBalance() {
        return balance;
    }

    public static void setSnapshot(EconomySnapshot value) {
        snapshot = value;
    }

    public static EconomySnapshot getSnapshot() {
        EconomySnapshot s = snapshot;
        return s == null ? EconomySnapshot.EMPTY : s;
    }

    public static boolean hasSnapshot() {
        return snapshot != null;
    }

    /** Called on disconnect so a stale dashboard can never leak into the next server. */
    public static void clear() {
        snapshot = null;
        balance = 0L;
    }
}
