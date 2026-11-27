package com.coint.ui.data;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Trade requests: a player offers a trade, the target has 15 seconds to accept.
 *
 * <p>Only the handshake lives here — the actual trade window is a separate feature.</p>
 */
public final class TradeRequests {
    public static final int TIMEOUT_SECONDS = 15;

    private record Pending(UUID from, String fromName, String toName, long expiresAt) {}

    private static final Map<UUID, Pending> BY_TARGET = new ConcurrentHashMap<>();

    private TradeRequests() {}

    public static void request(ServerPlayer sender, String targetName) {
        MinecraftServer server = sender.getServer();
        if (server == null) return;
        ServerPlayer target = server.getPlayerList().getPlayerByName(targetName);
        if (target == null) {
            com.coint.ui.network.BpNetwork.tradeResult(sender, "Игрок не в сети", false);
            return;
        }
        if (target.getUUID().equals(sender.getUUID())) {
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
        if (BY_TARGET.containsKey(target.getUUID())) {
            com.coint.ui.network.BpNetwork.tradeResult(sender, "У игрока уже есть запрос", false);
            return;
        }

        BY_TARGET.put(target.getUUID(), new Pending(sender.getUUID(),
                sender.getScoreboardName(), target.getScoreboardName(),
                System.currentTimeMillis() + TIMEOUT_SECONDS * 1000L));

        com.coint.ui.network.BpNetwork.tradeSent(sender, target.getScoreboardName(), TIMEOUT_SECONDS);
        com.coint.ui.network.BpNetwork.tradeIncoming(target, sender.getScoreboardName());
        target.sendSystemMessage(Component.literal("§6[COINT] §f" + sender.getScoreboardName()
                + " §7предлагает обмен. §a[Принять]")
                .withStyle(style -> style.withClickEvent(new net.minecraft.network.chat.ClickEvent(
                        net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,
                        "/coint trade accept " + sender.getScoreboardName()))));
        target.sendSystemMessage(Component.literal("§c[Отклонить]")
                .withStyle(style -> style.withClickEvent(new net.minecraft.network.chat.ClickEvent(
                        net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,
                        "/coint trade decline " + sender.getScoreboardName()))));
    }

    public static void answer(ServerPlayer target, String fromName, boolean accept) {
        Pending pending = BY_TARGET.get(target.getUUID());
        if (pending == null || !pending.fromName().equalsIgnoreCase(fromName)) {
            com.coint.ui.network.BpNetwork.tradeResult(target, "Запрос не найден", false);
            return;
        }
        BY_TARGET.remove(target.getUUID());

        MinecraftServer server = target.getServer();
        ServerPlayer from = server == null ? null : server.getPlayerList().getPlayer(pending.from());
        if (System.currentTimeMillis() > pending.expiresAt()) {
            com.coint.ui.network.BpNetwork.tradeResult(target, "Запрос истёк", false);
            if (from != null) com.coint.ui.network.BpNetwork.tradeResult(from, "Запрос истёк", false);
            return;
        }

        if (accept) {
            if (from == null || from == target) {
                com.coint.ui.network.BpNetwork.tradeResult(target, "Игрок уже недоступен", false);
            } else if (TradeSessions.inTrade(from) || TradeSessions.inTrade(target)
                    || !TradeSessions.open(from, target)) {
                com.coint.ui.network.BpNetwork.tradeResult(target, "Один из игроков уже в обмене", false);
                com.coint.ui.network.BpNetwork.tradeResult(from, "Один из игроков уже в обмене", false);
            }
        } else {
            com.coint.ui.network.BpNetwork.tradeResult(target, "Запрос отклонён", false);
            if (from != null) {
                com.coint.ui.network.BpNetwork.tradeResult(from,
                        pending.toName() + " отклонил запрос", false);
            }
        }
    }

    /** Drops expired requests; called once a second from the server tick. */
    public static void tick(MinecraftServer server) {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Pending>> it = BY_TARGET.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Pending> entry = it.next();
            if (entry.getValue().expiresAt() > now) continue;
            it.remove();
            ServerPlayer from = server.getPlayerList().getPlayer(entry.getValue().from());
            if (from != null) {
                com.coint.ui.network.BpNetwork.tradeResult(from, "Запрос истёк", false);
            }
        }
    }

    /** Names of everyone online, for the exchange dropdown. */
    public static List<String> onlineNames(MinecraftServer server) {
        List<String> names = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) names.add(p.getScoreboardName());
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }
}
