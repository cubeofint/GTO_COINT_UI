package com.coint.ui.client.npc;

import com.coint.ui.npc.TextLabelEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Billboard text for {@code /cointui set_label}. Supports legacy {@code &} colour codes,
 * explicit {@code \n} and automatic wrapping after six words.
 */
public final class TextLabelRenderer extends EntityRenderer<TextLabelEntity> {

    private static final ResourceLocation DUMMY =
            new ResourceLocation("coint_ui", "textures/entity/npc/engineer.png");
    private static final int WORDS_PER_LINE = 6;

    public TextLabelRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(TextLabelEntity entity) {
        return DUMMY;
    }

    @Override
    public void render(TextLabelEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        String raw = entity.getText();
        if (raw == null || raw.isBlank()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceToSqr(entity) > 64.0D * 64.0D) return;

        List<Component> lines = lines(raw);
        if (lines.isEmpty()) return;

        Font font = mc.font;
        int maxWidth = 0;
        for (Component line : lines) {
            maxWidth = Math.max(maxWidth, font.width(line));
        }

        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        Matrix4f matrix = pose.last().pose();

        float pad = 5.0F;
        float top = -4.0F;
        float bottom = lines.size() * 10.0F + 4.0F;
        VertexConsumer background = buffer.getBuffer(RenderType.textBackgroundSeeThrough());
        int bgColor = 0xA0000000;
        background.vertex(matrix, -maxWidth / 2.0F - pad, top, -0.01F).color(bgColor).uv2(0, 0xF000F0).endVertex();
        background.vertex(matrix, -maxWidth / 2.0F - pad, bottom, -0.01F).color(bgColor).uv2(0, 0xF000F0).endVertex();
        background.vertex(matrix, maxWidth / 2.0F + pad, bottom, -0.01F).color(bgColor).uv2(0, 0xF000F0).endVertex();
        background.vertex(matrix, maxWidth / 2.0F + pad, top, -0.01F).color(bgColor).uv2(0, 0xF000F0).endVertex();
        if (buffer instanceof MultiBufferSource.BufferSource source) {
            source.endBatch(RenderType.textBackgroundSeeThrough());
        }

        for (int i = 0; i < lines.size(); i++) {
            Component line = lines.get(i);
            font.drawInBatch(line, -font.width(line) / 2.0F, i * 10.0F, 0xFFFFFFFF,
                    false, matrix, buffer, Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
        }
        pose.popPose();
    }

    public static List<Component> lines(String raw) {
        String text = raw.replace("\\n", "\n");
        String prefix = leadingPrefix(text);

        List<String> plain = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            String trimmed = paragraph.trim();
            if (trimmed.isEmpty()) continue;
            String[] words = trimmed.split("\\s+");
            StringBuilder line = new StringBuilder();
            int count = 0;
            for (String word : words) {
                if (count == WORDS_PER_LINE) {
                    plain.add(line.toString());
                    line.setLength(0);
                    count = 0;
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
                count++;
            }
            if (line.length() > 0) plain.add(line.toString());
        }

        List<Component> out = new ArrayList<>(plain.size());
        for (int i = 0; i < plain.size(); i++) {
            String line = plain.get(i);
            out.add(parse(i == 0 ? line : prefix + line));
        }
        return out;
    }

    /** Legacy codes at the very beginning, repeated on every wrapped line. */
    private static String leadingPrefix(String text) {
        StringBuilder prefix = new StringBuilder();
        for (int i = 0; i + 1 < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '&' && c != '\u00a7') break;
            ChatFormatting formatting = ChatFormatting.getByCode(text.charAt(i + 1));
            if (formatting == null) break;
            prefix.append(c).append(text.charAt(i + 1));
            i++;
        }
        return prefix.toString();
    }

    public static Component parse(String text) {
        MutableComponent out = Component.empty();
        StringBuilder buffer = new StringBuilder();
        Style style = Style.EMPTY;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c == '&' || c == '\u00a7') && i + 1 < text.length()) {
                ChatFormatting formatting = ChatFormatting.getByCode(text.charAt(i + 1));
                if (formatting != null) {
                    flush(out, buffer, style);
                    style = formatting == ChatFormatting.RESET
                            ? Style.EMPTY : style.applyFormat(formatting);
                    i++;
                    continue;
                }
            }
            buffer.append(c);
        }
        flush(out, buffer, style);
        return out;
    }

    private static void flush(MutableComponent out, StringBuilder buffer, Style style) {
        if (buffer.length() == 0) return;
        out.append(Component.literal(buffer.toString()).withStyle(style));
        buffer.setLength(0);
    }
}
