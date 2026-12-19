package com.coint.ui.client.leaderboard;

import com.coint.ui.leaderboard.LeaderboardPayload;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * Vector artwork for the in-world leaderboard panels. Every board of every type is drawn from
 * the same primitives, palette and layout from {@link BoardStyle}, mirroring the clean neon
 * glass look of CointCoreGTO's station boards: sharp rectangular frame, thin accent rails,
 * corner brackets, glossy glass fill and live animation, all in COINT UI's own palette.
 *
 * <p>Coordinates are design pixels: the whole panel is 550 x 350 and maps to 11 x 7 blocks.
 * The slim "your place" plate sits 9 px below the main panel.</p>
 */
public final class LeaderboardBoardArt {
    public static final int WIDTH = 550;
    public static final int HEIGHT = 350;
    public static final int SELF_GAP = 9;
    public static final int SELF_HEIGHT = 52;

    private static final int TOP_ROW = 111;
    private static final int MAX_ROWS = 12;
    private static final float ROW_STEP = 17.0F;
    private static final float ROW_HEIGHT = 15.0F;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter
            .ofPattern("HH:mm:ss", Locale.ROOT)
            .withZone(ZoneId.of("Europe/Moscow"));

    /** Sink for quads, text and player faces; implemented by the world renderer. */
    public interface Canvas {
        void quad(float x0, float y0, float x1, float y1, float x2, float y2,
                  float x3, float y3, float z,
                  int c0, int c1, int c2, int c3);

        void label(String value, int x, int y, int width, float size, int color,
                   boolean bold, int align);

        void face(UUID player, float x, float y, float size, float z);
    }

    public void draw(Canvas g, String type, LeaderboardPayload payload, long now,
                     String selfName, int seed) {
        LeaderboardPayload.Snapshot snapshot = payload == null ? null : payload.boards.get(type);
        if (snapshot == null && payload != null) {
            snapshot = payload.boards.get(LeaderboardPayload.COMBINED);
        }
        if (snapshot == null) {
            snapshot = new LeaderboardPayload.Snapshot();
            snapshot.title = "НЕТ ДАННЫХ";
        }
        float t = ((now % 600_000L) / 1000.0F) + (seed & 0x7F) * 0.11F;
        glass(g, type, t);
        content(g, type, snapshot, now, t, selfName);
        selfPlate(g, type, t, snapshot, selfName);
    }

    /* ------------------------------------------------------------- background */

