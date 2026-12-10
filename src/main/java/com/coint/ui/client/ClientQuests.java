package com.coint.ui.client;

import com.coint.ui.data.Quests;

import java.util.ArrayList;
import java.util.List;

/** Client-side mirror of the player's quest snapshot. */
public final class ClientQuests {
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static List<Quests.Entry> daily = List.of();
    private static List<Quests.Entry> weekly = List.of();
    private static String day = "";
    private static String week = "";
    private static long dailyResetAt;
    private static long weeklyResetAt;

    private ClientQuests() {}

    public static void update(String newDay, String newWeek, int dailySeconds, int weeklySeconds,
                              List<Quests.Entry> newDaily, List<Quests.Entry> newWeekly) {
        day = newDay;
        week = newWeek;
        daily = newDaily == null ? List.of() : newDaily;
        weekly = newWeekly == null ? List.of() : newWeekly;
        long now = System.currentTimeMillis();
        dailyResetAt = now + Math.max(0, dailySeconds) * 1000L;
        weeklyResetAt = now + Math.max(0, weeklySeconds) * 1000L;
        notifyListeners();
    }

    public static List<Quests.Entry> daily() { return daily; }

    public static List<Quests.Entry> weekly() { return weekly; }

    public static String day() { return day; }

    public static String week() { return week; }

    public static int secondsLeft(boolean weeklySection) {
        long at = weeklySection ? weeklyResetAt : dailyResetAt;
        if (at <= 0L) return 0;
        return (int) Math.max(0L, (at - System.currentTimeMillis()) / 1000L);
    }

    public static void addListener(Runnable listener) {
        if (!LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static void notifyListeners() {
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            try {
                r.run();
            } catch (Throwable ignored) {
                // a broken view must not starve the others
            }
        }
    }
}
