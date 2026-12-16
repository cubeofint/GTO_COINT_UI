package com.coint.ui.client.menu;

import com.coint.ui.client.ClientPrefs;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** A small, world-independent 3D assembly. No level, resource pack or GT client is needed. */
final class TitleReactor extends MinecraftSurfaceView {
    private static final float TAU = (float) (Math.PI * 2);
    private static final int DARK = 0xFF102139, STEEL = 0xFF355882, RIM = 0xFF6D96BD;
    private static final int LIGHT = 0xFF9CD6FB, BLUE = 0xFF139DEA, GOLD = 0xFFFFCA54;
    private static final long ORIGIN = System.nanoTime();
    private static final Mesh MODEL = new Mesh();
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
        Minecraft.getInstance().execute(this::release);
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
            vertices.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            renderModel(vertices, w, h);
            BufferUploader.drawWithShader(vertices.end());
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

    private void renderModel(VertexConsumer out, int w, int h) {
        HubPing.Reactor snapshot = progress;
        boolean paused = snapshot != null && snapshot.state().equals("paused");
        boolean active = snapshot != null && snapshot.state().equals("live");
        float paid = snapshot == null ? 1F : snapshot.paid() / 10000F;
        double t = !paused && ClientPrefs.motionFx() ? (System.nanoTime() - ORIGIN) * 1.0e-9 : 0;
        float pulse = (float) (0.5 + 0.5 * Math.sin(t * (active ? 1.32 : 0.86)));
        float size = Math.min(w / 352F, h / 288F);
        screen.identity().translate(w / 2F, h / 2F, 0).scale(size, -size, 1).translate(0, 10, 0);
        // Keep the bevels, panel gaps and lights on a stable pixel grid. Only light moves.
        world.set(screen).rotateX(0.365F).rotateY(TAU / 8);
        glow(out, 0, 3, -145, 158, 0x59054999);
        glow(out, 0, 4, -144, 99, 0x80118DD6);
        for (int i = -4; i <= 4; i++) {
            float p = i * 22;
            line(out, world, -102, -107, p, 102, -107, p, 0.7F, 0x442B98E9);
            line(out, world, p, -107, -102, p, -107, 102, 0.7F, 0x442B98E9);
        }
        MODEL.draw(out, world, paid, paused, active);
        beam(out, t, paid, pulse, paused, active);
        orbit(out, t, active);
    }

    // Continuous gradients avoid single-pixel streaks switching on and off as they move.
    private void beam(VertexConsumer out, double t, float paid, float pulse, boolean paused, boolean active) {
        int col = paused ? 0xFF739CBD : 0xFF12C7FF;
        int hot = paused ? 0xFFA9D3EC : 0xFFD8FFFF;
        float r = 9 + paid * 7;
        int brightness = (int) (90 + paid * 103 + 36 * pulse);
        for (int side = -1; side <= 1; side += 2) {
            float x = side * r;
            ribbon(out, 0, x, -62, 62, 0, hot, col);
            ribbon(out, x, side * 24, -60, 59, 0, alpha(col, brightness), alpha(BLUE, 68));
            ribbon(out, side * 24, side * 49, -59, 58, 0, alpha(BLUE, 75), alpha(BLUE, 0));
            ribbon(out, side * 24, side * 24.7F, -59, 57, 0, alpha(hot, 140), alpha(col, 150));
        }
        if (paused) return;
        glow(out, 0, 0, 10, 46, alpha(0xFF63FFFF, (int) ((active ? 90 : 42) + pulse * 55)));
        glow(out, 0, 35F * (float) Math.sin(t * 0.75), 12, 21, 0x87E5FFFF);
        for (int sign = -1; sign <= 1; sign += 2) {
            glow(out, 0, sign * 47, 17, 35, alpha(BLUE, brightness / 2));
        }
    }

    private void ribbon(VertexConsumer out, float a, float b, float bottom, float top, float z, int ca, int cb) {
        if (b < a) {
            ribbon(out, b, a, bottom, top, z, cb, ca);
            return;
        }
        vertex(out, screen, a, bottom, z, ca);
        vertex(out, screen, b, bottom, z, cb);
        vertex(out, screen, b, top, z, cb);
        vertex(out, screen, a, top, z, ca);
    }

