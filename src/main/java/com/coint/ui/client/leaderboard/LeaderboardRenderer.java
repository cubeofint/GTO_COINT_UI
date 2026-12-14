package com.coint.ui.client.leaderboard;

import com.coint.ui.leaderboard.LeaderboardClient;
import com.coint.ui.leaderboard.LeaderboardPayload;
import com.coint.ui.leaderboard.LeaderboardScreenEntity;
import com.coint.ui.leaderboard.LeaderboardService;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;

/** Renders a leaderboard as one flat textured quad, like an in-world screen. */
public final class LeaderboardRenderer extends EntityRenderer<LeaderboardScreenEntity> {
    private static final ResourceLocation DUMMY =
            new ResourceLocation("coint_ui", "textures/entity/npc/engineer.png");
    private static final int TEX_W = 1100;
    private static final int TEX_H = 700;
    private static final float SCREEN_W = 11.0F;
    private static final float SCREEN_H = 7.0F;
    private static final int ROW_STEP = 32;
    private static final int ROWS_TOP = 188;

    /** Slim "your place" plate under the screen. */
    private static final int SELF_TEX_W = 1100;
    private static final int SELF_TEX_H = 105;
    private static final float SELF_W = SCREEN_W;
    private static final float SELF_H = 1.05F;
    private static final float SELF_GAP = 0.18F;

    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> LAST = new HashMap<>();
    /** Epoch name of the viewer's own row on the tech board, captured while the main texture bakes. */
    private static final Map<String, String> SELF_EPOCH = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, ResourceLocation> SELF_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> SELF_LAST = new HashMap<>();
    private static final Map<ResourceLocation, RenderType> RENDER_TYPES = new HashMap<>();
    private static final Map<String, CompletableFuture<NativeImage>> PENDING = new HashMap<>();
    private static final Map<String, CompletableFuture<NativeImage>> SELF_PENDING = new HashMap<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "COINT-Board-Texture");
        thread.setDaemon(true);
        return thread;
    });
    private static Font font;
    private static Font fontBold;

    // Temporary diagnostics: tells us whether the screen itself costs frame time.
    private static long statStart = System.nanoTime();
    private static long statFrames;
    private static long statTotalNanos;
    private static long statMaxNanos;
    private static long statBakes;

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
        long start = System.nanoTime();
        try {
            draw(entity, pose, buffer);
        } finally {
            stats(System.nanoTime() - start);
        }
    }

    private void draw(LeaderboardScreenEntity entity, PoseStack pose, MultiBufferSource buffer) {
        String json = entity.getPayload();
        if (json == null || json.isBlank()) return;
        String type = entity.getBoardType();
        ResourceLocation texture = texture(type, json);
        if (texture == null) return;

        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-entity.getYRot()));
        Matrix4f matrix = pose.last().pose();
        float x0 = -SCREEN_W / 2.0F;
        float x1 = SCREEN_W / 2.0F;

        // Submit only the face the camera is looking at: the back quad would be pure overdraw.
        double yawRad = Math.toRadians(entity.getYRot());
        net.minecraft.world.phys.Vec3 normal = new net.minecraft.world.phys.Vec3(
                -Math.sin(yawRad), 0.0D, Math.cos(yawRad));
        net.minecraft.world.phys.Vec3 eye = Minecraft.getInstance().gameRenderer
                .getMainCamera().getPosition();
        boolean front = eye.subtract(entity.position()).dot(normal) >= 0.0D;

        VertexConsumer vc = buffer.getBuffer(
                RENDER_TYPES.computeIfAbsent(texture, RenderType::entitySolid));
        if (front) {
            quad(vc, matrix, x0, x1, 0.0F, SCREEN_H, 0.0F, 0, 0, 1);
        } else {
            // Geometry is mirrored so the text stays readable from the back.
            quad(vc, matrix, x1, x0, 0.0F, SCREEN_H, -0.01F, 0, 0, -1);
        }

        ResourceLocation self = selfTexture(type);
        if (self != null) {
            VertexConsumer svc = buffer.getBuffer(
                    RENDER_TYPES.computeIfAbsent(self, RenderType::entitySolid));
            float sx0 = -SELF_W / 2.0F;
            float sx1 = SELF_W / 2.0F;
            float y1 = -SELF_GAP;
            float y0 = y1 - SELF_H;
            if (front) {
                quad(svc, matrix, sx0, sx1, y0, y1, 0.0F, 0, 0, 1);
            } else {
                quad(svc, matrix, sx1, sx0, y0, y1, -0.01F, 0, 0, -1);
            }
        }
        pose.popPose();
    }

    private static void stats(long nanos) {
        statFrames++;
        statTotalNanos += nanos;
        if (nanos > statMaxNanos) statMaxNanos = nanos;
        long elapsed = System.nanoTime() - statStart;
        if (elapsed < 5_000_000_000L) return;
        double seconds = elapsed / 1.0e9D;
        com.coint.ui.CointUiMod.LOGGER.info(
                "[Board] fps~{} render avg={}us max={}us bakes={} tex={} self={} pending={}",
                Math.round(statFrames / Math.max(0.001D, seconds)),
                String.format(java.util.Locale.ROOT, "%.1f",
                        statTotalNanos / 1000.0D / Math.max(1L, statFrames)),
                String.format(java.util.Locale.ROOT, "%.1f", statMaxNanos / 1000.0D),
                statBakes, CACHE.size(), SELF_CACHE.size(), PENDING.size() + SELF_PENDING.size());
        statStart = System.nanoTime();
        statFrames = 0L;
        statTotalNanos = 0L;
        statMaxNanos = 0L;
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float x1,
                             float y0, float y1, float z,
                             float u0, float v0, float normalZ) {
        vc.vertex(m, x0, y0, z).color(255, 255, 255, 255)
                .uv(u0, 1F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(0, 0, normalZ).endVertex();
        vc.vertex(m, x1, y0, z).color(255, 255, 255, 255)
                .uv(1F, 1F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(0, 0, normalZ).endVertex();
        vc.vertex(m, x1, y1, z).color(255, 255, 255, 255)
                .uv(1F, 0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(0, 0, normalZ).endVertex();
        vc.vertex(m, x0, y1, z).color(255, 255, 255, 255)
                .uv(u0, 0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(0, 0, normalZ).endVertex();
    }

    private static synchronized ResourceLocation texture(String type, String json) {
        String key = type + "|" + json.hashCode();
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) {
            LAST.put(type, cached);
            return cached;
        }

        CompletableFuture<NativeImage> pending = PENDING.get(key);
        if (pending == null) {
            Minecraft mc = Minecraft.getInstance();
            String self = mc.player == null ? "" : mc.player.getScoreboardName();
            final String payload = json;
            pending = CompletableFuture.supplyAsync(() -> bake(type, payload, self), WORKER);
            PENDING.put(key, pending);
        }

        if (pending.isDone()) {
            NativeImage image = null;
            try {
                image = pending.join();
                if (image == null) {
                    PENDING.remove(key);
                    return LAST.get(type);
                }
                ResourceLocation location = upload(image, "leaderboard/" + Integer.toHexString(key.hashCode()));
                CACHE.put(key, location);
                LAST.put(type, location);
                PENDING.remove(key);
                trim();
                return location;
            } catch (Throwable throwable) {
                if (image != null) image.close();
                PENDING.remove(key);
                com.coint.ui.CointUiMod.LOGGER.warn("[Board] texture upload failed: {}",
                        throwable.toString());
            }
        }
        // Keep drawing the previous texture until the new one is uploaded.
        return LAST.get(type);
    }

    /** The viewer's own place, baked per player and per board type. */
    private static synchronized ResourceLocation selfTexture(String type) {
        int rank = LeaderboardClient.rank(type);
        if (rank <= 0) return null;
        long score = LeaderboardClient.score(type);
        String epoch = SELF_EPOCH.getOrDefault(type, "");
        String key = "self|" + type + "|" + rank + "|" + score + "|" + epoch;
        ResourceLocation cached = SELF_CACHE.get(key);
        if (cached != null) {
            SELF_LAST.put(type, cached);
            return cached;
        }
        CompletableFuture<NativeImage> pending = SELF_PENDING.get(key);
        if (pending == null) {
            final String boardType = type;
            final int place = rank;
            final long value = score;
            final String epochLabel = epoch;
            pending = CompletableFuture.supplyAsync(
                    () -> bakeSelf(boardType, place, value, epochLabel), WORKER);
            SELF_PENDING.put(key, pending);
        }
        if (pending.isDone()) {
            NativeImage image = null;
            try {
                image = pending.join();
                if (image == null) {
                    SELF_PENDING.remove(key);
                    return SELF_LAST.get(type);
                }
                ResourceLocation location = upload(image,
                        "leaderboard/self_" + Integer.toHexString(key.hashCode()));
                SELF_CACHE.put(key, location);
                SELF_LAST.put(type, location);
                SELF_PENDING.remove(key);
                trimSelf();
                return location;
            } catch (Throwable throwable) {
                if (image != null) image.close();
                SELF_PENDING.remove(key);
            }
        }
        return SELF_LAST.get(type);
    }

    private static ResourceLocation upload(NativeImage image, String path) {
        DynamicTexture texture = new DynamicTexture(image);
        ResourceLocation location = new ResourceLocation("coint_ui", path);
        Minecraft.getInstance().getTextureManager().register(location, texture);
        statBakes++;
        return location;
    }

    /**
     * Frees stale bakes. Textures currently drawn by a screen are never released: with several
     * screens visible, evicting a live one makes it re-bake every frame (a texture thrash loop).
     */
    private static void trim() {
        if (CACHE.size() <= 16) return;
        java.util.Iterator<Map.Entry<String, ResourceLocation>> it = CACHE.entrySet().iterator();
        while (it.hasNext() && CACHE.size() > 16) {
            Map.Entry<String, ResourceLocation> entry = it.next();
            if (LAST.containsValue(entry.getValue())) continue;
            it.remove();
            RENDER_TYPES.remove(entry.getValue());
            Minecraft.getInstance().getTextureManager().release(entry.getValue());
        }
    }

    private static void trimSelf() {
        if (SELF_CACHE.size() <= 8) return;
        java.util.Iterator<Map.Entry<String, ResourceLocation>> it = SELF_CACHE.entrySet().iterator();
        while (it.hasNext() && SELF_CACHE.size() > 8) {
            Map.Entry<String, ResourceLocation> entry = it.next();
            if (SELF_LAST.containsValue(entry.getValue())) continue;
            it.remove();
            RENDER_TYPES.remove(entry.getValue());
            Minecraft.getInstance().getTextureManager().release(entry.getValue());
        }
    }

    private static NativeImage bake(String type, String json, String selfName) {
        try {
            return NativeImage.read(new ByteArrayInputStream(png(renderImage(type, json, selfName))));
        } catch (Throwable throwable) {
            com.coint.ui.CointUiMod.LOGGER.warn("[Board] bake failed: {}", throwable.toString());
            return null;
        }
    }

    private static NativeImage bakeSelf(String type, int rank, long score, String epoch) {
        try {
            return NativeImage.read(new ByteArrayInputStream(png(renderSelfImage(type, rank, score, epoch))));
        } catch (Throwable throwable) {
            com.coint.ui.CointUiMod.LOGGER.warn("[Board] self bake failed: {}", throwable.toString());
            return null;
        }
    }

    private static byte[] png(BufferedImage image) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (Throwable throwable) {
            throw new RuntimeException(throwable);
        }
    }

    private static String scoreText(String type, long score) {
        return switch (type) {
            case LeaderboardPayload.WEALTH -> LeaderboardService.group(score) + " G";
            case LeaderboardPayload.ONLINE -> (score / 3600L) + " ч";
            // Tech race stores seconds spent until the epoch was first reached, not points.
            default -> {
                long hours = score / 3600L;
                long minutes = (score % 3600L) / 60L;
                yield hours > 0L
                        ? hours + " ч " + (minutes < 10L ? "0" : "") + minutes + " мин"
                        : minutes + " мин";
            }
        };
    }

    private static String valueHeader(String type) {
        return switch (type) {
            case LeaderboardPayload.WEALTH -> "БАЛАНС";
            case LeaderboardPayload.ONLINE -> "ЧАСЫ";
            default -> "ЭПОХА / ЧАСЫ";
        };
    }

    /** Per-board accent: online -> green, wealth -> gold, tech race -> violet. */
    private static int accent(String type) {
        return switch (type) {
            case LeaderboardPayload.ONLINE -> 0xFF4DFF88;
            case LeaderboardPayload.WEALTH -> 0xFFFFC95C;
            default -> 0xFFB07CFF;
        };
    }

    /** Lighter accent used for numbers so they stay readable on the dark rows. */
    private static int light(String type) {
        return switch (type) {
            case LeaderboardPayload.ONLINE -> 0xFFBDFFE1;
            case LeaderboardPayload.WEALTH -> 0xFFFFE7B0;
            default -> 0xFFE6D4FF;
        };
    }

    private static int mix(int a, int b, float t) {
        t = Math.max(0F, Math.min(1F, t));
        int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return (0xFF << 24) | (r << 16) | (g << 8) | bl;
    }

    private static BufferedImage renderImage(String type, String json, String selfName) {
        LeaderboardPayload payload;
        try {
            payload = LeaderboardPayload.GSON.fromJson(json, LeaderboardPayload.class);
        } catch (Throwable ignored) {
            return null;
        }
        LeaderboardPayload.Snapshot snapshot = payload == null ? null : payload.boards.get(type);
        if (snapshot == null) {
            snapshot = new LeaderboardPayload.Snapshot();
            snapshot.title = "НЕТ ДАННЫХ";
        }
        boolean rewards = !LeaderboardPayload.COMBINED.equals(type);
        int accent = accent(type);
        int accentLight = light(type);

        BufferedImage image = new BufferedImage(TEX_W, TEX_H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(0x0C1422), 0, TEX_H, new Color(0x05080E)));
        g.fillRect(0, 0, TEX_W, TEX_H);
        g.setColor(new Color(accent));
        g.setStroke(new java.awt.BasicStroke(4F));
        g.drawRect(2, 2, TEX_W - 4, TEX_H - 4);
        g.setColor(new Color(accent));
        g.fillRect(2, 2, TEX_W - 4, 6);

        g.setFont(bold().deriveFont(62F));
        g.setColor(new Color(accent));
        drawCentered(g, snapshot.title, TEX_W / 2, 96);

        g.setFont(bold().deriveFont(22F));
        g.setColor(new Color(0xFFA8BBD8));
        g.drawString("МЕСТО", 56, 156);
        g.drawString("ИГРОК", 226, 156);
        g.drawString(valueHeader(type), 604, 156);
        if (rewards) {
            g.drawString("НАГРАДА", 870, 156);
        }
        g.setColor(new Color(mix(0xFF1C3768, accent, 0.38F)));
        g.fillRect(44, 166, TEX_W - 88, 2);

        int y = ROWS_TOP + 22;
        for (int i = 0; i < snapshot.rows.size() && i < 15; i++) {
            LeaderboardPayload.Row row = snapshot.rows.get(i);
            boolean self = selfName.equalsIgnoreCase(row.name);
            if (self && LeaderboardPayload.COMBINED.equals(type) && row.value != null) {
                int separator = row.value.indexOf(" · ");
                SELF_EPOCH.put(type, separator > 0 ? row.value.substring(0, separator) : "");
            }
            int bg;
            if (self) bg = mix(0xFF0C1422, accent, 0.24F);
            else if (i == 0) bg = mix(0xFF2C2510, accent, 0.12F);
            else if (i < 3) bg = mix(0xFF1B2118, accent, 0.16F);
            else bg = mix(i % 2 == 0 ? 0xFF0A172B : 0xFF0C1A30, accent, 0.10F);
            g.setColor(new Color(bg));
            g.fillRoundRect(40, y - 24, TEX_W - 80, 30, 8, 8);
            if (i < 3) {
                g.setColor(new Color(i == 0 ? 0xFFFFD166 : 0xAAFFC04D));
                g.fillRoundRect(40, y - 24, 5, 30, 4, 4);
            } else {
                g.setColor(new Color((0x66 << 24) | (accent & 0xFFFFFF), true));
                g.fillRoundRect(40, y - 24, 5, 30, 4, 4);
            }

            g.setFont(bold().deriveFont(22F));
            g.setColor(i == 0 ? new Color(0xFFFFD166)
                    : i < 3 ? new Color(0xFFFFC04D) : new Color(mix(0xFF8FA4C8, accent, 0.45F)));
            g.drawString(String.valueOf(row.rank), 74, y);

            g.setFont(bold().deriveFont(19F));
            g.setColor(self ? new Color(accentLight) : new Color(0xFFF2F6FF));
            g.drawString(row.name, 226, y);

            g.setFont(bold().deriveFont(18F));
            g.setColor(new Color(accentLight));
            g.drawString(row.value, 604, y);

            if (rewards) {
                g.setFont(bold().deriveFont(15F));
                g.setColor(new Color(0xFFFFC266));
                g.drawString(row.reward == null ? "" : row.reward, 870, y);
            }
            y += ROW_STEP;
        }

        if (snapshot.rows.isEmpty()) {
            g.setFont(regular().deriveFont(30F));
            g.setColor(new Color(mix(0xFF8FA4C8, accent, 0.40F)));
            drawCentered(g, "НЕТ ДАННЫХ", TEX_W / 2, 340);
        }

        g.dispose();
        return image;
    }

    /** The slim "your place" plate under the screen. */
    private static BufferedImage renderSelfImage(String type, int rank, long score, String epoch) {
        BufferedImage image = new BufferedImage(SELF_TEX_W, SELF_TEX_H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, new Color(0x131E33), 0, SELF_TEX_H, new Color(0x0A111E)));
        g.fillRect(0, 0, SELF_TEX_W, SELF_TEX_H);

        Color accent = rank == 1 ? new Color(0xFFFFD166)
                : rank <= 3 ? new Color(0xFFFFC04D) : new Color(accent(type));
        g.setColor(accent);
        g.fillRect(0, 0, 8, SELF_TEX_H);

        g.setFont(bold().deriveFont(36F));
        String left = "ВЫ: " + rank + "-е место";
        int x = 46;
        int baseline = 68;
        g.setColor(new Color(0xFFA8BBD8));
        g.drawString(left, x, baseline);
        FontMetrics fm = g.getFontMetrics();
        x += fm.stringWidth(left) + 26;

        g.setColor(accent);
        String amount = scoreText(type, score);
        if (epoch != null && !epoch.isBlank()) amount = epoch + " | " + amount;
        g.drawString("· " + amount, x, baseline);

        g.setFont(bold().deriveFont(22F));
        g.setColor(new Color(mix(0xFF5F7FA8, accent(type), 0.32F)));
        String right = switch (type) {
            case LeaderboardPayload.WEALTH -> "баланс глюонов";
            case LeaderboardPayload.ONLINE -> "время в игре";
            default -> "";
        };
        if (!right.isEmpty()) {
            FontMetrics rf = g.getFontMetrics();
            g.drawString(right, SELF_TEX_W - 46 - rf.stringWidth(right), baseline);
        }

        g.dispose();
        return image;
    }

    private static void drawCentered(Graphics2D g, String text, int cx, int baseline) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, baseline);
    }

    private static synchronized Font regular() {
        if (font == null) font = load("/assets/coint_ui/fonts/Inter-Regular.ttf", Font.PLAIN);
        return font;
    }

    private static synchronized Font bold() {
        if (fontBold == null) fontBold = load("/assets/coint_ui/fonts/Inter-SemiBold.ttf", Font.BOLD);
        return fontBold;
    }

    private static Font load(String path, int style) {
        try (InputStream in = LeaderboardRenderer.class.getResourceAsStream(path)) {
            if (in != null) return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(style);
        } catch (Throwable ignored) { }
        return new Font("SansSerif", style, 24);
    }
}
