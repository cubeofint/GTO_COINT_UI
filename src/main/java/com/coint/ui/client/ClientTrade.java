package com.coint.ui.client;

import java.util.ArrayList;
import java.util.List;

/** Trade request state for the exchange tab. */
public final class ClientTrade {
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static List<String> online = List.of();
    private static String pendingTarget = null;
    private static long deadline;
    private static String message = null;
    private static boolean messageOk = true;
    private static long messageAt;
    private static final long MESSAGE_TTL = 8000L;

    private ClientTrade() {}

    public static void setOnline(List<String> names) {
        online = names == null ? List.of() : names;
        notifyListeners();
    }

    public static List<String> online() { return online; }

    public static void sent(String target, int seconds) {
        pendingTarget = target;
        deadline = System.currentTimeMillis() + Math.max(1, seconds) * 1000L;
        message = null;
        notifyListeners();
    }

    public static void incoming(String from) {
        message = from + " предлагает обмен";
        messageOk = true;
        messageAt = System.currentTimeMillis();
        notifyListeners();
    }

    public static void result(String text, boolean ok) {
        pendingTarget = null;
        message = text;
        messageOk = ok;
        messageAt = System.currentTimeMillis();
        notifyListeners();
    }

    /** Status lines fade away on their own after a few seconds. */
    public static boolean messageAlive() {
        return message != null && System.currentTimeMillis() - messageAt < MESSAGE_TTL;
    }

    public static String pendingTarget() { return pendingTarget; }

    public static int secondsLeft() {
        if (pendingTarget == null) return 0;
        return (int) Math.max(0L, (deadline - System.currentTimeMillis()) / 1000L);
    }

    public static String message() { return messageAlive() ? message : null; }

    public static boolean messageOk() { return messageOk; }

    public static void clearMessage() {
        message = null;
        notifyListeners();
    }

    public static void addListener(Runnable r) {
        if (!LISTENERS.contains(r)) LISTENERS.add(r);
    }

    public static void removeListener(Runnable r) {
        LISTENERS.remove(r);
    }

    private static void notifyListeners() {
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            try {
                r.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
