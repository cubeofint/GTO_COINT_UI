package com.coint.economy.api;

import com.coint.economy.economy.EconomyManager;
import com.coint.economy.economy.GluonMath;
import com.coint.economy.economy.GluonStore;
import com.coint.economy.economy.Ledger;
import com.coint.economy.economy.LedgerEntry;
import com.coint.economy.economy.Payments;
import com.coint.economy.economy.PriceRegistry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Public API of COINT Economy for other COINT mods.
 *
 * <p>Callers integrate via reflection bridges (no compile-time dependency), e.g. in
 * COINT_UI: {@code Class.forName("com.coint.economy.api.GluonApi").getMethod("balance", ...)}.
 * Keep these signatures stable — they are the cross-mod contract.</p>
 *
 * <p><b>Units:</b> every amount is fixed-point milli-gluons, {@code 1 gluon = 1000 units}.
 * {@link #unitsPerGluon()} exposes the factor for formatting; no {@code double} is accepted
 * or returned for money.</p>
 *
 * <p>All methods are <b>server-side only</b>: call them from packet handlers, commands or
 * server events on the main thread. Never trust values coming from the client.</p>
 */
public final class GluonApi {
    /** Hard cap for one wallet history request. */
    private static final int MAX_HISTORY = 100;

    private GluonApi() {}

    /** Internal units in one displayed gluon (1000 = three decimals). */
    public static long unitsPerGluon() {
        return GluonMath.UNITS_PER_GLUON;
    }

    /** Cumulative whole gluons owed on this world for a seasonal repair, including podium bonuses. */
    public static int creditGateTotal(UUID player, UUID run, int total) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || !com.coint.economy.economy.EconomyPersistence.loaded()) return -1;
        return com.coint.economy.economy.EconomySavedData.get(server).creditGateTotal(player, run, total);
    }

    /** Current balance of a player in internal units. */
    public static long balance(UUID playerId) {
        return GluonStore.balanceOf(playerId);
    }

    /** Moves gluons from one player to another. Returns false if funds are missing. */
    public static boolean transfer(UUID from, UUID to, long amount, String reason) {
        return GluonStore.transfer(from, to, amount, reason);
    }

    /** Adds gluons (mint, admin grant, backend purchase). */
    public static boolean credit(UUID target, long amount, String reason) {
        return GluonStore.credit(target, amount, reason);
    }

    /** Removes gluons (burn). */
    public static boolean debit(UUID target, long amount, String reason) {
        return GluonStore.debit(target, amount, reason);
    }

    /**
     * Wallet history for one player, newest first.
     *
     * @param limit max rows, clamped to {@value #MAX_HISTORY}
     */
    public static List<WalletEntry> history(UUID playerId, int limit) {
        List<WalletEntry> out = new ArrayList<>();
        if (playerId == null || limit <= 0) return out;

        int capped = Math.min(limit, MAX_HISTORY);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        Map<UUID, String> names = new HashMap<>();
        for (LedgerEntry e : Ledger.forPlayer(playerId, capped)) {
            boolean incoming = playerId.equals(e.to());
            boolean outgoing = playerId.equals(e.from());
            String direction = incoming && !outgoing ? "IN" : outgoing && !incoming ? "OUT" : "SYSTEM";
            UUID other = incoming ? e.from() : e.to();
            String name = other == null ? "SYSTEM" : EconomyManager.nameOf(server, other, names);
            out.add(new WalletEntry(e.time(), e.type().name(), direction, name,
                    e.amount(), e.reason() == null ? "" : e.reason()));
        }
        return out;
    }

    /**
     * Wallet transfer by target name, the exact behaviour of {@code /pay}.
     *
     * @return {@code 0} OK, {@code 1} self, {@code 2} offline, {@code 3} no funds,
     *         {@code 4} bad amount, {@code 5} economy unavailable
     */
    public static int pay(ServerPlayer from, String targetName, long units) {
        if (from == null || targetName == null || targetName.isBlank()) return 4;
        if (units <= 0L || units > GluonStore.MAX_BALANCE) return 4;
        MinecraftServer server = from.getServer();
        if (server == null) return 5;
        ServerPlayer to = server.getPlayerList().getPlayerByName(targetName.trim());
        if (to == null) return 2;

        Payments.Result result = Payments.pay(from, to, units, "pay");
        return switch (result) {
            case OK -> 0;
            case SELF -> 1;
            case OFFLINE -> 2;
            case NO_FUNDS -> 3;
            case BAD_AMOUNT -> 4;
            case DISABLED -> 5;
        };
    }

    /** Virtual price of one item (registry path like "minecraft:diamond"), 0 when unpriced. */
    public static long itemPrice(String itemId) {
        return PriceRegistry.priceOf(itemId);
    }

    /** Virtual price of a stack: price * count, capped for overflow safety. */
    public static long stackValue(String itemId, int count) {
        long price = itemPrice(itemId);
        if (price <= 0 || count <= 0) return 0L;
        if (price > GluonStore.MAX_BALANCE / count) return GluonStore.MAX_BALANCE;
        return price * count;
    }
}
