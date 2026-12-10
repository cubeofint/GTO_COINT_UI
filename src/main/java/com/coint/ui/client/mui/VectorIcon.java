package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.View;

/**
 * Vector line icons drawn with Canvas primitives (no textures, no unicode glyphs).
 * The artwork is authored in a 24x24 box and scaled to the view.
 */
public final class VectorIcon extends View {
    public static final int USER = 0;
    public static final int CROWN = 1;
    public static final int CHECK = 2;
    public static final int HEX = 3;
    public static final int SWAP = 4;
    public static final int WALLET = 5;
    public static final int STAR = 6;
    public static final int LIST = 7;
    public static final int DIAMOND = 8;
    public static final int GEAR = 9;
    public static final int CUBE = 10;
    public static final int CALENDAR = 11;
    public static final int SWORD = 12;
    public static final int TROPHY = 13;
    public static final int CLOCK = 14;
    public static final int CLOSE = 15;
    public static final int SPARK = 16;
    public static final int LOCK = 17;
    public static final int SKULL = 18;
    public static final int BELL = 19;
    public static final int CHART = 20;
    public static final int RADIO = 21;
    public static final int PLAY = 22;
    public static final int EXIT = 23;

    private final int kind;
    private int color;
    private float thickness = 1.9F;
    private final Paint paint = new Paint();

    public VectorIcon(Context context, int kind, int color, float designSizePx) {
        super(context);
        this.kind = kind;
        this.color = color;
        this.paint.setAntiAlias(true);
        this.paint.setColor(color);
        this.paint.setStyle(Paint.Style.STROKE);
        this.paint.setStrokeCap(Paint.Cap.ROUND);
        this.paint.setStrokeJoin(Paint.Join.ROUND);
        this.thickness = Math.max(1.4F, 1.9F * designSizePx / 24F);
    }

    public void setIconColor(int color) {
        this.color = color;
        this.paint.setColor(color);
        invalidate();
    }

    public void setThickness(float thickness) {
        this.thickness = thickness;
        this.paint.setStrokeWidth(thickness);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0F || h <= 0F) return;
        float size = Math.min(w, h);
        float k = size / 24F;

        canvas.save();
        canvas.translate((w - size) / 2F, (h - size) / 2F);
        canvas.scale(k, k);

        paint.setStrokeWidth(Math.max(1F, thickness / k));
        paint.setColor(color);
        paint.setAntiAlias(true);
        paint.setStrokeCap(Paint.Cap.ROUND);

