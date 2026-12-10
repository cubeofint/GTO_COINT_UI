package com.coint.economy.client.mui;

import com.coint.economy.trade.S2COpenTerminalPacket;

import java.util.ArrayList;
import java.util.List;

/** Last terminal state from the server, plus a tiny listener list for in-place refreshes. */
public final class ClientTerminalData {
    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static S2COpenTerminalPacket current;

    private ClientTerminalData() {
    }

    public static void set(S2COpenTerminalPacket packet) {
        current = packet;
        for (Runnable listener : List.copyOf(LISTENERS)) {
            listener.run();
        }
    }

    public static S2COpenTerminalPacket get() {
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

    public static void clear() {
        current = null;
    }
}
