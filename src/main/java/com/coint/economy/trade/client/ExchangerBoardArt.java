package com.coint.economy.trade.client;

import com.coint.economy.trade.ExchangerBlock;
import com.coint.economy.trade.ExchangerBlockEntity;
import com.coint.economy.trade.TradeBoardGizmo;
import com.coint.ui.client.WalletFormat;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Rich in-world display mounted on the right column of the assembled trading terminal.
 *
 * <p>The whole panel (glass body, cards, icons, animated glow, Tektur text and live values) is
 * painted with Java2D into a 300×750 dynamic texture and drawn as one fullbright quad over the
 * 1×2.5 block screen area. Animated at ~13 fps: breathing border, sliding sheen, scanline,
 * floating motes, pulsing status dot with radar ring, signal bars, oscilloscope pulse, bobbing
 * cube icon, spinning coin glint and count-up transitions for the two numeric values.</p>
 */
public final class ExchangerBoardArt {
    private static final float W = 200.0F;
    private static final float H = 500.0F;
    private static final float BLOCK_W = 1.0F;
    private static final float BLOCK_H = 2.5F;
    private static final float QUAD_Z = 0.004F;
    private static final float S = 1.5F;
    private static final int PW = 300;
    private static final int PH = 750;
    private static final long FRAME_MS = 75L;

    private static final Color ACCENT_GREEN = new Color(0x2FE18A);
    private static final Color ACCENT_CYAN = new Color(0x62D7FF);
    private static final Color GOLD = new Color(0xFFD166);
    private static final Color ORANGE = new Color(0xFF8A3D);
    private static final Color RED = new Color(0xFF6B6B);
    private static final Color MUTED = new Color(0x8FA4C8);
    private static final Color TEXT = new Color(0xEAF0FF);

    private static Font baseRegular;
    private static Font baseBold;
    private static BufferedImage gluonArt;
    private static final Map<Long, BoardTexture> BOARDS = new HashMap<>();

    private ExchangerBoardArt() {}

    public static synchronized void invalidateResources() {
        for (BoardTexture board : BOARDS.values()) {
            try {
                board.texture.close();
            } catch (Throwable ignored) {
                // texture manager may already have released it
            }
        }
        BOARDS.clear();
        baseRegular = null;
        baseBold = null;
        gluonArt = null;
    }

    /* ---------------------------------------------------------------- render */

    public static void render(ExchangerBlockEntity be, float partialTick, PoseStack pose,
                              MultiBufferSource buffer) {
        if (be == null || !ensureFonts()) return;
        BlockState state = be.getBlockState();
        Direction facing = state.hasProperty(ExchangerBlock.FACING)
                ? state.getValue(ExchangerBlock.FACING) : Direction.NORTH;
        Direction right = facing.getCounterClockWise();
        float fx = facing.getStepX();
        float fz = facing.getStepZ();
        float rx = right.getStepX();
        float rz = right.getStepZ();

        // Placement comes from TradeBoardGizmo (live-tunable with
        // /coint econ exchange debugboard ...; stored in config/coint_ui/trade_board.json).
        TradeBoardGizmo.Data gizmo = TradeBoardGizmo.get();
        float rightOffset = gizmo.right;
        float front = gizmo.front;
        float boardWidth = Math.max(0.1F, gizmo.width);
        float boardHeight = Math.max(0.1F, gizmo.height);
        float cx = 0.5F + rx * rightOffset + fx * front;
        float cz = 0.5F + rz * rightOffset + fz * front;
        float cy = 0.5F + gizmo.up;
        float sx = boardWidth / W;
        float sy = boardHeight / H;
        float tx = cx - rx * (boardWidth * 0.5F);
        float ty = cy + boardHeight * 0.5F;
        float tz = cz - rz * (boardWidth * 0.5F);

        Matrix4f local = new Matrix4f(
                rx * sx, 0.0F, rz * sx, 0.0F,
                0.0F, -sy, 0.0F, 0.0F,
                fx, 0.0F, fz, 0.0F,
                tx, ty, tz, 1.0F);
        Matrix4f plane = new Matrix4f(pose.last().pose()).mul(local);

        BoardTexture board = board(be.getBlockPos());
        if (board == null) return;
        long now = System.currentTimeMillis();
        String owner = be.getOwnerName() == null ? "" : be.getOwnerName();
        boolean online = be.isMeOnline();
        long targetGluons = Math.max(0L, be.getGluonBalance());
        long targetGoods = Math.max(0L, be.getGoodsCount());

        boolean fresh = !board.primed;
        boolean dataChanged = fresh || !owner.equals(board.lastOwner)
                || online != board.lastOnline || targetGluons != board.lastGluons
                || targetGoods != board.lastGoods;
        if (fresh) {
            board.primed = true;
            board.owner = owner;
            board.online = online;
            board.lastOwner = owner;
            board.lastOnline = online;
            board.lastGluons = targetGluons;
            board.lastGoods = targetGoods;
            board.gluonsFrom = board.gluonsTo = targetGluons;
            board.goodsFrom = board.goodsTo = targetGoods;
            board.gluonsStart = now - 1000L;
            board.goodsStart = now - 1000L;
        } else {
            if (targetGluons != board.lastGluons) {
                board.gluonsFrom = animValue(board.gluonsFrom, board.gluonsTo,
                        board.gluonsStart, now);
                board.gluonsTo = targetGluons;
                board.gluonsStart = now;
                board.lastGluons = targetGluons;
            }
            if (targetGoods != board.lastGoods) {
                board.goodsFrom = animValue(board.goodsFrom, board.goodsTo,
                        board.goodsStart, now);
                board.goodsTo = targetGoods;
                board.goodsStart = now;
                board.lastGoods = targetGoods;
            }
            board.owner = owner;
            board.online = online;
            board.lastOwner = owner;
            board.lastOnline = online;
        }

        if (dataChanged || now - board.lastPaint >= FRAME_MS) {
            long shownGluons = animValue(board.gluonsFrom, board.gluonsTo,
                    board.gluonsStart, now);
            long shownGoods = animValue(board.goodsFrom, board.goodsTo,
                    board.goodsStart, now);
            paintBoard(board, owner, online, shownGluons, shownGoods, now);
            upload(board);
            board.lastPaint = now;
        }

        VertexConsumer out = buffer.getBuffer(board.renderType);
        vertex(out, plane, 0.0F, 0.0F, 0.0F, 0.0F);
        vertex(out, plane, W, 0.0F, 1.0F, 0.0F);
        vertex(out, plane, W, H, 1.0F, 1.0F);
        vertex(out, plane, 0.0F, H, 0.0F, 1.0F);
    }