    private static void glass(Canvas g, String type, float t) {
        int accent = BoardStyle.accent(type);
        int bright = BoardStyle.mix(accent, 0xFFFFFFFF, 0.55F);

        // dark glass body
        rect(g, 0, 0, WIDTH, HEIGHT, 0xFF050C17, 0.05F);

        // soft outer glow along the edges
        rect(g, 0, 0, WIDTH, 4.0F, BoardStyle.alpha(accent, 0x2E), 0.10F);
        rect(g, 0, HEIGHT - 4.0F, WIDTH, 4.0F, BoardStyle.alpha(accent, 0x26), 0.10F);
        rect(g, 0, 0, 4.0F, HEIGHT, BoardStyle.alpha(accent, 0x20), 0.10F);
        rect(g, WIDTH - 4.0F, 0, 4.0F, HEIGHT, BoardStyle.alpha(accent, 0x20), 0.10F);

        // glass gradient
        int top = BoardStyle.mix(0xFF0C1B31, accent, 0.06F);
        int bottom = 0xFF060E1A;
        g.quad(2.5F, 2.5F, WIDTH - 2.5F, 2.5F, WIDTH - 2.5F, HEIGHT - 2.5F, 2.5F, HEIGHT - 2.5F,
                0.13F, top, top, bottom, bottom);

        // top gloss band
        g.quad(2.5F, 2.5F, WIDTH - 2.5F, 2.5F, WIDTH - 2.5F, 76F, 2.5F, 76F, 0.14F,
                0x12FFFFFF, 0x08FFFFFF, 0x00FFFFFF, 0x04FFFFFF);

        // subtle side vignette
        g.quad(2.5F, 2.5F, 32F, 2.5F, 32F, HEIGHT - 2.5F, 2.5F, HEIGHT - 2.5F, 0.145F,
                0x28000000, 0x00000000, 0x00000000, 0x28000000);
        g.quad(WIDTH - 32F, 2.5F, WIDTH - 2.5F, 2.5F, WIDTH - 2.5F, HEIGHT - 2.5F,
                WIDTH - 32F, HEIGHT - 2.5F, 0.145F,
                0x00000000, 0x28000000, 0x28000000, 0x00000000);

        // faint table grid
        for (int y = 108; y <= 314; y += 26) {
            rect(g, 12, y, WIDTH - 24, 0.7F, 0x0A8FA4C8, 0.26F);
        }
        for (int x = 34; x <= WIDTH - 20; x += 44) {
            rect(g, x, 108, 0.7F, 206, 0x068FA4C8, 0.26F);
        }

        // slow glass sheen sliding across the panel (vertical, always clipped inside)
        float span = WIDTH - 20F - 68F;
        float bx = 10F + ((t * 46F) % span);
        g.quad(bx, 8F, bx + 68F, 8F, bx + 68F, HEIGHT - 8F, bx, HEIGHT - 8F, 0.27F,
                0x00FFFFFF, 0x0DFFFFFF, 0x09FFFFFF, 0x00FFFFFF);

        // travelling scanline
        float sy = 88F + ((t * 17F) % 224F);
        rect(g, 10, sy, WIDTH - 20, 1.0F, BoardStyle.alpha(accent, 0x24), 0.285F);

        // thin neon frame with brighter top/bottom rails (reference style)
        frameRect(g, 0.7F, 0.7F, WIDTH - 1.4F, HEIGHT - 1.4F, 1.4F,
                BoardStyle.alpha(accent, 0xD8), 0.50F);
        rect(g, 0, 0, WIDTH, 2.2F, accent, 0.52F);
        rect(g, 0, 2.2F, WIDTH, 3.6F, BoardStyle.alpha(accent, 0x18), 0.515F);
        rect(g, 0, HEIGHT - 1.8F, WIDTH, 1.8F, BoardStyle.alpha(accent, 0xCC), 0.52F);
        frameRect(g, 5.0F, 5.0F, WIDTH - 10F, HEIGHT - 10F, 0.8F,
                BoardStyle.alpha(accent, 0x24), 0.51F);

        // corner brackets
        int corner = BoardStyle.alpha(BoardStyle.mix(accent, 0xFFFFFFFF, 0.78F), 0xE8);
        stroke(g, 4.5F, 18F, 4.5F, 4.5F, 1.8F, corner, 0.55F);
        stroke(g, 4.5F, 4.5F, 18F, 4.5F, 1.8F, corner, 0.55F);
        stroke(g, WIDTH - 4.5F, 18F, WIDTH - 4.5F, 4.5F, 1.8F, corner, 0.55F);
        stroke(g, WIDTH - 18F, 4.5F, WIDTH - 4.5F, 4.5F, 1.8F, corner, 0.55F);
        int cornerDim = BoardStyle.alpha(BoardStyle.mix(accent, 0xFFFFFFFF, 0.35F), 0xB0);
        stroke(g, 4.5F, HEIGHT - 18F, 4.5F, HEIGHT - 4.5F, 1.5F, cornerDim, 0.55F);
        stroke(g, 4.5F, HEIGHT - 4.5F, 18F, HEIGHT - 4.5F, 1.5F, cornerDim, 0.55F);
        stroke(g, WIDTH - 4.5F, HEIGHT - 18F, WIDTH - 4.5F, HEIGHT - 4.5F, 1.5F, cornerDim, 0.55F);
        stroke(g, WIDTH - 18F, HEIGHT - 4.5F, WIDTH - 4.5F, HEIGHT - 4.5F, 1.5F, cornerDim, 0.55F);

        // tiny side notches
        for (int i = 0; i < 3; i++) {
            rect(g, 0, 124 + i * 44, 4.0F, 1.6F, BoardStyle.alpha(accent, 0x99), 0.53F);
            rect(g, WIDTH - 4.0F, 124 + i * 44, 4.0F, 1.6F, BoardStyle.alpha(accent, 0x99), 0.53F);
        }
    }

    /* ------------------------------------------------------------------ content */

