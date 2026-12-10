package com.coint.economy.client.export;

import com.coint.economy.economy.EconomySnapshot;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Builds an Excel workbook from the dashboard snapshot: KPI, top players, transactions,
 * prices and the supply chart. Intended for analytics (pivot tables, charts) outside the game.
 *
 * <p>Amount columns are written twice: {@code *_GLUONS} as a numeric value with three
 * decimals, and {@code UNITS} as the exact integer (1 gluon = 1000 units).</p>
 */
public final class EconomyXlsxExport {
    private static final DateTimeFormatter FILE_STAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final DateTimeFormatter CELL_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final long DAY_MS = 24L * 60L * 60L * 1000L;

    private EconomyXlsxExport() {}

    public static Path export(EconomySnapshot snapshot, boolean demo) throws IOException {
        SimpleXlsx xlsx = new SimpleXlsx();

        summary(xlsx, snapshot, demo);
        top(xlsx, snapshot);
        transactions(xlsx, snapshot);
        prices(xlsx, snapshot);
        chart(xlsx, snapshot);
        legend(xlsx);

        Path dir = FMLPaths.GAMEDIR.get().resolve("coint_exports");
        Path file = dir.resolve("coint-economy-"
                + LocalDateTime.now().format(FILE_STAMP) + ".xlsx");
        xlsx.write(file);
        return file;
    }

    private static void summary(SimpleXlsx xlsx, EconomySnapshot snap, boolean demo) {
        SimpleXlsx.Sheet sheet = xlsx.sheet("Summary", 30, 20, 22, 42);
        sheet.row(SimpleXlsx.Cell.header("METRIC"), SimpleXlsx.Cell.header("VALUE_GLUONS"),
                SimpleXlsx.Cell.header("UNITS"), SimpleXlsx.Cell.header("NOTE"));

        moneyRow(sheet, "MONEY SUPPLY", snap.moneySupply(),
                "minted - burned, all time");
        moneyRow(sheet, "CIRCULATING", snap.circulating(),
                "sum of live player balances");
        moneyRow(sheet, "VOLUME 24H", snap.volume24h(),
                "minted + burned + transferred");
        moneyRow(sheet, "MINTED 24H", snap.minted24h(), "issued");
        moneyRow(sheet, "BURNED 24H", snap.burned24h(), "removed");
        moneyRow(sheet, "TRANSFERRED 24H", snap.transferred24h(), "player to player");

        countRow(sheet, "ACCOUNTS", snap.accounts(), "players with a balance");
        countRow(sheet, "LEDGER ENTRIES", snap.ledgerSize(), "kept in memory/disk");
        countRow(sheet, "PRICED ITEMS", snap.priceCount(), "calculator + manual");

        textRow(sheet, "PRICE SOURCE", snap.priceSource().isBlank() ? "-" : snap.priceSource());
        textRow(sheet, "DATA MODE", demo ? "DEMO (no live data)" : "LIVE");
        textRow(sheet, "SNAPSHOT AT", time(snap.generatedAt()));
        textRow(sheet, "EXPORTED AT", time(System.currentTimeMillis()));
        countRow(sheet, "UNITS PER GLUON", 1000L, "fixed-point precision");
    }

    private static void top(SimpleXlsx xlsx, EconomySnapshot snap) {
        SimpleXlsx.Sheet sheet = xlsx.sheet("Top players", 8, 28, 18, 18, 12);
        sheet.row(SimpleXlsx.Cell.header("RANK"), SimpleXlsx.Cell.header("PLAYER"),
                SimpleXlsx.Cell.header("BALANCE_GLUONS"), SimpleXlsx.Cell.header("UNITS"),
                SimpleXlsx.Cell.header("SHARE_%"));
        int rank = 1;
        for (EconomySnapshot.TopPlayer player : snap.top()) {
            sheet.row(SimpleXlsx.Cell.integer(rank++),
                    SimpleXlsx.Cell.text(player.name()),
                    SimpleXlsx.Cell.money(player.balance()),
                    SimpleXlsx.Cell.integer(player.balance()),
                    SimpleXlsx.Cell.number(player.share(), SimpleXlsx.STYLE_PERCENT));
        }
    }

    private static void transactions(SimpleXlsx xlsx, EconomySnapshot snap) {
        SimpleXlsx.Sheet sheet = xlsx.sheet("Transactions", 20, 12, 22, 22, 18, 18, 34);
        sheet.row(SimpleXlsx.Cell.header("TIME"), SimpleXlsx.Cell.header("TYPE"),
                SimpleXlsx.Cell.header("FROM"), SimpleXlsx.Cell.header("TO"),
                SimpleXlsx.Cell.header("AMOUNT_GLUONS"), SimpleXlsx.Cell.header("UNITS"),
                SimpleXlsx.Cell.header("REASON"));
        for (EconomySnapshot.Transaction tx : snap.transactions()) {
            sheet.row(SimpleXlsx.Cell.text(time(tx.time())),
                    SimpleXlsx.Cell.text(tx.type()),
                    SimpleXlsx.Cell.text(tx.from()),
                    SimpleXlsx.Cell.text(tx.to()),
                    SimpleXlsx.Cell.money(tx.amount()),
                    SimpleXlsx.Cell.integer(tx.amount()),
                    SimpleXlsx.Cell.text(tx.reason()));
        }
    }

