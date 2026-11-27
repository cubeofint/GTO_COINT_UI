package com.coint.cosmetics.client.mui;

import com.coint.cosmetics.api.CosmeticPlacement;
import com.coint.cosmetics.client.ClientOffsetOverrides;

import java.util.ArrayDeque;
import java.util.Deque;

/** Undo stack for the placement tuner: remembers offsets before every drag. */
public final class TuneHistory {
    private record Entry(String itemId, float x, float y, float z) {
    }

    private static final int LIMIT = 64;
    private static final Deque<Entry> STACK = new ArrayDeque<>();

    private TuneHistory() {
    }

    public static void push(String itemId, CosmeticPlacement placement) {
        if (itemId == null || placement == null) {
            return;
        }
        if (STACK.size() >= LIMIT) {
            STACK.removeFirst();
        }
        STACK.addLast(new Entry(itemId, placement.offsetX(), placement.offsetY(), placement.offsetZ()));
    }

    public static boolean canUndo() {
        return !STACK.isEmpty();
    }

    /** Restores the previous offsets; returns false when the stack is empty. */
    public static boolean undo() {
        Entry entry = STACK.pollLast();
        if (entry == null) {
            return false;
        }
        ClientOffsetOverrides.setOffsets(entry.itemId(), entry.x(), entry.y(), entry.z());
        return true;
    }

    public static void clear() {
        STACK.clear();
    }
}