    private static void content(Canvas g, String type, LeaderboardPayload.Snapshot snapshot,
                                long now, float t, String selfName) {
        int accent = BoardStyle.accent(type);
        int accentLight = BoardStyle.accentLight(type);
        int bright = BoardStyle.mix(accent, 0xFFFFFFFF, 0.55F);
        int titleColor = BoardStyle.mix(accent, 0xFFFFFFFF, 0.18F);

        // brand line
        rect(g, 20, 10.8F, 2.6F, 9.8F, bright, 0.70F);
        label(g, "COINT", 27, 10, 60, 1.35F, BoardStyle.TEXT, true, 0);
        label(g, "// РЕЙТИНГ", 75, 11, 100, 1.02F, BoardStyle.MUTED, false, 0);

        // live indicator in the top-right corner; the Moscow clock is shown only on the tech-race board
        float pulse = (t * 0.55F) % 1.0F;
        int glow = BoardStyle.alpha(accent, Math.round(120 * (1.0F - pulse)));
        float dotX = WIDTH - 30F;
        float dotY = 15.0F;
        arc(g, dotX, dotY, 4.4F + pulse * 3.0F, 4.4F + pulse * 3.0F,
                0F, (float) (Math.PI * 2), 0.7F, glow, 0.56F);
        arc(g, dotX, dotY, 4.2F, 4.2F, 0F, (float) (Math.PI * 2), 0.6F,
                BoardStyle.alpha(accent, 0x66), 0.60F);
        circle(g, dotX, dotY, 2.0F, accent, 0.64F);
        label(g, "LIVE", WIDTH - 84, 11, 42, 0.90F, accent, true, 2);
        if (LeaderboardPayload.COMBINED.equals(type)) {
            label(g, CLOCK.format(Instant.ofEpochMilli(now)) + " МСК",
                    WIDTH - 236, 11, 146, 1.12F, accentLight, true, 2);
        }

        // title + subtitle
        String title = snapshot.title == null || snapshot.title.isBlank()
                ? BoardStyle.titleFor(type) : snapshot.title;
        title = title.toUpperCase(Locale.ROOT);
        label(g, title, 20, 32, 364, 2.35F, titleColor, true, 0);
        label(g, BoardStyle.subtitleFor(type), 21, 61, 364, 1.02F,
                BoardStyle.mix(BoardStyle.DIM, accent, 0.14F), false, 0);

        // header rule
        rect(g, 16, 84, WIDTH - 32, 1.1F, BoardStyle.alpha(accent, 0x4A), 0.50F);
        rect(g, 16, 83.4F, 64, 2.1F, bright, 0.52F);

        boolean rewards = BoardStyle.hasRewards(type);
        int valueRight = rewards ? 400 : WIDTH - 18;
        // The tech race prints "STEAM · 1 ч 05 мин"; give that column a little more room.
        int valueWidth = rewards ? 136 : 166;
        int valueX = valueRight - valueWidth;
        int rewardX = WIDTH - 18 - 122;
        int nameWidth = Math.max(90, valueX - 76 - 10);
        label(g, "МЕСТО", 16, 92, 40, 0.92F, BoardStyle.MUTED, true, 1);
        label(g, "ИГРОК", 76, 92, nameWidth, 0.92F, BoardStyle.MUTED, true, 0);
        label(g, BoardStyle.valueHeader(type), valueX, 92, valueWidth, 0.92F,
                BoardStyle.MUTED, true, 2);
        if (rewards) {
            label(g, "НАГРАДА", rewardX, 92, 122, 0.92F, BoardStyle.MUTED, true, 2);
        }
        rect(g, 16, 106, WIDTH - 32, 0.9F, BoardStyle.alpha(accent, 0x33), 0.52F);

        int shown = Math.min(MAX_ROWS, snapshot.rows.size());
        for (int i = 0; i < shown; i++) {
            LeaderboardPayload.Row row = snapshot.rows.get(i);
            boolean mine = selfName != null && !selfName.isBlank()
                    && selfName.equalsIgnoreCase(row.name);
            float y = TOP_ROW + i * ROW_STEP;
            int rowBg;
            if (mine) {
                rowBg = BoardStyle.alpha(BoardStyle.mix(0xFF0A1628, accent, 0.24F), 0xE0);
            } else if (i == 0) {
                rowBg = BoardStyle.alpha(BoardStyle.mix(0xFF0B1524, BoardStyle.GOLD, 0.14F), 0xCC);
            } else if (i < 3) {
                rowBg = BoardStyle.alpha(BoardStyle.mix(0xFF0B1524, accent, 0.10F), 0xCC);
            } else {
                rowBg = BoardStyle.alpha(i % 2 == 0 ? 0xFF0A1628 : 0xFF081320, 0xCC);
            }
            rect(g, 16, y, WIDTH - 32, ROW_HEIGHT, rowBg, 0.60F);
            int border = mine ? BoardStyle.alpha(accent, 0xBB)
                    : i == 0 ? BoardStyle.alpha(BoardStyle.GOLD, 0x80)
                    : i < 3 ? BoardStyle.alpha(BoardStyle.mix(BoardStyle.GOLD, accent, 0.5F), 0x66)
                    : BoardStyle.alpha(BoardStyle.mix(BoardStyle.LINE, accent, 0.15F), 0x80);
            frameRect(g, 16, y, WIDTH - 32, ROW_HEIGHT, 1.0F, border, 0.64F);

            int barColor = i == 0 ? BoardStyle.GOLD
                    : i == 1 ? BoardStyle.SILVER
                    : i == 2 ? BoardStyle.BRONZE
                    : BoardStyle.alpha(accent, 0xAA);
            rect(g, 16.5F, y + 2.5F, 2.4F, ROW_HEIGHT - 5.0F, barColor, 0.68F);

            int rank = row.rank <= 0 ? i + 1 : row.rank;
            int rankColor = i == 0 ? BoardStyle.GOLD
                    : i == 1 ? BoardStyle.SILVER
                    : i == 2 ? BoardStyle.BRONZE
                    : BoardStyle.mix(BoardStyle.MUTED, accent, 0.40F);
            label(g, String.valueOf(rank), 20, Math.round(y + 2.1F), 30, 1.28F,
                    rankColor, true, 1);

            // player face plate
            float fx = 58F;
            float fy = y + 2.0F;
            float fs = 11.0F;
            int faceBg = BoardStyle.alpha(
                    BoardStyle.mix(0xFF101E36, accent, i < 3 ? 0.35F : 0.15F), 0xEE);
            rect(g, fx - 1.0F, fy - 1.0F, fs + 2.0F, fs + 2.0F, faceBg, 0.66F);
            if (i < 3) {
                frameRect(g, fx - 1.0F, fy - 1.0F, fs + 2.0F, fs + 2.0F, 0.8F,
                        BoardStyle.alpha(BoardStyle.GOLD, 0x77), 0.67F);
            }
            UUID uuid = parseUuid(row.id);
            if (uuid != null) {
                g.face(uuid, fx, fy, fs, 1.05F);
            } else {
                circle(g, fx + fs * 0.5F, fy + fs * 0.5F, fs * 0.30F, accent, 0.80F);
            }

            int nameColor = mine ? accentLight : BoardStyle.TEXT;
            label(g, row.name == null ? "" : row.name, 76, Math.round(y + 2.0F),
                    nameWidth, 1.30F, nameColor, true, 0);
            label(g, row.value == null ? "" : row.value, valueX, Math.round(y + 2.2F),
                    valueWidth, 1.22F, accentLight, true, 2);
            if (rewards && row.reward != null && !row.reward.isBlank()) {
                label(g, row.reward, rewardX, Math.round(y + 2.6F),
                        122, 1.08F, BoardStyle.ORANGE, true, 2);
            }
        }

        if (snapshot.rows.isEmpty()) {
            label(g, "НЕТ ДАННЫХ", 0, 198, WIDTH, 1.75F,
                    BoardStyle.mix(BoardStyle.MUTED, accent, 0.40F), false, 1);
        }

        // footer
        rect(g, 16, 320, WIDTH - 32, 0.9F, BoardStyle.alpha(accent, 0x33), 0.52F);
        label(g, "COINT · РЕЙТИНГ", 20, 326, 170, 0.86F, BoardStyle.MUTED, true, 0);
    }

