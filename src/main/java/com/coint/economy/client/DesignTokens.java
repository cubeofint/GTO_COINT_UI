package com.coint.economy.client;

/**
 * Design tokens for COINT Economy, taken 1:1 from {@code docs/DESIGN_SYSTEM.md} and aligned
 * with the live COINT UI canon for the two colours the doc lags behind
 * ({@code MUTED = #8FA4C8}, {@code GOLD = #FFD166}).
 *
 * <p>The rule is strict: only these colours, transparency instead of new shades
 * ({@code 0x33}/{@code 0x66}/{@code 0xAA} of a base token), pure black/white only for
 * text/icon shadows. No bright glow line on panel tops — it was removed from the design.</p>
 */
public final class DesignTokens {
    /* background and panel gradient */
    public static final int BG = 0xFF080D1B;
    public static final int PANEL_TOP = 0xFF0B1424;
    public static final int PANEL_BOTTOM = 0xFF060A12;

    /* surfaces */
    public static final int SURFACE = 0xFF16223C;
    public static final int SURFACE_DEEP = 0xFF0F1830;
    public static final int SURFACE_HOVER = 0xFF1B2A4A;

    /* dashboard cards / tabs (exact mockup values) */
    public static final int CARD_TOP = 0xFF111D35;
    public static final int CARD_BOTTOM = 0xFF0B1424;
    public static final int CARD_EDGE = 0xFF13264E;
    public static final int CARD_INNER = 0xFF04101F;
    public static final int TAB_IDLE = 0xFF041332;
    public static final int TAB_IDLE_EDGE = 0xFF06183B;

    /* accents */
    public static final int PRIMARY = 0xFF4169F5;
    public static final int PRIMARY_DARK = 0xFF2547C4;
    public static final int BLUE = 0xFF175CFF;
    public static final int BLUE_DARK = 0xFF0847A1;
    public static final int ACCENT = 0xFF62D7FF;

    /* text */
    public static final int TEXT = 0xFFEAF0FF;
    public static final int MUTED = 0xFF8FA4C8;

    /* status colours */
    public static final int DANGER = 0xFFC1122F;
    public static final int GOLD = 0xFFFFD166;
    public static final int GREEN = 0xFF2FE18A;

    /* ModernUI panel edge (same as COINT_UI DesignFragment) */
    public static final int PANEL_EDGE_TOP = 0xFF21428F;
    public static final int PANEL_EDGE_BOTTOM = 0xFF13264E;
    public static final int PANEL_FILL = 0xFF030D1D;

    /* radii from the design system */
    public static final float RADIUS_PANEL = 16F;
    public static final float RADIUS_CARD = 10F;
    public static final float RADIUS_DETAIL = 12F;
    public static final float RADIUS_BUTTON = 6F;
    public static final float RADIUS_SLOT = 8F;

    private DesignTokens() {}
}
