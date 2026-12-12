package com.coint.ui.client.mui;

import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.graphics.RadialGradient;
import icyllis.modernui.graphics.Shader;
import icyllis.modernui.view.View;

/**
 * Projected 4D hypercube used as the case-opening backdrop.
 *
 * <p>16 vertices, 32 edges; rotates in the XW/YZ planes and is projected to 2D with perspective.
 * Purely decorative, no interaction.</p>
 */
public final class TesseractView extends View {
    private static final int[][] VERTICES = new int[16][4];
    private static final int[][] EDGES;

    static {
        int index = 0;
        for (int x = -1; x <= 1; x += 2) {
            for (int y = -1; y <= 1; y += 2) {
                for (int z = -1; z <= 1; z += 2) {
                    for (int w = -1; w <= 1; w += 2) {
                        VERTICES[index++] = new int[]{x, y, z, w};
                    }
                }
            }
        }
        int edgeCount = 0;
        for (int i = 0; i < 16; i++) {
            for (int j = i + 1; j < 16; j++) {
                int diff = 0;
                for (int k = 0; k < 4; k++) {
                    if (VERTICES[i][k] != VERTICES[j][k]) diff++;
                }
                if (diff == 1) edgeCount++;
            }
        }
        EDGES = new int[edgeCount][2];
        int e = 0;
        for (int i = 0; i < 16; i++) {
            for (int j = i + 1; j < 16; j++) {
                int diff = 0;
                for (int k = 0; k < 4; k++) {
                    if (VERTICES[i][k] != VERTICES[j][k]) diff++;
                }
                if (diff == 1) {
                    EDGES[e][0] = i;
                    EDGES[e][1] = j;
                    e++;
                }
            }
        }
    }

    private final Paint paint = new Paint();
    private final float[] projected = new float[16 * 3];
    private ValueAnimator anim;
    private float phase;
    /** 0 = common … 5 = mystical: drives speed, palette and extra effects. */
    private int tier;

    public TesseractView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    /** Case grade from cases.json (common / uncommon / rare / epic / legendary). */
    public void setGrade(String grade) {
        int next = 0;
        if (grade != null) {
            next = switch (grade.toLowerCase(java.util.Locale.ROOT)) {
                case "uncommon" -> 1;
                case "rare" -> 2;
                case "epic" -> 3;
                case "legendary" -> 4;
                case "mystical" -> 5;
                default -> 0;
            };
        }
        if (next == tier) return;
        tier = next;
        if (anim != null) anim.setDuration(duration());
        invalidate();
    }

    private long duration() {
        return switch (tier) {
            case 1 -> 15000L;
            case 2 -> 12000L;
            case 3 -> 9000L;
            case 4 -> 6500L;
            case 5 -> 5000L;
            default -> 18000L;
        };
    }

    private int primary() {
        return switch (tier) {
            case 1 -> 0xFF2E9E5B;
            case 2 -> 0xFF4F6FA8;
            case 3 -> 0xFF9E4FA8;
            case 4 -> 0xFFC05A5A;
            case 5 -> 0xFFC9A45C;
            default -> 0xFF6E6E6E;
        };
    }

    private int accent() {
        return switch (tier) {
            case 1 -> 0xFF4F6FA8;
            case 2 -> 0xFF7A9BFF;
            case 3 -> 0xFF4F6FA8;
            case 4 -> 0xFFC9A45C;
            case 5 -> 0xFFC05A5A;
            default -> 0xFF8A8A8A;
        };
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(duration());
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(a -> {
                phase = (float) a.getAnimatedValue();
                invalidate();
            });
        }
        if (!anim.isRunning()) anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float cx = w / 2F;
        float cy = h / 2F;
        float scale = Math.min(w, h) * (0.30F + tier * 0.03F);

        double t = phase * Math.PI * 2D;
        double ax = t * 0.7D;
        double ay = t * 1.1D;
        double az = t * 0.45D;
        double cosX = Math.cos(ax), sinX = Math.sin(ax);
        double cosY = Math.cos(ay), sinY = Math.sin(ay);
        double cosZ = Math.cos(az), sinZ = Math.sin(az);

        for (int i = 0; i < 16; i++) {
            double x = VERTICES[i][0];
            double y = VERTICES[i][1];
            double z = VERTICES[i][2];
            double ww = VERTICES[i][3];

            // XW rotation
            double x1 = x * cosX - ww * sinX;
            double w1 = x * sinX + ww * cosX;
            // YZ rotation
            double y1 = y * cosY - z * sinY;
            double z1 = y * sinY + z * cosY;
            // ZW rotation
            double z2 = z1 * cosZ - w1 * sinZ;
            double w2 = z1 * sinZ + w1 * cosZ;

            double perspective = 2.6D / (2.6D + w2);
            projected[i * 3] = (float) (cx + x1 * perspective * scale);
            projected[i * 3 + 1] = (float) (cy + y1 * perspective * scale);
            projected[i * 3 + 2] = (float) (z2 + w2 * 0.35D);
        }

