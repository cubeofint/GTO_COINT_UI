package com.coint.economy.economy;

import java.util.UUID;

/**
 * One immutable record of a Gluon balance change.
 *
 * <p>{@code from} is {@code null} for minting (the system creates money) and
 * {@code to} is {@code null} for burning. Every entry is also the idempotency anchor
 * for future backend synchronisation.</p>
 */
public final class LedgerEntry {
    public enum Type {
        /** System issued new gluons (admin grant, backend purchase). */
        MINT,
        /** Gluons were removed from circulation. */
        BURN,
        /** Player-to-player movement. */
        TRANSFER,
        /** Administrative adjustment (audit correction, rollback). */
        ADMIN
    }

    private final long time;
    private final Type type;
    private final UUID from;
    private final UUID to;
    private final long amount;
    private final String reason;

    public LedgerEntry(long time, Type type, UUID from, UUID to, long amount, String reason) {
        this.time = time;
        this.type = type;
        this.from = from;
        this.to = to;
        this.amount = amount;
        this.reason = reason;
    }

    public long time() { return time; }
    public Type type() { return type; }
    public UUID from() { return from; }
    public UUID to() { return to; }
    public long amount() { return amount; }
    public String reason() { return reason; }

    @Override
    public String toString() {
        String fromName = from == null ? "SYSTEM" : from.toString();
        String toName = to == null ? "SYSTEM" : to.toString();
        return "[" + type + "] " + fromName + " -> " + toName + " : " + amount + " (" + reason + ")";
    }
}