    private static void prices(SimpleXlsx xlsx, EconomySnapshot snap) {
        SimpleXlsx.Sheet sheet = xlsx.sheet("Prices", 38, 18, 18, 10, 42);
        sheet.row(SimpleXlsx.Cell.header("ITEM_ID"), SimpleXlsx.Cell.header("PRICE_GLUONS"),
                SimpleXlsx.Cell.header("UNITS"), SimpleXlsx.Cell.header("SOURCE"),
                SimpleXlsx.Cell.header("RECIPE"));
        for (EconomySnapshot.PriceRow price : snap.prices()) {
            sheet.row(SimpleXlsx.Cell.text(price.itemId()),
                    SimpleXlsx.Cell.money(price.price()),
                    SimpleXlsx.Cell.integer(price.price()),
                    SimpleXlsx.Cell.text(price.source()),
                    SimpleXlsx.Cell.text(price.recipe()));
        }
    }

    private static void chart(SimpleXlsx xlsx, EconomySnapshot snap) {
        long[] chart = snap.chart();
        if (chart == null || chart.length == 0) return;
        SimpleXlsx.Sheet sheet = xlsx.sheet("Supply chart", 20, 20, 20);
        sheet.row(SimpleXlsx.Cell.header("TIME"), SimpleXlsx.Cell.header("SUPPLY_GLUONS"),
                SimpleXlsx.Cell.header("UNITS"));
        long step = chart.length > 1 ? DAY_MS / (chart.length - 1) : 0L;
        long start = snap.generatedAt() - (long) (chart.length - 1) * step;
        for (int i = 0; i < chart.length; i++) {
            sheet.row(SimpleXlsx.Cell.text(time(start + i * step)),
                    SimpleXlsx.Cell.money(chart[i]),
                    SimpleXlsx.Cell.integer(chart[i]));
        }
    }

    private static void legend(SimpleXlsx xlsx) {
        SimpleXlsx.Sheet sheet = xlsx.sheet("Legend", 26, 70);
        sheet.row(SimpleXlsx.Cell.header("COLUMN"), SimpleXlsx.Cell.header("MEANING"));
        sheet.row(SimpleXlsx.Cell.text("*_GLUONS"), SimpleXlsx.Cell.text(
                "Displayed currency amount: 0.25 gluons = 1 iron ingot, three decimals."));
        sheet.row(SimpleXlsx.Cell.text("UNITS"), SimpleXlsx.Cell.text(
                "Exact fixed-point integer: 1 gluon = 1000 units. Use for sums without rounding."));
        sheet.row(SimpleXlsx.Cell.text("TIME"), SimpleXlsx.Cell.text(
                "Local time of the machine that exported the file."));
        sheet.row(SimpleXlsx.Cell.text("TYPE"), SimpleXlsx.Cell.text(
                "MINT = issued, BURN = removed, TRANSFER = player to player, ADMIN = correction."));
        sheet.row(SimpleXlsx.Cell.text("SHARE_%"), SimpleXlsx.Cell.text(
                "Player balance as a percentage of all circulating gluons."));
        sheet.row(SimpleXlsx.Cell.text("SOURCE"), SimpleXlsx.Cell.text(
                "MAN = manual admin price, CMP = recipe calculator, FLAT = test mode."));
    }

    /* ---------------------------------------------------------------- helpers */

    private static void moneyRow(SimpleXlsx.Sheet sheet, String label, long units, String note) {
        sheet.row(SimpleXlsx.Cell.text(label), SimpleXlsx.Cell.money(units),
                SimpleXlsx.Cell.integer(units), SimpleXlsx.Cell.text(note));
    }

    private static void countRow(SimpleXlsx.Sheet sheet, String label, long value, String note) {
        sheet.row(SimpleXlsx.Cell.text(label), SimpleXlsx.Cell.integer(value),
                SimpleXlsx.Cell.text(""), SimpleXlsx.Cell.text(note));
    }

    private static void textRow(SimpleXlsx.Sheet sheet, String label, String value) {
        sheet.row(SimpleXlsx.Cell.text(label), SimpleXlsx.Cell.text(value),
                SimpleXlsx.Cell.text(""), SimpleXlsx.Cell.text(""));
    }

    private static String time(long epochMillis) {
        if (epochMillis <= 0L) return "-";
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
                .format(CELL_TIME);
    }
}
