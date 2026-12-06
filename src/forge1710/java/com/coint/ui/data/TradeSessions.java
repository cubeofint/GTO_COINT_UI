package com.coint.ui.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;

import com.coint.economy.economy.GluonStore;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.forge.LegacyServer;

/**
 * Server-authoritative trades.
 *
 * <p>
 * Players offer whole inventory slots (0..35). The server keeps the slot indices, so the client
 * can never invent items: at completion the slots are re-read and moved. Both sides have to
 * confirm, and after the second confirmation there is a 3 second window in which any change
 * cancels the deal — this is the anti-scam delay.
 * </p>
 */
public final class TradeSessions {

    public static final int OFFER_SLOTS = 27;
    public static final int CONFIRM_DELAY_MS = 3000;

    private static final class Session {

        final UUID a, b;
        final String aName, bName;
        final int[] aSlots = new int[OFFER_SLOTS];
        final int[] bSlots = new int[OFFER_SLOTS];
        final int[] aCounts = new int[OFFER_SLOTS];
        final int[] bCounts = new int[OFFER_SLOTS];
        /** what each side actually offered; the deal is only valid while these still match */
        ItemStack[] aSnapshot = emptySnapshot();
        ItemStack[] bSnapshot = emptySnapshot();
        boolean aConfirm, bConfirm;
        long completeAt;
        long aCoins, bCoins;

        /** newest offer of each side, applied at most once per server tick */
        final int[] aPendingSlots = new int[OFFER_SLOTS];
        final int[] aPendingCounts = new int[OFFER_SLOTS];
        final int[] bPendingSlots = new int[OFFER_SLOTS];
        final int[] bPendingCounts = new int[OFFER_SLOTS];
        boolean aPending, bPending;
        long aPendingCoins, bPendingCoins;
        long aPendingRev, bPendingRev;

        /** revision of the applied offer, echoed back so the client can trust the server's clamp */
        long aRev, bRev;
        boolean dirty;
        int countdownSent = -1;
        long aLastChat, bLastChat;

        Session(EntityPlayerMP first, EntityPlayerMP second) {
            a = first.getUniqueID();
            b = second.getUniqueID();
            aName = first.getCommandSenderName();
            bName = second.getCommandSenderName();
            java.util.Arrays.fill(aSlots, -1);
            java.util.Arrays.fill(bSlots, -1);
            java.util.Arrays.fill(aCounts, 1);
            java.util.Arrays.fill(bCounts, 1);
            java.util.Arrays.fill(aPendingSlots, -1);
            java.util.Arrays.fill(bPendingSlots, -1);
        }
    }

    private static final Map<UUID, Session> BY_PLAYER = new HashMap<>();
    private static final java.util.Set<Session> SESSIONS = new java.util.LinkedHashSet<>();

    private TradeSessions() {}

    public static void clear() {
        BY_PLAYER.clear();
        SESSIONS.clear();
    }

    public static boolean inTrade(EntityPlayerMP player) {
        return BY_PLAYER.containsKey(player.getUniqueID());
    }

    /** @return false when either player is already trading; a second session would corrupt both. */
    public static boolean open(EntityPlayerMP first, EntityPlayerMP second) {
        if (inTrade(first) || inTrade(second)) return false;
        Session session = new Session(first, second);
        BY_PLAYER.put(first.getUniqueID(), session);
        BY_PLAYER.put(second.getUniqueID(), session);
        SESSIONS.add(session);
        com.coint.ui.network.BpNetwork.tradeOpen(first, second.getCommandSenderName());
        com.coint.ui.network.BpNetwork.tradeOpen(second, first.getCommandSenderName());
        broadcast(session);
        return true;
    }

