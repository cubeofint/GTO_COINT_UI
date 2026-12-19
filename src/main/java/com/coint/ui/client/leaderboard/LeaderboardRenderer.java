package com.coint.ui.client.leaderboard;

import com.coint.ui.leaderboard.LeaderboardPayload;
import com.coint.ui.leaderboard.LeaderboardScreenEntity;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Draws each in-world leaderboard panel as live vector artwork, without baking PNG textures.
 * The approach mirrors CointCoreGTO's station boards: a design-space plane matrix, unlit
 * vertex-coloured quads for the glass and rows, the mod's Tektur font for labels and player
 * skin faces, all animated from the same {@link LeaderboardBoardArt} / {@link BoardStyle}.
 *
 * <p>All draw operations are recorded first and then submitted in four passes (depth-writing
 * backplate, painter-ordered quads, skin faces, text). This is essential because Minecraft's
 * {@link MultiBufferSource.BufferSource} reuses one shared {@code BufferBuilder} for every
 * non-fixed render type: caching a {@code VertexConsumer} across a text or skin draw corrupts
 * the batch format. The quads themselves are unlit and do not write depth, so the sub-millimetre
 * design-space layer offsets can never z-fight as the player moves away.</p>
 */
public final class LeaderboardRenderer extends EntityRenderer<LeaderboardScreenEntity> {
    private static final float SCREEN_W = 11.0F;
    private static final float SCREEN_H = 7.0F;
    private static final float UNIT = SCREEN_W / LeaderboardBoardArt.WIDTH;
    private static final ResourceLocation WHITE_ID =
            new ResourceLocation("coint_ui", "textures/board/white.png");
    private static final ResourceLocation DUMMY =
            new ResourceLocation("coint_ui", "textures/entity/npc/engineer.png");

    /** Opaque colour of the depth-writing backplate; matches the glass body base. */
    private static final int BACK_COLOR = 0xFF050C17;
    /** Design-pixel Z offsets (multiplied by UNIT) for the flat painter-order layers. */
    private static final float BACK_Z = 0.0F;
    private static final float QUAD_Z = 6.0F;
    private static final float FACE_Z = 6.5F;
    private static final float TEXT_Z = 7.0F;

    private static ResourceLocation whiteId;
    private static RenderType quadType;
    private static RenderType backType;
    private static final Map<ResourceLocation, RenderType> SKIN_TYPES = new HashMap<>();
    private static final Map<Integer, CachedBoard> CACHE = new HashMap<>();

    private final LeaderboardBoardArt art = new LeaderboardBoardArt();

    public LeaderboardRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(LeaderboardScreenEntity entity) {
        return DUMMY;
    }

    @Override
    public void render(LeaderboardScreenEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        String json = entity.getPayload();
        if (json == null || json.isBlank()) return;
        String type = entity.getBoardType();
        if (type == null || type.isBlank()) type = LeaderboardPayload.COMBINED;
        LeaderboardPayload payload = parsed(entity.getId(), type, json);
        if (payload == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (ensureWhiteTexture() == null) return;

        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 center = entity.position();
        double yawRad = Math.toRadians(entity.getYRot());
        double nx = -Math.sin(yawRad);
        double nz = Math.cos(yawRad);
        float side = (eye.x - center.x) * nx + (eye.z - center.z) * nz >= 0.0D ? 1.0F : -1.0F;

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
        Matrix4f plane = new Matrix4f(pose.last().pose())
                .translate(-SCREEN_W * 0.5F * side, SCREEN_H, 0.0F)
                .scale(side * UNIT, -UNIT, side * UNIT);
        long now = System.currentTimeMillis();
        RenderCanvas canvas = new RenderCanvas(plane, buffer, side);
        art.draw(canvas, type, payload, now, mc.player.getScoreboardName(), entity.getId());
        canvas.flush();
        pose.popPose();
    }

    /** Drops client-side caches on a resource reload (registered fonts and textures refresh). */
    public static synchronized void invalidateResources() {
        whiteId = null;
        quadType = null;
        backType = null;
        SKIN_TYPES.clear();
        CACHE.clear();
    }

    private static synchronized ResourceLocation ensureWhiteTexture() {
        if (whiteId == null) {
            try {
                NativeImage image = new NativeImage(1, 1, false);
                image.setPixelRGBA(0, 0, 0xFFFFFFFF);
                DynamicTexture texture = new DynamicTexture(image);
                Minecraft.getInstance().getTextureManager().register(WHITE_ID, texture);
                quadType = boardType("coint_board_quads", WHITE_ID, BoardShards.colorWrite());
                backType = boardType("coint_board_back", WHITE_ID, BoardShards.colorDepthWrite());
                whiteId = WHITE_ID;
            } catch (Throwable ignored) {
                return null;
            }
        }
        return whiteId;
    }

    /**
     * Fullbright translucent type backed by Forge's unlit entity shader. Quads never write depth
     * so overlapping glass layers blend strictly in submission order without z-fighting.
     */
    private static RenderType boardType(String name, ResourceLocation texture,
                                        RenderStateShard.WriteMaskStateShard mask) {
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(BoardShards.entityTranslucentShader())
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setTransparencyState(BoardShards.translucent())
                .setCullState(BoardShards.noCull())
                .setDepthTestState(BoardShards.lequal())
                .setLightmapState(BoardShards.lightmap())
                .setOverlayState(BoardShards.overlay())
                .setWriteMaskState(mask)
                .createCompositeState(true);
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                256, true, false, state);
    }

