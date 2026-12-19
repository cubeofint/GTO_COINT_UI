package com.coint.ui.client.npc;

import com.coint.ui.client.L10n;
import com.coint.ui.client.leaderboard.BoardFonts;
import com.coint.ui.client.leaderboard.BoardStyle;
import com.coint.ui.npc.NpcEntity;
import com.coint.ui.npc.NpcKind;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.EntityHitResult;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared board-style floating panel renderer used by NPC nameplates and {@code /coint label}
 * text labels. Draws an opaque, depth-writing backplate (so panels are properly occluded by
 * terrain and other entities, not visible through walls), then painter-ordered unlit quads,
 * then Tektur text. Matches {@code LeaderboardBoardArt}: dark glass, accent frame, corner
 * brackets, accent bar, sliding sheen and scanline, without baking PNG textures.
 */
public final class NpcNameTagArt {
    static final float SCALE = 0.025F;
    private static final ResourceLocation WHITE_ID =
            new ResourceLocation("coint_ui", "textures/npc/tag_white.png");

    private static final float PAD_LEFT = 14.5F;
    private static final float PAD_RIGHT = 10.0F;
    private static final float MAX_TEXT_WIDTH = 150.0F;
    private static final float NAME_SIZE = 1.06F;
    private static final float ROLE_SIZE = 0.84F;
    private static final float TWO_LINE_HEIGHT = 30.0F;
    private static final float ONE_LINE_HEIGHT = 22.0F;
    private static final float HOVER_HEIGHT = 42.0F;
    private static final float NAME_Y = 5.0F;
    private static final float ROLE_Y = 17.0F;
    private static final float HINT_Y = 29.0F;
    private static final float HINT_SIZE = 0.76F;

    private static final int BACK_COLOR = 0xFF050C17;
    // With cameraOrientation(), local -Z points toward the viewer: content must sit at
    // smaller Z than the depth-writing backplate, otherwise the backplate hides it.
    private static final float BACK_Z = 0.0F;
    private static final float QUAD_Z = -2.0F;
    private static final float TEXT_Z = -2.5F;

    private static ResourceLocation whiteId;
    private static RenderType quadType;
    private static RenderType backType;

    private NpcNameTagArt() {}

    public static synchronized void invalidateResources() {
        whiteId = null;
        quadType = null;
        backType = null;
    }

    private static synchronized boolean ensureTypes() {
        if (quadType != null && backType != null) return true;
        try {
            if (whiteId == null) {
                NativeImage image = new NativeImage(1, 1, false);
                image.setPixelRGBA(0, 0, 0xFFFFFFFF);
                Minecraft.getInstance().getTextureManager().register(WHITE_ID, new DynamicTexture(image));
                whiteId = WHITE_ID;
            }
            quadType = tagType("coint_npc_tag_quads", TagShards.colorWrite());
            backType = tagType("coint_npc_tag_back", TagShards.colorDepthWrite());
            return true;
        } catch (Throwable ignored) {
            quadType = null;
            backType = null;
            return false;
        }
    }

