package com.coint.economy.trade;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative trades.
 *
 * <p>Players offer whole inventory slots (0..35). The server keeps the slot indices, so the client
 * can never invent items: at completion the slots are re-read and moved. Both sides have to
 * confirm, and after the second confirmation there is a 3 second window in which any change
 * cancels the deal — this is the anti-scam delay.</p>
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

        Session(ServerPlayer first, ServerPlayer second) {
            a = first.getUUID();
            b = second.getUUID();
            aName = first.getScoreboardName();
            bName = second.getScoreboardName();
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

    public static boolean inTrade(ServerPlayer player) {
        return BY_PLAYER.containsKey(player.getUUID());
    }

    /** @return false when either player is already trading; a second session would corrupt both. */
    public static boolean open(ServerPlayer first, ServerPlayer second) {
        if (inTrade(first) || inTrade(second)) return false;
        Session session = new Session(first, second);
        BY_PLAYER.put(first.getUUID(), session);
        BY_PLAYER.put(second.getUUID(), session);
        SESSIONS.add(session);
        com.coint.ui.network.BpNetwork.tradeOpen(first, second.getScoreboardName());
        com.coint.ui.network.BpNetwork.tradeOpen(second, first.getScoreboardName());
        broadcast(session);
        return true;
    }

    /**
     * Queues the newest offer. Inventory lookups and broadcasts happen once per server tick in
     * {@link #tick(MinecraftServer)}, so a client cannot amplify its traffic by spamming packets.
     */
    public static void offer(ServerPlayer player, int[] slots, int[] counts, long coins, long rev) {
        Session s = BY_PLAYER.get(player.getUUID());
        if (s == null) return;
        boolean isA = s.a.equals(player.getUUID());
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
    private static void applyOffer(ServerPlayer player, Session s, boolean isA) {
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
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            if (contains(target, next, slot)) continue;   // no duplicates

            int wanted = pendingCounts[i];
            amounts[next] = Math.max(1, Math.min(Math.min(wanted, stack.getCount()),
                    stack.getMaxStackSize()));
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

    private static void applyPending(ServerPlayer a, ServerPlayer b, Session s) {
        if (s.aPending) {
            s.aPending = false;
            applyOffer(a, s, true);
        }
        if (s.bPending) {
            s.bPending = false;
            applyOffer(b, s, false);
        }
    }

    public static void confirm(ServerPlayer player) {
        Session s = BY_PLAYER.get(player.getUUID());
        if (s == null) return;
        boolean isA = s.a.equals(player.getUUID());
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
    public static void chat(ServerPlayer player, String text) {
        Session s = BY_PLAYER.get(player.getUUID());
        if (s == null) return;
        String clean = text == null ? "" : text.replace('\n', ' ').replace('\r', ' ').strip();
        clean = clean.replaceAll("\u00a7.", "");
        if (clean.isEmpty()) return;
        if (clean.length() > 200) clean = clean.substring(0, 200);

        boolean isA = s.a.equals(player.getUUID());
        long now = System.currentTimeMillis();
        if (now - (isA ? s.aLastChat : s.bLastChat) < 150L) return;
        if (isA) s.aLastChat = now; else s.bLastChat = now;

        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerPlayer a = server.getPlayerList().getPlayer(s.a);
        ServerPlayer b = server.getPlayerList().getPlayer(s.b);
        if (a == null || b == null) return;

        // both sides must see the actual sender, not the name of whoever receives the packet
        String sender = isA ? s.aName : s.bName;
        com.coint.ui.network.BpNetwork.tradeChat(a, sender, clean);
        com.coint.ui.network.BpNetwork.tradeChat(b, sender, clean);
    }

    private static void system(Session s, String text) {
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerPlayer a = server.getPlayerList().getPlayer(s.a);
        ServerPlayer b = server.getPlayerList().getPlayer(s.b);
        if (a == null || b == null) return;
        com.coint.ui.network.BpNetwork.tradeChat(a, "", text);
        com.coint.ui.network.BpNetwork.tradeChat(b, "", text);
    }

    public static void cancel(ServerPlayer player) {
        Session s = BY_PLAYER.get(player.getUUID());
        if (s == null) return;
        close(s, "Обмен отменён");
    }

    /** Force-closes the session without a client packet (death, kick, admin action). */
    public static void abort(ServerPlayer player, String reason) {
        Session s = BY_PLAYER.get(player.getUUID());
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
            ServerPlayer a = server.getPlayerList().getPlayer(s.a);
            ServerPlayer b = server.getPlayerList().getPlayer(s.b);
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
                        s.dirty = true;      // one packet per second, not one per tick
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

    private static void complete(ServerPlayer a, ServerPlayer b, Session s) {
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
        if (!canFitAfter(a, s.aSlots, s.aCounts, forA)
                || !canFitAfter(b, s.bSlots, s.bCounts, forB)) {
            close(s, "Не хватает места в инвентаре");
            return;
        }

        if (s.aCoins > 0 && balanceOf(a) < s.aCoins) {
            close(s, "Недостаточно глюонов");
            return;
        }
        if (s.bCoins > 0 && balanceOf(b) < s.bCoins) {
            close(s, "Недостаточно глюонов");
            return;
        }

        // coins first: if the economy refuses, nothing has left either inventory yet
        if (s.aCoins > 0 && !transfer(a, b, s.aCoins)) {
            close(s, "Не удалось перевести глюоны");
            return;
        }
        if (s.bCoins > 0 && !transfer(b, a, s.bCoins)) {
            if (s.aCoins > 0) transfer(b, a, s.aCoins);   // best-effort rollback
            close(s, "Не удалось перевести глюоны");
            return;
        }

        String aToB = describeTrade(forB, s.aCoins);
        String bToA = describeTrade(forA, s.bCoins);
        com.coint.economy.risk.TradeRisk.Report risk =
                com.coint.economy.risk.TradeRisk.evaluate(a, b, forA, forB, s.aCoins, s.bCoins);
        if (risk.score() > 0 || risk.unpriced() > 0) {
            com.coint.ui.CointUiMod.LOGGER.info("[Risk] {} <-> {} score={} unpriced={} {}",
                    s.aName, s.bName, risk.score(), risk.unpriced(), risk.reasons());
        }

        take(a, s.aSlots, s.aCounts);
        take(b, s.bSlots, s.bCounts);
        // the fit was simulated, but never delete a stack if the real inventory disagrees
        for (ItemStack stack : forA) {
            if (!stack.isEmpty() && !a.getInventory().add(stack)) a.drop(stack, false);
        }
        for (ItemStack stack : forB) {
            if (!stack.isEmpty() && !b.getInventory().add(stack)) b.drop(stack, false);
        }

        a.containerMenu.broadcastChanges();
        b.containerMenu.broadcastChanges();
        // coins moved: refresh the wallet chips without waiting for the 10 s heartbeat
        com.coint.economy.trade.Wallet.pushBalance(a);
        com.coint.economy.trade.Wallet.pushBalance(b);

        com.coint.ui.discord.DiscordLog.trade("Обмен завершён",
                "**" + s.aName + " → " + s.bName + "**\n"
                        + aToB
                        + "\n**" + s.bName + " → " + s.aName + "**\n"
                        + bToA,
                risk.score(), risk.reasons(), risk.unpriced());
        close(s, "Обмен завершён", true);
        // clickable rating cards for both players (chat + reputation saved data)
        com.coint.ui.reputation.Reputation.onTradeComplete(a, b);
    }

    /** Item list for one direction: quantity, id and the display name, plus the gluon amount. */
    private static String describeTrade(ItemStack[] stacks, long coins) {
        java.util.LinkedHashMap<String, Integer> counts = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<String, String> names = new java.util.LinkedHashMap<>();
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) continue;
            var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
            String id = key == null ? stack.getItem().toString() : key.toString();
            counts.merge(id, stack.getCount(), Integer::sum);
            names.putIfAbsent(id, com.coint.economy.trade.ItemNames.display(stack));
        }

        StringBuilder text = new StringBuilder();
        int shown = 0;
        for (var entry : counts.entrySet()) {
            if (shown >= 20 || text.length() > 1400) {
                text.append("• … ещё ").append(counts.size() - shown).append(" поз.\n");
                break;
            }
            String id = entry.getKey();
            String name = names.getOrDefault(id, id);
            text.append("• ").append(entry.getValue()).append(" × **").append(name)
                    .append("** (`").append(id).append("`)\n");
            shown++;
        }
        if (coins > 0L) {
            text.append("• **").append(com.coint.economy.economy.GluonMath.format(coins))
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
        java.util.Arrays.fill(out, ItemStack.EMPTY);
        return out;
    }

    private static boolean snapshotMatches(ServerPlayer player, int[] slots, int[] amounts,
                                           ItemStack[] expected) {
        ItemStack[] current = resolve(player, slots, amounts);
        for (int i = 0; i < OFFER_SLOTS; i++) {
            if (!sameStack(expected[i], current[i])) return false;
        }
        return true;
    }

    private static boolean sameStack(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
        return a.getCount() == b.getCount() && ItemStack.isSameItemSameTags(a, b);
    }

    private static void refreshSnapshots(ServerPlayer a, ServerPlayer b, Session s) {
        s.aSnapshot = resolve(a, s.aSlots, s.aCounts);
        s.bSnapshot = resolve(b, s.bSlots, s.bCounts);
    }

    private static void notice(ServerPlayer player, String text) {
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§6[COINT] §7" + text));
    }

    private static ItemStack[] resolve(ServerPlayer player, int[] slots, int[] amounts) {
        ItemStack[] out = new ItemStack[OFFER_SLOTS];
        for (int i = 0; i < OFFER_SLOTS; i++) {
            int slot = slots[i];
            if (slot < 0 || slot > 35) {
                out[i] = ItemStack.EMPTY;
                continue;
            }
            ItemStack stack = player.getInventory().getItem(slot).copy();
            if (!stack.isEmpty()) stack.setCount(Math.max(1, Math.min(amounts[i], stack.getCount())));
            out[i] = stack;
        }
        return out;
    }

    private static void take(ServerPlayer player, int[] slots, int[] amounts) {
        for (int i = 0; i < OFFER_SLOTS; i++) {
            int slot = slots[i];
            if (slot < 0 || slot > 35) continue;
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            int left = stack.getCount() - Math.max(1, Math.min(amounts[i], stack.getCount()));
            if (left <= 0) {
                player.getInventory().setItem(slot, ItemStack.EMPTY);
            } else {
                ItemStack copy = stack.copy();
                copy.setCount(left);
                player.getInventory().setItem(slot, copy);
            }
        }
    }

    private static boolean canFitAfter(ServerPlayer player, int[] takeSlots, int[] takeAmounts,
                                       ItemStack[] stacks) {
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        ItemStack[] sim = new ItemStack[36];
        for (int i = 0; i < 36; i++) sim[i] = inv.getItem(i).copy();

        for (int i = 0; i < OFFER_SLOTS; i++) {
            int slot = takeSlots[i];
            if (slot < 0 || slot > 35) continue;
            ItemStack stack = sim[slot];
            if (stack.isEmpty()) continue;
            int left = stack.getCount() - Math.max(1, Math.min(takeAmounts[i], stack.getCount()));
            if (left <= 0) {
                sim[slot] = ItemStack.EMPTY;
            } else {
                ItemStack copy = stack.copy();
                copy.setCount(left);
                sim[slot] = copy;
            }
        }

        for (ItemStack incoming : stacks) {
            if (incoming.isEmpty()) continue;
            int max = incoming.getMaxStackSize();
            int remaining = incoming.getCount();

            // top up matching stacks first, exactly like Inventory#add
            for (int i = 0; i < 36 && remaining > 0; i++) {
                ItemStack slot = sim[i];
                if (slot.isEmpty() || !ItemStack.isSameItemSameTags(slot, incoming)) continue;
                int capacity = Math.min(max, slot.getMaxStackSize()) - slot.getCount();
                if (capacity <= 0) continue;
                int take = Math.min(remaining, capacity);
                slot.grow(take);          // sim holds copies, the real inventory is untouched
                remaining -= take;
            }

            // then empty slots; a slot holds only what this item can stack to, not always 64
            for (int i = 0; i < 36 && remaining > 0; i++) {
                if (!sim[i].isEmpty()) continue;
                int take = Math.min(remaining, max);
                ItemStack placed = incoming.copy();
                placed.setCount(take);
                sim[i] = placed;
                remaining -= take;
            }

            if (remaining > 0) return false;
        }
        return true;
    }

    /* ---------------------------------------------------- gluons (optional mod) */

    public static long balanceOf(ServerPlayer player) {
        return com.coint.integration.EconomyBridge.balance(player.getUUID());
    }

    private static boolean transfer(ServerPlayer from, ServerPlayer to, long amount) {
        return com.coint.integration.EconomyBridge.transfer(
                from.getUUID(), to.getUUID(), amount, "trade");
    }

    private static void close(Session s, String reason) {
        close(s, reason, false);
    }

    private static void close(Session s, String reason, boolean success) {
        BY_PLAYER.remove(s.a, s);
        BY_PLAYER.remove(s.b, s);
        SESSIONS.remove(s);
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerPlayer a = server.getPlayerList().getPlayer(s.a);
        ServerPlayer b = server.getPlayerList().getPlayer(s.b);
        if (a != null) com.coint.ui.network.BpNetwork.tradeClosed(a, reason, success);
        if (b != null) com.coint.ui.network.BpNetwork.tradeClosed(b, reason, success);

        // errors also go to the notifier, so the player gets the chime even with the window open
        if (!success && !"Обмен отменён".equals(reason)) {
            if (a != null) com.coint.ui.api.Notifications.to(a, reason);
            if (b != null) com.coint.ui.api.Notifications.to(b, reason);
        }
    }

    private static void broadcast(Session s) {
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerPlayer a = server.getPlayerList().getPlayer(s.a);
        ServerPlayer b = server.getPlayerList().getPlayer(s.b);
        if (a == null || b == null) return;

        int countdown = 0;
        if (s.completeAt != 0L) {
            countdown = (int) Math.max(0L, (s.completeAt - System.currentTimeMillis() + 999L) / 1000L);
        }

        com.coint.ui.network.BpNetwork.tradeState(a, s.aName, s.bName,
                resolve(a, s.aSlots, s.aCounts), resolve(b, s.bSlots, s.bCounts),
                s.aConfirm, s.bConfirm, countdown, s.aCoins, s.bCoins,
                s.aRev, s.aSlots, s.aCounts);
        com.coint.ui.network.BpNetwork.tradeState(b, s.bName, s.aName,
                resolve(b, s.bSlots, s.bCounts), resolve(a, s.aSlots, s.aCounts),
                s.bConfirm, s.aConfirm, countdown, s.bCoins, s.aCoins,
                s.bRev, s.bSlots, s.bCounts);
    }
}
