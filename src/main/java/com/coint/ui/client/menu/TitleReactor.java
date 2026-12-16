package com.coint.ui.client.menu;

import com.coint.ui.client.ClientPrefs;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** A small, world-independent 3D assembly. No level, resource pack or GT client is needed. */
final class TitleReactor extends MinecraftSurfaceView {
    private static final float TAU = (float) (Math.PI * 2);
    private static final int CIRCLE = 40;
    private static final float[] COS = new float[CIRCLE + 1], SIN = new float[CIRCLE + 1];
    static {
        for (int i = 0; i <= CIRCLE; i++) {
            COS[i] = (float) Math.cos(i * TAU / CIRCLE);
            SIN[i] = (float) Math.sin(i * TAU / CIRCLE);
        }
    }
    private static final long ORIGIN = System.nanoTime();
    private final AuroraHull hull = new AuroraHull();
    private final ReactorWireframe wireframe = new ReactorWireframe();
    private final Matrix4f view = new Matrix4f().rotationX(.225F).rotateY(-.315F);
    private final Matrix4f drawing = new Matrix4f();
    private final Vector3f lens = new Vector3f();
    private final Matrix4f screen = new Matrix4f(), world = new Matrix4f();
    private TextureTarget target;
    private volatile HubPing.Reactor progress;
    private int width, height;

    TitleReactor(Context context) {
        super(context);
        setRenderer(new Renderer() {
            @Override public void onSurfaceChanged(int w, int h) {
                width = w;
                height = h;
            }

            @Override public void onDraw(GuiGraphics g, int x, int y, float tick, double guiScale, float alpha) {
                if (width > 0 && height > 0 && alpha > 0 && guiScale > 0) draw(g, (float) guiScale, alpha);
            }
        });
    }

    void setProgress(HubPing.Reactor value) {
        progress = value;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        Minecraft.getInstance().execute(() -> {
            release();
            hull.close();
            wireframe.close();
        });
    }

    private void release() {
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
    }

