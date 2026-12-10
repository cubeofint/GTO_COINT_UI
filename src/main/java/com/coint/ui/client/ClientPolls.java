package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import com.coint.ui.polls.PollPayload;
import com.coint.ui.polls.PollView;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.List;

/** Client mirror of the poll list; written only by {@code PollNetwork}. */
public final class ClientPolls {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static volatile List<PollView> POLLS = List.of();
    private static volatile boolean canManage;
    private static volatile boolean loaded;

    private ClientPolls() {}

    public static void apply(String json) {
        try {
            PollPayload payload = GSON.fromJson(json, PollPayload.class);
            if (payload == null) return;
            POLLS = payload.polls == null ? List.of() : List.copyOf(payload.polls);
            canManage = payload.canManage;
            loaded = true;
            notifyListeners();
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Polls] bad snapshot: {}", throwable.toString());
        }
    }

    public static void clear() {
        POLLS = List.of();
        canManage = false;
        loaded = false;
        notifyListeners();
    }

    public static List<PollView> polls() {
        return POLLS;
    }

    public static boolean loaded() {
        return loaded;
    }

    public static boolean canManage() {
        return canManage;
    }

    /** True when at least one open poll has not been answered by this player. */
    public static boolean hasUnvoted() {
        return !unanswered().isEmpty();
    }

    /** Open polls this player can still answer (premium-only polls respect the pass). */
    public static List<PollView> unanswered() {
        boolean premium = ClientBpCache.isPremium();
        List<PollView> out = new ArrayList<>();
        for (PollView poll : POLLS) {
            if (!poll.open || poll.voted != 0) continue;
            if ("premium".equalsIgnoreCase(poll.audience) && !premium) continue;
            out.add(poll);
        }
        return out;
    }

    public static PollView byId(String id) {
        if (id == null) return null;
        for (PollView poll : POLLS) {
            if (id.equals(poll.id)) return poll;
        }
        return null;
    }

    public static void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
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
