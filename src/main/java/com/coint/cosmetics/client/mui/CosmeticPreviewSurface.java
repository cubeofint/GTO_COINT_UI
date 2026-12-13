package com.coint.cosmetics.client.mui;

import com.coint.cosmetics.client.renderer.CosmeticLayer;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import icyllis.modernui.view.MotionEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Live player preview inside the ModernUI tree: mouse move rotates the model, the wheel zooms,
 * the front/back buttons flip it. The selected cosmetic is drawn as a phantom.
 */
public final class CosmeticPreviewSurface extends MinecraftSurfaceView {
    private int surfaceW = 1;
    private int surfaceH = 1;

    private float yaw = -20F;
    private float pitch;
    private float zoom = 0.75F;
    private boolean back;

    public CosmeticPreviewSurface(Context context) {
        super(context);
        setRenderer(new Renderer() {
            @Override
            public void onSurfaceChanged(int width, int height) {
                surfaceW = Math.max(1, width);
                surfaceH = Math.max(1, height);
            }

            @Override
            public void onDraw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                               double guiScale, float alpha) {
                renderPlayer(graphics, guiScale, alpha);
            }
        });
    }

    public void setBack(boolean value) {
        this.back = value;
        invalidate();
    }

    @Override
    public boolean onHoverEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_HOVER_MOVE) {
            turn(event.getX(), event.getY());
            return true;
        }
        return super.onHoverEvent(event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            turn(event.getX(), event.getY());
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
            float delta = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            this.zoom = Math.max(0.65F, Math.min(0.95F, this.zoom + delta * 0.08F));
            invalidate();
            return true;
        }
        return super.onGenericMotionEvent(event);
    }

    private void turn(float x, float y) {
        float w = Math.max(1, getWidth());
        float h = Math.max(1, getHeight());
        float nx = x / w - 0.5F;
        float ny = y / h - 0.5F;
        this.yaw = Math.max(-20F, Math.min(20F, nx * 40F));
        this.pitch = Math.max(-18F, Math.min(18F, ny * 36F));
        invalidate();
    }

    private static final java.lang.reflect.Field F_LEFT = field("mWindowSpaceLeft");
    private static final java.lang.reflect.Field F_TOP = field("mWindowSpaceTop");
    private static final java.lang.reflect.Field F_WIDTH = field("mSurfaceWidth");
    private static final java.lang.reflect.Field F_HEIGHT = field("mSurfaceHeight");

    private static java.lang.reflect.Field field(String name) {
        try {
            var f = MinecraftSurfaceView.class.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    private int readInt(java.lang.reflect.Field field, int fallback) {
        if (field == null) return fallback;
        try {
            return field.getInt(this);
        } catch (Throwable t) {
            return fallback;
        }
    }

    private void renderPlayer(GuiGraphics g, double guiScale, float alpha) {
        LivingEntity player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        float gs = guiScale <= 0D ? 1F : (float) guiScale;
        float w = surfaceW / gs;
        float h = surfaceH / gs;
        int cx = Math.round(w * 0.5F);
        int feet = Math.round(h * 0.95F);
        float base = Math.min(w / 2.1F, h / 2.0F);
        int model = Math.max(16, Math.round(base * zoom));

        // Clip to the surface rect: wings and other wide cosmetics must not spill over
        // the surrounding GUI (they are drawn on top of the frame otherwise).
        int[] location = new int[2];
        getLocationInWindow(location);
        int winLeft = readInt(F_LEFT, location[0]);
        int winTop = readInt(F_TOP, location[1]);
        int winW = readInt(F_WIDTH, surfaceW);
        int winH = readInt(F_HEIGHT, surfaceH);
        int sx1 = (int) Math.floor(winLeft / gs);
        int sy1 = (int) Math.floor(winTop / gs);
        int sx2 = (int) Math.ceil((winLeft + winW) / gs);
        int sy2 = (int) Math.ceil((winTop + winH) / gs);
        g.enableScissor(sx1, sy1, sx2, sy2);

        ItemStack preview = CosmeticFragment.previewStack;
        CosmeticLayer.PREVIEW_ITEM = preview == null || preview.isEmpty() ? null : preview;
        com.coint.cosmetics.api.CosmeticPreviewState.PREVIEWING = true;
        try {
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(
                    1F, 1F, 1F, Math.max(0F, Math.min(1F, alpha)));
            if (back) {
                renderBack(g, player, cx, feet, model);
            } else {
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx, feet, model,
                        yaw, pitch, player);
            }
        } catch (Throwable ignored) {
            // preview is optional
        } finally {
            CosmeticLayer.PREVIEW_ITEM = null;
            com.coint.cosmetics.api.CosmeticPreviewState.PREVIEWING = false;
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            g.disableScissor();
        }
    }

    /** True back view: the vanilla follows-mouse renderer never turns the body 180 degrees. */
    private void renderBack(GuiGraphics g, LivingEntity player, int cx, int feet, int model) {
        if (!(player instanceof net.minecraft.client.player.AbstractClientPlayer client)) {
            return;
        }
        float spin = Math.max(-18F, Math.min(18F, -yaw));
        float tilt = Math.max(-12F, Math.min(12F, pitch));
        float oldBody = client.yBodyRot;
        float oldBodyO = client.yBodyRotO;
        float oldYaw = client.getYRot();
        float oldHead = client.yHeadRot;
        float oldHeadO = client.yHeadRotO;
        float oldPitch = client.getXRot();
        try {
            client.yBodyRot = spin;
            client.yBodyRotO = spin;
            client.setYRot(spin);
            client.yHeadRot = spin;
            client.yHeadRotO = spin;
            client.setXRot(tilt);
            float tiltRad = tilt * 0.017453292F;
            org.joml.Quaternionf upright = new org.joml.Quaternionf()
                    .rotateZ((float) Math.PI)
                    .rotateX(tiltRad);
            org.joml.Quaternionf noTilt = new org.joml.Quaternionf().rotateX(tiltRad);
            InventoryScreen.renderEntityInInventory(g, cx, feet, model, upright, noTilt, client);
        } finally {
            client.yBodyRot = oldBody;
            client.yBodyRotO = oldBodyO;
            client.setYRot(oldYaw);
            client.yHeadRot = oldHead;
            client.yHeadRotO = oldHeadO;
            client.setXRot(oldPitch);
        }
    }
}
