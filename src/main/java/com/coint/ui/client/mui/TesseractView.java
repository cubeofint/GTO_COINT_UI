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

    public TesseractView(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        if (anim == null) {
            anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(12000L);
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
        float scale = Math.min(w, h) * 0.34F;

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

        // soft core glow
        paint.setShader(new RadialGradient(cx, cy, scale * 1.4F,
                new int[]{0x3362D7FF, 0x114C8DFF, 0x00000000},
                new float[]{0F, 0.45F, 1F}, Shader.TileMode.CLAMP, null));
        c.drawCircle(cx, cy, scale * 1.4F, paint);
        paint.setShader(null);

        for (int[] edge : EDGES) {
            int a = edge[0];
            int b = edge[1];
            float depth = (projected[a * 3 + 2] + projected[b * 3 + 2]) * 0.5F;
            float near = Math.max(0F, Math.min(1F, 0.45F + depth * 0.22F));
            int alpha = Math.round(34F + 150F * near);
            int color = (a + b) % 7 == 0 ? 0xFFFFD166 : 0xFF62D7FF;

            paint.setStrokeWidth(Math.max(1F, 2.2F * near));
            paint.setColor((Math.min(alpha, 70) << 24) | (color & 0x00FFFFFF));
            c.drawLine(projected[a * 3], projected[a * 3 + 1],
                    projected[b * 3], projected[b * 3 + 1], paint);

            paint.setStrokeWidth(Math.max(1F, 1.2F * near));
            paint.setColor((alpha << 24) | (color & 0x00FFFFFF));
            c.drawLine(projected[a * 3], projected[a * 3 + 1],
                    projected[b * 3], projected[b * 3 + 1], paint);
        }

        // vertices
        paint.setColor(0xCCFFFFFF);
        for (int i = 0; i < 16; i++) {
            float depth = projected[i * 3 + 2];
            float r = Math.max(1F, 2.4F + depth * 0.6F);
            c.drawCircle(projected[i * 3], projected[i * 3 + 1], r, paint);
        }
    }
}
