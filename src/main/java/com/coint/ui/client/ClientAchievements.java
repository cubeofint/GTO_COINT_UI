package com.coint.ui.client;

import com.coint.ui.data.Achievements;

import java.util.ArrayList;
import java.util.List;

/** Client mirror of the lifetime achievement counters. */
public final class ClientAchievements {
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static List<Achievements.Entry> entries = List.of();

    private ClientAchievements() {}

    public static void update(List<Achievements.Entry> newEntries) {
        entries = newEntries == null ? List.of() : newEntries;
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            try {
                r.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }

    public static List<Achievements.Entry> entries() { return entries; }

    public static Achievements.Entry find(String id) {
        for (Achievements.Entry e : entries) if (e.id().equals(id)) return e;
        return null;
    }

    public static void addListener(Runnable r) {
        if (!LISTENERS.contains(r)) LISTENERS.add(r);
    }

    public static void removeListener(Runnable r) {
        LISTENERS.remove(r);
    }
}