        float pulse = 0.5F + 0.5F * (float) Math.sin(t * (2.0D + tier * 0.4D));
        if (tier >= 3) scale *= 1F + 0.025F * pulse;
        int primary = primary();
        int accent = accent();

        // soft core glow: stronger and wider with every tier
        int coreAlpha = 0x22 + tier * 6;
        int midAlpha = 0x10 + tier * 4;
        paint.setShader(new RadialGradient(cx, cy, scale * (1.3F + tier * 0.08F),
                new int[]{(coreAlpha << 24) | (primary & 0x00FFFFFF),
                        (midAlpha << 24) | (primary & 0x00FFFFFF), 0x00000000},
                new float[]{0F, 0.45F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawCircle(cx, cy, scale * (1.3F + tier * 0.08F), paint);
        paint.setShader(null);

        float baseAlpha = 14F + tier * 5F;
        float span = 90F + tier * 26F;
        for (int[] edge : EDGES) {
            int a = edge[0];
            int b = edge[1];
            float depth = (projected[a * 3 + 2] + projected[b * 3 + 2]) * 0.5F;
            float near = Math.max(0F, Math.min(1F, 0.45F + depth * 0.22F));
            int alpha = Math.round(baseAlpha + span * near);
            int color = (a + b) % 7 == 0 ? accent : primary;

            paint.setStrokeWidth(Math.max(1F, (1.9F + tier * 0.25F) * near));
            paint.setColor((Math.min(alpha, 55 + tier * 12) << 24) | (color & 0x00FFFFFF));
            c.drawLine(projected[a * 3], projected[a * 3 + 1],
                    projected[b * 3], projected[b * 3 + 1], paint);

            paint.setStrokeWidth(Math.max(1F, (0.9F + tier * 0.2F) * near));
            paint.setColor((alpha << 24) | (color & 0x00FFFFFF));
            c.drawLine(projected[a * 3], projected[a * 3 + 1],
                    projected[b * 3], projected[b * 3 + 1], paint);
        }

        // rare+: sparks travelling along the edges
        if (tier >= 2) {
            int sparks = 6 + tier * 5;
            for (int k = 0; k < sparks; k++) {
                int[] edge = EDGES[(k * 13 + tier) % EDGES.length];
                int a = edge[0];
                int b = edge[1];
                float travel = (phase * (1.1F + 0.35F * tier) + k * 0.173F) % 1F;
                float sx = projected[a * 3] + (projected[b * 3] - projected[a * 3]) * travel;
                float sy = projected[a * 3 + 1] + (projected[b * 3 + 1] - projected[a * 3 + 1]) * travel;
                int sparkAlpha = Math.round(80F + 140F
                        * (0.5F + 0.5F * (float) Math.sin(t * 3D + k)));
                paint.setColor((Math.min(sparkAlpha, 230) << 24)
                        | ((k % 3 == 0 ? accent : primary) & 0x00FFFFFF));
                c.drawCircle(sx, sy, 1.1F + tier * 0.25F, paint);
            }
        }

        // epic+: pulsing halo rings around the cube
        if (tier >= 3) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.4F + 0.3F * (tier - 3));
            paint.setColor(((0x28 + (tier - 3) * 0x10) << 24) | (accent & 0x00FFFFFF));
            c.drawCircle(cx, cy, scale * (1.15F + 0.06F * pulse), paint);
            if (tier >= 4) {
                paint.setStrokeWidth(1F);
                paint.setColor((0x22 << 24) | (primary & 0x00FFFFFF));
                c.drawCircle(cx, cy, scale * (1.5F + 0.08F * pulse), paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        // vertices; legendary ones glow and shimmer gold
        int vertexColor = tier >= 4 ? 0xFFFFF0C0 : 0xCCFFFFFF;
        for (int i = 0; i < 16; i++) {
            float depth = projected[i * 3 + 2];
            float r = Math.max(1F, 2.0F + tier * 0.3F + depth * 0.6F);
            if (tier >= 3) {
                paint.setColor(((0x18 + tier * 5) << 24) | (accent & 0x00FFFFFF));
                c.drawCircle(projected[i * 3], projected[i * 3 + 1], r * 2.4F, paint);
            }
            paint.setColor(vertexColor);
            c.drawCircle(projected[i * 3], projected[i * 3 + 1], r, paint);
        }
    }
}
