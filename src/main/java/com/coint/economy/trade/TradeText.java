package com.coint.economy.trade;

import java.util.regex.Pattern;

/**
 * Cleans text that comes from item names, chat/notice packets or user input before it is rendered.
 *
 * <p>Modded items sometimes bake {@code §} / GTOCore {@code $} colour keys, control characters or
 * very long strings into their display names. Those break ModernUI layout and can be abused to
 * inject formatting into the terminal. Everything user-visible goes through this class.</p>
 */
public final class TradeText {
    private static final Pattern CODES = Pattern.compile("[\\u00A7$][0-9a-fk-orA-FK-OR]");
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n\\t]]");

    private TradeText() {
    }

    /** Strips colour keys and control characters, collapses whitespace and caps the length. */
    public static String clean(String value, int max) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String out = CODES.matcher(value).replaceAll("");
        out = CONTROL.matcher(out).replaceAll(" ");
        out = out.replaceAll("\\s+", " ").trim();
        if (max > 0 && out.length() > max) {
            out = out.substring(0, Math.max(0, max - 1)).trim() + "…";
        }
        return out;
    }

    /** Query text: lowercase, no controls, capped to 64 characters. */
    public static String query(String value) {
        if (value == null) {
            return "";
        }
        String out = CONTROL.matcher(value).replaceAll(" ");
        out = out.trim().toLowerCase(java.util.Locale.ROOT);
        return out.length() > 64 ? out.substring(0, 64) : out;
    }

    /** User-facing floor message, amount is in fixed gluon units. */
    public static String minPrice(long units) {
        return "Минимальная цена: "
                + com.coint.economy.economy.GluonMath.formatPlain(Math.max(0L, units)) + " G";
    }
}
