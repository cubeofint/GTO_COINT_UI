package com.coint.ui.client;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Money formatting for the wallet and the trade window.
 *
 * <p>Balances are fixed-point milli-gluons: {@code 1 gluon = 1000 units}. Display keeps up to
 * three decimals and trims trailing zeros ({@code 250 -> "0.25"}, {@code 1000 -> "1"}).</p>
 */
public final class WalletFormat {
    /** Must match {@code com.coint.economy.economy.GluonMath.UNITS_PER_GLUON}. */
    public static final long UNITS_PER_GLUON = 1000L;
    public static final int DECIMALS = 3;

    private static final NumberFormat GROUP = NumberFormat.getIntegerInstance(Locale.ROOT);

    private WalletFormat() {}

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

    /** Signed amount for history rows: {@code +0.25} / {@code -12}. */
    public static String signed(long units) {
        return (units < 0L ? "-" : "+") + format(Math.abs(units));
    }

    /**
     * Parses user input ({@code 0.25}, {@code 0,25}, {@code 1 200.5}) into units.
     *
     * @return internal units, or {@code -1} when the text is not a valid non-negative amount
     */
    public static long parse(String text) {
        if (text == null) return -1L;
        String clean = text.trim().replace(" ", "").replace('\u00a0', ' ').replace(',', '.');
        if (clean.isEmpty()) return -1L;
        try {
            BigDecimal value = new BigDecimal(clean);
            if (value.signum() < 0) return -1L;
            return value.setScale(DECIMALS, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(UNITS_PER_GLUON))
                    .longValueExact();
        } catch (Throwable t) {
            return -1L;
        }
    }
}