    /* ---------------------------------------------------------------- self plate */

    private static void selfPlate(Canvas g, String type, float t,
                                  LeaderboardPayload.Snapshot snapshot, String selfName) {
        int accent = BoardStyle.accent(type);
        int accentLight = BoardStyle.accentLight(type);
        int bright = BoardStyle.mix(accent, 0xFFFFFFFF, 0.55F);
        float y = HEIGHT + SELF_GAP;
        float h = SELF_HEIGHT;
        int top = BoardStyle.mix(0xFF0C1B31, accent, 0.06F);

        // glass body + edges matching the main panel
        rect(g, 0, y, WIDTH, h, 0xFF050C17, 0.05F);
        g.quad(2.5F, y + 2.5F, WIDTH - 2.5F, y + 2.5F, WIDTH - 2.5F, y + h - 2.5F,
                2.5F, y + h - 2.5F, 0.13F, top, top, 0xFF060E1A, 0xFF060E1A);
        g.quad(2.5F, y + 2.5F, WIDTH - 2.5F, y + 2.5F, WIDTH - 2.5F, y + 26F,
                2.5F, y + 26F, 0.14F, 0x10FFFFFF, 0x07FFFFFF, 0x00FFFFFF, 0x02FFFFFF);
        rect(g, 0, y, WIDTH, 1.8F, accent, 0.52F);
        rect(g, 0, y + 1.8F, WIDTH, 3.0F, BoardStyle.alpha(accent, 0x16), 0.515F);
        rect(g, 0, y + h - 1.6F, WIDTH, 1.6F, BoardStyle.alpha(accent, 0xCC), 0.52F);
        frameRect(g, 0.7F, y + 0.7F, WIDTH - 1.4F, h - 1.4F, 1.4F,
                BoardStyle.alpha(accent, 0xCC), 0.50F);
        frameRect(g, 5.0F, y + 5.0F, WIDTH - 10F, h - 10F, 0.8F,
                BoardStyle.alpha(accent, 0x20), 0.51F);

        int corner = BoardStyle.alpha(BoardStyle.mix(accent, 0xFFFFFFFF, 0.78F), 0xE8);
        stroke(g, 4.5F, y + 16F, 4.5F, y + 4.5F, 1.6F, corner, 0.55F);
        stroke(g, 4.5F, y + 4.5F, 16F, y + 4.5F, 1.6F, corner, 0.55F);
        stroke(g, WIDTH - 4.5F, y + 16F, WIDTH - 4.5F, y + 4.5F, 1.6F, corner, 0.55F);
        stroke(g, WIDTH - 16F, y + 4.5F, WIDTH - 4.5F, y + 4.5F, 1.6F, corner, 0.55F);
        int cornerDim = BoardStyle.alpha(BoardStyle.mix(accent, 0xFFFFFFFF, 0.35F), 0xB0);
        stroke(g, 4.5F, y + h - 16F, 4.5F, y + h - 4.5F, 1.4F, cornerDim, 0.55F);
        stroke(g, 4.5F, y + h - 4.5F, 16F, y + h - 4.5F, 1.4F, cornerDim, 0.55F);
        stroke(g, WIDTH - 4.5F, y + h - 16F, WIDTH - 4.5F, y + h - 4.5F, 1.4F, cornerDim, 0.55F);
        stroke(g, WIDTH - 16F, y + h - 4.5F, WIDTH - 4.5F, y + h - 4.5F, 1.4F, cornerDim, 0.55F);

        float span = WIDTH - 20F - 54F;
        float bx = 10F + ((t * 40F) % span);
        g.quad(bx, y + 7F, bx + 54F, y + 7F, bx + 54F, y + h - 7F, bx, y + h - 7F, 0.26F,
                0x00FFFFFF, 0x0CFFFFFF, 0x08FFFFFF, 0x00FFFFFF);

        int rank = com.coint.ui.leaderboard.LeaderboardClient.rank(type);
        long score = com.coint.ui.leaderboard.LeaderboardClient.score(type);
        int stripeColor = rank == 1 ? BoardStyle.GOLD : bright;
        rect(g, 14, y + 11, 4.0F, h - 22, stripeColor, 0.55F);

        label(g, "ВАША ПОЗИЦИЯ", 27, Math.round(y + 8), 170, 0.90F,
                BoardStyle.MUTED, true, 0);

        if (rank <= 0) {
            label(g, "ВНЕ РЕЙТИНГА", 27, Math.round(y + 20), 280, 1.70F,
                    BoardStyle.mix(BoardStyle.MUTED, accent, 0.50F), true, 0);
            label(g, BoardStyle.valueName(type), WIDTH - 20 - 170, Math.round(y + 21),
                    170, 1.02F, BoardStyle.MUTED, false, 2);
            return;
        }

        int rankColor = rank == 1 ? BoardStyle.GOLD
                : rank <= 3 ? BoardStyle.BRONZE : accentLight;
        label(g, "#" + rank, 27, Math.round(y + 20), 86, 1.85F, rankColor, true, 0);

        String amount = BoardStyle.scoreText(type, score);
        String epoch = "";
        if (LeaderboardPayload.COMBINED.equals(type) && selfName != null && !selfName.isBlank()) {
            for (LeaderboardPayload.Row row : snapshot.rows) {
                if (selfName.equalsIgnoreCase(row.name)) {
                    int sep = row.value == null ? -1 : row.value.indexOf(" · ");
                    if (sep > 0) epoch = row.value.substring(0, sep);
                    break;
                }
            }
        }
        String mainText = epoch.isBlank() ? amount : epoch + " · " + amount;
        label(g, mainText, 104, Math.round(y + 21), 288, 1.58F, accentLight, true, 0);
        label(g, BoardStyle.valueName(type), WIDTH - 20 - 150, Math.round(y + 21),
                150, 1.00F, BoardStyle.MUTED, false, 2);
    }

