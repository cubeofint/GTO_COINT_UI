package com.coint.economy.economy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import com.coint.ui.forge.LegacyServer;

/**
 * Builds the dashboard aggregate on the server. Everything the admin screen shows is derived
 * here from the live {@link GluonStore}, {@link Ledger} and {@link PriceRegistry}.
 *
 * <p>
 * Cost is deliberately bounded: at most {@link #TOP_LIMIT} players, {@link #TX_LIMIT}
 * ledger rows and {@link #PRICE_LIMIT} prices are serialized, and the 24h window scan stops
 * as soon as entries fall out of the window.
 * </p>
 */
public final class EconomyManager {

    public static final int TOP_LIMIT = 10;
    public static final int TX_LIMIT = 24;
    public static final int PRICE_LIMIT = 60;

    private static final long DAY_MS = 24L * 60L * 60L * 1000L;

    /* Previous build, used for the KPI trend arrows (change since the last snapshot). */
    private static long prevSupply;
    private static long prevCirculating;
    private static long prevVolume;
    private static int prevAccounts;
    private static boolean havePrev;

    private EconomyManager() {}

    public static EconomySnapshot build(MinecraftServer server) {
        long now = System.currentTimeMillis();

        Map<UUID, Long> balances = GluonStore.allBalances();
        long circulating = 0L;
        for (long value : balances.values()) circulating += Math.max(0L, value);

        long supply = Math.max(0L, Ledger.mintedTotal() - Ledger.burnedTotal());

        long minted24h = 0L;
        long burned24h = 0L;
        long transferred24h = 0L;
        int txCount24h = 0;
        List<LedgerEntry> window = Ledger.since(now - DAY_MS, 200_000);
        for (LedgerEntry e : window) {
            switch (e.type()) {
                case MINT -> minted24h += e.amount();
                case BURN -> burned24h += e.amount();
                case TRANSFER -> transferred24h += e.amount();
                case ADMIN -> {
                    if (e.from() == null) minted24h += e.amount();
                    else burned24h += e.amount();
                }
            }
            txCount24h++;
        }
        long volume24h = minted24h + burned24h + transferred24h;

        double supplyTrend = trend(supply, prevSupply);
        double circulatingTrend = trend(circulating, prevCirculating);
        double volumeTrend = trend(volume24h, prevVolume);
        double playersTrend = trend(balances.size(), prevAccounts);
        prevSupply = supply;
        prevCirculating = circulating;
        prevVolume = volume24h;
        prevAccounts = balances.size();
        havePrev = true;

        long[] chart = buildChart(supply, window, now);

        // Top players: online names first, profile cache as fallback.
        Map<UUID, String> names = new HashMap<>();
        List<Map.Entry<UUID, Long>> sorted = new ArrayList<>();
        for (Map.Entry<UUID, Long> e : balances.entrySet()) {
            if (e.getValue() != null && e.getValue() > 0L) sorted.add(e);
        }
        sorted.sort(
            Comparator.comparingLong((Map.Entry<UUID, Long> e) -> e.getValue())
                .reversed());
        List<EconomySnapshot.TopPlayer> top = new ArrayList<>();
        for (Map.Entry<UUID, Long> e : sorted) {
            if (top.size() >= TOP_LIMIT) break;
            long balance = e.getValue();
            double share = circulating <= 0L ? 0D : balance * 100D / circulating;
            top.add(new EconomySnapshot.TopPlayer(nameOf(server, e.getKey(), names), balance, share));
        }

        List<EconomySnapshot.Transaction> tx = new ArrayList<>();
        for (LedgerEntry e : Ledger.last(TX_LIMIT)) {
            tx.add(
                new EconomySnapshot.Transaction(
                    e.type()
                        .name(),
                    e.from() == null ? "SYSTEM" : nameOf(server, e.from(), names),
                    e.to() == null ? "SYSTEM" : nameOf(server, e.to(), names),
                    e.amount(),
                    e.reason() == null ? "" : e.reason(),
                    e.time()));
        }

        List<EconomySnapshot.PriceRow> prices = new ArrayList<>();
        for (PriceEntry e : PriceRegistry.entries(PRICE_LIMIT)) {
            prices.add(new EconomySnapshot.PriceRow(e.itemId(), e.price(), e.source(), e.recipe()));
        }

        return new EconomySnapshot(
            supply,
            circulating,
            volume24h,
            minted24h,
            burned24h,
            transferred24h,
            balances.size(),
            Ledger.size(),
            now,
            supplyTrend,
            circulatingTrend,
            volumeTrend,
            playersTrend,
            PriceRegistry.size(),
            PriceRegistry.computedSource(),
            chart,
            top,
            tx,
            prices);
    }

    /**
     * 24h supply curve: start from "supply at window start", then walk buckets adding
     * mint/burn deltas. Transfers do not change the supply and are skipped.
     */
    private static long[] buildChart(long supply, List<LedgerEntry> window, long now) {
        long[] chart = new long[EconomySnapshot.CHART_POINTS];
        if (window.isEmpty()) {
            java.util.Arrays.fill(chart, supply);
            return chart;
        }
        long start = now - DAY_MS;
        long bucketMs = DAY_MS / (EconomySnapshot.CHART_POINTS - 1);
        long[] delta = new long[EconomySnapshot.CHART_POINTS];
        long netWindow = 0L;
        for (LedgerEntry e : window) {
            long d;
            switch (e.type()) {
                case MINT -> d = e.amount();
                case BURN -> d = -e.amount();
                case ADMIN -> d = e.from() == null ? e.amount() : -e.amount();
                default -> d = 0L;
            }
            if (d == 0L) continue;
            int idx = (int) ((e.time() - start) / bucketMs);
            if (idx < 0) idx = 0;
            if (idx >= chart.length) idx = chart.length - 1;
            delta[idx] += d;
            netWindow += d;
        }
        long acc = Math.max(0L, supply - netWindow);
        for (int i = 0; i < chart.length; i++) {
            acc = Math.max(0L, acc + delta[i]);
            chart[i] = acc;
        }
        return chart;
    }

    /** Online name → profile cache → short UUID. Shared with the public wallet API. */
    public static String nameOf(MinecraftServer server, UUID id, Map<UUID, String> cache) {
        if (id == null) return "SYSTEM";
        String cached = cache.get(id);
        if (cached != null) return cached;

        String name = null;
        if (server != null) {
            try {
                EntityPlayerMP online = LegacyServer.player(id);
                if (online != null) name = online.getGameProfile()
                    .getName();
            } catch (Throwable ignored) {}
        }
        if (name == null || name.isBlank()) {
            name = id.toString()
                .substring(0, 8);
        }
        cache.put(id, name);
        return name;
    }

    private static double trend(long current, long previous) {
        if (!havePrev || previous <= 0L) return 0D;
        return (current - previous) * 100D / previous;
    }

    /** Compact debug line, also handy when someone asks "where are my numbers". */
    public static String describe(EconomySnapshot s) {
        return String.format(
            Locale.ROOT,
            "supply=%d circulating=%d vol24h=%d accounts=%d ledger=%d",
            s.moneySupply(),
            s.circulating(),
            s.volume24h(),
            s.accounts(),
            s.ledgerSize());
    }
}