    private static RenderType tagType(String name, RenderStateShard.WriteMaskStateShard mask) {
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(TagShards.entityTranslucentShader())
                .setTextureState(new RenderStateShard.TextureStateShard(WHITE_ID, false, false))
                .setTransparencyState(TagShards.translucent())
                .setCullState(TagShards.noCull())
                .setDepthTestState(TagShards.lequal())
                .setLightmapState(TagShards.lightmap())
                .setOverlayState(TagShards.overlay())
                .setWriteMaskState(mask)
                .createCompositeState(true);
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                256, true, false, state);
    }

    public static void render(NpcEntity entity, PoseStack pose, MultiBufferSource buffer) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceToSqr(entity) > 32.0D * 32.0D) return;
        if (!ensureTypes()) return;

        String id = entity.getNpcId();
        NpcKind kind = NpcKind.of(id);
        boolean statue = entity.isStatue();
        String nameRaw = statue
                ? entity.getStatueName()
                : kind.matches(id) ? L10n.tr(kind.nameKey()) : id;
        String roleRaw = statue
                ? (entity.getStatueSubtitle().isBlank()
                        ? "" : TextLabelRenderer.parse(entity.getStatueSubtitle()).getString())
                : L10n.tr(kind.subtitleKey());

        int accent = statue ? 0xFF62D7FF : kind.accent();
        int nameColor = statue ? 0xFFEAF0FF : kind.nameColor();
        int roleColor = statue ? 0xFFD6F4FF : kind.accent();

        boolean targeted = !statue && mc.hitResult instanceof EntityHitResult hit
                && hit.getEntity() == entity;
        Font font = mc.font;
        Line name = fit(font, nameRaw, BoardFonts.heading(), NAME_SIZE);
        boolean hasRole = roleRaw != null && !roleRaw.isBlank();
        Line role = hasRole ? fit(font, roleRaw, BoardFonts.body(), ROLE_SIZE) : null;
        Line hint = targeted ? fit(font, L10n.tr("coint_ui.npc.hint"), BoardFonts.heading(), HINT_SIZE) : null;

        float textW = Math.max(name.width, role == null ? 0.0F : role.width);
        if (hint != null) textW = Math.max(textW, hint.width);
        float w = Math.max(64.0F, PAD_LEFT + textW + PAD_RIGHT);
        float h = targeted ? HOVER_HEIGHT : hasRole ? TWO_LINE_HEIGHT : ONE_LINE_HEIGHT;
        float nameY = hasRole ? NAME_Y : 6.0F;
        float now = ((System.currentTimeMillis() % 600_000L) / 1000.0F)
                + (entity.getId() & 0x7F) * 0.13F;

        List<Label> labels = new ArrayList<>(3);
        labels.add(new Label(name.component, PAD_LEFT, nameY, NAME_SIZE, nameColor));
        if (role != null) {
            labels.add(new Label(role.component, PAD_LEFT, ROLE_Y, ROLE_SIZE, roleColor));
        }
        if (hint != null) {
            int hintColor = BoardStyle.mix(accent, 0xFFFFFFFF, 0.45F);
            labels.add(new Label(hint.component, PAD_LEFT, HINT_Y, HINT_SIZE, hintColor));
        }

        pose.pushPose();
        pose.translate(0.0D, entity.getBbHeight() + 0.35D + h * SCALE, 0.0D);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-SCALE, -SCALE, SCALE);
        drawPanel(pose, buffer, w, h, accent, nameY, now, labels, targeted);
        pose.popPose();
    }

    /**
     * Draws a board-style panel in design coordinates. The caller must already have applied the
     * billboard pose (translate + cameraOrientation + scale(-SCALE, -SCALE, SCALE)); design
     * origin is the top-centre of the panel.
     */
    static void drawPanel(PoseStack pose, MultiBufferSource buffer, float w, float h,
                          int accent, float contentTop, float t, List<Label> labels) {
        drawPanel(pose, buffer, w, h, accent, contentTop, t, labels, false);
    }

    static void drawPanel(PoseStack pose, MultiBufferSource buffer, float w, float h,
                          int accent, float contentTop, float t, List<Label> labels,
                          boolean focused) {
        if (!ensureTypes()) return;
        List<Quad> quads = new ArrayList<>(48);
        paint(quads, accent, w, h, contentTop, t, focused);
        Matrix4f plane = new Matrix4f(pose.last().pose())
                .translate(-w * 0.5F, 0.0F, 0.0F);

        // 1. Opaque depth-writing backplate so terrain/entities in front occlude the panel.
        VertexConsumer back = buffer.getBuffer(backType);
        vertex(back, plane, 0.0F, 0.0F, BACK_Z, BACK_COLOR);
        vertex(back, plane, w, 0.0F, BACK_Z, BACK_COLOR);
        vertex(back, plane, w, h, BACK_Z, BACK_COLOR);
        vertex(back, plane, 0.0F, h, BACK_Z, BACK_COLOR);

        // 2. All panel quads in painter order; no depth write, no z-fighting.
        if (!quads.isEmpty()) {
            VertexConsumer out = buffer.getBuffer(quadType);
            for (Quad q : quads) {
                vertex(out, plane, q.x0, q.y0, QUAD_Z, q.c0);
                vertex(out, plane, q.x1, q.y1, QUAD_Z, q.c1);
                vertex(out, plane, q.x2, q.y2, QUAD_Z, q.c2);
                vertex(out, plane, q.x3, q.y3, QUAD_Z, q.c3);
            }
        }

        // 3. Text last; switching render type flushes the quad batch.
        Font font = Minecraft.getInstance().font;
        for (Label label : labels) {
            Matrix4f glyphs = new Matrix4f(plane)
                    .translate(label.x, label.y, TEXT_Z)
                    .scale(label.size, label.size, 1.0F);
            font.drawInBatch(label.text, 0.0F, 0.0F, label.color, false, glyphs,
                    buffer, Font.DisplayMode.NORMAL, 0, 0xF000F0);
        }
    }

    private static void paint(List<Quad> quads, int accent, float w, float h,
                              float contentTop, float t, boolean focused) {
        int bright = BoardStyle.mix(accent, 0xFFFFFFFF, 0.55F);
        float focusPulse = focused
                ? 0.5F + 0.5F * (float) Math.sin(t * 4.2D) : 0F;

        // soft outer glow + dark glass body
        if (focused) {
            int halo = Math.round(0x18 + 0x14 * focusPulse);
            rect(quads, -4.0F, -4.0F, w + 8.0F, h + 8.0F, BoardStyle.alpha(accent, halo / 2));
            rect(quads, -2.0F, -2.0F, w + 4.0F, h + 4.0F, BoardStyle.alpha(accent, halo));
        } else {
            rect(quads, -2.0F, -2.0F, w + 4.0F, h + 4.0F, BoardStyle.alpha(accent, 0x14));
        }
        rect(quads, 0.0F, 0.0F, w, h, 0xFF050C17);

        int top = BoardStyle.mix(0xFF0C1B31, accent, 0.10F);
        int bottom = 0xFF060E1A;
        quad(quads, 1.5F, 1.5F, w - 1.5F, 1.5F, w - 1.5F, h - 1.5F, 1.5F, h - 1.5F,
                top, top, bottom, bottom);

        // top gloss
        quad(quads, 1.5F, 1.5F, w - 1.5F, 1.5F, w - 1.5F, h * 0.55F, 1.5F, h * 0.55F,
                0x18FFFFFF, 0x0AFFFFFF, 0x00FFFFFF, 0x03FFFFFF);

        // side vignette
        quad(quads, 1.5F, 1.5F, 8.0F, 1.5F, 8.0F, h - 1.5F, 1.5F, h - 1.5F,
                0x26000000, 0x00000000, 0x00000000, 0x26000000);
        quad(quads, w - 8.0F, 1.5F, w - 1.5F, 1.5F, w - 1.5F, h - 1.5F, w - 8.0F, h - 1.5F,
                0x00000000, 0x26000000, 0x26000000, 0x00000000);

        // sliding glass sheen (clipped inside the panel by construction)
        float band = Math.min(22.0F, w * 0.4F);
        float span = Math.max(1.0F, w - 16.0F - band);
        float bx = 8.0F + ((t * 22.0F) % span);
        quad(quads, bx, 3.0F, bx + band, 3.0F, bx + band, h - 3.0F, bx, h - 3.0F,
                0x00FFFFFF, 0x12FFFFFF, 0x0AFFFFFF, 0x00FFFFFF);

        // travelling scanline
        float sy = 4.0F + ((t * 7.5F) % Math.max(1.0F, h - 8.0F));
        rect(quads, 4.0F, sy, w - 8.0F, 0.7F, BoardStyle.alpha(accent, 0x22));

        // neon frame + rails + inner hairline
        frameRect(quads, 0.6F, 0.6F, w - 1.2F, h - 1.2F, 1.15F,
                BoardStyle.alpha(accent, focused ? 0xFF : 0xD8));
        rect(quads, 0.0F, 0.0F, w, 1.7F, accent);
        rect(quads, 0.0F, 1.7F, w, focused ? 4.0F : 2.6F,
                BoardStyle.alpha(accent, focused ? 0x26 : 0x16));
        rect(quads, 0.0F, h - 1.4F, w, 1.4F, BoardStyle.alpha(accent, 0xCC));
        frameRect(quads, 3.6F, 3.6F, w - 7.2F, h - 7.2F, 0.65F,
                BoardStyle.alpha(accent, focused ? 0x44 : 0x26));

        // left accent bar with bright cap
        float barTop = contentTop + 0.4F;
        float barH = Math.max(6.0F, h - barTop * 2.0F);
        rect(quads, 6.6F, barTop, 2.0F, barH, accent);
        rect(quads, 6.6F, barTop, 2.0F, Math.min(8.0F, barH), bright);
    }

    private static void vertex(VertexConsumer out, Matrix4f plane,
                               float x, float y, float z, int color) {
        out.vertex(plane, x, y, z)
                .color(color)
                .uv(0.5F, 0.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0xF000F0)
                .normal(0.0F, 0.0F, 1.0F)
                .endVertex();
    }

    private static Line fit(Font font, String raw, Style style, float size) {
        MutableComponent line = Component.literal(raw == null ? "" : raw).withStyle(style);
        int limit = (int) (MAX_TEXT_WIDTH / size);
        if (font.width(line) > limit) {
            int ellipsis = font.width(Component.literal("…").withStyle(style));
            FormattedText clipped = font.substrByWidth(line, Math.max(0, limit - ellipsis));
            line = Component.literal(clipped.getString() + "…").withStyle(style);
        }
        return new Line(line, font.width(line) * size);
    }

    private static void quad(List<Quad> out, float x0, float y0, float x1, float y1,
                             float x2, float y2, float x3, float y3,
                             int c0, int c1, int c2, int c3) {
        out.add(new Quad(x0, y0, x1, y1, x2, y2, x3, y3, c0, c1, c2, c3));
    }

    private static void rect(List<Quad> out, float x, float y, float w, float h, int color) {
        if (w <= 0F || h <= 0F) return;
        quad(out, x, y, x + w, y, x + w, y + h, x, y + h, color, color, color, color);
    }

    private static void frameRect(List<Quad> out, float x, float y, float w, float h,
                                  float thick, int color) {
        float t = Math.max(0.2F, thick);
        rect(out, x, y, w, t, color);
        rect(out, x, y + h - t, w, t, color);
        rect(out, x, y + t, t, h - 2 * t, color);
        rect(out, x + w - t, y + t, t, h - 2 * t, color);
    }

    /** Exposes protected render-state shards for the custom unlit tag render types. */
    private static final class TagShards extends RenderStateShard {
        private TagShards() {
            super("coint_npc_tag_shards", () -> {}, () -> {});
        }

        /**
         * Vanilla translucent entity shader, which Iris/Oculus replaces with its own program
         * while shaders are active. Forge's unlit shader is masked out there, and the emissive
         * (spider-eyes) program drops the dark opaque panel fill.
         */
        static RenderStateShard.ShaderStateShard entityTranslucentShader() {
            return RENDERTYPE_ENTITY_TRANSLUCENT_SHADER;
        }

        static RenderStateShard.TransparencyStateShard translucent() {
            return TRANSLUCENT_TRANSPARENCY;
        }

        static RenderStateShard.CullStateShard noCull() {
            return NO_CULL;
        }

        static RenderStateShard.DepthTestStateShard lequal() {
            return LEQUAL_DEPTH_TEST;
        }

        static RenderStateShard.LightmapStateShard lightmap() {
            return LIGHTMAP;
        }

        static RenderStateShard.OverlayStateShard overlay() {
            return OVERLAY;
        }

        static RenderStateShard.WriteMaskStateShard colorWrite() {
            return COLOR_WRITE;
        }

        static RenderStateShard.WriteMaskStateShard colorDepthWrite() {
            return COLOR_DEPTH_WRITE;
        }
    }

    private static final class Quad {
        final float x0, y0, x1, y1, x2, y2, x3, y3;
        final int c0, c1, c2, c3;

        Quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
             int c0, int c1, int c2, int c3) {
            this.x0 = x0; this.y0 = y0;
            this.x1 = x1; this.y1 = y1;
            this.x2 = x2; this.y2 = y2;
            this.x3 = x3; this.y3 = y3;
            this.c0 = c0; this.c1 = c1; this.c2 = c2; this.c3 = c3;
        }
    }

    static final class Label {
        final Component text;
        final float x, y, size;
        final int color;

        Label(Component text, float x, float y, float size, int color) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.size = size;
            this.color = color;
        }
    }

    private static final class Line {
        final MutableComponent component;
        final float width;

        Line(MutableComponent component, float width) {
            this.component = component;
            this.width = width;
        }
    }
}
