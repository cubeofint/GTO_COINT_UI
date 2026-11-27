package com.coint.economy.economy;

import java.util.List;

/**
 * Immutable server-side aggregate for the admin dashboard, sent to clients as one S2C packet.
 *
 * <p>Built by {@link EconomyManager} from the live {@link GluonStore}, {@link Ledger} and
 * {@link PriceRegistry}. Client only renders it — the server remains the single source of
 * truth. All lists are bounded and already sorted the way the dashboard needs them.</p>
 */
public final class EconomySnapshot {
    /** Points in the currency-movement chart (24h split into equal buckets). */
    public static final int CHART_POINTS = 21;

    /** One row of the "Top positions" / "Top players" ranking. */
    public record TopPlayer(String name, long balance, double share) {}

    /** One ledger row for "Recent transactions" / "History". */
    public record Transaction(String type, String from, String to, long amount, String reason, long time) {}

    /** One row of the item price table. */
    public record PriceRow(String itemId, long price, String source, String recipe) {}

    public static final EconomySnapshot EMPTY = new EconomySnapshot(
            0L, 0L, 0L, 0L, 0L, 0L,
            0, 0, 0L,
            0D, 0D, 0D, 0D,
            0, "NONE",
            new long[CHART_POINTS],
            List.of(), List.of(), List.of());

    private final long moneySupply;
    private final long circulating;
    private final long volume24h;
    private final long minted24h;
    private final long burned24h;
    private final long transferred24h;
    private final int accounts;
    private final int ledgerSize;
    private final long generatedAt;
    private final double supplyTrend;
    private final double circulatingTrend;
    private final double volumeTrend;
    private final double playersTrend;
    private final int priceCount;
    private final String priceSource;
    private final long[] chart;
    private final List<TopPlayer> top;
    private final List<Transaction> transactions;
    private final List<PriceRow> prices;

    public EconomySnapshot(long moneySupply, long circulating, long volume24h,
                           long minted24h, long burned24h, long transferred24h,
                           int accounts, int ledgerSize, long generatedAt,
                           double supplyTrend, double circulatingTrend,
                           double volumeTrend, double playersTrend,
                           int priceCount, String priceSource,
                           long[] chart,
                           List<TopPlayer> top,
                           List<Transaction> transactions,
                           List<PriceRow> prices) {
        this.moneySupply = moneySupply;
        this.circulating = circulating;
        this.volume24h = volume24h;
        this.minted24h = minted24h;
        this.burned24h = burned24h;
        this.transferred24h = transferred24h;
        this.accounts = accounts;
        this.ledgerSize = ledgerSize;
        this.generatedAt = generatedAt;
        this.supplyTrend = supplyTrend;
        this.circulatingTrend = circulatingTrend;
        this.volumeTrend = volumeTrend;
        this.playersTrend = playersTrend;
        this.priceCount = priceCount;
        this.priceSource = priceSource == null ? "" : priceSource;
        this.chart = chart == null ? new long[CHART_POINTS] : chart;
        this.top = top == null ? List.of() : List.copyOf(top);
        this.transactions = transactions == null ? List.of() : List.copyOf(transactions);
        this.prices = prices == null ? List.of() : List.copyOf(prices);
    }

    public long moneySupply() { return moneySupply; }
    public long circulating() { return circulating; }
    public long volume24h() { return volume24h; }
    public long minted24h() { return minted24h; }
    public long burned24h() { return burned24h; }
    public long transferred24h() { return transferred24h; }
    public int accounts() { return accounts; }
    public int ledgerSize() { return ledgerSize; }
    public long generatedAt() { return generatedAt; }
    public double supplyTrend() { return supplyTrend; }
    public double circulatingTrend() { return circulatingTrend; }
    public double volumeTrend() { return volumeTrend; }
    public double playersTrend() { return playersTrend; }
    public int priceCount() { return priceCount; }
    public String priceSource() { return priceSource; }
    public long[] chart() { return chart; }
    public List<TopPlayer> top() { return top; }
    public List<Transaction> transactions() { return transactions; }
    public List<PriceRow> prices() { return prices; }

    /** Net 24h emission: minted minus burned. Negative means the supply shrank. */
    public long netEmission24h() {
        return minted24h - burned24h;
    }
}
