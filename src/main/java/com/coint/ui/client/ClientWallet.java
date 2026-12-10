package com.coint.ui.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Client mirror of the economy wallet: balance, recent history and the last transfer result.
 * Written only by server packets; views subscribe through {@link #addListener}.
 */
public final class ClientWallet {
    /** One history row as sent by the server. */
    public record Entry(long time, String type, String direction, String counterparty,
                        long amount, String reason) {}

    private static final long MESSAGE_TTL = 8000L;
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static volatile long balance;
    private static volatile List<Entry> entries = List.of();
    private static volatile long updatedAt;
    private static volatile int lastCode = -1;
    private static volatile long messageAt;
    private static volatile boolean everLoaded;
    private static volatile boolean available;

    private ClientWallet() {}

    /* ------------------------------------------------------------------ writes */

    public static void setState(long value, List<Entry> rows) {
        setState(value, rows, available);
    }

    public static void setState(long value, List<Entry> rows, boolean economyAvailable) {
        balance = value;
        entries = rows == null ? List.of() : List.copyOf(rows);
        available = economyAvailable;
        updatedAt = System.currentTimeMillis();
        everLoaded = true;
        notifyListeners();
    }

    public static void setBalance(long value) {
        balance = value;
        updatedAt = System.currentTimeMillis();
        notifyListeners();
    }

    /** @param code 0 OK, 1 self, 2 offline, 3 no funds, 4 bad amount, 5 economy unavailable */
    public static void result(int code) {
        lastCode = code;
        messageAt = System.currentTimeMillis();
        notifyListeners();
    }

    public static void clear() {
        balance = 0L;
        entries = List.of();
        updatedAt = 0L;
        lastCode = -1;
        messageAt = 0L;
        everLoaded = false;
        available = false;
        notifyListeners();
    }

    /* ------------------------------------------------------------------- reads */

    public static long balance() { return balance; }

    /** Server-side flag from the last snapshot: false when COINT_Economy is not installed. */
    public static boolean available() { return available; }

    public static List<Entry> entries() { return entries; }

    public static long updatedAt() { return updatedAt; }

    /** True once a real snapshot arrived (so the UI can tell 0 from "not loaded yet"). */
    public static boolean loaded() { return everLoaded; }

    public static boolean messageAlive() {
        return lastCode >= 0 && System.currentTimeMillis() - messageAt < MESSAGE_TTL;
    }

    public static int lastCode() { return lastCode; }

    public static void clearMessage() {
        lastCode = -1;
        notifyListeners();
    }

    public static void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static void notifyListeners() {
        for (Runnable listener : new ArrayList<>(LISTENERS)) {
            try {
                listener.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