    private void orbit(VertexConsumer out, double t, boolean active) {
        // Inclined orbit projected onto the title plane. Z still crosses behind the frame.
        for (int i = 0; i < 168; i++) {
            double a = i * TAU / 168, b = (i + 1) * TAU / 168;
            float x = 145 * (float) Math.cos(a), z = 124 * (float) Math.sin(a);
            float nx = 145 * (float) Math.cos(b), nz = 124 * (float) Math.sin(b);
            line(out, screen, x, 0.235F * x + 0.22F * z, z, nx, 0.235F * nx + 0.22F * nz, nz,
                    0.74F, z > 0 ? 0x857ACBFF : 0x4D4098DD);
        }
        for (int i = 0; i < 3; i++) {
            double a = t * (active ? 0.26 : 0.16) + i * TAU / 3;
            float x = 145 * (float) Math.cos(a), z = 124 * (float) Math.sin(a);
            float y = x * 0.235F + z * 0.22F;
            glow(out, x, y, z, 10, 0xA51C9BFF);
            glow(out, x, y, z + 0.1F, 2.7F, 0xE9BCF4FF);
        }
    }

    private static void line(VertexConsumer out, Matrix4f mat, float ax, float ay, float az,
                             float bx, float by, float bz, float width, int color) {
        float dx = bx - ax, dy = by - ay;
        float k = width * 0.5F / Math.max(0.01F, (float) Math.sqrt(dx * dx + dy * dy));
        float x = -dy * k, y = dx * k;
        // A floor line that runs along Z needs its width along X.
        if (dx == 0 && dy == 0) x = width;
        vertex(out, mat, ax - x, ay - y, az, color);
        vertex(out, mat, bx - x, by - y, bz, color);
        vertex(out, mat, bx + x, by + y, bz, color);
        vertex(out, mat, ax + x, ay + y, az, color);
    }

    private void glow(VertexConsumer out, float x, float y, float z, float radius, int color) {
        for (int i = 0; i < 36; i++) {
            double a = i * TAU / 36, b = (i + 1) * TAU / 36;
            vertex(out, screen, x, y, z, color);
            vertex(out, screen, x + radius * (float) Math.cos(a), y + radius * (float) Math.sin(a), z, alpha(color, 0));
            vertex(out, screen, x + radius * (float) Math.cos(b), y + radius * (float) Math.sin(b), z, alpha(color, 0));
            vertex(out, screen, x, y, z, color);
        }
    }

    private static int alpha(int c, int opacity) {
        return (c & 0xFFFFFF) | (opacity << 24);
    }

    private static void vertex(VertexConsumer out, Matrix4f mat, float x, float y, float z, int c) {
        out.vertex(mat, x, y, z).color(c).endVertex();
    }

    /** Bake the steelwork once, including bevels, panel gaps and the two rows of progress lights. */
    private static final class Mesh {
        private record Point(float x, float y, float z) {}
        private record Face(Point a, Point b, Point c, Point d, int bottom, int top, int lamp) {}

        private final List<Face> faces = new ArrayList<>();
        private float sin, cos;
        private int lamp;

        Mesh() {
            for (int i = 0; i < 4; i++) {
                rotate(i * TAU / 4);
                tower(i == 3);
                base();
                if (i == 3) continue;
                rotate(i * TAU / 4 + TAU / 8);
                box(0, 68, 65, 12, 8, 63, DARK);
                box(0, 72, 65, 10, 3, 62, STEEL);
                box(0, 74, 65, 6, 1, 62, RIM);
                box(0, 68, 62, 14, 11, 9, STEEL);
                box(0, 69, 80, 14, 11, 6, STEEL);
                box(0, -89, 69, 22, 16, 59, DARK);
                box(0, -81, 69, 16, 3, 59, STEEL);
                box(0, -5, 50, 7, 144, 8, DARK);
                box(0, -5, 54, 4, 140, 2, STEEL);
                box(0, -5, 55, 1, 139, 1, BLUE);
            }
            rotate(0);
            drum(-105, -81, 44);
            drum(-80, -66, 40);
            drum(57, 78, 48);
            ring(24, 38, 40, 78, 80, RIM, 0);
            ring(24, 24, 38, 78, 81, STEEL, 0.025F);
            drum(81, 108, 25);
            ring(16, 13, 26, 108, 112, STEEL, 0.014F);
            ring(16, 13, 20, 112, 113, RIM, 0.01F);
            ring(16, 10, 13, 109, 113, DARK, 0.01F);
            ring(16, 0, 10, 107, 108, DARK, 0);
            ring(16, 9, 10, 108, 109, BLUE, 0);
            for (int i = 0; i < 8; i++) {
                rotate(i * TAU / 8);
                box(0, 95, 25, 12, 14, 2, DARK);
                for (int k = 0; k < 3; k++) box(0, 91 + 3 * k, 26, 9, 1.4F, 1, GOLD);
            }
            for (int sign = -1; sign <= 1; sign += 2) {
                rotate(0);
                float y = sign == 1 ? 51 : -65;
                ring(20, 18, 30, y, y + 8, DARK, 0);
                ring(20, 25, 32, y + 2, y + 6, STEEL, 0.012F);
                ring(20, 18, 26, y - 0.8F, y + 1, BLUE, 0.008F);
                ring(20, 18, 26, y + 7, y + 8.7F, LIGHT, 0.008F);
            }
            inductionRing(-26, 0);
            inductionRing(26, 20);
        }

