package com.coint.ui.client.leaderboard;

import com.coint.ui.leaderboard.LeaderboardPayload;

/**
 * Shared visual language for every in-world leaderboard panel and its interactive ModernUI
 * counterpart. Keeping the palette, accents and labels in one place makes the three boards
 * (combined / wealth / online) read as one family.
 */
public final class BoardStyle {
    /* palette — mirrors MuiUi/styles.css */
    public static final int BG_TOP = 0xFF0B1424;
    public static final int BG_BOTTOM = 0xFF060A12;
    public static final int PANEL = 0xFF0A1326;
    public static final int CARD_TOP = 0xFF111D35;
    public static final int CARD_BOTTOM = 0xFF0B1424;
    public static final int SLOT = 0xFF0D1A31;
    public static final int LINE = 0xFF1C3768;
    public static final int LINE_SOFT = 0xFF1A315A;
    public static final int BLUE = 0xFF4169F5;
    public static final int BLUE_DARK = 0xFF2449CB;
    public static final int CYAN = 0xFF62D7FF;
    public static final int TEXT = 0xFFEAF0FF;
    public static final int MUTED = 0xFF8FA4C8;
    public static final int DIM = 0xFFA9BEE2;
    public static final int GREEN = 0xFF2FE18A;
    public static final int GOLD = 0xFFFFD166;
    public static final int SILVER = 0xFFC6D6F2;
    public static final int BRONZE = 0xFFFFA53D;
    public static final int ORANGE = 0xFFFFA500;
    public static final int VIOLET = 0xFFB07CFF;
    public static final int TRACK = 0xFF14254A;

    private BoardStyle() {}

    /** Main accent of a board: online -> green, wealth -> amber, tech race -> cyan. */
    public static int accent(String type) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.ONLINE -> 0xFF4DFF88;
            case LeaderboardPayload.WEALTH -> 0xFFFFB454;
            default -> CYAN;
        };
    }

    /** Lighter tint used for numbers and highlighted names on dark rows. */
    public static int accentLight(String type) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.ONLINE -> 0xFFBDFFE1;
            case LeaderboardPayload.WEALTH -> 0xFFFFE7B0;
            default -> 0xFFD6F4FF;
        };
    }

    public static int accentDark(String type) {
        return mix(0xFF060A12, accent(type), 0.24F);
    }

    public static String titleFor(String type) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.WEALTH -> "БОГАТСТВО";
            case LeaderboardPayload.ONLINE -> "ВРЕМЯ В ИГРЕ";
            default -> "ГОНКА ТЕХНОЛОГИЙ";
        };
    }

    public static String badgeFor(String type) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.WEALTH -> "БОГАТСТВО";
            case LeaderboardPayload.ONLINE -> "ОНЛАЙН";
            default -> "ТЕХНОЛОГИИ";
        };
    }

    public static String subtitleFor(String type) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.WEALTH -> "Баланс глюонов · кварки за топ-5";
            case LeaderboardPayload.ONLINE -> "Наигранные часы · кварки за топ-5";
            default -> "Эпоха и время до неё · кварки за топ-5";
        };
    }

    public static String valueHeader(String type) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.WEALTH -> "БАЛАНС";
            case LeaderboardPayload.ONLINE -> "ЧАСЫ";
            default -> "ЭПОХА / ЧАСЫ";
        };
    }

    public static String valueName(String type) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.WEALTH -> "баланс глюонов";
            case LeaderboardPayload.ONLINE -> "время в игре";
            default -> "гонка технологий";
        };
    }

    public static String footerNote(String type) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.WEALTH -> "Награды в кварках начисляются на сайте. Баланс обновляется автоматически.";
            case LeaderboardPayload.ONLINE -> "Награды в кварках начисляются на сайте. Часы считаются по времени в игре.";
            default -> "Награды в кварках начисляются на сайте. 1 час = 1 000 очков.";
        };
    }

    /** False for the tech board: its rewards are handled manually through the website. */
    public static boolean hasRewards(String type) {
        return !LeaderboardPayload.COMBINED.equals(type == null ? LeaderboardPayload.COMBINED : type);
    }

    public static String scoreText(String type, long score) {
        return switch (type == null ? LeaderboardPayload.COMBINED : type) {
            case LeaderboardPayload.WEALTH -> group(score) + " G";
            case LeaderboardPayload.ONLINE -> (score / 3600L) + " ч";
            default -> {
                long hours = score / 3600L;
                long minutes = (score % 3600L) / 60L;
                yield hours > 0L
                        ? hours + " ч " + (minutes < 10L ? "0" : "") + minutes + " мин"
                        : minutes + " мин";
            }
        };
    }

    public static String group(long value) {
        return String.format(java.util.Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0F, Math.min(1F, t));
        int aa = (a >>> 24) & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        int al = Math.round(aa + (ba - aa) * t);
        return (al << 24) | (r << 16) | (g << 8) | bl;
    }

    public static int alpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static int fade(int color, float factor) {
        int a = (color >>> 24) & 0xFF;
        return alpha(color, Math.max(0, Math.min(255, Math.round(a * factor))));
    }
}