    // Render just the reactor at twice the viewport resolution. Linear minification
    // averages four samples per pixel without softening the rest of the menu.
    private void draw(GuiGraphics g, float guiScale, float alpha) {
        Minecraft client = Minecraft.getInstance();
        int scale = Math.max(width, height) <= Math.min(1200, RenderSystem.maxSupportedTextureSize() / 2) ? 2 : 1;
        int w = width * scale, h = height * scale;
        g.flush();
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        var sorting = RenderSystem.getVertexSorting();
        var stack = RenderSystem.getModelViewStack();
        stack.pushPose();
        try {
            if (scissor) GlStateManager._disableScissorTest();
            if (target == null || target.width != w || target.height != h) {
                release();
                target = new TextureTarget(w, h, true, Minecraft.ON_OSX);
                target.setClearColor(0, 0, 0, 0);
                target.setFilterMode(GL11.GL_LINEAR);
            }
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, w, h, 0, -256, 256),
                    VertexSorting.ORTHOGRAPHIC_Z);
            stack.setIdentity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder vertices = Tesselator.getInstance().getBuilder();
            renderModel(vertices, w, h);
        } finally {
            stack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
            client.getMainRenderTarget().bindWrite(true);
            if (scissor) GlStateManager._enableScissorTest();
            RenderSystem.defaultBlendFunc();
        }
        try {
            // The offscreen pass already multiplied RGB by alpha.
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            RenderSystem.disableDepthTest();
            RenderSystem.setShaderColor(alpha, alpha, alpha, alpha);
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, target.getColorTextureId());
            BufferBuilder quad = Tesselator.getInstance().getBuilder();
            quad.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            Matrix4f m = g.pose().last().pose();
            float x = width / guiScale, y = height / guiScale;
            quad.vertex(m, 0, 0, 0).uv(0, 1).endVertex();
            quad.vertex(m, 0, y, 0).uv(0, 0).endVertex();
            quad.vertex(m, x, y, 0).uv(1, 0).endVertex();
            quad.vertex(m, x, 0, 0).uv(1, 1).endVertex();
            BufferUploader.drawWithShader(quad.end());
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }

    private void renderModel(BufferBuilder out, int w, int h) {
        HubPing.Reactor snapshot = progress;
        boolean paused = snapshot != null && snapshot.state().equals("paused");
        boolean active = snapshot != null && snapshot.state().equals("live");
        var build = snapshot == null ? null : snapshot.build();
        var model = build == null ? ReactorBlueprint.AURORA : build.model();
        float progress = snapshot == null ? 1F : snapshot.basisPoints() / 10000F;
        double t = !paused && ClientPrefs.motionFx() ? (System.nanoTime() - ORIGIN) * 1.0e-9 : 0;
        float size = Math.min(w / 75F, h / 67F) * 60F / model.height;
        screen.identity().translate(w / 2F, h / 2F, 0).scale(size, -size, 1).translate(0, 1.65F, 0);
        world.set(screen).mul(view);
        boolean drafting = build != null && snapshot.basisPoints() < 10000;
        if (drafting) {
            // Orthographic projection keeps the plan aligned at every depth. Leave the entire
            // solid hull in front, even when the far side is built before the near side.
            drawing.set(world).translateLocal(0, 0, -112);
            float brightness = paused ? .64F : .93F + .05F * (float) Math.sin(t * .85);
            RenderSystem.setShaderColor(1, 1, 1, brightness);
            try {
                drawMesh(wireframe.mesh(model), drawing);
            } finally {
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
        } else {
            wireframe.close();
        }
        var mesh = hull.mesh(build, progress, paused);
        if (mesh != null) drawMesh(mesh, world);

        // Test the effects against the hull, but never let a transparent halo mask the next one.
        RenderSystem.depthMask(false);
        try {
            out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            glow(out, -10, 0, -42, 26, drafting ? 0x383482D5 : 0x492AB6BA);
            glow(out, 12, 4, -42, 26, drafting ? 0x304490D6 : 0x58DE6A29);
            if (build == null || active) {
                plasma(out, t, progress, paused, active);
            } else {
                survey(out, t, model);
            }
            BufferUploader.drawWithShader(out.end());
        } finally {
            RenderSystem.depthMask(true);
        }
    }

    private static void drawMesh(VertexBuffer mesh, Matrix4f transform) {
        mesh.bind();
        try {
            mesh.drawWithShader(transform, RenderSystem.getProjectionMatrix(), GameRenderer.getPositionColorShader());
        } finally {
            VertexBuffer.unbind();
        }
    }

    // Survey marks sit outside the footprint and never stand in for unplaced blocks.
    private void survey(VertexConsumer out, double t, ReactorBlueprint model) {
        float y = -model.coreY - .55F;
        float radius = model.radius + 1.4F;
        for (int i = 0; i < 96; i++) {
            double a = i * TAU / 96, b = a + TAU / 96 * .82;
            int tint = Math.cos(a) < 0 ? 0x62E9FF : 0xFFBD6A;
            float r = radius + (i % 8 == 0 ? .9F : .24F);
            int color = alpha(tint, (int) (120 + 60 * Math.cos(a * 2 - t)));
            float x0 = (float) Math.cos(a), z0 = (float) Math.sin(a);
            float x1 = (float) Math.cos(b), z1 = (float) Math.sin(b);
            vertex(out, world, x0 * radius, y, z0 * radius, color);
            vertex(out, world, x1 * radius, y, z1 * radius, color);
            vertex(out, world, x1 * r, y, z1 * r, color);
            vertex(out, world, x0 * r, y, z0 * r, color);
        }
    }

    private void plasma(VertexConsumer out, double t, float paid, boolean paused, boolean active) {
        float pulse = (float) Math.sin(t * (active ? 1.5 : .94));
        float r = 1.9F + 1.24F * paid + .09F * pulse;
        int left = paused ? 0xFF8AABB4 : 0xFF37F2F9;
        int right = paused ? 0xFFC1A68C : 0xFFFFAD42;
        int white = paused ? 0xFFCACBCA : 0xFFFFFFEB;
        float power = paused ? .35F : .64F + .29F * paid + .06F * pulse;
        for (int sign = -1; sign <= 1; sign += 2) {
            int color = sign < 0 ? left : right;
            // Each solenoid ends at x=±12. The two vertical lenses are at y=-12 and y=13.
            ray(out, sign * 12, 0, color, power);
            ray(out, 0, sign < 0 ? -12 : 13, white, power * .72F);
            glow(out, sign * 2.2F, 0, 0, 8.6F, alpha(color, (int) (125 * power)));
        }
        // The rear part of each field line is drawn before the opaque heart.
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 3; i++) {
                int tint = i == 0 ? left : i == 1 ? right : white;
                orbit(out, t, i, pass, tint, power, active);
            }
            if (pass == 0) {
                glow(out, 0, 0, 0, r * 2.2F, alpha(white, (int) (142 * power)));
                glow(out, -r * .33F, 0, 0, r * 1.44F, left);
                glow(out, r * .33F, 0, 0, r * 1.44F, right);
                glow(out, 0, 0, 0, r * 1.08F, white, r * .65F);
            }
        }
    }

    private void ray(VertexConsumer out, float dx, float dy, int color, float power) {
        float ux = -Math.signum(dy), uy = Math.signum(dx);
        for (int side = -1; side <= 1; side += 2) {
            int center = alpha(color, (int) (235 * power));
            int edge = alpha(color, 0);
            float w = side * 1.22F * power;
            float x = side < 0 ? dx : 0, y = side < 0 ? dy : 0;
            vertex(out, world, x, y, 0, center);
            vertex(out, world, dx - x, dy - y, 0, center);
            vertex(out, world, dx - x + ux * w, dy - y + uy * w, 0, edge);
            vertex(out, world, x + ux * w, y + uy * w, 0, edge);
        }
        line(out, world, 0, 0, 0, dx, dy, 0, .28F, alpha(0xFFFFFFF4, (int) (255 * power)));
        // Let the beam illuminate the lens at the actual contact point in model space.
        view.transformPosition(dx * .96F, dy * .96F, 0, lens);
        glow(out, lens.x, lens.y, lens.z + .5F, 3.9F, alpha(color, (int) (205 * power)));
    }

    // Three inclined ellipses with smoothly moving charges and a slowly precessing axis.
    private void orbit(VertexConsumer out, double t, int i, int pass, int color, float power, boolean active) {
        float tilt = .36F + i * TAU / 6 + .13F * (float) Math.sin(t * .37 + i);
        float cs = (float) Math.cos(tilt), sn = (float) Math.sin(tilt);
        float radius = 6.3F + i * .7F;
        float minor = 2.4F + .3F * i;
        double phase = t * (active ? .83 : .51) * (1 + .14 * i) + i * TAU / 3;
        float px = 0, py = 0, pz = 0;
        for (int j = 0; j <= 56; j++) {
            double a = (j / 56.0 + 1 - pass) * TAU * .5;
            float u = (float) Math.cos(a), v = (float) Math.sin(a);
            float x = radius * u * cs - minor * v * sn;
            float y = radius * u * sn + minor * v * cs;
            float z = radius * v;
            if (j > 0) {
                int opacity = (int) (power * (pass == 0 ? 105 : 194));
                line(out, screen, px, py, pz, x, y, z, .52F, alpha(color, opacity / 4));
                line(out, screen, px, py, pz, x, y, z, .17F, alpha(color, opacity));
            }
            px = x;
            py = y;
            pz = z;
        }
        float u = (float) Math.cos(phase), v = (float) Math.sin(phase);
        if ((v >= 0) == (pass == 1)) {
            float x = radius * u * cs - minor * v * sn;
            float y = radius * u * sn + minor * v * cs;
            glow(out, x, y, radius * v, 1.8F, alpha(color, (int) (210 * power)));
            glow(out, x, y, radius * v, .53F, 0xFFFFFFED, .24F);
        }
    }

    private static void line(VertexConsumer out, Matrix4f mat, float ax, float ay, float az,
                             float bx, float by, float bz, float width, int color) {
        float dx = bx - ax, dy = by - ay;
        float k = width * .5F / Math.max(.01F, (float) Math.sqrt(dx * dx + dy * dy));
        float x = -dy * k, y = dx * k;
        vertex(out, mat, ax - x, ay - y, az, color);
        vertex(out, mat, bx - x, by - y, bz, color);
        vertex(out, mat, bx + x, by + y, bz, color);
        vertex(out, mat, ax + x, ay + y, az, color);
    }

    private void glow(VertexConsumer out, float x, float y, float z, float radius, int color) {
        glow(out, x, y, z, radius, color, 0);
    }

    private void glow(VertexConsumer out, float x, float y, float z, float radius, int color, float solid) {
        for (int i = 0; i < CIRCLE; i++) {
            float ca = COS[i], sa = SIN[i], cb = COS[i + 1], sb = SIN[i + 1];
            if (solid > 0) {
                vertex(out, screen, x, y, z, color);
                vertex(out, screen, x + solid * ca, y + solid * sa, z, color);
                vertex(out, screen, x + solid * cb, y + solid * sb, z, color);
                vertex(out, screen, x, y, z, color);
            }
            vertex(out, screen, x + solid * ca, y + solid * sa, z, color);
            vertex(out, screen, x + radius * ca, y + radius * sa, z, alpha(color, 0));
            vertex(out, screen, x + radius * cb, y + radius * sb, z, alpha(color, 0));
            vertex(out, screen, x + solid * cb, y + solid * sb, z, color);
        }
    }

    private static int alpha(int c, int opacity) {
        return (c & 0xFFFFFF) | (opacity << 24);
    }

    private static void vertex(VertexConsumer out, Matrix4f mat, float x, float y, float z, int c) {
        out.vertex(mat, x, y, z).color(c).endVertex();
    }
}
