package com.coint.ui.client;

import java.util.ArrayList;
import java.util.List;

/** Broadcasts finished quests to whoever wants to react (the in-menu popup). */
public final class ClientQuestEvents {
    public interface Listener {
        void onQuestDone(String metric, int xp, boolean weekly);
    }

    private static final List<Listener> LISTENERS = new ArrayList<>();

    private ClientQuestEvents() {}

    public static void add(Listener listener) {
        if (!LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void remove(Listener listener) {
        LISTENERS.remove(listener);
    }

    public static void fire(String metric, int xp, boolean weekly) {
        for (Listener l : new ArrayList<>(LISTENERS)) {
            try {
                l.onQuestDone(metric, xp, weekly);
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
