package com.coint.ui.client;

import java.util.ArrayList;
import java.util.List;

/** Client mirror of the player's trade reputation (+good / -bad). */
public final class ClientReputation {
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static int up;
    private static int down;
    private static boolean loaded;

    private ClientReputation() {}

    public static void update(int positive, int negative) {
        up = Math.max(0, positive);
        down = Math.max(0, negative);
        loaded = true;
        for (Runnable listener : new ArrayList<>(LISTENERS)) {
            try {
                listener.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }

    public static void clear() {
        up = 0;
        down = 0;
        loaded = false;
    }

    public static int up() { return up; }

    public static int down() { return down; }

    public static int score() { return up - down; }

    public static boolean loaded() { return loaded; }

    public static void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }
}