    private static RenderType skinType(ResourceLocation location) {
        RenderType type = SKIN_TYPES.get(location);
        if (type == null) {
            if (SKIN_TYPES.size() > 64) SKIN_TYPES.clear();
            type = boardType("coint_board_skin", location, BoardShards.colorWrite());
            SKIN_TYPES.put(location, type);
        }
        return type;
    }

    /** Exposes the protected vanilla render-state shards to build the custom board types. */
    private static final class BoardShards extends RenderStateShard {
        private BoardShards() {
            super("coint_board_shards", () -> {}, () -> {});
        }

        /**
         * Vanilla translucent entity shader. Iris/Oculus replaces this shader with its own
         * extended program when a shader pack is active, so the board is drawn through the
         * pack's normal translucent-entity pipeline (normal alpha blending for the dark glass
         * panels). Forge's custom unlit shader is not recognized by Oculus and gets masked out,
         * while the emissive (spider-eyes) program drops the opaque dark fill.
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

    private static LeaderboardPayload parsed(int entityId, String type, String json) {
        CachedBoard cached = CACHE.get(entityId);
        if (cached != null && cached.json == json && cached.type.equals(type)) {
            return cached.payload;
        }
        LeaderboardPayload payload;
        try {
            payload = LeaderboardPayload.GSON.fromJson(json, LeaderboardPayload.class);
        } catch (Throwable ignored) {
            payload = null;
        }
        if (payload == null) payload = new LeaderboardPayload();
        CACHE.put(entityId, new CachedBoard(json, type, payload));
        if (CACHE.size() > 64) CACHE.clear();
        return payload;
    }

    private static ResourceLocation skin(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener connection = mc.getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(uuid);
        if (info != null) {
            ResourceLocation location = info.getSkinLocation();
            if (location != null) return location;
        }
        return DefaultPlayerSkin.getDefaultSkin(uuid);
    }

    private static final class CachedBoard {
        final String json;
        final String type;
        final LeaderboardPayload payload;

        CachedBoard(String json, String type, LeaderboardPayload payload) {
            this.json = json;
            this.type = type;
            this.payload = payload;
        }
    }

    /**
     * Records the {@link LeaderboardBoardArt.Canvas} stream and renders it in clean passes so the
     * shared {@code BufferBuilder} is never used with a stale vertex format.
     */
    private static final class RenderCanvas implements LeaderboardBoardArt.Canvas {
        private final Matrix4f plane;
        private final MultiBufferSource buffer;
        private final float side;
        private final List<Quad> quads = new ArrayList<>();
        private final List<Face> faces = new ArrayList<>();
        private final List<Label> labels = new ArrayList<>();

        RenderCanvas(Matrix4f plane, MultiBufferSource buffer, float side) {
            this.plane = plane;
            this.buffer = buffer;
            this.side = side;
        }

        @Override
        public void quad(float x0, float y0, float x1, float y1, float x2, float y2,
                         float x3, float y3, float z,
                         int c0, int c1, int c2, int c3) {
            quads.add(new Quad(x0, y0, x1, y1, x2, y2, x3, y3, c0, c1, c2, c3));
        }

        @Override
        public void label(String value, int x, int y, int width, float size, int color,
                          boolean bold, int align) {
            if (value == null || value.isEmpty() || size <= 0.0F) return;
            labels.add(new Label(value, x, y, width, size, color, bold, align));
        }

        @Override
        public void face(UUID player, float x, float y, float size, float z) {
            if (player == null || size <= 0.0F) return;
            faces.add(new Face(player, x, y, size));
        }