    /**
     * Queues the newest offer. Inventory lookups and broadcasts happen once per server tick in
     * {@link #tick(MinecraftServer)}, so a client cannot amplify its traffic by spamming packets.
     */
    public static void offer(EntityPlayerMP player, int[] slots, int[] counts, long coins, long rev) {
        Session s = BY_PLAYER.get(player.getUniqueID());
        if (s == null) return;
        boolean isA = s.a.equals(player.getUniqueID());
        int[] pendingSlots = isA ? s.aPendingSlots : s.bPendingSlots;
        int[] pendingCounts = isA ? s.aPendingCounts : s.bPendingCounts;

        java.util.Arrays.fill(pendingSlots, -1);
        int n = Math.min(OFFER_SLOTS, slots.length);
        for (int i = 0; i < n; i++) {
            pendingSlots[i] = slots[i];
            pendingCounts[i] = counts != null && i < counts.length ? counts[i] : 1;
        }
        if (isA) {
            s.aPending = true;
            s.aPendingCoins = coins;
            s.aPendingRev = rev;
        } else {
            s.bPending = true;
            s.bPendingCoins = coins;
            s.bPendingRev = rev;
        }
    }

    /** Turns the queued arrays into a validated offer, clamped to the real inventory. */
    private static void applyOffer(EntityPlayerMP player, Session s, boolean isA) {
        int[] pendingSlots = isA ? s.aPendingSlots : s.bPendingSlots;
        int[] pendingCounts = isA ? s.aPendingCounts : s.bPendingCounts;
        long pendingCoins = isA ? s.aPendingCoins : s.bPendingCoins;
        long rev = isA ? s.aPendingRev : s.bPendingRev;
        int[] target = isA ? s.aSlots : s.bSlots;
        int[] amounts = isA ? s.aCounts : s.bCounts;

        java.util.Arrays.fill(target, -1);
        int next = 0;
        for (int i = 0; i < OFFER_SLOTS; i++) {
            int slot = pendingSlots[i];
            if (slot < 0 || slot > 35) continue;
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (LegacyItems.empty(stack)) continue;
            if (contains(target, next, slot)) continue; // no duplicates

            int wanted = pendingCounts[i];
            amounts[next] = Math.max(1, Math.min(Math.min(wanted, stack.stackSize), stack.getMaxStackSize()));
            target[next++] = slot;
        }
        long max = balanceOf(player);
        long amount = Math.max(0L, Math.min(pendingCoins, max));

        if (isA) {
            s.aCoins = amount;
            s.aRev = rev;
            s.aSnapshot = resolve(player, s.aSlots, s.aCounts);
        } else {
            s.bCoins = amount;
            s.bRev = rev;
            s.bSnapshot = resolve(player, s.bSlots, s.bCounts);
        }
        resetConfirm(s);
        s.dirty = true;
    }

    private static void applyPending(EntityPlayerMP a, EntityPlayerMP b, Session s) {
        if (s.aPending) {
            s.aPending = false;
            applyOffer(a, s, true);
        }
        if (s.bPending) {
            s.bPending = false;
            applyOffer(b, s, false);
        }
    }

    public static void confirm(EntityPlayerMP player) {
        Session s = BY_PLAYER.get(player.getUniqueID());
        if (s == null) return;
        boolean isA = s.a.equals(player.getUniqueID());
        boolean already = isA ? s.aConfirm : s.bConfirm;

        // the offer that was sent right before the confirm must be applied first
        if (isA) {
            if (s.aPending) {
                s.aPending = false;
                applyOffer(player, s, true);
            }
            s.aConfirm = true;
        } else {
            if (s.bPending) {
                s.bPending = false;
                applyOffer(player, s, false);
            }
            s.bConfirm = true;
        }

        if (!already) {
            system(s, (isA ? s.aName : s.bName) + " подтвердил обмен");
        }
        if (s.aConfirm && s.bConfirm) {
            if (s.completeAt == 0L) {
                s.completeAt = System.currentTimeMillis() + CONFIRM_DELAY_MS;
                system(s, "Оба готовы. Обмен через 3 секунды…");
            }
        }
        s.dirty = true;
    }