        switch (kind) {
            case USER -> drawUser(canvas);
            case CROWN -> drawCrown(canvas);
            case CHECK -> {
                canvas.drawLine(5F, 12.5F, 10F, 17.5F, paint);
                canvas.drawLine(10F, 17.5F, 19F, 7F, paint);
            }
            case HEX -> polygon(canvas, 12F, 12F, 8.6F, 6, -90F);
            case SWAP -> {
                canvas.drawLine(4F, 9F, 18.5F, 9F, paint);
                canvas.drawLine(15F, 5.5F, 18.5F, 9F, paint);
                canvas.drawLine(15F, 12.5F, 18.5F, 9F, paint);
                canvas.drawLine(20F, 15F, 5.5F, 15F, paint);
                canvas.drawLine(9F, 11.5F, 5.5F, 15F, paint);
                canvas.drawLine(9F, 18.5F, 5.5F, 15F, paint);
            }
            case WALLET -> {
                roundRect(canvas, 3.5F, 6.5F, 20.5F, 18.5F, 3.2F);
                canvas.drawLine(3.5F, 10.5F, 20.5F, 10.5F, paint);
                canvas.drawCircle(16.2F, 14.5F, 1.4F, fill());
            }
            case STAR -> star(canvas, 12F, 12F, 9F, 4.2F);
            case LIST -> {
                for (int i = 0; i < 3; i++) {
                    float y = 7.5F + i * 4.5F;
                    canvas.drawCircle(5F, y, 1.1F, fill());
                    canvas.drawLine(8.5F, y, 19.5F, y, paint);
                }
            }
            case DIAMOND -> polygon(canvas, 12F, 12F, 8.6F, 4, -90F);
            case GEAR -> {
                canvas.drawCircle(12F, 12F, 4.2F, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45D);
                    float x0 = (float) (12D + Math.cos(a) * 6.6D);
                    float y0 = (float) (12D + Math.sin(a) * 6.6D);
                    float x1 = (float) (12D + Math.cos(a) * 9.2D);
                    float y1 = (float) (12D + Math.sin(a) * 9.2D);
                    canvas.drawLine(x0, y0, x1, y1, paint);
                }
            }
            case CUBE -> {
                polygon(canvas, 12F, 12F, 8.8F, 6, -90F);
                canvas.drawLine(12F, 12F, 12F, 3.4F, paint);
                canvas.drawLine(12F, 12F, 4.4F, 16.4F, paint);
                canvas.drawLine(12F, 12F, 19.6F, 16.4F, paint);
            }
            case CALENDAR -> {
                roundRect(canvas, 4F, 6F, 20F, 20F, 2.6F);
                canvas.drawLine(4F, 10.5F, 20F, 10.5F, paint);
                canvas.drawLine(8.5F, 3.5F, 8.5F, 8F, paint);
                canvas.drawLine(15.5F, 3.5F, 15.5F, 8F, paint);
            }
            case SWORD -> {
                canvas.drawLine(6F, 18F, 17.5F, 6.5F, paint);
                canvas.drawLine(14.5F, 4.5F, 19.5F, 9.5F, paint);
                canvas.drawLine(4F, 15.5F, 8.5F, 20F, paint);
                canvas.drawCircle(4.6F, 19.4F, 1.3F, paint);
            }
            case TROPHY -> {
                canvas.drawArc(12F, 8.5F, 5.2F, 0F, 180F, paint);
                canvas.drawLine(6.8F, 8.5F, 6.8F, 7.5F, paint);
                canvas.drawLine(17.2F, 8.5F, 17.2F, 7.5F, paint);
                canvas.drawLine(12F, 13.7F, 12F, 17.5F, paint);
                canvas.drawLine(8.5F, 19.5F, 15.5F, 19.5F, paint);
                canvas.drawLine(9.5F, 17.2F, 14.5F, 17.2F, paint);
            }
            case CLOCK -> {
                canvas.drawCircle(12F, 12F, 8.4F, paint);
                canvas.drawLine(12F, 7.2F, 12F, 12F, paint);
                canvas.drawLine(12F, 12F, 15.6F, 14F, paint);
            }
            case CLOSE -> {
                canvas.drawLine(6.5F, 6.5F, 17.5F, 17.5F, paint);
                canvas.drawLine(17.5F, 6.5F, 6.5F, 17.5F, paint);
            }
            case LOCK -> {
                canvas.drawArc(12F, 10.5F, 4.2F, 180F, 180F, paint);
                roundRect(canvas, 6.5F, 10.5F, 17.5F, 20.5F, 2.4F);
            }
            case SPARK -> {
                canvas.drawLine(12F, 3.5F, 12F, 20.5F, paint);
                canvas.drawLine(3.5F, 12F, 20.5F, 12F, paint);
                canvas.drawLine(6.5F, 6.5F, 17.5F, 17.5F, paint);
                canvas.drawLine(17.5F, 6.5F, 6.5F, 17.5F, paint);
            }
            case SKULL -> {
                canvas.drawCircle(12F, 10.2F, 6.6F, paint);
                canvas.drawLine(8.2F, 16.2F, 15.8F, 16.2F, paint);
                canvas.drawLine(9.2F, 16.2F, 10.2F, 19.8F, paint);
                canvas.drawLine(14.8F, 16.2F, 13.8F, 19.8F, paint);
                canvas.drawCircle(9.5F, 9.8F, 1.6F, fill());
                canvas.drawCircle(14.5F, 9.8F, 1.6F, fill());
            }
            case BELL -> {
                canvas.drawLine(12F, 4.2F, 12F, 6.2F, paint);
                canvas.drawArc(12F, 14F, 7F, 180F, 180F, paint);
                canvas.drawLine(4.6F, 15.8F, 19.4F, 15.8F, paint);
                canvas.drawCircle(12F, 19.2F, 1.5F, fill());
            }
            case CHART -> {
                canvas.drawLine(3.8F, 20.5F, 20.2F, 20.5F, paint);
                canvas.drawLine(6F, 18.5F, 6F, 13F, paint);
                canvas.drawLine(12F, 18.5F, 12F, 7.5F, paint);
                canvas.drawLine(18F, 18.5F, 18F, 11F, paint);
            }
            case RADIO -> {
                canvas.drawCircle(12F, 12F, 8.2F, paint);
                canvas.drawCircle(12F, 12F, 4F, fill());
            }
            case PLAY -> {
                // Filled rows, not 1 px lines: thin lines looked like a striped/broken glyph.
                Paint solid = fill();
                for (int y = 5; y < 19; y++) {
                    float t = (y - 5) / 14F;
                    canvas.drawRect(8F, y, 8F + 11F * t, y + 1.05F, solid);
                }
            }
            case EXIT -> {
                canvas.drawRoundRect(4F, 4F, 14F, 20F, 2.2F, paint);
                canvas.drawLine(10F, 12F, 21F, 12F, paint);
                canvas.drawLine(18F, 9F, 21F, 12F, paint);
                canvas.drawLine(21F, 12F, 18F, 15F, paint);
            }
            default -> {
            }
        }
        canvas.restore();
    }

    private Paint fill() {
        Paint p = new Paint();
        p.setAntiAlias(true);
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        return p;
    }

    private void roundRect(Canvas c, float l, float t, float r, float b, float radius) {
        c.drawRoundRect(l, t, r, b, radius, paint);
    }

    private void polygon(Canvas c, float cx, float cy, float radius, int sides, float rotationDeg) {
        float[] xs = new float[sides];
        float[] ys = new float[sides];
        for (int i = 0; i < sides; i++) {
            double a = Math.toRadians(rotationDeg + i * (360D / sides));
            xs[i] = (float) (cx + Math.cos(a) * radius);
            ys[i] = (float) (cy + Math.sin(a) * radius);
        }
        for (int i = 0; i < sides; i++) {
            int j = (i + 1) % sides;
            c.drawLine(xs[i], ys[i], xs[j], ys[j], paint);
        }
    }

    private void star(Canvas c, float cx, float cy, float outer, float inner) {
        float[] xs = new float[10];
        float[] ys = new float[10];
        for (int i = 0; i < 10; i++) {
            double a = Math.toRadians(-90D + i * 36D);
            float r = (i % 2 == 0) ? outer : inner;
            xs[i] = (float) (cx + Math.cos(a) * r);
            ys[i] = (float) (cy + Math.sin(a) * r);
        }
        for (int i = 0; i < 10; i++) {
            int j = (i + 1) % 10;
            c.drawLine(xs[i], ys[i], xs[j], ys[j], paint);
        }
    }

    private void drawUser(Canvas c) {
        c.drawCircle(12F, 8F, 3.6F, paint);
        c.drawArc(12F, 20.5F, 7.4F, 180F, 180F, paint);
    }

    private void drawCrown(Canvas c) {
        c.drawLine(4.5F, 18.5F, 4.5F, 8.5F, paint);
        c.drawLine(4.5F, 8.5F, 8.5F, 12.5F, paint);
        c.drawLine(8.5F, 12.5F, 12F, 6F, paint);
        c.drawLine(12F, 6F, 15.5F, 12.5F, paint);
        c.drawLine(15.5F, 12.5F, 19.5F, 8.5F, paint);
        c.drawLine(19.5F, 8.5F, 19.5F, 18.5F, paint);
        c.drawLine(4.5F, 18.5F, 19.5F, 18.5F, paint);
    }
}
