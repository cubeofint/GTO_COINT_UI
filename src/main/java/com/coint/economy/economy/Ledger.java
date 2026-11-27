package com.coint.economy.economy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * In-memory transaction ledger: every balance mutation must end up here.
 *
 * <p>This is the "currency movement" source for the admin dashboard and the player wallet
 * history. The newest {@link #MAX_ENTRIES} entries are mirrored into
 * {@link EconomySavedData}, so history survives a server restart; older rows are trimmed.</p>
 */
public final class Ledger {
    /** In-memory cap and the number of rows persisted with the world. */
    public static final int MAX_ENTRIES = 5_000;

    private static final Deque<LedgerEntry> ENTRIES = new ArrayDeque<>();

    /** Lifetime counters, kept in sync inside {@link #append}; basis for MONEY SUPPLY. */
    private static long mintedTotal;
    private static long burnedTotal;

    private Ledger() {}

    /** Appends an entry, trimming the oldest ones past the cap. Main thread only. */
    public static void append(LedgerEntry entry) {
        if (entry == null) return;
        synchronized (ENTRIES) {
            ENTRIES.addFirst(entry);
            while (ENTRIES.size() > MAX_ENTRIES) {
                ENTRIES.removeLast();
            }
            switch (entry.type()) {
                case MINT -> mintedTotal += entry.amount();
                case BURN -> burnedTotal += entry.amount();
                case ADMIN -> {
                    if (entry.from() == null) mintedTotal += entry.amount();
                    else burnedTotal += entry.amount();
                }
                default -> { }
            }
        }
    }

    /** Replaces the whole ledger (world load). {@code newestFirst} is ordered head → tail. */
    public static void restore(List<LedgerEntry> newestFirst, long minted, long burned) {
        synchronized (ENTRIES) {
            ENTRIES.clear();
            if (newestFirst != null) {
                for (LedgerEntry entry : newestFirst) {
                    if (entry == null) continue;
                    ENTRIES.addLast(entry);
                    if (ENTRIES.size() >= MAX_ENTRIES) break;
                }
            }
            mintedTotal = Math.max(0L, minted);
            burnedTotal = Math.max(0L, burned);
        }
    }

    /** Newest-first snapshot, bounded by {@code limit}. */
    public static List<LedgerEntry> last(int limit) {
        List<LedgerEntry> out = new ArrayList<>();
        if (limit <= 0) return out;
        synchronized (ENTRIES) {
            for (LedgerEntry e : ENTRIES) {
                out.add(e);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    /** Newest-first entries where the player is either side (wallet history). */
    public static List<LedgerEntry> forPlayer(UUID playerId, int limit) {
        List<LedgerEntry> out = new ArrayList<>();
        if (playerId == null || limit <= 0) return out;
        synchronized (ENTRIES) {
            for (LedgerEntry e : ENTRIES) {
                if (playerId.equals(e.from()) || playerId.equals(e.to())) {
                    out.add(e);
                    if (out.size() >= limit) break;
                }
            }
        }
        return out;
    }

    /** Newest-first snapshot of entries at or after {@code sinceMillis}, bounded by {@code limit}. */
    public static List<LedgerEntry> since(long sinceMillis, int limit) {
        List<LedgerEntry> out = new ArrayList<>();
        if (limit <= 0) return out;
        synchronized (ENTRIES) {
            for (LedgerEntry e : ENTRIES) {
                if (e.time() < sinceMillis) break;
                out.add(e);
                if (out.size() >= limit) break;
            }
        }
        return out;
    }

    public static int size() {
        synchronized (ENTRIES) {
            return ENTRIES.size();
        }
    }

    /** Gross gluons ever issued (mint + admin grants). */
    public static long mintedTotal() {
        synchronized (ENTRIES) {
            return mintedTotal;
        }
    }

    /** Gross gluons ever removed from circulation. */
    public static long burnedTotal() {
        synchronized (ENTRIES) {
            return burnedTotal;
        }
    }

    /** Recomputes lifetime counters from a restored ledger (repair / migration path). */
    public static void recount() {
        synchronized (ENTRIES) {
            long minted = 0L;
            long burned = 0L;
            for (LedgerEntry entry : ENTRIES) {
                switch (entry.type()) {
                    case MINT -> minted += entry.amount();
                    case BURN -> burned += entry.amount();
                    case ADMIN -> {
                        if (entry.from() == null) minted += entry.amount();
                        else burned += entry.amount();
                    }
                    default -> { }
                }
            }
            mintedTotal = minted;
            burnedTotal = burned;
        }
    }
}