        void flush() {
            // 1. Opaque depth-writing backplates (main panel + self plate) so the board still
            //    occludes terrain/other boards correctly without its translucent layers writing depth.
            VertexConsumer back = buffer.getBuffer(backType);
            backQuad(back, 0.0F, 0.0F, LeaderboardBoardArt.WIDTH, LeaderboardBoardArt.HEIGHT);
            float selfY = LeaderboardBoardArt.HEIGHT + LeaderboardBoardArt.SELF_GAP;
            backQuad(back, 0.0F, selfY, LeaderboardBoardArt.WIDTH,
                    selfY + LeaderboardBoardArt.SELF_HEIGHT);

            // 2. All vertex-coloured quads in painter's order, flat on the content plane.
            if (!quads.isEmpty()) {
                VertexConsumer out = buffer.getBuffer(quadType);
                for (Quad q : quads) {
                    quadVertex(out, q.x0, q.y0, q.c0);
                    quadVertex(out, q.x1, q.y1, q.c1);
                    quadVertex(out, q.x2, q.y2, q.c2);
                    quadVertex(out, q.x3, q.y3, q.c3);
                }
            }

            // 3. Player skin faces, textured with Forge's unlit translucent type.
            for (Face face : faces) {
                drawFace(face);
            }

            // 4. Labels last, batched by the vanilla/ModernUI font renderer.
            for (Label label : labels) {
                drawLabel(label);
            }
        }

        private void backQuad(VertexConsumer out, float x0, float y0, float x1, float y1) {
            backVertex(out, x0, y0);
            backVertex(out, x1, y0);
            backVertex(out, x1, y1);
            backVertex(out, x0, y1);
        }

        private void backVertex(VertexConsumer out, float x, float y) {
            out.vertex(plane, x, y, BACK_Z)
                    .color(BACK_COLOR)
                    .uv(0.5F, 0.5F)
                    .overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(0xF000F0)
                    .normal(0.0F, 0.0F, side)
                    .endVertex();
        }

        private void quadVertex(VertexConsumer out, float x, float y, int color) {
            out.vertex(plane, x, y, QUAD_Z)
                    .color(color)
                    .uv(0.5F, 0.5F)
                    .overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(0xF000F0)
                    .normal(0.0F, 0.0F, side)
                    .endVertex();
        }

        private void drawFace(Face face) {
            ResourceLocation location = skin(face.player);
            VertexConsumer out = buffer.getBuffer(skinType(location));
            float x = face.x;
            float y = face.y;
            float size = face.size;
            for (int layer = 0; layer <= 1; layer++) {
                float u0 = (8 + 32 * layer) / 64.0F;
                float u1 = u0 + 8.0F / 64.0F;
                float v0 = 8.0F / 64.0F;
                float v1 = v0 + 8.0F / 64.0F;
                faceVertex(out, x, y, u0, v0);
                faceVertex(out, x + size, y, u1, v0);
                faceVertex(out, x + size, y + size, u1, v1);
                faceVertex(out, x, y + size, u0, v1);
            }
        }

        private void faceVertex(VertexConsumer out, float x, float y, float u, float v) {
            out.vertex(plane, x, y, FACE_Z)
                    .color(255, 255, 255, 255)
                    .uv(u, v)
                    .overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(0xF000F0)
                    .normal(0.0F, 0.0F, side)
                    .endVertex();
        }

        private void drawLabel(Label entry) {
            Font font = Minecraft.getInstance().font;
            Style style = entry.bold ? BoardFonts.heading() : BoardFonts.body();
            MutableComponent line = Component.literal(entry.value).withStyle(style);
            int limit = (int) (entry.width / entry.size);
            if (font.width(line) > limit) {
                int ellipsis = font.width(Component.literal("…").withStyle(style));
                FormattedText clipped = font.substrByWidth(line, Math.max(0, limit - ellipsis));
                line = Component.literal(clipped.getString() + "…").withStyle(style);
            }
            float factor = entry.align == 1 ? 0.5F : entry.align == 2 ? 1.0F : 0.0F;
            float left = entry.x + (entry.width - font.width(line) * entry.size) * factor;
            Matrix4f glyphs = new Matrix4f(plane)
                    .translate(left, entry.y, TEXT_Z)
                    .scale(entry.size, entry.size, 1.0F);
            font.drawInBatch(line, 0.0F, 0.0F, entry.color, false, glyphs,
                    buffer, Font.DisplayMode.NORMAL, 0, 0xF000F0);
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

    private static final class Face {
        final UUID player;
        final float x, y, size;

        Face(UUID player, float x, float y, float size) {
            this.player = player;
            this.x = x;
            this.y = y;
            this.size = size;
        }
    }

    private static final class Label {
        final String value;
        final int x, y, width, color, align;
        final float size;
        final boolean bold;

        Label(String value, int x, int y, int width, float size, int color,
              boolean bold, int align) {
            this.value = value;
            this.x = x;
            this.y = y;
            this.width = width;
            this.size = size;
            this.color = color;
            this.bold = bold;
            this.align = align;
        }
    }
}
