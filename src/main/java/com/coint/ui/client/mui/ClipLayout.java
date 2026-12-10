package com.coint.ui.client.mui;

import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.Canvas;
import icyllis.modernui.widget.AbsoluteLayout;

/**
 * AbsoluteLayout that hard-clips its children to its own bounds.
 *
 * <p>Needed for the scrollable settings column: {@code setClipChildren(true)} is not enough on
 * every ModernUI build, and translated rows were leaking below the viewport.</p>
 */
public final class ClipLayout extends AbsoluteLayout {
    public ClipLayout(Context context) {
        super(context);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        int save = canvas.save();
        canvas.clipRect(0F, 0F, getWidth(), getHeight());
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
    }
}
