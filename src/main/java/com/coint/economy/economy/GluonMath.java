package com.coint.economy.economy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Fixed-point money helpers.
 *
 * <p>Gluons are stored as whole {@code long} units in <b>milli-gluons</b>: 1 glуон = 1000 units.
 * That keeps every balance, ledger entry and price exact (no {@code double} drift) while the UI
 * still shows decimals: {@code 250 units -> "0.25"}.</p>
 */
public final class GluonMath {
    /** Internal units in one displayed glуон (3 decimal places). */
    public static final long UNITS_PER_GLUON = 1000L;
    public static final int DECIMALS = 3;

    private static final NumberFormat GROUP = NumberFormat.getIntegerInstance(Locale.ROOT);

    private GluonMath() {}

    /** Converts a displayed amount (e.g. {@code 0.25}) into internal units. */
    public static long fromDisplay(double gluons) {
        return Math.round(gluons * UNITS_PER_GLUON);
    }

    /** Converts internal units into a displayed amount. */
    public static double toDisplay(long units) {
        return units / (double) UNITS_PER_GLUON;
    }

    /** Parses user input ({@code 0.25}, {@code 12}, {@code 1.5}) into internal units. */
    public static long parse(String text) {
        if (text == null || text.isBlank()) throw new NumberFormatException("empty amount");
        BigDecimal value = new BigDecimal(text.trim().replace(',', '.'));
        return value.setScale(DECIMALS, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(UNITS_PER_GLUON))
                .longValueExact();
    }

    /**
     * UI format: grouping for the integer part, up to 3 decimals, trailing zeros trimmed.
     * Examples: {@code 250 -> "0.25"}, {@code 1000 -> "1"}, {@code 200000 -> "200"}.
     */
    public static String format(long units) {
        boolean negative = units < 0L;
        long abs = Math.abs(units);
        long whole = abs / UNITS_PER_GLUON;
        long frac = abs % UNITS_PER_GLUON;

        StringBuilder out = new StringBuilder();
        if (negative) out.append('-');
        out.append(GROUP.format(whole).replace(',', ' '));
        if (frac != 0L) {
            String decimals = String.format(Locale.ROOT, "%03d", frac);
            int end = decimals.length();
            while (end > 0 && decimals.charAt(end - 1) == '0') end--;
            out.append('.').append(decimals, 0, end);
        }
        return out.toString();
    }

    /** Same as {@link #format} but without grouping (commands, logs). */
    public static String formatPlain(long units) {
        boolean negative = units < 0L;
        long abs = Math.abs(units);
        long whole = abs / UNITS_PER_GLUON;
        long frac = abs % UNITS_PER_GLUON;
        StringBuilder out = new StringBuilder();
        if (negative) out.append('-');
        out.append(whole);
        if (frac != 0L) {
            String decimals = String.format(Locale.ROOT, "%03d", frac);
            int end = decimals.length();
            while (end > 0 && decimals.charAt(end - 1) == '0') end--;
            out.append('.').append(decimals, 0, end);
        }
        return out.toString();
    }
}