        private void tower(boolean front) {
            box(74, -91, 74, 30, 30, 30, DARK);
            box(74, -89, 74, 31, 19, 31, STEEL);
            box(74, -78, 74, 32, 4, 32, RIM);
            for (int j = 0; j < 5; j++) {
                float p = 74 - j * 1.65F, span = 22 - j * 1.5F;
                box(p, -73 + j * 5, p, span, 5, span, STEEL);
                box(p, -71 + j * 5, p, span + 0.4F, 0.8F, span + 0.4F, RIM);
            }
            box(70, -49, 70, 23, 5, 23, DARK);
            box(70, -46, 70, 21, 1, 21, RIM);
            for (int i = -1; i <= 1; i += 2) {
                box(74 + 7 * i, -89, 90, 2, 19, 1, DARK);
                box(90, -89, 74 + 7 * i, 1, 19, 2, DARK);
            }
            for (int h : new int[]{-88, 70}) {
                if (h > 0 && front) break;
                int depth = h < 0 ? 90 : 86;
                box(74, h, depth, 12, 9, 1, DARK);
                box(depth, h, 74, 1, 9, 12, DARK);
                for (int j = -1; j <= 1; j++) {
                    box(74 + 3 * j, h, depth + 0.6F, 1.6F, 5, 0.6F, GOLD);
                    box(depth + 0.6F, h, 74 + 3 * j, 0.6F, 5, 1.6F, GOLD);
                }
            }
            if (front) {
                box(70, -44, 70, 16, 3, 16, DARK);
                box(70, -42, 70, 11, 1, 11, BLUE);
                return;
            }
            box(74, 7, 74, 12, 114, 12, DARK);
            for (int i = -1; i <= 1; i += 2) {
                box(74 + 5 * i, 7, 80, 2, 112, 2, RIM);
                box(80, 7, 74 + 5 * i, 2, 112, 2, STEEL);
            }
            box(74, 7, 80, 2, 112, 1, BLUE);
            box(80, 7, 74, 1, 112, 2, BLUE);
            for (int y = -44; y <= 56; y += 50) box(74, y, 74, 15, 2, 15, STEEL);
            box(74, 59, 74, 17, 7, 17, STEEL);
            box(74, 70, 74, 23, 18, 23, STEEL);
            box(74, 80, 74, 24, 2, 24, RIM);
            box(74, 81, 74, 18, 2, 18, DARK);
            box(74, 83, 74, 11, 3, 11, STEEL);
        }

        private void base() {
            box(0, -98, 74, 123, 8, 10, STEEL);
            box(0, -86, 74, 122, 8, 10, DARK);
            box(0, -85, 80, 120, 1, 2, BLUE);
            for (int i = -1; i <= 1; i += 2) {
                box(i * 35, -92, 74, 17, 24, 18, DARK);
                for (int j : new int[]{-5, 0, 5}) {
                    box(i * 35 + j, -92, 74, 3, 26, 20, STEEL);
                    box(i * 35 + j, -90, 84, 1, 18, 1, GOLD);
                }
            }
            box(0, -87, 74, 25, 38, 22, STEEL);
            box(0, -86, 85, 19, 30, 2, DARK);
            box(0, -79, 87, 12, 10, 2, RIM);
            box(0, -79, 88, 9, 7, 1, DARK);
            box(0, -79, 89, 5, 2, 1, GOLD);
            for (int y = -98; y <= -89; y += 3) box(0, y, 87, 15, 1, 1, STEEL);
        }

        private void drum(float lo, float hi, float r) {
            ring(24, 0, r - 1, lo, hi, DARK, 0);
            ring(24, r - 2, r + 1, lo + 1, hi - 1, STEEL, 0.012F);
            ring(24, r - 2, r + 1.4F, (lo + hi) / 2, (lo + hi) / 2 + 1, DARK, 0);
            ring(24, r - 4, r + 1.5F, hi - 1, hi, RIM, 0.01F);
            ring(24, r - 2, r, lo - 0.6F, lo, BLUE, 0);
        }

