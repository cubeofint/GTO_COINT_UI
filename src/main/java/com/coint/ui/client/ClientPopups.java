package com.coint.ui.client;

import java.util.ArrayList;
import java.util.List;

/** Menu popups that are triggered by server events. */
public final class ClientPopups {
    public interface Listener {
        void onClaimDenied();
    }

    private static final List<Listener> LISTENERS = new ArrayList<>();

    private ClientPopups() {}

    public static void add(Listener listener) {
        if (!LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void remove(Listener listener) {
        LISTENERS.remove(listener);
    }

    public static void fireClaimDenied() {
        for (Listener l : new ArrayList<>(LISTENERS)) {
            try {
                l.onClaimDenied();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
