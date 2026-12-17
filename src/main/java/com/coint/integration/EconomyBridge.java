package com.coint.integration;

import com.coint.ui.client.ClientWallet;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Reflection bridge to COINT_Economy. The UI mod has no compile dependency on the economy:
 * if it is missing, every call degrades gracefully and the wallet tab shows "unavailable".
 *
 * <p>All money is fixed-point milli-gluons ({@link com.coint.ui.client.WalletFormat#UNITS_PER_GLUON}).
 * {@link #history} and {@link #pay} are server-side only.</p>
 */
public final class EconomyBridge {
    private static final String API = "com.coint.economy.api.GluonApi";

    private static volatile boolean probed;
    private static volatile boolean available;
    private static Method balance;
    private static Method history;
    private static Method pay;
    private static Method transfer;
    private static Method credit;
    private static Method debit;

    private EconomyBridge() {}

    public static boolean available() {
        probe();
        return available;
    }

    public static long balance(UUID playerId) {
        if (!available() || playerId == null) return 0L;
        try {
            Object value = balance.invoke(null, playerId);
            return value instanceof Number number ? number.longValue() : 0L;
        } catch (Throwable t) {
            return 0L;
        }
    }

    /** Newest-first wallet history, already name-resolved by the economy. */
    public static List<ClientWallet.Entry> history(UUID playerId, int limit) {
        List<ClientWallet.Entry> out = new ArrayList<>();
        if (!available() || playerId == null || limit <= 0) return out;
        try {
            Object value = history.invoke(null, playerId, limit);
            if (!(value instanceof List<?> list)) return out;
            for (Object row : list) {
                if (row == null) continue;
                out.add(new ClientWallet.Entry(
                        callLong(row, "time"),
                        callString(row, "type"),
                        callString(row, "direction"),
                        callString(row, "counterparty"),
                        callLong(row, "amount"),
                        callString(row, "reason")));
            }
        } catch (Throwable ignored) { }
        return out;
    }

    /** Exact {@code /pay} behaviour. Server-side only. */
    public static int pay(ServerPlayer from, String targetName, long units) {
        if (!available() || from == null || targetName == null) return 5;
        try {
            Object value = pay.invoke(null, from, targetName, units);
            return value instanceof Number number ? number.intValue() : 5;
        } catch (Throwable t) {
            return 5;
        }
    }

    public static boolean transfer(UUID from, UUID to, long units, String reason) {
        if (!available() || from == null || to == null) return false;
        try {
            Object value = transfer.invoke(null, from, to, units, reason);
            return value instanceof Boolean flag && flag;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Server-side minting (battle-pass rewards). Returns {@code false} when the economy is absent. */
    public static boolean credit(UUID target, long units, String reason) {
        if (!available() || target == null || units <= 0L) return false;
        try {
            Object value = credit.invoke(null, target, units, reason);
            return value instanceof Boolean flag && flag;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Server-side burn (shop purchases). Returns {@code false} when funds are missing or the economy is absent. */
    public static boolean debit(UUID target, long units, String reason) {
        if (!available() || target == null || units <= 0L) return false;
        try {
            Object value = debit.invoke(null, target, units, reason);
            return value instanceof Boolean flag && flag;
        } catch (Throwable t) {
            return false;
        }
    }

    /* --------------------------------------------------------------- reflection */

    private static void probe() {
        if (probed) return;
        synchronized (EconomyBridge.class) {
            if (probed) return;
            try {
                Class<?> api = Class.forName(API);
                balance = api.getMethod("balance", UUID.class);
                history = api.getMethod("history", UUID.class, int.class);
                pay = api.getMethod("pay", ServerPlayer.class, String.class, long.class);
                transfer = api.getMethod("transfer", UUID.class, UUID.class, long.class, String.class);
                credit = api.getMethod("credit", UUID.class, long.class, String.class);
                debit = api.getMethod("debit", UUID.class, long.class, String.class);
                available = true;
            } catch (Throwable t) {
                available = false;
            } finally {
                probed = true;
            }
        }
    }

    private static long callLong(Object row, String name) {
        try {
            Object value = row.getClass().getMethod(name).invoke(row);
            return value instanceof Number number ? number.longValue() : 0L;
        } catch (Throwable t) {
            return 0L;
        }
    }

    private static String callString(Object row, String name) {
        try {
            Object value = row.getClass().getMethod(name).invoke(row);
            return value == null ? "" : String.valueOf(value);
        } catch (Throwable t) {
            return "";
        }
    }
}
