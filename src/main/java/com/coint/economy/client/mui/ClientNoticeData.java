package com.coint.economy.client.mui;

import java.util.ArrayList;
import java.util.List;

/** Last in-terminal notice; the fragment renders it as a bar and auto-hides it. */
public final class ClientNoticeData {
    public record Notice(String text, boolean error, long at) {
    }

    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static Notice current;

    private ClientNoticeData() {
    }

    public static void set(Notice notice) {
        current = notice;
        for (Runnable listener : List.copyOf(LISTENERS)) {
            listener.run();
        }
    }

    public static Notice get() {
        return current;
    }

    public static void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }
}
