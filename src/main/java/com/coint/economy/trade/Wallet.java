package com.coint.economy.trade;

import com.coint.ui.client.ClientWallet;
import com.coint.integration.EconomyBridge;
import com.coint.ui.network.BpNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server side of the wallet tab: reads the economy through {@link EconomyBridge} and sends
 * snapshots to the client. The UI never mutates a balance itself — the economy decides.
 */
public final class Wallet {
    /** Rows per snapshot; the view filters them locally. */
    public static final int HISTORY_LIMIT = 50;

    private static final long REQUEST_COOLDOWN_MS = 400L;
    private static final long TRANSFER_COOLDOWN_MS = 900L;

    private static final Map<UUID, Long> LAST_REQUEST = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_TRANSFER = new ConcurrentHashMap<>();

    private Wallet() {}

    public static boolean economyAvailable() {
        return EconomyBridge.available();
    }

    /** Full state: balance + history. Rate-limited, so a stuck client cannot spam it. */
    public static void request(ServerPlayer player) {
        if (player == null) return;
        long now = System.currentTimeMillis();
        Long previous = LAST_REQUEST.get(player.getUUID());
        if (previous != null && now - previous < REQUEST_COOLDOWN_MS) return;
        LAST_REQUEST.put(player.getUUID(), now);
        sendState(player);
    }

    /** Balance only — cheap heartbeat push. */
    public static void pushBalance(ServerPlayer player) {
        if (player == null) return;
        BpNetwork.walletBalance(player, EconomyBridge.balance(player.getUUID()));
    }

    public static void sendState(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        boolean ok = EconomyBridge.available();
        long balance = EconomyBridge.balance(id);
        List<ClientWallet.Entry> rows = new ArrayList<>();
        if (ok) rows.addAll(EconomyBridge.history(id, HISTORY_LIMIT));
        BpNetwork.walletState(player, balance, rows, ok);
    }

    /** Menu transfer: the same validation and chat feedback as {@code /pay}. */
    public static void transfer(ServerPlayer player, String targetName, long units) {
        if (player == null) return;
        long now = System.currentTimeMillis();
        Long previous = LAST_TRANSFER.get(player.getUUID());
        if (previous != null && now - previous < TRANSFER_COOLDOWN_MS) return;
        LAST_TRANSFER.put(player.getUUID(), now);

        String name = targetName == null ? "" : targetName.trim();
        int code;
        if (!EconomyBridge.available()) {
            code = 5;
        } else if (name.isEmpty() || units <= 0L) {
            code = 4;
        } else {
            code = EconomyBridge.pay(player, name, units);
        }

        BpNetwork.walletResult(player, code);
        sendState(player);

        if (code == 0) {
            MinecraftServer server = player.getServer();
            ServerPlayer target = server == null ? null
                    : server.getPlayerList().getPlayerByName(name);
            if (target != null) {
                BpNetwork.walletBalance(target, EconomyBridge.balance(target.getUUID()));
                sendState(target);
            }
        }
    }

    /** Drops cooldowns when a player disconnects (called from the server tick). */
    public static void forget(UUID playerId) {
        if (playerId == null) return;
        LAST_REQUEST.remove(playerId);
        LAST_TRANSFER.remove(playerId);
    }
}
