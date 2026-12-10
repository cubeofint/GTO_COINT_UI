package com.coint.ui.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** State of the open trade window. */
public final class ClientTradeScreen {
    public static final int SLOTS = 27;

    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private static String opponent = "";
    private static ItemStack[] mine = empty();
    private static ItemStack[] theirs = empty();
    private static boolean myConfirm;
    private static boolean theirConfirm;
    private static long countdownUntil;
    private static final int[] slots = new int[SLOTS];
    private static final int[] counts = new int[SLOTS];
    /** increments on every send; the server echoes it so stale responses cannot rewrite the offer */
    private static long offerRev;
    private static long coins;
    private static long theirCoins;
    /** true once the server ended the trade, so closing the view must not send another cancel */
    private static boolean serverClosed;
    private static ItemStack[] lastTheirs = empty();
    private static long lastTheirCoins;
    private static boolean lastTheirConfirm;
    private static String offerWarning;
    private static long offerWarningAt;
    private static final long WARNING_TTL = 3000L;
    private static final boolean[] CHANGED = new boolean[SLOTS];
    private static long changedAt;
    private static boolean sawTheirOffer;

    private ClientTradeScreen() {}

    private static ItemStack[] empty() {
        ItemStack[] out = new ItemStack[SLOTS];
        Arrays.fill(out, ItemStack.EMPTY);
        return out;
    }

