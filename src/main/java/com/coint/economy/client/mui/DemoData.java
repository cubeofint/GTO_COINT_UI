package com.coint.economy.client.mui;

import com.coint.economy.economy.EconomySnapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * Demo dataset for the dashboard: shown only while the server has no real economy yet
 * (no accounts, no ledger entries). The header switches to a gold {@code DEMO} badge,
 * so nobody mistakes it for live numbers. As soon as a real snapshot arrives with data,
 * this class is not used at all.
 */
public final class DemoData {
    private static final long U = com.coint.economy.economy.GluonMath.UNITS_PER_GLUON;
    private static final long CIRCULATING = 7_842_320L * U;
    private static final long SUPPLY = 8_248_750L * U;

    private static volatile EconomySnapshot snapshot;

    private static final String[] NAMES = {
            "DedInsider", "MrTechno", "KappaEz", "_Builder_", "PhoenixRage",
            "TechGoblin", "SellerPro", "VoidMiner", "GregEnjoyer", "AtomSmash"
    };
    private static final long[] BALANCES = {
            842_100L, 721_450L, 639_220L, 597_310L, 556_780L,
            512_300L, 498_120L, 470_900L, 455_300L, 431_000L
    };

    private DemoData() {}

    public static EconomySnapshot get() {
        EconomySnapshot s = snapshot;
        if (s == null) {
            synchronized (DemoData.class) {
                if (snapshot == null) snapshot = build();
                s = snapshot;
            }
        }
        return s;
    }

    private static EconomySnapshot build() {
        long now = System.currentTimeMillis();

        List<EconomySnapshot.TopPlayer> top = new ArrayList<>();
        for (int i = 0; i < NAMES.length; i++) {
            long balance = BALANCES[i] * U;
            double share = balance * 100D / CIRCULATING;
            top.add(new EconomySnapshot.TopPlayer(NAMES[i], balance, share));
        }

        long[] chart = buildChart();

        List<EconomySnapshot.Transaction> tx = new ArrayList<>();
        String[][] rows = {
                {"MINT", "SYSTEM", "DedInsider", "10000", "Daily reward"},
                {"TRANSFER", "MrTechno", "KappaEz", "25000", "Deal: ore batch"},
                {"BURN", "_Builder_", "SYSTEM", "5000", "Premium cosmetics"},
                {"TRANSFER", "PhoenixRage", "TechGoblin", "8400", "Deal: circuits"},
                {"ADMIN", "SYSTEM", "SellerPro", "50000", "Admin adjustment"},
                {"MINT", "SYSTEM", "GregEnjoyer", "18000", "Quest reward"},
                {"TRANSFER", "VoidMiner", "AtomSmash", "12500", "Deal: dust"},
                {"BURN", "AtomSmash", "SYSTEM", "3200", "Trade fee"},
                {"TRANSFER", "DedInsider", "MrTechno", "64000", "Deal: turbines"},
                {"MINT", "SYSTEM", "KappaEz", "7500", "Vote reward"},
                {"TRANSFER", "TechGoblin", "VoidMiner", "9100", "Deal: plates"},
                {"BURN", "SellerPro", "SYSTEM", "15000", "Auction fee"},
                {"TRANSFER", "KappaEz", "DedInsider", "30000", "Deal: naquadah"},
                {"ADMIN", "SYSTEM", "PhoenixRage", "20000", "Correction"},
                {"MINT", "SYSTEM", "_Builder_", "22000", "Event reward"},
                {"TRANSFER", "AtomSmash", "SellerPro", "4800", "Deal: wires"},
                {"BURN", "VoidMiner", "SYSTEM", "2600", "Repair cost"},
                {"TRANSFER", "GregEnjoyer", "TechGoblin", "17000", "Deal: motors"},
                {"MINT", "SYSTEM", "MrTechno", "9000", "Daily reward"},
                {"TRANSFER", "DedInsider", "PhoenixRage", "41000", "Deal: casings"}
        };
        for (int i = 0; i < rows.length; i++) {
            String[] r = rows[i];
            tx.add(new EconomySnapshot.Transaction(r[0], r[1], r[2],
                    Long.parseLong(r[3]) * U, r[4], now - (i + 1) * 23L * 60_000L));
        }

        List<EconomySnapshot.PriceRow> prices = List.of(
                new EconomySnapshot.PriceRow("minecraft:diamond", 4500L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:netherite_ingot", 12000L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:emerald", 3200L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:gold_ingot", 1800L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("gtceu:steel_ingot", 1500L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:ender_pearl", 1200L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:blaze_rod", 950L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:iron_ingot", 900L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("gtceu:aluminium_ingot", 600L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:lapis_lazuli", 420L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("gtceu:tin_ingot", 400L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:glowstone_dust", 350L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:quartz", 300L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("gtceu:copper_ingot", 250L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:redstone", 180L * U, "DEMO", "demo"),
                new EconomySnapshot.PriceRow("minecraft:coal", 60L * U, "DEMO", "demo")
        );

        return new EconomySnapshot(SUPPLY, CIRCULATING, 1_512_660L * U,
                512_660L * U, 100_000L * U, 900_000L * U,
                248, 18_432, now,
                2.4D, 1.8D, -3.1D, 12.7D,
                prices.size(), "DEMO",
                chart, top, tx, prices);
    }

    /**
     * 21-point supply curve shaped like the approved mockup: steady growth with a dip
     * around the middle, ending near the current supply.
     */
    private static long[] buildChart() {
        double[] shape = {
                0.31D, 0.47D, 0.44D, 0.43D, 0.48D, 0.59D, 0.66D, 0.64D, 0.68D, 0.72D,
                0.70D, 0.66D, 0.63D, 0.61D, 0.70D, 0.74D, 0.69D, 0.75D, 0.73D, 0.79D, 0.83D
        };
        long[] chart = new long[shape.length];
        long base = 7_150_000L * U;
        double span = SUPPLY - base;
        for (int i = 0; i < shape.length; i++) {
            chart[i] = base + Math.round(shape[i] * span);
        }
        chart[chart.length - 1] = SUPPLY;
        return chart;
    }
}