    private static void vertex(VertexConsumer out, Matrix4f plane,
                               float x, float y, float u, float v) {
        out.vertex(plane, x, y, QUAD_Z)
                .color(0xFFFFFFFF)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0xF000F0)
                .normal(0.0F, 0.0F, 1.0F)
                .endVertex();
    }

    private static synchronized BoardTexture board(BlockPos pos) {
        long key = pos.asLong();
        BoardTexture existing = BOARDS.get(key);
        if (existing != null) return existing;
        if (BOARDS.size() >= 32) {
            invalidateResources();
            ensureFonts();
        }
        try {
            BoardTexture created = new BoardTexture(key);
            BOARDS.put(key, created);
            return created;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static synchronized boolean ensureFonts() {
        if (baseRegular != null && baseBold != null) return true;
        baseRegular = loadFont("/assets/coint_ui/fonts/Tektur-Regular.ttf");
        baseBold = loadFont("/assets/coint_ui/fonts/Tektur-SemiBold.ttf");
        try (InputStream in = ExchangerBoardArt.class.getResourceAsStream(
                "/assets/coint_ui/textures/gui/design/gluon.png")) {
            if (in != null) gluonArt = javax.imageio.ImageIO.read(in);
        } catch (Throwable ignored) {
            gluonArt = null;
        }
        return baseRegular != null && baseBold != null;
    }

    private static Font loadFont(String path) {
        try (InputStream in = ExchangerBoardArt.class.getResourceAsStream(path)) {
            if (in != null) return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (Throwable ignored) {
            // fall back below
        }
        return new Font("SansSerif", Font.PLAIN, 12);
    }

    private static void upload(BoardTexture board) {
        board.image.getRGB(0, 0, PW, PH, board.argb, 0, PW);
        NativeImage pixels = board.texture.getPixels();
        if (pixels == null) return;
        for (int y = 0; y < PH; y++) {
            int row = y * PW;
            for (int x = 0; x < PW; x++) {
                int c = board.argb[row + x];
                // BufferedImage ARGB -> NativeImage ABGR (RGBA byte order)
                int abgr = (c & 0xFF000000) | ((c & 0xFF) << 16)
                        | (c & 0xFF00) | ((c >> 16) & 0xFF);
                pixels.setPixelRGBA(x, y, abgr);
            }
        }
        board.texture.upload();
    }

    private static long animValue(long from, long to, long start, long now) {
        float p = Math.min(1.0F, Math.max(0.0F, (now - start) / 650.0F));
        float eased = 1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p);
        return Math.round(from + (to - from) * (double) eased);
    }

    private static RenderType createType(ResourceLocation textureId) {
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(BoardShards.entityTranslucentShader())
                .setTextureState(new RenderStateShard.TextureStateShard(textureId, false, false))
                .setTransparencyState(BoardShards.translucent())
                .setCullState(BoardShards.noCull())
                .setDepthTestState(BoardShards.lequal())
                .setLightmapState(BoardShards.lightmap())
                .setOverlayState(BoardShards.overlay())
                .setWriteMaskState(BoardShards.colorDepthWrite())
                .createCompositeState(true);
        return RenderType.create("coint_trade_board_" + Integer.toHexString(textureId.hashCode()),
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                256, true, false, state);
    }

    /* -------------------------------------------------------------- painting */

    private static void paintBoard(BoardTexture board, String owner, boolean online,
                                   long gluons, long goods, long now) {
        BufferedImage image = board.image;
        Graphics2D g = image.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.setColor(new Color(0, 0, 0, 0));
        g.fillRect(0, 0, PW, PH);
        g.setComposite(AlphaComposite.SrcOver);
        g.scale(S, S);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        float t = (now % 1_000_000L) / 1000.0F;
        Color accent = online ? ACCENT_GREEN : ACCENT_CYAN;
        Color status = online ? ACCENT_GREEN : RED;

        // Full-bleed panel silhouette + clipped interior.
        RoundRectangle2D panel = new RoundRectangle2D.Float(1.5F, 1.5F, W - 3F, H - 3F, 18F, 18F);
        g.setPaint(new GradientPaint(0F, 0F, new Color(0x0C2237), 0F, H, new Color(0x030812)));
        g.fill(panel);
        g.setPaint(new RadialGradientPaint(160F, 36F, 95F, new float[]{0F, 1F},
                new Color[]{withAlpha(accent, online ? 38 : 28), withAlpha(accent, 0)}));
        g.fill(panel);
        g.setPaint(new RadialGradientPaint(30F, 448F, 110F, new float[]{0F, 1F},
                new Color[]{new Color(255, 138, 61, 18), new Color(255, 138, 61, 0)}));
        g.fill(panel);

        ShapeClip clip = new ShapeClip(g, panel);
        // dotted matrix background
        g.setColor(new Color(160, 200, 255, 14));
        for (float gy = 12F; gy < 490F; gy += 14F) {
            for (float gx = 12F; gx < 194F; gx += 14F) {
                g.fill(new Ellipse2D.Float(gx, gy, 0.9F, 0.9F));
            }
        }

        // floating ambient motes
        for (int i = 0; i < 11; i++) {
            float mx = 14F + ((i * 53 + 19) % 170);
            float speed = 6.0F + (i % 4) * 2.1F;
            float range = 410F;
            float my = 476F - ((t * speed + i * 47F) % range);
            float twinkle = 0.5F + 0.5F * (float) Math.sin(t * 1.7D + i * 1.31D);
            float r = 0.55F + (i % 3) * 0.28F;
            g.setColor(withAlpha(accent, Math.round(22 + 78 * twinkle)));
            g.fill(new Ellipse2D.Float(mx - r, my - r, r * 2F, r * 2F));
        }

        paintHeader(g, accent, t);
        paintCards(g, accent, status, owner, online, gluons, goods, t);

        // footer divider + brand + activity dots (the only COINT MARKET label)
        g.setPaint(new GradientPaint(16F, 471.5F, withAlpha(accent, 0),
                100F, 471.5F, withAlpha(accent, 110)));
        g.fill(new java.awt.geom.Rectangle2D.Float(16F, 471.2F, 168F, 0.6F));
        g.setPaint(new GradientPaint(100F, 471.5F, withAlpha(accent, 110),
                184F, 471.5F, withAlpha(accent, 0)));
        g.fill(new java.awt.geom.Rectangle2D.Float(16F, 471.2F, 168F, 0.6F));
        drawSpaced(g, "COINT MARKET", 16F, 487.5F, true, 6.1F, 0.95F,
                new Color(158, 182, 214, 190));
        for (int i = 0; i < 4; i++) {
            float a = Math.max(0F, (float) Math.sin(t * 2.4D - i * 0.8D));
            float r = 1.1F + 0.5F * a;
            float dx = 158F + i * 6F;
            g.setColor(withAlpha(accent, Math.round(48 + 170 * a)));
            g.fill(new Ellipse2D.Float(dx - r, 485.8F - r, r * 2F, r * 2F));
        }

        // sliding sheen + travelling scanline (clipped by panel shape)
        float sheenX = -46F + ((t * 30F) % 300F);
        g.setPaint(new GradientPaint(sheenX, 0F, new Color(255, 255, 255, 0),
                sheenX + 26F, 0F, new Color(255, 255, 255, 20)));
        g.fill(new java.awt.geom.Rectangle2D.Float(sheenX, 2F, 26F, H - 4F));
        g.setPaint(new GradientPaint(sheenX + 26F, 0F, new Color(255, 255, 255, 20),
                sheenX + 52F, 0F, new Color(255, 255, 255, 0)));
        g.fill(new java.awt.geom.Rectangle2D.Float(sheenX + 26F, 2F, 26F, H - 4F));

        float scanY = 88F + ((t * 26F) % 392F);
        g.setPaint(new GradientPaint(0F, scanY - 10F, withAlpha(accent, 0),
                0F, scanY, withAlpha(accent, 22)));
        g.fill(new java.awt.geom.Rectangle2D.Float(5F, scanY - 10F, W - 10F, 10F));
        g.setPaint(new GradientPaint(0F, scanY, withAlpha(accent, 22),
                0F, scanY + 10F, withAlpha(accent, 0)));
        g.fill(new java.awt.geom.Rectangle2D.Float(5F, scanY, W - 10F, 10F));
        g.setColor(withAlpha(accent, 95));
        g.fill(new java.awt.geom.Rectangle2D.Float(5F, scanY, W - 10F, 0.9F));
        clip.close();

        // neon border + corner brackets
        int borderAlpha = online
                ? 170 + Math.round(48 * (0.5F + 0.5F * (float) Math.sin(t * 1.9D)))
                : 120;
        g.setStroke(new BasicStroke(4.5F));
        g.setColor(withAlpha(accent, 22));
        g.draw(panel);
        g.setStroke(new BasicStroke(1.6F));
        g.setColor(withAlpha(accent, borderAlpha));
        g.draw(panel);
        g.setStroke(new BasicStroke(0.7F));
        g.setColor(withAlpha(accent, 54));
        g.draw(new RoundRectangle2D.Float(5.2F, 5.2F, W - 10.4F, H - 10.4F, 12F, 12F));
        g.setColor(new Color(205, 255, 235, 235));
        g.setStroke(new BasicStroke(2.0F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        drawCorner(g, 2.4F, 2.4F, 1F, 1F);
        drawCorner(g, W - 2.4F, 2.4F, -1F, 1F);
        drawCorner(g, 2.4F, H - 2.4F, 1F, -1F);
        drawCorner(g, W - 2.4F, H - 2.4F, -1F, -1F);

        g.dispose();
    }

    private static void paintHeader(Graphics2D g, Color accent, float t) {
        // title (no duplicated COINT MARKET here; the brand lives in the footer only)
        Font title = font(true, 17.5F);
        g.setFont(title);
        g.setColor(new Color(0, 0, 0, 130));
        g.drawString("ТОРГОВЫЙ", 17.0F, 31.2F);
        g.drawString("АВТОМАТ", 17.0F, 51.2F);
        g.setPaint(new GradientPaint(16F, 16F, new Color(0xF6FBFF), 16F, 34F,
                new Color(0xB7D9FF)));
        g.drawString("ТОРГОВЫЙ", 16F, 30F);
        g.setPaint(new GradientPaint(16F, 36F, new Color(0xFFF7D9), 16F, 54F,
                new Color(0xFFD166)));
        g.drawString("АВТОМАТ", 16F, 50F);

        // thin animated oscilloscope line under the title
        Path2D wave = new Path2D.Float();
        for (int x = 16; x <= 132; x += 2) {
            float y = 70F + 2.8F * (float) Math.sin(x * 0.145F + t * 3.1D)
                    + 1.3F * (float) Math.sin(x * 0.34F - t * 4.4D);
            if (x == 16) wave.moveTo(x, y);
            else wave.lineTo(x, y);
        }
        g.setStroke(new BasicStroke(2.4F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(accent, 45));
        g.draw(wave);
        g.setStroke(new BasicStroke(0.85F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(accent, 205));
        g.draw(wave);
        float dotX = 16F + ((t * 24F) % 116F);
        float dotY = 70F + 2.8F * (float) Math.sin(dotX * 0.145F + t * 3.1D)
                + 1.3F * (float) Math.sin(dotX * 0.34F - t * 4.4D);
        g.setColor(new Color(225, 255, 240, 230));
        g.fill(new Ellipse2D.Float(dotX - 1.1F, dotY - 1.1F, 2.2F, 2.2F));

        // divider under the header
        g.setPaint(new GradientPaint(16F, 84.5F, withAlpha(accent, 0),
                100F, 84.5F, withAlpha(accent, 95)));
        g.fill(new java.awt.geom.Rectangle2D.Float(16F, 84.2F, 84F, 0.7F));
        g.setPaint(new GradientPaint(100F, 84.5F, withAlpha(accent, 95),
                184F, 84.5F, withAlpha(accent, 0)));
        g.fill(new java.awt.geom.Rectangle2D.Float(100F, 84.2F, 84F, 0.7F));

        paintGluonEmblem(g, 171F, 38F, 31F, 35F, accent, t);
    }

    private static void paintCards(Graphics2D g, Color accent, Color status,
                                   String owner, boolean online, long gluons,
                                   long goods, float t) {
        // ---- owner card -----------------------------------------------------
        drawCard(g, 12F, 94F, 176F, 80F, accent);
        drawBadge(g, 20F, 104F, 22F, accent);
        drawUserIcon(g, 31F, 115F, accent);
        drawSpaced(g, "ВЛАДЕЛЕЦ", 49F, 115F, true, 6.2F, 0.8F, MUTED);
        String ownerText = owner == null || owner.isBlank() ? "—" : owner;
        drawFit(g, ownerText, 20F, 158F, true, 16.5F, 10.5F, 158F,
                new GradientPaint(20F, 138F, new Color(0xFFF9E4), 20F, 160F,
                        new Color(0xFFD166)));
        paintCardBars(g, 152F, 158F, accent, t, 5);

        // ---- ME status card -------------------------------------------------
        drawCard(g, 12F, 182F, 176F, 86F, status);
        drawBadge(g, 20F, 192F, 22F, status);
        drawNetworkIcon(g, 31F, 203F, status);
        drawSpaced(g, "СТАТУС МЭ СЕТИ", 49F, 203F, true, 6.2F, 0.8F, MUTED);

        float px = 20F, py = 214F, pw = 160F, ph = 42F;
        float pulse = 0.5F + 0.5F * (float) Math.sin(t * 3.4D);
        g.setPaint(new GradientPaint(px, py, online
                ? new Color(0x0F3528) : new Color(0x34151A),
                px, py + ph, online ? new Color(0x081C16) : new Color(0x1D0B0F)));
        g.fill(new RoundRectangle2D.Float(px, py, pw, ph, 16F, 16F));
        g.setStroke(new BasicStroke(1.1F));
        g.setColor(withAlpha(status, online ? Math.round(150 + 90 * pulse) : 150));
        g.draw(new RoundRectangle2D.Float(px, py, pw, ph, 16F, 16F));
        g.setStroke(new BasicStroke(0.5F));
        g.setColor(withAlpha(status, 45));
        g.draw(new RoundRectangle2D.Float(px + 2.2F, py + 2.2F, pw - 4.4F, ph - 4.4F,
                12F, 12F));

        float dotX = px + 18F;
        float dotY = py + ph * 0.5F;
        if (online) {
            float phase = (t * 0.72F) % 1F;
            float ring = 4.5F + phase * 9F;
            g.setStroke(new BasicStroke(0.9F));
            g.setColor(withAlpha(status, Math.round((1F - phase) * 150F)));
            g.draw(new Ellipse2D.Float(dotX - ring, dotY - ring, ring * 2F, ring * 2F));
            g.setPaint(new RadialGradientPaint(dotX, dotY, 10F + 3F * pulse,
                    new float[]{0F, 1F}, new Color[]{
                    withAlpha(status, Math.round(70 + 40 * pulse)),
                    withAlpha(status, 0)}));
            g.fill(new Ellipse2D.Float(dotX - 13F, dotY - 13F, 26F, 26F));
        }
        g.setColor(status);
        g.fill(new Ellipse2D.Float(dotX - 3.8F, dotY - 3.8F, 7.6F, 7.6F));
        g.setColor(new Color(255, 255, 255, 195));
        g.fill(new Ellipse2D.Float(dotX - 1.5F, dotY - 1.5F, 3.0F, 3.0F));

        drawFit(g, online ? "Online" : "Offline", px + 33F, py + 26.5F, true, 14.5F,
                10.5F, 74F, new GradientPaint(px, py + 12F, online
                ? new Color(0xB8FFD9) : new Color(0xFFC5C5),
                px, py + 30F, online ? new Color(0x2FE18A) : new Color(0xFF6B6B)));

        // signal bars
        float barBase = py + ph - 9F;
        for (int i = 0; i < 4; i++) {
            float level = online
                    ? 0.38F + 0.62F * (0.5F + 0.5F
                    * (float) Math.sin(t * 2.6D + i * 0.9D))
                    : 0.24F + 0.07F * i;
            float bh = 5F + 17F * level;
            g.setPaint(new GradientPaint(0F, barBase - bh, withAlpha(status, 235),
                    0F, barBase, withAlpha(status, online ? 120 : 70)));
            g.fill(new RoundRectangle2D.Float(px + pw - 28F + i * 5.6F, barBase - bh,
                    3.4F, bh, 2.4F, 2.4F));
        }

        // ---- gluons card ----------------------------------------------------
        drawCard(g, 12F, 276F, 176F, 92F, GOLD);
        drawBadge(g, 20F, 286F, 22F, GOLD);
        drawGluonImage(g, 31F, 297F, 16F, 18F);
        drawSpaced(g, "КОЛ-ВО ГЛЮОНОВ", 49F, 297F, true, 6.2F, 0.8F, MUTED);
        drawFit(g, WalletFormat.format(gluons), 20F, 344F, true, 24F, 13F, 116F,
                new GradientPaint(20F, 322F, new Color(0xFFF4C4), 20F, 348F,
                        new Color(0xFFAE36)));
        paintCardBars(g, 20F, 359F, GOLD, t, 8);
        paintGluonEmblem(g, 164F, 331F, 31F, 35F, ACCENT_CYAN, t);

        // ---- goods card -----------------------------------------------------
        drawCard(g, 12F, 376F, 176F, 92F, ACCENT_CYAN);
        drawBadge(g, 20F, 386F, 22F, ACCENT_CYAN);
        drawSmallCube(g, 31F, 397F, 6.4F, ACCENT_CYAN);
        drawSpaced(g, "КОЛ-ВО ТОВАРА", 49F, 397F, true, 6.2F, 0.8F, MUTED);
        drawFit(g, group(goods), 20F, 444F, true, 24F, 13F, 116F,
                new GradientPaint(20F, 422F, new Color(0xE9FBFF), 20F, 448F,
                        new Color(0x45B8F0)));
        paintCardBars(g, 20F, 459F, ACCENT_CYAN, t, 8);
        paintBigCube(g, 164F, 430F + 1.2F * (float) Math.sin(t * 1.6D), 16F, t);
    }

    /** Draws the COINT Gluon.png artwork centered at the given point. */
    private static void drawGluonImage(Graphics2D g, float cx, float cy, float w, float h) {
        if (gluonArt == null) {
            diamond(g, cx, cy, Math.min(w, h) * 0.42F, ACCENT_CYAN);
            return;
        }
        Object old = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int x = Math.round(cx - w * 0.5F);
        int y = Math.round(cy - h * 0.5F);
        int iw = Math.max(1, Math.round(w));
        int ih = Math.max(1, Math.round(h));
        g.drawImage(gluonArt, x, y, iw, ih, null);
        if (old != null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, old);
    }

    /** Gluon.png emblem with a soft blue halo, orbiting highlight and sparkle. */
    private static void paintGluonEmblem(Graphics2D g, float cx, float cy, float w, float h,
                                         Color accent, float t) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(t * 2.6D);
        float radius = Math.max(w, h) * 0.72F;
        g.setPaint(new RadialGradientPaint(cx, cy, w * 0.95F, new float[]{0F, 1F},
                new Color[]{new Color(59, 168, 255, Math.round(52 + 26 * pulse)),
                        new Color(59, 168, 255, 0)}));
        g.fill(new Ellipse2D.Float(cx - w * 0.95F, cy - w * 0.95F,
                w * 1.9F, w * 1.9F));
        g.setStroke(new BasicStroke(0.9F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(150, 225, 255, 145));
        g.draw(new Arc2D.Float(cx - radius, cy - radius, radius * 2F, radius * 2F,
                (t * 55F) % 360F, 72F, Arc2D.OPEN));
        g.setColor(withAlpha(accent, 115));
        g.draw(new Arc2D.Float(cx - radius, cy - radius, radius * 2F, radius * 2F,
                (t * 55F + 180F) % 360F, 44F, Arc2D.OPEN));
        drawGluonImage(g, cx, cy, w, h);
        float ang = t * 1.35F;
        float sx = cx + (float) Math.cos(ang) * radius * 0.95F;
        float sy = cy + (float) Math.sin(ang) * radius * 0.95F;
        float sr = 1.4F + 1.2F * pulse;
        g.setColor(new Color(235, 250, 255, Math.round(170 + 70 * pulse)));
        g.setStroke(new BasicStroke(0.55F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Float(sx - sr, sy, sx + sr, sy));
        g.draw(new java.awt.geom.Line2D.Float(sx, sy - sr, sx, sy + sr));
    }

    private static void diamond(Graphics2D g, float cx, float cy, float r, Color color) {
        Path2D d = new Path2D.Float();
        d.moveTo(cx, cy - r);
        d.lineTo(cx + r * 0.78F, cy);
        d.lineTo(cx, cy + r);
        d.lineTo(cx - r * 0.78F, cy);
        d.closePath();
        g.setColor(color);
        g.fill(d);
    }

    /* -------------------------------------------------------------- shapes */

    private static void drawCard(Graphics2D g, float x, float y, float w, float h,
                                 Color accent) {
        RoundRectangle2D shape = new RoundRectangle2D.Float(x, y, w, h, 16F, 16F);
        g.setPaint(new GradientPaint(x, y, new Color(0x10263C), x, y + h,
                new Color(0x071424)));
        g.fill(shape);
        g.setPaint(new GradientPaint(x, y, new Color(255, 255, 255, 16),
                x, y + 28F, new Color(255, 255, 255, 0)));
        g.fill(shape);
        g.setStroke(new BasicStroke(0.85F));
        g.setColor(withAlpha(accent, 66));
        g.draw(shape);
        g.setStroke(new BasicStroke(0.55F));
        g.setColor(new Color(255, 255, 255, 28));
        g.draw(new java.awt.geom.Line2D.Float(x + 10F, y + 1.2F, x + w - 10F, y + 1.2F));
    }

    private static void drawBadge(Graphics2D g, float x, float y, float size, Color accent) {
        g.setColor(withAlpha(accent, 26));
        g.fill(new RoundRectangle2D.Float(x, y, size, size, 12F, 12F));
        g.setStroke(new BasicStroke(0.7F));
        g.setColor(withAlpha(accent, 105));
        g.draw(new RoundRectangle2D.Float(x, y, size, size, 12F, 12F));
    }

    private static void drawUserIcon(Graphics2D g, float cx, float cy, Color accent) {
        g.setColor(withAlpha(accent, 235));
        g.fill(new Ellipse2D.Float(cx - 2.8F, cy - 5.2F, 5.6F, 5.6F));
        g.fill(new RoundRectangle2D.Float(cx - 5.2F, cy - 0.4F, 10.4F, 5.2F, 5F, 5F));
    }

    private static void drawNetworkIcon(Graphics2D g, float cx, float cy, Color accent) {
        g.setColor(withAlpha(accent, 170));
        g.setStroke(new BasicStroke(0.8F));
        g.draw(new java.awt.geom.Line2D.Float(cx, cy - 4.2F, cx - 4.2F, cy + 3.6F));
        g.draw(new java.awt.geom.Line2D.Float(cx, cy - 4.2F, cx + 4.2F, cy + 3.6F));
        g.draw(new java.awt.geom.Line2D.Float(cx - 4.2F, cy + 3.6F, cx + 4.2F, cy + 3.6F));
        g.setColor(withAlpha(accent, 245));
        g.fill(new Ellipse2D.Float(cx - 2.0F, cy - 6.0F, 4.0F, 4.0F));
        g.fill(new Ellipse2D.Float(cx - 6.2F, cy + 1.8F, 4.0F, 4.0F));
        g.fill(new Ellipse2D.Float(cx + 2.2F, cy + 1.8F, 4.0F, 4.0F));
    }

    private static void drawSmallCoin(Graphics2D g, float cx, float cy, float r, float t) {
        g.setPaint(new GradientPaint(cx - r, cy - r, new Color(0xFFE7A8),
                cx + r, cy + r, new Color(0xD77A24)));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2F, r * 2F));
        g.setColor(new Color(0x0B1A29));
        g.fill(new Ellipse2D.Float(cx - r + 1.4F, cy - r + 1.4F, r * 2F - 2.8F, r * 2F - 2.8F));
        g.setColor(new Color(0x7DFFE2));
        Path2D d = new Path2D.Float();
        d.moveTo(cx, cy - r * 0.52F);
        d.lineTo(cx + r * 0.52F, cy);
        d.lineTo(cx, cy + r * 0.52F);
        d.lineTo(cx - r * 0.52F, cy);
        d.closePath();
        g.fill(d);
    }

    private static void drawSmallCube(Graphics2D g, float cx, float cy, float r, Color accent) {
        float dx = r * 0.86F;
        Path2D top = new Path2D.Float();
        top.moveTo(cx, cy - r);
        top.lineTo(cx + dx, cy - r * 0.5F);
        top.lineTo(cx, cy);
        top.lineTo(cx - dx, cy - r * 0.5F);
        top.closePath();
        g.setColor(withAlpha(accent, 235));
        g.fill(top);
        Path2D left = new Path2D.Float();
        left.moveTo(cx - dx, cy - r * 0.5F);
        left.lineTo(cx, cy);
        left.lineTo(cx, cy + r);
        left.lineTo(cx - dx, cy + r * 0.5F);
        left.closePath();
        g.setColor(new Color(0x2B8FD8));
        g.fill(left);
        Path2D right = new Path2D.Float();
        right.moveTo(cx + dx, cy - r * 0.5F);
        right.lineTo(cx, cy);
        right.lineTo(cx, cy + r);
        right.lineTo(cx + dx, cy + r * 0.5F);
        right.closePath();
        g.setColor(new Color(0x1B6EB2));
        g.fill(right);
    }

    private static void paintCardBars(Graphics2D g, float x, float baseline, Color color,
                                      float t, int count) {
        for (int i = 0; i < count; i++) {
            float level = 0.35F + 0.65F * (0.5F + 0.5F
                    * (float) Math.sin(t * 2.1D + i * 0.7D));
            float bh = 1.8F + 4.6F * level;
            g.setColor(withAlpha(color, 55 + Math.round(50 * level)));
            g.fill(new RoundRectangle2D.Float(x + i * 3.6F, baseline - bh, 2.0F, bh,
                    1.4F, 1.4F));
        }
    }

    private static void paintBigCoin(Graphics2D g, float cx, float cy, float r,
                                     Color accent, float t) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(t * 2.6D);

        // soft gold halo
        g.setPaint(new RadialGradientPaint(cx, cy, r * 2.0F, new float[]{0F, 1F},
                new Color[]{new Color(255, 186, 72, 48), new Color(255, 186, 72, 0)}));
        g.fill(new Ellipse2D.Float(cx - r * 2F, cy - r * 2F, r * 4F, r * 4F));

        // rotating accent orbit
        g.setStroke(new BasicStroke(1.0F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 220, 150, 135));
        g.draw(new Arc2D.Float(cx - r - 2.6F, cy - r - 2.6F, (r + 2.6F) * 2F,
                (r + 2.6F) * 2F, (t * 55F) % 360F, 68F, Arc2D.OPEN));
        g.setColor(withAlpha(accent, 115));
        g.draw(new Arc2D.Float(cx - r - 2.6F, cy - r - 2.6F, (r + 2.6F) * 2F,
                (r + 2.6F) * 2F, (t * 55F + 180F) % 360F, 44F, Arc2D.OPEN));

        // gold rim + dark inner face
        g.setPaint(new GradientPaint(cx - r, cy - r, new Color(0xFFEDB8),
                cx + r, cy + r, new Color(0xC96A1E)));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2F, r * 2F));
        g.setPaint(new GradientPaint(cx - r, cy - r, new Color(0x1D3852),
                cx + r, cy + r, new Color(0x081524)));
        g.fill(new Ellipse2D.Float(cx - r + 2.5F, cy - r + 2.5F,
                r * 2F - 5F, r * 2F - 5F));
        g.setStroke(new BasicStroke(0.7F));
        g.setColor(new Color(255, 255, 255, 95));
        g.draw(new Arc2D.Float(cx - r + 3.4F, cy - r + 3.4F, r * 2F - 6.8F,
                r * 2F - 6.8F, 40F, 105F, Arc2D.OPEN));

        // diamond emblem
        float d = r * 0.52F;
        Path2D diamond = new Path2D.Float();
        diamond.moveTo(cx, cy - d);
        diamond.lineTo(cx + d * 0.78F, cy);
        diamond.lineTo(cx, cy + d);
        diamond.lineTo(cx - d * 0.78F, cy);
        diamond.closePath();
        g.setPaint(new GradientPaint(cx, cy - d, new Color(0xC8FFF0),
                cx, cy + d, new Color(0x2FC79A)));
        g.fill(diamond);
        g.setStroke(new BasicStroke(0.6F));
        g.setColor(new Color(230, 255, 250, 190));
        g.draw(diamond);
        float core = d * 0.34F;
        g.setColor(withAlpha(new Color(0xFFFFFF), Math.round(170 + 70 * pulse)));
        Path2D coreShape = new Path2D.Float();
        coreShape.moveTo(cx, cy - core);
        coreShape.lineTo(cx + core * 0.78F, cy);
        coreShape.lineTo(cx, cy + core);
        coreShape.lineTo(cx - core * 0.78F, cy);
        coreShape.closePath();
        g.fill(coreShape);

        // rotating sparkle
        float ang = t * 1.35F;
        float sx = cx + (float) Math.cos(ang) * r * 0.82F;
        float sy = cy + (float) Math.sin(ang) * r * 0.82F;
        float sr = 1.4F + 1.2F * pulse;
        g.setColor(new Color(255, 255, 255, Math.round(170 + 70 * pulse)));
        g.setStroke(new BasicStroke(0.55F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Float(sx - sr, sy, sx + sr, sy));
        g.draw(new java.awt.geom.Line2D.Float(sx, sy - sr, sx, sy + sr));
    }

    private static void paintBigCube(Graphics2D g, float cx, float cy, float r, float t) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(t * 2.2D);
        g.setPaint(new RadialGradientPaint(cx, cy, r * 1.9F, new float[]{0F, 1F},
                new Color[]{withAlpha(ACCENT_CYAN, Math.round(46 + 28 * pulse)),
                        withAlpha(ACCENT_CYAN, 0)}));
        g.fill(new Ellipse2D.Float(cx - r * 1.9F, cy - r * 1.9F,
                r * 3.8F, r * 3.8F));

        float dx = r * 0.86F;
        Path2D left = new Path2D.Float();
        left.moveTo(cx - dx, cy - r * 0.5F);
        left.lineTo(cx, cy);
        left.lineTo(cx, cy + r);
        left.lineTo(cx - dx, cy + r * 0.5F);
        left.closePath();
        g.setPaint(new GradientPaint(cx - dx, cy, new Color(0x2A7FC4),
                cx, cy + r, new Color(0x123F70)));
        g.fill(left);

        Path2D right = new Path2D.Float();
        right.moveTo(cx + dx, cy - r * 0.5F);
        right.lineTo(cx, cy);
        right.lineTo(cx, cy + r);
        right.lineTo(cx + dx, cy + r * 0.5F);
        right.closePath();
        g.setPaint(new GradientPaint(cx, cy, new Color(0x1A5E98),
                cx + dx, cy + r, new Color(0x0C2C52)));
        g.fill(right);

        Path2D top = new Path2D.Float();
        top.moveTo(cx, cy - r);
        top.lineTo(cx + dx, cy - r * 0.5F);
        top.lineTo(cx, cy);
        top.lineTo(cx - dx, cy - r * 0.5F);
        top.closePath();
        g.setPaint(new GradientPaint(cx, cy - r, new Color(0xBDF1FF),
                cx, cy, new Color(0x56C4F5)));
        g.fill(top);

        g.setStroke(new BasicStroke(0.75F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(new Color(0xD9F8FF), Math.round(150 + 70 * pulse)));
        g.draw(top);
        g.draw(left);
        g.draw(right);
        g.setColor(new Color(225, 255, 255, 200));
        g.setStroke(new BasicStroke(0.6F));
        g.draw(new java.awt.geom.Line2D.Float(cx, cy, cx, cy + r * 0.96F));
    }

    private static void drawSpaced(Graphics2D g, String text, float x, float baseline,
                                   boolean bold, float size, float tracking, Color color) {
        Font f = font(bold, size);
        g.setFont(f);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        float cx = x;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            g.drawString(ch, cx, baseline);
            cx += fm.stringWidth(ch) + tracking;
        }
    }

    private static void drawFit(Graphics2D g, String text, float x, float baseline,
                                boolean bold, float size, float minSize,
                                float maxWidth, Paint paint) {
        if (text == null || text.isEmpty()) return;
        Font f = font(bold, size);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        float width = fm.stringWidth(text);
        if (width > maxWidth) {
            float scaled = Math.max(minSize, size * maxWidth / width);
            if (scaled < size - 0.01F) {
                f = font(bold, scaled);
                g.setFont(f);
                fm = g.getFontMetrics();
            }
            text = ellipsize(fm, text, maxWidth);
        }
        g.setColor(new Color(0, 0, 0, 130));
        g.drawString(text, x + 0.8F, baseline + 1.1F);
        g.setPaint(paint);
        g.drawString(text, x, baseline);
    }

    private static String ellipsize(FontMetrics fm, String text, float maxWidth) {
        if (fm.stringWidth(text) <= maxWidth) return text;
        String suffix = "\u2026";
        int end = text.length();
        while (end > 1 && fm.stringWidth(text.substring(0, end) + suffix) > maxWidth) {
            end--;
        }
        return text.substring(0, end) + suffix;
    }

    private static void drawCorner(Graphics2D g, float x, float y, float dx, float dy) {
        g.draw(new java.awt.geom.Line2D.Float(x, y, x + dx * 16F, y));
        g.draw(new java.awt.geom.Line2D.Float(x, y, x, y + dy * 16F));
    }

    private static Font font(boolean bold, float size) {
        Font base = bold ? baseBold : baseRegular;
        if (base == null) base = new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, 12);
        return base.deriveFont(size);
    }

    private static Color withAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(),
                Math.max(0, Math.min(255, alpha)));
    }

    private static String group(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    private static final class ShapeClip {
        private final Graphics2D g;

        ShapeClip(Graphics2D g, java.awt.Shape shape) {
            this.g = g;
            g.clip(shape);
        }

        void close() {
            g.setClip(null);
        }
    }

    private static final class BoardTexture {
        final BufferedImage image = new BufferedImage(PW, PH, BufferedImage.TYPE_INT_ARGB);
        final int[] argb = new int[PW * PH];
        final DynamicTexture texture;
        final RenderType renderType;
        long lastPaint;
        boolean primed;
        String owner = "";
        boolean online;
        String lastOwner = "\u0000";
        boolean lastOnline;
        long lastGluons = Long.MIN_VALUE;
        long lastGoods = Long.MIN_VALUE;
        long gluonsFrom;
        long gluonsTo;
        long gluonsStart;
        long goodsFrom;
        long goodsTo;
        long goodsStart;

        BoardTexture(long key) {
            NativeImage pixels = new NativeImage(PW, PH, false);
            this.texture = new DynamicTexture(pixels);
            ResourceLocation id = new ResourceLocation("coint_economy",
                    "dynamic/trade_board_" + Long.toUnsignedString(key));
            Minecraft.getInstance().getTextureManager().register(id, texture);
            this.renderType = createType(id);
        }
    }

    /** Exposes protected render-state shards for the board's custom unlit render type. */
    private static final class BoardShards extends RenderStateShard {
        private BoardShards() {
            super("coint_trade_board_shards", () -> {}, () -> {});
        }

        /**
         * Vanilla translucent entity shader; Iris/Oculus overrides it with its own program when
         * shaders are active, unlike Forge's custom unlit shader.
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

        static RenderStateShard.WriteMaskStateShard colorDepthWrite() {
            return COLOR_DEPTH_WRITE;
        }
    }
}
