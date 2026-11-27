package com.coint.ui.client;

import java.util.ArrayList;
import java.util.List;

/** Player statistics shown on the profile tab (kills, deaths, play time). */
public final class ClientStats {
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static int kills;
    private static int deaths;
    private static int playTicks;
    /** Epoch millis of the first join, 0 when unknown. */
    private static long firstJoin;

    private ClientStats() {}

    public static void update(int newKills, int newDeaths, int newPlayTicks, long newFirstJoin) {
        kills = newKills;
        deaths = newDeaths;
        playTicks = newPlayTicks;
        firstJoin = newFirstJoin;
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            try {
                r.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }

    public static int kills() { return kills; }

    public static int deaths() { return deaths; }

    public static int playTicks() { return playTicks; }

    public static int playHours() { return playTicks / 20 / 3600; }

    /** Epoch millis of the first join on this server, 0 when the server did not send it. */
    public static long firstJoin() { return firstJoin; }

    public static void addListener(Runnable r) {
        if (!LISTENERS.contains(r)) LISTENERS.add(r);
    }

    public static void removeListener(Runnable r) {
        LISTENERS.remove(r);
    }
}
