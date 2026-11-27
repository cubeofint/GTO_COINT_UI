package com.coint.economy.api;

/**
 * One row of a player's wallet history, prepared for other COINT mods (COINT_UI).
 *
 * <p>Amounts are internal units: 1 gluon = {@link GluonApi#unitsPerGluon()} units. The
 * counterparty name is already resolved on the server, so the client never sees raw UUIDs.</p>
 *
 * @param time         epoch millis
 * @param type         {@code MINT}, {@code BURN}, {@code TRANSFER}, {@code ADMIN}
 * @param direction    {@code IN} (money arrived), {@code OUT} (money left) or {@code SYSTEM}
 * @param counterparty display name of the other side, or {@code SYSTEM}
 * @param amount       always positive, in internal units
 * @param reason       short machine reason ({@code pay}, {@code trade}, {@code admin grant}…)
 */
public record WalletEntry(long time, String type, String direction, String counterparty,
                          long amount, String reason) {}
