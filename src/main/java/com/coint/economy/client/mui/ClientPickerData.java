package com.coint.economy.client.mui;

import com.coint.economy.trade.S2CPickerPacket;

import java.util.ArrayList;
import java.util.List;

/** Latest picker page from the server; the fragment re-renders only the grid when it arrives. */
public final class ClientPickerData {
    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static S2CPickerPacket current;

    private ClientPickerData() {
    }

    public static void set(S2CPickerPacket packet) {
        current = packet;
        for (Runnable listener : List.copyOf(LISTENERS)) {
            listener.run();
        }
    }

    public static S2CPickerPacket get() {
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