    /** Private trade chat: only the two participants, one short message per tick at most. */
    public static void chat(EntityPlayerMP player, String text) {
        Session s = BY_PLAYER.get(player.getUniqueID());
        if (s == null) return;
        String clean = text == null ? ""
            : text.replace('\n', ' ')
                .replace('\r', ' ')
                .strip();
        clean = clean.replaceAll("\u00a7.", "");
        if (clean.isEmpty()) return;
        if (clean.length() > 200) clean = clean.substring(0, 200);

        boolean isA = s.a.equals(player.getUniqueID());
        long now = System.currentTimeMillis();
        if (now - (isA ? s.aLastChat : s.bLastChat) < 150L) return;
        if (isA) s.aLastChat = now;
        else s.bLastChat = now;

        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        EntityPlayerMP a = LegacyServer.player(s.a);
        EntityPlayerMP b = LegacyServer.player(s.b);
        if (a == null || b == null) return;

        // both sides must see the actual sender, not the name of whoever receives the packet
        String sender = isA ? s.aName : s.bName;
        com.coint.ui.network.BpNetwork.tradeChat(a, sender, clean);
        com.coint.ui.network.BpNetwork.tradeChat(b, sender, clean);
    }

    private static void system(Session s, String text) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        EntityPlayerMP a = LegacyServer.player(s.a);
        EntityPlayerMP b = LegacyServer.player(s.b);
        if (a == null || b == null) return;
        com.coint.ui.network.BpNetwork.tradeChat(a, "", text);
        com.coint.ui.network.BpNetwork.tradeChat(b, "", text);
    }

    public static void cancel(EntityPlayerMP player) {
        Session s = BY_PLAYER.get(player.getUniqueID());
        if (s == null) return;
        close(s, "Обмен отменён");
    }

    /** Force-closes the session without a client packet (death, kick, admin action). */
    public static void abort(EntityPlayerMP player, String reason) {
        Session s = BY_PLAYER.get(player.getUniqueID());
        if (s == null) return;
        close(s, reason);
    }

    private static void resetConfirm(Session s) {
        if (s.aConfirm || s.bConfirm || s.completeAt != 0L) {
            s.aConfirm = false;
            s.bConfirm = false;
            s.completeAt = 0L;
        }
        s.countdownSent = -1;
    }

    /** Called once per server tick. All packet-driven work is coalesced into this loop. */
    public static void tick(MinecraftServer server) {
        if (BY_PLAYER.isEmpty()) return;
        List<Session> sessions = new ArrayList<>(SESSIONS);
        for (Session s : sessions) {
            EntityPlayerMP a = LegacyServer.player(s.a);
            EntityPlayerMP b = LegacyServer.player(s.b);
            if (a == null || b == null) {
                close(s, "Игрок вышел из игры");
                continue;
            }

            applyPending(a, b, s);

            if (s.completeAt != 0L) {
                long now = System.currentTimeMillis();
                int countdown = (int) Math.max(0L, (s.completeAt - now + 999L) / 1000L);
                if (countdown != s.countdownSent) {
                    if (!snapshotMatches(a, s.aSlots, s.aCounts, s.aSnapshot)
                        || !snapshotMatches(b, s.bSlots, s.bCounts, s.bSnapshot)) {
                        // someone moved/replaced an offered stack during the countdown
                        resetConfirm(s);
                        refreshSnapshots(a, b, s);
                        s.dirty = true;
                        notice(a, "Предложение изменилось — подтвердите заново");
                        notice(b, "Предложение изменилось — подтвердите заново");
                    } else if (now >= s.completeAt) {
                        complete(a, b, s);
                        continue;
                    } else {
                        s.countdownSent = countdown;
                        s.dirty = true; // one packet per second, not one per tick
                    }
                } else if (now >= s.completeAt) {
                    complete(a, b, s);
                    continue;
                }
            }

            if (s.dirty) {
                broadcast(s);
                s.dirty = false;
            }
        }
    }

    private static void complete(EntityPlayerMP a, EntityPlayerMP b, Session s) {
        // last line of defence: what the players confirmed must still be in the slots
        if (!snapshotMatches(a, s.aSlots, s.aCounts, s.aSnapshot)
            || !snapshotMatches(b, s.bSlots, s.bCounts, s.bSnapshot)) {
            close(s, "Предложение изменилось — обмен отменён");
            return;
        }

        ItemStack[] forA = resolve(b, s.bSlots, s.bCounts);
        ItemStack[] forB = resolve(a, s.aSlots, s.aCounts);

        // the offered stacks leave the inventory before the incoming ones arrive, so the
        // free space has to be measured after that removal (partial offers can free a slot)
        ItemStack[] afterA = afterTrade(a, s.aSlots, s.aCounts, forA);
        ItemStack[] afterB = afterTrade(b, s.bSlots, s.bCounts, forB);
        if (afterA == null || afterB == null) {
            close(s, "Не хватает места в инвентаре");
            return;
        }
        if (!GluonStore.exchange(a.getUniqueID(), b.getUniqueID(), s.aCoins, s.bCoins, "trade")) {
            close(s, "Не удалось перевести глюоны. Проверьте баланс и лимит кошелька.");
            return;
        }
        LegacyItems.setInventory(a, afterA);
        LegacyItems.setInventory(b, afterB);

        String aToB = describeTrade(forB, s.aCoins);
        String bToA = describeTrade(forA, s.bCoins);
        com.coint.ui.risk.TradeRisk.Report risk = com.coint.ui.risk.TradeRisk
            .evaluate(a, b, forA, forB, s.aCoins, s.bCoins);
        if (risk.score() > 0 || risk.unpriced() > 0) {
            com.coint.ui.CointUiMod.LOGGER.info(
                "[Risk] {} <-> {} score={} unpriced={} {}",
                s.aName,
                s.bName,
                risk.score(),
                risk.unpriced(),
                risk.reasons());
        }

        // coins moved: refresh the wallet chips without waiting for the 10 s heartbeat
        com.coint.ui.data.Wallet.pushBalance(a);
        com.coint.ui.data.Wallet.pushBalance(b);

        com.coint.ui.discord.DiscordLog.trade(
            "Обмен завершён",
            "**" + s.aName + " → " + s.bName + "**\n" + aToB + "\n**" + s.bName + " → " + s.aName + "**\n" + bToA,
            risk.score(),
            risk.reasons(),
            risk.unpriced());
        close(s, "Обмен завершён", true);
    }

    /** Item list for one direction: quantity, id and the display name, plus the gluon amount. */
    private static String describeTrade(ItemStack[] stacks, long coins) {
        java.util.LinkedHashMap<String, Integer> counts = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<String, String> names = new java.util.LinkedHashMap<>();
        for (ItemStack stack : stacks) {
            if (stack == null || LegacyItems.empty(stack)) continue;
            String id = LegacyItems.id(stack);
            counts.merge(id, stack.stackSize, Integer::sum);
            names.putIfAbsent(id, stack.getDisplayName());
        }

        StringBuilder text = new StringBuilder();
        int shown = 0;
        for (var entry : counts.entrySet()) {
            if (shown >= 20 || text.length() > 1400) {
                text.append("• … ещё ")
                    .append(counts.size() - shown)
                    .append(" поз.\n");
                break;
            }
            String id = entry.getKey();
            String name = names.getOrDefault(id, id);
            text.append("• ")
                .append(entry.getValue())
                .append(" × **")
                .append(name)
                .append("** (`")
                .append(id)
                .append("`)\n");
            shown++;
        }
        if (coins > 0L) {
            text.append("• **")
                .append(com.coint.economy.economy.GluonMath.format(coins))
                .append(" G**\n");
        }
        if (text.length() == 0) text.append("• пусто\n");
        return text.toString();
    }

    private static boolean contains(int[] slots, int length, int slot) {
        for (int i = 0; i < length; i++) if (slots[i] == slot) return true;
        return false;
    }

    private static ItemStack[] emptySnapshot() {
        ItemStack[] out = new ItemStack[OFFER_SLOTS];
        return out;
    }

    private static boolean snapshotMatches(EntityPlayerMP player, int[] slots, int[] amounts, ItemStack[] expected) {
        ItemStack[] current = resolve(player, slots, amounts);
        for (int i = 0; i < OFFER_SLOTS; i++) {
            if (!sameStack(expected[i], current[i])) return false;
        }
        return true;
    }

    private static boolean sameStack(ItemStack a, ItemStack b) {
        if (LegacyItems.empty(a) || LegacyItems.empty(b)) return LegacyItems.empty(a) && LegacyItems.empty(b);
        return a.stackSize == b.stackSize && LegacyItems.matches(a, b);
    }

    private static void refreshSnapshots(EntityPlayerMP a, EntityPlayerMP b, Session s) {
        s.aSnapshot = resolve(a, s.aSlots, s.aCounts);
        s.bSnapshot = resolve(b, s.bSlots, s.bCounts);
    }

    private static void notice(EntityPlayerMP player, String text) {
        LegacyServer.tell(player, "§6[COINT] §7" + text);
    }

    private static ItemStack[] resolve(EntityPlayerMP player, int[] slots, int[] amounts) {
        ItemStack[] out = new ItemStack[OFFER_SLOTS];
        for (int i = 0; i < OFFER_SLOTS; i++) {
            int slot = slots[i];
            if (slot < 0 || slot > 35) {
                continue;
            }
            ItemStack stack = player.inventory.getStackInSlot(slot);
            out[i] = LegacyItems.empty(stack) ? null : LegacyItems.copy(stack, Math.min(amounts[i], stack.stackSize));
        }
        return out;
    }

    private static ItemStack[] afterTrade(EntityPlayerMP player, int[] takeSlots, int[] takeAmounts,
        ItemStack[] incoming) {
        ItemStack[] next = LegacyItems.inventory(player);
        for (int i = 0; i < takeSlots.length; i++) {
            int slot = takeSlots[i];
            if (slot < 0 || slot >= next.length || LegacyItems.empty(next[slot])) continue;
            next[slot] = LegacyItems.copy(next[slot], next[slot].stackSize - takeAmounts[i]);
        }
        for (ItemStack stack : incoming) {
            if (!LegacyItems.empty(stack) && !LegacyItems.insert(next, stack)) return null;
        }
        return next;
    }

    /* ---------------------------------------------------- gluons (optional mod) */

    public static long balanceOf(EntityPlayerMP player) {
        return GluonStore.balanceOf(player.getUniqueID());
    }

    private static void close(Session s, String reason) {
        close(s, reason, false);
    }

    private static void close(Session s, String reason, boolean success) {
        BY_PLAYER.remove(s.a, s);
        BY_PLAYER.remove(s.b, s);
        SESSIONS.remove(s);
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        EntityPlayerMP a = LegacyServer.player(s.a);
        EntityPlayerMP b = LegacyServer.player(s.b);
        if (a != null) com.coint.ui.network.BpNetwork.tradeClosed(a, reason, success);
        if (b != null) com.coint.ui.network.BpNetwork.tradeClosed(b, reason, success);

        // errors also go to the notifier, so the player gets the chime even with the window open
        if (!success && !"Обмен отменён".equals(reason)) {
            if (a != null) com.coint.ui.api.Notifications.to(a, reason);
            if (b != null) com.coint.ui.api.Notifications.to(b, reason);
        }
    }

    private static void broadcast(Session s) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        EntityPlayerMP a = LegacyServer.player(s.a);
        EntityPlayerMP b = LegacyServer.player(s.b);
        if (a == null || b == null) return;

        int countdown = 0;
        if (s.completeAt != 0L) {
            countdown = (int) Math.max(0L, (s.completeAt - System.currentTimeMillis() + 999L) / 1000L);
        }

        com.coint.ui.network.BpNetwork.tradeState(
            a,
            s.aName,
            s.bName,
            resolve(a, s.aSlots, s.aCounts),
            resolve(b, s.bSlots, s.bCounts),
            s.aConfirm,
            s.bConfirm,
            countdown,
            s.aCoins,
            s.bCoins,
            s.aRev,
            s.aSlots,
            s.aCounts);
        com.coint.ui.network.BpNetwork.tradeState(
            b,
            s.bName,
            s.aName,
            resolve(b, s.bSlots, s.bCounts),
            resolve(a, s.aSlots, s.aCounts),
            s.bConfirm,
            s.aConfirm,
            countdown,
            s.bCoins,
            s.aCoins,
            s.bRev,
            s.bSlots,
            s.bCounts);
    }
}
