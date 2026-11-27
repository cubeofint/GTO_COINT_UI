package com.coint.ui.client;

import java.util.ArrayList;
import java.util.List;

/** Private chat of one trade session: recent messages only, cleared when a new trade opens. */
public final class ClientTradeChat {
    public static final int MAX_MESSAGES = 6;
    private static final int MAX_LENGTH = 200;

    public record Message(String name, String text) {
        public boolean system() {
            return name == null || name.isEmpty();
        }
    }

    private static final List<Message> MESSAGES = new ArrayList<>();
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private ClientTradeChat() {}

    public static void open() {
        synchronized (MESSAGES) {
            MESSAGES.clear();
        }
        notifyListeners();
    }

    public static void add(String name, String text) {
        String clean = clean(text);
        if (clean.isEmpty()) return;
        synchronized (MESSAGES) {
            MESSAGES.add(new Message(name == null ? "" : name, clean));
            while (MESSAGES.size() > MAX_MESSAGES) MESSAGES.remove(0);
        }
        notifyListeners();
    }

    public static List<Message> messages() {
        synchronized (MESSAGES) {
            return new ArrayList<>(MESSAGES);
        }
    }

    public static void send(String text) {
        String clean = clean(text);
        if (clean.isEmpty()) return;
        com.coint.ui.network.BpNetwork.CHANNEL.sendToServer(
                new com.coint.ui.network.BpNetwork.TradeChatSendPacket(clean));
    }

    public static void addListener(Runnable listener) {
        if (!LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static String clean(String text) {
        if (text == null) return "";
        String value = text.replace('\n', ' ').replace('\r', ' ').strip();
        // § formatting codes would let a message repaint the whole line
        value = value.replaceAll("\u00a7.", "");
        return value.length() > MAX_LENGTH ? value.substring(0, MAX_LENGTH) : value;
    }

    private static void notifyListeners() {
        for (Runnable listener : new ArrayList<>(LISTENERS)) {
            try {
                listener.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