    /* ---------------------------------------------------------------- primitives */

    static void rect(Canvas g, float x, float y, float w, float h, int color, float z) {
        if (w <= 0F || h <= 0F) return;
        g.quad(x, y, x + w, y, x + w, y + h, x, y + h, z,
                color, color, color, color);
    }

    static void frameRect(Canvas g, float x, float y, float w, float h,
                          float thick, int color, float z) {
        float t = Math.max(0.2F, thick);
        rect(g, x, y, w, t, color, z);
        rect(g, x, y + h - t, w, t, color, z);
        rect(g, x, y + t, t, h - 2 * t, color, z);
        rect(g, x + w - t, y + t, t, h - 2 * t, color, z);
    }

    static void stroke(Canvas g, float x1, float y1, float x2, float y2,
                       float thick, int color, float z) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.0001F) return;
        float half = Math.max(0.2F, thick) * 0.5F;
        float nx = -dy / len * half;
        float ny = dx / len * half;
        g.quad(x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny, z,
                color, color, color, color);
    }

    static void arc(Canvas g, float cx, float cy, float rx, float ry,
                    float a0, float a1, float thick, int color, float z) {
        int seg = Math.max(12, Math.min(36,
                (int) Math.ceil(Math.abs(a1 - a0) * Math.max(rx, ry) * 0.8F)));
        float px = cx + rx * (float) Math.cos(a0);
        float py = cy + ry * (float) Math.sin(a0);
        for (int i = 1; i <= seg; i++) {
            float a = a0 + (a1 - a0) * i / seg;
            float nx = cx + rx * (float) Math.cos(a);
            float ny = cy + ry * (float) Math.sin(a);
            stroke(g, px, py, nx, ny, thick, color, z);
            px = nx;
            py = ny;
        }
    }

    static void circle(Canvas g, float cx, float cy, float r, int color, float z) {
        if (r <= 0F) return;
        int seg = Math.max(12, Math.min(32, (int) Math.ceil(r * 6.0F)));
        float px = cx + r;
        float py = cy;
        for (int i = 1; i <= seg; i++) {
            float a = (float) (Math.PI * 2.0 * i / seg);
            float nx = cx + r * (float) Math.cos(a);
            float ny = cy + r * (float) Math.sin(a);
            g.quad(cx, cy, px, py, nx, ny, cx, cy, z,
                    color, color, color, color);
            px = nx;
            py = ny;
        }
    }

    private static void label(Canvas g, String value, int x, int y, int width, float size,
                              int color, boolean bold, int align) {
        if (value == null || value.isEmpty()) return;
        g.label(value, x, y, width, size, color, bold, align);
    }

    private static UUID parseUuid(String raw) {
        if (raw == null || raw.length() < 32) return null;
        try {
            return UUID.fromString(raw);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
