package com.coint.economy.economy;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side Gluon balances. This is the single source of truth while the economy runs.
 *
 * <p>
 * Money is fixed-point: balances, ledger amounts and prices are stored as whole
 * <b>milli-gluons</b> ({@link GluonMath#UNITS_PER_GLUON} units per displayed gluon), so
 * {@code 0.25} gluons is {@code 250} units and no {@code double} ever touches a balance.
 * </p>
 *
 * <p>
 * Never mutate balances bypassing {@link #transfer}, {@link #credit} or {@link #debit} —
 * every mutation must be ledgered. All calls are main-thread only; the map is concurrent
 * so read-only API queries from other mods are safe.
 * </p>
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
        if (toBalance > MAX_BALANCE - amount) return false;
        long toAfter = toBalance + amount;
        BALANCES.put(from, clamp(fromBalance - amount));
        BALANCES.put(to, clamp(toAfter));
        Ledger.append(new LedgerEntry(System.currentTimeMillis(), LedgerEntry.Type.TRANSFER, from, to, amount, reason));
        EconomyPersistence.markDirty();
        return true;
    }

    /** Validates both full offers before applying their net effect on the server thread. */
    public static boolean exchange(UUID first, UUID second, long sentFirst, long sentSecond, String reason) {
        if (first == null || second == null || first.equals(second)) return false;
        if (sentFirst < 0 || sentSecond < 0 || sentFirst > MAX_BALANCE || sentSecond > MAX_BALANCE) return false;
        long firstBalance = balanceOf(first);
        long secondBalance = balanceOf(second);
        if (firstBalance < sentFirst || secondBalance < sentSecond) return false;
        long nextFirst = firstBalance - sentFirst + sentSecond;
        long nextSecond = secondBalance - sentSecond + sentFirst;
        if (nextFirst > MAX_BALANCE || nextSecond > MAX_BALANCE) return false;
        if (sentFirst == 0 && sentSecond == 0) return true;
        BALANCES.put(first, nextFirst);
        BALANCES.put(second, nextSecond);
        long now = System.currentTimeMillis();
        if (sentFirst > 0)
            Ledger.append(new LedgerEntry(now, LedgerEntry.Type.TRANSFER, first, second, sentFirst, reason));
        if (sentSecond > 0)
            Ledger.append(new LedgerEntry(now, LedgerEntry.Type.TRANSFER, second, first, sentSecond, reason));
        EconomyPersistence.markDirty();
        return true;
    }

    /** Moves the net proceeds to the seller and burns the commission in one operation. */
    public static boolean sale(UUID buyer, UUID seller, long amount, long fee, String reason) {
        if (buyer == null || seller == null || buyer.equals(seller) || !validAmount(amount) || fee < 0 || fee >= amount)
            return false;
        long net = amount - fee;
        long buyerBalance = balanceOf(buyer);
        long sellerBalance = balanceOf(seller);
        if (buyerBalance < amount || sellerBalance > MAX_BALANCE - net) return false;
        BALANCES.put(buyer, buyerBalance - amount);
        BALANCES.put(seller, sellerBalance + net);
        long now = System.currentTimeMillis();
        Ledger.append(new LedgerEntry(now, LedgerEntry.Type.TRANSFER, buyer, seller, net, reason));
        if (fee > 0) Ledger.append(new LedgerEntry(now, LedgerEntry.Type.BURN, buyer, null, fee, reason));
        EconomyPersistence.markDirty();
        return true;
    }

    /** Adds gluons to a player's balance (mint or admin grant). */
    public static boolean credit(UUID target, long amount, String reason) {
        if (target == null || !validAmount(amount)) return false;
        long before = balanceOf(target);
        if (before > MAX_BALANCE - amount) return false;
        long after = before + amount;
        after = clamp(after);
        BALANCES.put(target, after);
        Ledger.append(new LedgerEntry(System.currentTimeMillis(), LedgerEntry.Type.MINT, null, target, amount, reason));
        EconomyPersistence.markDirty();
        return true;
    }

    /** Removes gluons from a player's balance (burn). */
    public static boolean debit(UUID target, long amount, String reason) {
        if (target == null || !validAmount(amount)) return false;
        if (balanceOf(target) < amount) return false;
        BALANCES.put(target, balanceOf(target) - amount);
        Ledger.append(new LedgerEntry(System.currentTimeMillis(), LedgerEntry.Type.BURN, target, null, amount, reason));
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
