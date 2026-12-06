package com.coint.ui.data;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.event.ClickEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;

import com.coint.ui.forge.LegacyServer;

/**
 * Trade requests: a player offers a trade, the target has 15 seconds to accept.
 *
 * <p>
 * Only the handshake lives here — the actual trade window is a separate feature.
 * </p>
 */
public final class TradeRequests {

    public static final int TIMEOUT_SECONDS = 15;

    private record Pending(UUID from, String fromName, String toName, long expiresAt) {}

    private static final Map<UUID, Pending> BY_TARGET = new ConcurrentHashMap<>();

    private TradeRequests() {}

    public static void request(EntityPlayerMP sender, String targetName) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        EntityPlayerMP target = LegacyServer.player(targetName);
        if (target == null) {
            com.coint.ui.network.BpNetwork.tradeResult(sender, "Игрок не в сети", false);
            return;
        }
        if (target.getUniqueID()
            .equals(sender.getUniqueID())) {
            com.coint.ui.network.BpNetwork.tradeResult(sender, "Нельзя обменяться с собой", false);
            return;
        }
        if (TradeSessions.inTrade(sender)) {
            com.coint.ui.network.BpNetwork.tradeResult(sender, "Вы уже в обмене", false);
            return;
        }
        if (TradeSessions.inTrade(target)) {
            com.coint.ui.network.BpNetwork.tradeResult(sender, "Игрок уже в обмене", false);
            return;
        }
        if (BY_TARGET.containsKey(target.getUniqueID())) {
            com.coint.ui.network.BpNetwork.tradeResult(sender, "У игрока уже есть запрос", false);
            return;
        }

        BY_TARGET.put(
            target.getUniqueID(),
            new Pending(
                sender.getUniqueID(),
                sender.getCommandSenderName(),
                target.getCommandSenderName(),
                System.currentTimeMillis() + TIMEOUT_SECONDS * 1000L));

        com.coint.ui.network.BpNetwork.tradeSent(sender, target.getCommandSenderName(), TIMEOUT_SECONDS);
        com.coint.ui.network.BpNetwork.tradeIncoming(target, sender.getCommandSenderName());
        ChatComponentText accept = new ChatComponentText(
            "§6[COINT] §f" + sender.getCommandSenderName() + " предлагает обмен. §a[Принять]");
        accept.getChatStyle()
            .setChatClickEvent(
                new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/coint trade accept " + sender.getCommandSenderName()));
        ChatComponentText decline = new ChatComponentText(" §c[Отклонить]");
        decline.getChatStyle()
            .setChatClickEvent(
                new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/coint trade decline " + sender.getCommandSenderName()));
        target.addChatMessage(accept.appendSibling(decline));
    }

    public static void answer(EntityPlayerMP target, String fromName, boolean accept) {
        Pending pending = BY_TARGET.get(target.getUniqueID());
        if (pending == null || !pending.fromName()
            .equalsIgnoreCase(fromName)) {
            com.coint.ui.network.BpNetwork.tradeResult(target, "Запрос не найден", false);
            return;
        }
        BY_TARGET.remove(target.getUniqueID());

        MinecraftServer server = MinecraftServer.getServer();
        EntityPlayerMP from = server == null ? null : LegacyServer.player(pending.from());
        if (System.currentTimeMillis() > pending.expiresAt()) {
            com.coint.ui.network.BpNetwork.tradeResult(target, "Запрос истёк", false);
            if (from != null) com.coint.ui.network.BpNetwork.tradeResult(from, "Запрос истёк", false);
            return;
        }

        if (accept) {
            if (from == null || from == target) {
                com.coint.ui.network.BpNetwork.tradeResult(target, "Игрок уже недоступен", false);
            } else
                if (TradeSessions.inTrade(from) || TradeSessions.inTrade(target) || !TradeSessions.open(from, target)) {
                    com.coint.ui.network.BpNetwork.tradeResult(target, "Один из игроков уже в обмене", false);
                    com.coint.ui.network.BpNetwork.tradeResult(from, "Один из игроков уже в обмене", false);
                }
        } else {
            com.coint.ui.network.BpNetwork.tradeResult(target, "Запрос отклонён", false);
            if (from != null) {
                com.coint.ui.network.BpNetwork.tradeResult(from, pending.toName() + " отклонил запрос", false);
            }
        }
    }

    public static void clear() {
        BY_TARGET.clear();
    }

    /** Drops expired requests; called once a second from the server tick. */
    public static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Pending>> it = BY_TARGET.entrySet()
            .iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Pending> entry = it.next();
            if (entry.getValue()
                .expiresAt() > now) continue;
            it.remove();
            EntityPlayerMP from = LegacyServer.player(
                entry.getValue()
                    .from());
            if (from != null) {
                com.coint.ui.network.BpNetwork.tradeResult(from, "Запрос истёк", false);
            }
        }
    }

    /** Names of everyone online, for the exchange dropdown. */
    public static List<String> onlineNames(MinecraftServer server) {
        List<String> names = new ArrayList<>();
        for (EntityPlayerMP p : LegacyServer.players()) names.add(p.getCommandSenderName());
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }
}