    public static void open(String name) {
        opponent = name == null ? "" : name;
        mine = empty();
        theirs = empty();
        myConfirm = false;
        theirConfirm = false;
        countdownUntil = 0L;
        Arrays.fill(slots, -1);
        Arrays.fill(counts, 1);
        offerRev = 0L;
        coins = 0;
        theirCoins = 0;
        serverClosed = false;
        lastTheirs = empty();
        lastTheirCoins = 0L;
        lastTheirConfirm = false;
        offerWarning = null;
        offerWarningAt = 0L;
        java.util.Arrays.fill(CHANGED, false);
        changedAt = 0L;
        sawTheirOffer = false;
        ClientPrefs.pushTradePartner(opponent);
        ClientTradeChat.open();

        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.setScreen(null);
            mc.tell(com.coint.ui.client.mui.MuiDashboard::openTrade);
        });
    }

    public static void update(String name, ItemStack[] my, ItemStack[] their,
                              boolean mineConfirm, boolean theirOk, int count,
                              long myCoins, long theirCoins,
                              long myRev, int[] mySlots, int[] myCounts) {
        if (name != null && !name.isEmpty()) opponent = name;
        if (my != null) mine = my;

        boolean partnerChanged = false;
        java.util.Arrays.fill(CHANGED, false);
        if (their != null) {
            if (!sawTheirOffer) {
                sawTheirOffer = true;
                lastTheirs = their.clone();
            } else {
                for (int i = 0; i < SLOTS; i++) {
                    ItemStack next = i < their.length ? their[i] : ItemStack.EMPTY;
                    ItemStack prev = i < lastTheirs.length ? lastTheirs[i] : ItemStack.EMPTY;
                    if (!ItemStack.matches(prev, next)) {
                        partnerChanged = true;
                        CHANGED[i] = true;
                    }
                }
                lastTheirs = their.clone();
            }
            if (theirCoins != lastTheirCoins && sawTheirOffer) partnerChanged = true;
            if (lastTheirConfirm && !theirOk) partnerChanged = true;
        }
        lastTheirCoins = theirCoins;
        lastTheirConfirm = theirOk;
        if (partnerChanged) changedAt = System.currentTimeMillis();

        if (partnerChanged && myConfirm) {
            offerWarning = L10n.tr("coint_ui.trade.offer_changed");
            offerWarningAt = System.currentTimeMillis();
        }

        if (their != null) theirs = their;
        myConfirm = mineConfirm;
        theirConfirm = theirOk;
        countdownUntil = count > 0 ? System.currentTimeMillis() + count * 1000L : 0L;
        ClientTradeScreen.theirCoins = theirCoins;
        if (myCoins != coins && !editingCoins) coins = myCoins;

        // only an acknowledgement of our latest packet may rewrite the local offer; otherwise
        // a delayed response would resurrect a stack the player already removed. The arrays are
        // owned by the ModernUI thread, so the adoption itself is posted there.
        final long ackRev = myRev;
        final int[] ackSlots = mySlots == null ? null : mySlots.clone();
        final int[] ackCounts = myCounts == null ? null : myCounts.clone();
        icyllis.modernui.mc.MuiModApi.postToUiThread(() -> {
            if (ackRev != offerRev || ackSlots == null || ackCounts == null) return;
            for (int i = 0; i < SLOTS; i++) {
                slots[i] = i < ackSlots.length && ackSlots[i] >= 0 && ackSlots[i] <= 35
                        ? ackSlots[i] : -1;
                counts[i] = i < ackCounts.length ? Math.max(1, ackCounts[i]) : 1;
            }
            notifyListeners();
        });
        notifyListeners();
    }

    public static void closed(String reason, boolean success) {
        serverClosed = true;
        if (success) UiSounds.notice();
        notifyListeners();
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof icyllis.modernui.mc.MuiScreen) {
            mc.execute(() -> mc.setScreen(null));
        }
        if (mc.player != null && reason != null && !reason.isBlank()) {
            mc.player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "§6[COINT] §7" + reason));
        }
    }

    public static String opponent() { return opponent; }

    public static ItemStack[] mine() { return mine; }

    public static ItemStack[] theirs() { return theirs; }

    public static boolean myConfirm() { return myConfirm; }

    public static boolean theirConfirm() { return theirConfirm; }

    /** True for three seconds after this slot changed in the partner's offer. */
    public static boolean changedSlot(int index) {
        return index >= 0 && index < SLOTS && CHANGED[index]
                && System.currentTimeMillis() - changedAt < 3000L;
    }

    /** True while our offer is locked by the confirm button. */
    public static boolean locked() {
        return myConfirm;
    }

    /** Visible for a few seconds after the partner edits the offer while we were ready. */
    public static String offerWarning() {
        if (offerWarning == null) return null;
        if (System.currentTimeMillis() - offerWarningAt > WARNING_TTL) {
            offerWarning = null;
            return null;
        }
        return offerWarning;
    }

    /** Seconds left before the trade is finalised, counted locally so the number actually ticks. */
    public static int countdown() {
        if (countdownUntil <= 0L) return 0;
        long left = countdownUntil - System.currentTimeMillis();
        return left <= 0L ? 0 : (int) ((left + 999L) / 1000L);
    }

    public static int[] slots() { return slots; }

    public static long coins() { return coins; }

    public static long theirCoins() { return theirCoins; }

    private static boolean editingCoins;

    /** True while the player is typing the amount, so server echoes do not fight the field. */
    public static void setEditingCoins(boolean editing) {
        editingCoins = editing;
    }

    public static void setCoins(long amount) {
        if (myConfirm) return;
        coins = Math.max(0L, amount);
        myConfirm = false;
        sendOffer();
    }

    public static void clearSlot(int index) {
        if (myConfirm) return;
        if (index < 0 || index >= SLOTS) return;
        slots[index] = -1;
        counts[index] = 1;
        myConfirm = false;
        sendOffer();
    }

    /** Left click: offer the whole stack, or take the whole offer back. */
    public static void clickInventorySlot(int inventorySlot) {
        if (myConfirm) return;
        int offer = offerIndexOf(inventorySlot);
        if (offer >= 0) {
            clearSlot(offer);
            return;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i] < 0) {
                slots[i] = inventorySlot;
                counts[i] = stackSize(inventorySlot);
                myConfirm = false;
                sendOffer();
                return;
            }
        }
    }

    public static int countAt(int index) {
        return index >= 0 && index < SLOTS ? counts[index] : 0;
    }

    /** How many items of this inventory slot are currently reserved by the offer. */
    public static int offeredCount(int inventorySlot) {
        int index = offerIndexOf(inventorySlot);
        return index >= 0 ? counts[index] : 0;
    }

    /** Mouse wheel over an offered cell: +/- amount, shift gives a bigger step. */
    public static void adjustOfferCount(int index, int delta) {
        if (myConfirm) return;
        if (index < 0 || index >= SLOTS || slots[index] < 0) return;
        int max = Math.max(1, Math.min(64, stackSize(slots[index])));
        int next = counts[index] + delta;
        if (next <= 0) {
            slots[index] = -1;
            counts[index] = 1;
        } else {
            counts[index] = Math.min(max, next);
        }
        myConfirm = false;
        sendOffer();
    }

    /**
     * Mouse wheel over the inventory: the first notch adds one step to the offer and the cell
     * shows the remainder. Wheel down shrinks an existing offer; click still takes the whole stack.
     */
    public static void adjustInventoryCount(int inventorySlot, int delta) {
        if (myConfirm) return;
        int index = offerIndexOf(inventorySlot);
        if (index >= 0) {
            adjustOfferCount(index, delta);
            return;
        }

        // wheel up puts one step into the offer (1, or 10 with Shift); further notches resize it
        if (delta <= 0) return;
        int max = Math.max(1, Math.min(64, stackSize(inventorySlot)));
        int amount = Math.max(1, Math.min(max, delta));
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i] < 0) {
                slots[i] = inventorySlot;
                counts[i] = amount;
                myConfirm = false;
                sendOffer();
                return;
            }
        }
    }

    private static int stackSize(int inventorySlot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || inventorySlot < 0 || inventorySlot > 35) return 1;
        return Math.max(1, mc.player.getInventory().getItem(inventorySlot).getCount());
    }

    public static boolean isOffered(int inventorySlot) {
        return offerIndexOf(inventorySlot) >= 0;
    }

    public static int offerIndexOf(int inventorySlot) {
        for (int i = 0; i < SLOTS; i++) if (slots[i] == inventorySlot) return i;
        return -1;
    }

    private static void sendOffer() {
        // keep the offer packed so it always fills cells from the first one
        int next = 0;
        int[] packed = new int[SLOTS];
        int[] packedCounts = new int[SLOTS];
        java.util.Arrays.fill(packed, -1);
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i] < 0) continue;
            packed[next] = slots[i];
            packedCounts[next] = counts[i];
            next++;
        }
        System.arraycopy(packed, 0, slots, 0, SLOTS);
        System.arraycopy(packedCounts, 0, counts, 0, SLOTS);

        com.coint.ui.network.BpNetwork.CHANNEL.sendToServer(
                new com.coint.ui.network.BpNetwork.TradeOfferPacket(
                        slots.clone(), counts.clone(), coins, ++offerRev));
        notifyListeners();
    }

    public static void confirm() {
        if (myConfirm) return;
        myConfirm = true;
        com.coint.ui.network.BpNetwork.CHANNEL.sendToServer(
                new com.coint.ui.network.BpNetwork.TradeConfirmPacket());
        notifyListeners();
    }

    /** Closes the window locally (used when the server went silent). */
    public static void forceClose() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof icyllis.modernui.mc.MuiScreen) {
            mc.execute(() -> mc.setScreen(null));
        }
    }

    public static void cancel() {
        com.coint.ui.network.BpNetwork.CHANNEL.sendToServer(
                new com.coint.ui.network.BpNetwork.TradeCancelPacket());
    }

    /** The player closed the window (Esc, E, another screen): end the trade for both sides. */
    public static void closeFromUi() {
        if (serverClosed) return;
        cancel();
    }

    public static void addListener(Runnable r) {
        if (!LISTENERS.contains(r)) LISTENERS.add(r);
    }

    public static void removeListener(Runnable r) {
        LISTENERS.remove(r);
    }

    private static void notifyListeners() {
        for (Runnable r : new ArrayList<>(LISTENERS)) {
            try {
                r.run();
            } catch (Throwable ignored) {
                // one broken view must not stop the rest
            }
        }
    }
}