        private void inductionRing(float y, int offset) {
            rotate(0);
            ring(40, 50, 61, y - 6, y + 6, DARK, 0);
            ring(40, 49, 51, y - 3, y + 3, BLUE, 0);
            ring(40, 51, 62, y + 5, y + 6.3F, STEEL, 0.01F);
            ring(40, 55, 62, y - 7, y - 5, STEEL, 0.01F);
            for (int i = 0; i < 20; i++) {
                rotate(i * TAU / 20);
                box(0, y, 61, 18.5F, 11, 5, STEEL);
                box(0, y + 6, 60, 17.5F, 1, 6, RIM);
                box(0, y, 64, 12, 7, 1.2F, DARK);
                lamp = offset + i + 1;
                box(0, y, 64.8F, 8, 2.8F, 0.55F, i % 4 == 0 ? GOLD : 0xFF55EBFF);
                lamp = 0;
            }
        }

        private void rotate(float angle) {
            sin = (float) Math.sin(angle);
            cos = (float) Math.cos(angle);
        }

        private Point point(float x, float y, float z) {
            return new Point(cos * x + sin * z, y, -sin * x + cos * z);
        }

        private void box(float x, float y, float z, float w, float h, float d, int color) {
            float x0 = x - w / 2, x1 = x + w / 2, z0 = z - d / 2, z1 = z + d / 2;
            prism(x0, z1, x1, z1, x1, z0, x0, z0, y - h / 2, y + h / 2, color);
        }

        private void ring(int n, float inner, float outer, float y0, float y1, int color, float gap) {
            for (int i = 0; i < n; i++) {
                double a = (i - 0.5) * TAU / n + gap / 2, b = (i + 0.5) * TAU / n - gap / 2;
                float sa = (float) Math.sin(a), ca = (float) Math.cos(a);
                float sb = (float) Math.sin(b), cb = (float) Math.cos(b);
                prism(sa * outer, ca * outer, sb * outer, cb * outer,
                        sb * inner, cb * inner, sa * inner, ca * inner, y0, y1, color);
            }
        }

        private void prism(float ax, float az, float bx, float bz, float cx, float cz, float dx, float dz,
                           float y0, float y1, int color) {
            Point a = point(ax, y0, az), b = point(bx, y0, bz), c = point(cx, y0, cz), d = point(dx, y0, dz);
            Point e = point(ax, y1, az), f = point(bx, y1, bz), g = point(cx, y1, cz), h = point(dx, y1, dz);
            faces.add(new Face(e, f, g, h, shade(color, 1.24F), shade(color, 1.48F), lamp));
            side(a, b, f, e, color);
            side(b, c, g, f, color);
            side(c, d, h, g, color);
            side(d, a, e, h, color);
        }

        private void side(Point a, Point b, Point c, Point d, int color) {
            float dx = b.x - a.x, dz = b.z - a.z;
            float length = (float) Math.sqrt(dx * dx + dz * dz);
            if (length == 0) return;
            float light = 0.78F + (0.32F * dx + 0.23F * dz) / length;
            if (color == GOLD || color == BLUE || lamp != 0) light = 1.12F;
            faces.add(new Face(a, b, c, d, shade(color, 0.73F * light), shade(color, 1.18F * light), lamp));
        }

        private static int shade(int c, float light) {
            return 0xFF000000 | Math.min(255, (int) ((c >> 16 & 255) * light)) << 16
                    | Math.min(255, (int) ((c >> 8 & 255) * light)) << 8
                    | Math.min(255, (int) ((c & 255) * light));
        }

        void draw(VertexConsumer out, Matrix4f mat, float paid, boolean paused, boolean active) {
            for (Face f : faces) {
                int bottom = f.bottom, top = f.top;
                if (f.lamp != 0) {
                    if (f.lamp > 40 * paid) bottom = top = STEEL;
                    else if (paused) bottom = top = RIM;
                    else if (active) bottom = top = 0xFF79FFE1;
                }
                vertex(out, mat, f.a.x, f.a.y, f.a.z, bottom);
                vertex(out, mat, f.b.x, f.b.y, f.b.z, bottom);
                vertex(out, mat, f.c.x, f.c.y, f.c.z, top);
                vertex(out, mat, f.d.x, f.d.y, f.d.z, top);
            }
        }
    }
}
