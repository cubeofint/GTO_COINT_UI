package com.coint.ui.client;

/**
 * Store links on cubeofinterest.ru, split by the GTO edition (normal / expert) selected by
 * the instance (JVM argument {@code -Dcoint.edition=expert|normal}, env {@code COINT_EDITION},
 * server branding or build marker — see {@link ClientEdition}).
 *
 * <p>Cases and the battle pass exist separately per edition ({@code ?mode=expert} on expert).
 * Cosmetics are shared/synchronised between both servers, so the cosmetics link has no mode.</p>
 */
public final class ShopLinks {
    private static final String CATALOG = "https://cubeofinterest.ru/shop/catalog/servers/4";

    private ShopLinks() {}

    /** Cases page for the current edition. */
    public static String cases() {
        return CATALOG + "/cases" + (ClientEdition.expert() ? "?mode=expert" : "");
    }

    /** Battle-pass page for the current edition. */
    public static String battlePass() {
        return CATALOG + "/battlepass" + (ClientEdition.expert() ? "?mode=expert" : "");
    }

    /** Cosmetics catalog: one shared purchase for both servers (no mode). */
    public static String cosmetics() {
        return CATALOG + "/cosmetics";
    }
}
