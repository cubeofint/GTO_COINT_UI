package com.coint.ui.client;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Client cache for virtual case counts and the latest opening result. */
public final class ClientCases {
    public record Entry(String id, int count, int pity) {
    }

    public record Result(String caseId, ItemStack reward, int index,
                         List<ItemStack> reel, int remaining, boolean guaranteed) {
    }

    private static final List<Runnable> LISTENERS = new ArrayList<>();
    private static volatile List<Entry> entries = List.of();
    private static volatile Result result;
    private static volatile String error;
    private static volatile String claimedCase;
    private static volatile boolean initialized;

    private ClientCases() {
    }

    public static void apply(List<Entry> next) {
        entries = next == null ? List.of() : List.copyOf(next);
        initialized = true;
        notifyListeners();
    }

    /** True once the server sent at least one case list in this session. */
    public static boolean initialized() {
        return initialized;
    }

    /** Catalog JSON was replaced from the server: views showing case definitions must rebuild. */
    public static void catalogChanged() {
        notifyListeners();
    }

    public static void applyResult(Result next) {
        result = next;
        error = null;
        claimedCase = null;
        notifyListeners();
    }

    public static void applyClaimed(String caseId) {
        claimedCase = caseId;
        error = null;
        notifyListeners();
    }

    public static String claimedCase() {
        return claimedCase;
    }

    public static void applyError(String message) {
        error = message;
        notifyListeners();
    }

    public static String error() {
        return error;
    }

    public static void clear() {
        entries = List.of();
        result = null;
        error = null;
        claimedCase = null;
        initialized = false;
    }

    public static List<Entry> entries() {
        return entries;
    }

    public static int count(String caseId) {
        if (caseId == null) return 0;
        for (Entry entry : entries) {
            if (caseId.equals(entry.id())) return Math.max(0, entry.count());
        }
        return 0;
    }

    /** Opens since the last legendary for this case (0..10). */
    public static int pity(String caseId) {
        if (caseId == null) return 0;
        for (Entry entry : entries) {
            if (caseId.equals(entry.id())) return Math.max(0, entry.pity());
        }
        return 0;
    }

    public static Result result() {
        return result;
    }

    public static void clearResult() {
        result = null;
        error = null;
        claimedCase = null;
    }

    public static void addListener(Runnable listener) {
        if (listener != null && !LISTENERS.contains(listener)) LISTENERS.add(listener);
    }

    public static void removeListener(Runnable listener) {
        LISTENERS.remove(listener);
    }

    private static void notifyListeners() {
        for (Runnable listener : List.copyOf(LISTENERS)) {
            try {
                listener.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
