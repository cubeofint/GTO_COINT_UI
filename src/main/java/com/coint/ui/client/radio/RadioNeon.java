package com.coint.ui.client.radio;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/** Soft radial neon glow used behind the radio logo. */
final class RadioNeon {
    private static ResourceLocation texture;
    private static ResourceLocation ringTexture;

    private RadioNeon() {
    }

    static void drawRing(GuiGraphics g, int cx, int cy, int radius, int accent, float alpha) {
        if (radius <= 0 || alpha <= 0.01F) return;
        ResourceLocation tex = ring();
        if (tex == null) return;

        float r = ((accent >> 16) & 0xFF) / 255F;
        float gr = ((accent >> 8) & 0xFF) / 255F;
        float b = (accent & 0xFF) / 255F;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(r, gr, b, Math.min(1F, alpha));
        drawTexture(g, tex, cx - radius, cy - radius, radius * 2, radius * 2);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private static ResourceLocation ring() {
        if (ringTexture != null) return ringTexture;
        try {
            int size = 128;
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float c = size / 2F;
            g.setPaint(new RadialGradientPaint(c, c, c,
                    new float[]{0F, 0.56F, 0.70F, 0.78F, 0.86F, 1F},
                    new Color[]{new Color(255, 255, 255, 0), new Color(255, 255, 255, 0),
                            new Color(255, 255, 255, 90), new Color(255, 255, 255, 235),
                            new Color(255, 255, 255, 70), new Color(255, 255, 255, 0)},
                    MultipleGradientPaint.CycleMethod.NO_CYCLE));
            g.fillRect(0, 0, size, size);
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture dynamic = new DynamicTexture(nativeImage);
            ringTexture = new ResourceLocation("coint_ui", "radio/ring");
            Minecraft.getInstance().getTextureManager().register(ringTexture, dynamic);
            return ringTexture;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[RADIO] ring texture failed: {}", t.toString());
            return null;
        }
    }

    static void draw(GuiGraphics g, int cx, int cy, int radius, int accent, float alpha) {
        if (radius <= 0 || alpha <= 0.01F) return;
        ResourceLocation tex = texture();
        if (tex == null) return;

        float r = ((accent >> 16) & 0xFF) / 255F;
        float gr = ((accent >> 8) & 0xFF) / 255F;
        float b = (accent & 0xFF) / 255F;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(r, gr, b, Math.min(1F, alpha));
        drawTexture(g, tex, cx - radius, cy - radius, radius * 2, radius * 2);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
    }

    private static ResourceLocation texture() {
        if (texture != null) return texture;
        try {
            int size = 128;
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float c = size / 2F;
            g.setPaint(new RadialGradientPaint(c, c, c, new float[]{0F, 0.32F, 0.62F, 1F},
                    new Color[]{new Color(255, 255, 255, 220), new Color(255, 255, 255, 120),
                            new Color(255, 255, 255, 36), new Color(255, 255, 255, 0)},
                    MultipleGradientPaint.CycleMethod.NO_CYCLE));
            g.fillRect(0, 0, size, size);
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
            DynamicTexture dynamic = new DynamicTexture(nativeImage);
            texture = new ResourceLocation("coint_ui", "radio/glow");
            Minecraft.getInstance().getTextureManager().register(texture, dynamic);
            return texture;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[RADIO] glow texture failed: {}", t.toString());
            return null;
        }
    }

    private static void drawTexture(GuiGraphics g, ResourceLocation tex,
                                    int x, int y, int w, int h) {
        RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, tex);
        org.joml.Matrix4f matrix = g.pose().last().pose();
        com.mojang.blaze3d.vertex.BufferBuilder buffer =
                com.mojang.blaze3d.vertex.Tesselator.getInstance().getBuilder();
        buffer.begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
                com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(matrix, x, y + h, 0F).uv(0F, 1F).endVertex();
        buffer.vertex(matrix, x + w, y + h, 0F).uv(1F, 1F).endVertex();
        buffer.vertex(matrix, x + w, y, 0F).uv(1F, 0F).endVertex();
        buffer.vertex(matrix, x, y, 0F).uv(0F, 0F).endVertex();
        com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(buffer.end());
    }
}
