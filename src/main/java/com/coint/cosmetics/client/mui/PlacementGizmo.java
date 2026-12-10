package com.coint.cosmetics.client.mui;

import com.coint.cosmetics.client.ClientOffsetOverrides;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.graphics.Paint;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;

/**
 * Draggable XYZ gizmo for the placement tuner inside the ModernUI preview.
 * <p>
 * X is red (right), Y green (up), Z blue (diagonal). Dragging writes straight into
 * {@link ClientOffsetOverrides}, so the phantom model moves live; the values can then be
 * published with {@code /cointcosmetics debug confirm}.
 */
public final class PlacementGizmo extends View {
    private static final float SENSITIVITY = 0.007F;

    private final Paint paint = new Paint();

    private String itemId;
    private int dragging = -1;      // 0 = X, 1 = Y, 2 = Z
    private int hovered = -1;
    private float startValue;
    private float startX;
    private float startY;

    public PlacementGizmo(Context context) {
        super(context);
        paint.setAntiAlias(true);
        setClickable(true);
    }

    public void setItem(String id) {
        this.itemId = id;
        invalidate();
    }

    public boolean hasItem() {
        return itemId != null;
    }

    /* ------------------------------------------------------------ geometry */

    private float originX() {
        return getWidth() * 0.28F;
    }

    private float originY() {
        return getHeight() * 0.62F;
    }

    private float length() {
        return Math.min(getWidth(), getHeight()) * 0.42F;
    }

    private float[] end(int axis) {
        float ox = originX();
        float oy = originY();
        float len = length();
        return switch (axis) {
            case 0 -> new float[]{ox + len, oy};
            case 1 -> new float[]{ox, oy - len};
            default -> new float[]{ox + len * 0.72F, oy + len * 0.72F};
        };
    }

    /* --------------------------------------------------------------- input */

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();
        if (action == MotionEvent.ACTION_DOWN) {
            this.dragging = axisAt(x, y);
            if (this.dragging < 0) {
                return false;
            }
            this.startX = x;
            this.startY = y;
            if (itemId != null) {
                TuneHistory.push(itemId, ClientOffsetOverrides.current(itemId));
            }
            this.startValue = current(this.dragging);
            invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE && this.dragging >= 0) {
            float dx = x - this.startX;
            float dy = y - this.startY;
            float delta = switch (this.dragging) {
                // +offsetY moves the model DOWN (the anchor sits at the neck and the geo is
                // authored feet-up), so dragging the green arrow up must decrease Y.
                case 0 -> dx * SENSITIVITY;
                case 1 -> dy * SENSITIVITY;
                default -> (dx + dy) * 0.7071F * SENSITIVITY;
            };
            apply(this.dragging, this.startValue + delta);
            invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (this.dragging >= 0) {
                this.dragging = -1;
                printCurrent();
                invalidate();
                return true;
            }
        }
        if (action == MotionEvent.ACTION_HOVER_MOVE) {
            int axis = axisAt(x, y);
            if (axis != this.hovered) {
                this.hovered = axis;
                invalidate();
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_HOVER_MOVE) {
            int axis = axisAt(event.getX(), event.getY());
            if (axis != this.hovered) {
                this.hovered = axis;
                invalidate();
            }
            return true;
        }
        return super.onHoverEvent(event);
    }

    private int axisAt(float x, float y) {
        float ox = originX();
        float oy = originY();
        for (int axis = 0; axis < 3; axis++) {
            float[] end = end(axis);
            if (distanceToSegment(x, y, ox, oy, end[0], end[1]) <= 10F) {
                return axis;
            }
        }
        return -1;
    }

    private static double distanceToSegment(float px, float py,
                                            float x1, float y1, float x2, float y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double len2 = dx * dx + dy * dy;
        double t = len2 == 0D ? 0D
                : Math.max(0D, Math.min(1D, ((px - x1) * dx + (py - y1) * dy) / len2));
        double cx = x1 + t * dx;
        double cy = y1 + t * dy;
        return Math.hypot(px - cx, py - cy);
    }

    /* ------------------------------------------------------------ overrides */

    private float current(int axis) {
        if (itemId == null) {
            return 0F;
        }
        var p = ClientOffsetOverrides.current(itemId);
        return switch (axis) {
            case 0 -> p.offsetX();
            case 1 -> p.offsetY();
            default -> p.offsetZ();
        };
    }

    private void apply(int axis, float value) {
        if (itemId == null) {
            return;
        }
        var p = ClientOffsetOverrides.current(itemId);
        float x = p.offsetX();
        float y = p.offsetY();
        float z = p.offsetZ();
        switch (axis) {
            case 0 -> x = value;
            case 1 -> y = value;
            default -> z = value;
        }
        ClientOffsetOverrides.setOffsets(itemId, x, y, z);
    }

    private void printCurrent() {
        if (itemId == null) {
            return;
        }
        var p = ClientOffsetOverrides.current(itemId);
        String message = String.format(java.util.Locale.ROOT,
                "[XYZ] %s  x=%.3f  y=%.3f  z=%.3f  scale=%.2f",
                itemId, p.offsetX(), p.offsetY(), p.offsetZ(), p.scale());
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        minecraft.execute(() -> {
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal(message), false);
            }
        });
    }

    /* --------------------------------------------------------------- draw */

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float ox = originX();
        float oy = originY();

        paint.setStyle(Paint.STROKE);
        paint.setStrokeWidth(2F);

        drawAxis(canvas, 0, 0xFFFF5A5A);
        drawAxis(canvas, 1, 0xFF5AF07A);
        drawAxis(canvas, 2, 0xFF5A9BFF);

        paint.setStyle(Paint.FILL);
        paint.setColor(0xCCFFFFFF);
        canvas.drawCircle(ox, oy, 3F, paint);
    }

    private void drawAxis(Canvas canvas, int axis, int color) {
        float ox = originX();
        float oy = originY();
        float[] end = end(axis);
        boolean active = axis == this.dragging || axis == this.hovered;
        paint.setColor(active ? 0xFFFFFFFF : color);
        paint.setStyle(Paint.STROKE);
        paint.setStrokeWidth(active ? 3F : 2F);
        canvas.drawLine(ox, oy, end[0], end[1], paint);
        paint.setStyle(Paint.FILL);
        canvas.drawCircle(end[0], end[1], active ? 5F : 4F, paint);
    }
}
