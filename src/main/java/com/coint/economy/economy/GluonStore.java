package com.coint.economy.economy;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side Gluon balances. This is the single source of truth while the economy runs.
 *
 * <p>Money is fixed-point: balances, ledger amounts and prices are stored as whole
 * <b>milli-gluons</b> ({@link GluonMath#UNITS_PER_GLUON} units per displayed gluon), so
 * {@code 0.25} gluons is {@code 250} units and no {@code double} ever touches a balance.</p>
 *
 * <p>Never mutate balances bypassing {@link #transfer}, {@link #credit} or {@link #debit} —
 * every mutation must be ledgered. All calls are main-thread only; the map is concurrent
 * so read-only API queries from other mods are safe.</p>
 */
public final class GluonStore {
    /** Displayed gluons in one balance cap. */
    public static final long MAX_GLUONS = 1_000_000_000L;
    /** Safety cap in internal units (milli-gluons). */
    public static final long MAX_BALANCE = MAX_GLUONS * GluonMath.UNITS_PER_GLUON;
    public static final long START_BALANCE = 0L;

    private static final Map<UUID, Long> BALANCES = new ConcurrentHashMap<>();

    private GluonStore() {}

    public static long balanceOf(UUID playerId) {
        if (playerId == null) return 0L;
        return BALANCES.getOrDefault(playerId, START_BALANCE);
    }

    /** Immutable copy of all balances — used by the dashboard snapshot builder and persistence. */
    public static Map<UUID, Long> allBalances() {
        return new java.util.HashMap<>(BALANCES);
    }

    /** Replaces every balance (server start / world load). Values are clamped to the cap. */
    public static void restore(Map<UUID, Long> balances) {
        BALANCES.clear();
        if (balances == null) return;
        for (Map.Entry<UUID, Long> e : balances.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            BALANCES.put(e.getKey(), clamp(e.getValue()));
        }
    }

    /** Drops all balances (full reset / tests). */
    public static void clear() {
        BALANCES.clear();
    }

    /** Moves gluons between two players. Fails when funds are missing or the amount is invalid. */
    public static boolean transfer(UUID from, UUID to, long amount, String reason) {
        if (from == null || to == null || from.equals(to)) return false;
        if (!validAmount(amount)) return false;
        long fromBalance = balanceOf(from);
        if (fromBalance < amount) return false;

        long toBalance = balanceOf(to);
        long toAfter = toBalance > MAX_BALANCE - amount ? MAX_BALANCE : toBalance + amount;
        BALANCES.put(from, clamp(fromBalance - amount));
        BALANCES.put(to, clamp(toAfter));
        Ledger.append(new LedgerEntry(System.currentTimeMillis(),
                LedgerEntry.Type.TRANSFER, from, to, amount, reason));
        EconomyPersistence.markDirty();
        return true;
    }

    /** Adds gluons to a player's balance (mint or admin grant). */
    public static boolean credit(UUID target, long amount, String reason) {
        if (target == null || !validAmount(amount)) return false;
        long before = balanceOf(target);
        long after = before > MAX_BALANCE - amount ? MAX_BALANCE : before + amount;
        after = clamp(after);
        BALANCES.put(target, after);
        Ledger.append(new LedgerEntry(System.currentTimeMillis(),
                LedgerEntry.Type.MINT, null, target, amount, reason));
        EconomyPersistence.markDirty();
        return true;
    }

    /** Removes gluons from a player's balance (burn). */
    public static boolean debit(UUID target, long amount, String reason) {
        if (target == null || !validAmount(amount)) return false;
        if (balanceOf(target) < amount) return false;
        BALANCES.put(target, balanceOf(target) - amount);
        Ledger.append(new LedgerEntry(System.currentTimeMillis(),
                LedgerEntry.Type.BURN, target, null, amount, reason));
        EconomyPersistence.markDirty();
        return true;
    }

    private static boolean validAmount(long amount) {
        // never allow an amount that could overflow the balance arithmetic
        return amount > 0L && amount <= MAX_BALANCE;
    }

    private static long clamp(long value) {
        return Math.max(0L, Math.min(value, MAX_BALANCE));
    }
}
