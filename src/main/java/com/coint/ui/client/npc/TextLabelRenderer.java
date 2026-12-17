package com.coint.ui.client.npc;

import com.coint.ui.client.leaderboard.BoardFonts;
import com.coint.ui.client.leaderboard.BoardStyle;
import com.coint.ui.npc.TextLabelEntity;
import com.coint.ui.npc.TitleDoc;
import com.coint.ui.client.TitleFonts;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Billboard text for {@code /coint title set}. Supports legacy {@code &} colour codes,
 * explicit {@code \n} and automatic wrapping after six words. Rendered as a board-style neon
 * glass panel (shared with NPC nameplates), occluded by walls.
 *
 * <p>Heading markup at the start of a paragraph: {@code # Заголовок} makes large bold Tektur
 * text, {@code ## ...} medium and {@code ### ...} slightly larger than body text.</p>
 */
public final class TextLabelRenderer extends EntityRenderer<TextLabelEntity> {

    private static final ResourceLocation DUMMY =
            new ResourceLocation("coint_ui", "textures/entity/npc/engineer.png");
    private static final int WORDS_PER_LINE = 6;
    private static final float MAX_BODY_WIDTH = 220.0F;
    private static final float MAX_HEADING_WIDTH = 310.0F;
    private static final float PAD_LEFT = 16.0F;
    private static final float PAD_RIGHT = 12.0F;
    private static final float FIRST_Y = 6.0F;
    private static final float LINE_GAP = 3.0F;
    private static final float BOTTOM_PAD = 5.5F;
    private static final float BODY_SIZE = 1.0F;
    private static final float HEADING1_SIZE = 1.85F;
    private static final float HEADING2_SIZE = 1.5F;
    private static final float HEADING3_SIZE = 1.25F;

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

        if (entity.hasCustomStyle()) {
            renderStyled(entity, pose, buffer);
            return;
        }

        List<TagLine> lines = layout(raw);
        if (lines.isEmpty()) return;

        Font font = mc.font;
        List<NpcNameTagArt.Label> labels = new ArrayList<>(lines.size());
        float maxW = 0.0F;
        float cursorY = FIRST_Y;
        for (TagLine line : lines) {
            float size = line.scale;
            Style base = line.heading ? BoardFonts.heading() : BoardFonts.body();
            Component comp = line.text;
            float limitDesign = line.heading ? MAX_HEADING_WIDTH : MAX_BODY_WIDTH;
            float width = font.width(comp) * size;
            if (width > limitDesign) {
                int limit = (int) (limitDesign / size);
                int ellipsis = font.width(Component.literal("…").withStyle(base));
                FormattedText clipped = font.substrByWidth(comp, Math.max(0, limit - ellipsis));
                comp = Component.literal(clipped.getString() + "…").withStyle(base);
                width = font.width(comp) * size;
            }
            int color = line.heading
                    ? BoardStyle.mix(0xFF62D7FF, 0xFFFFFFFF, 0.35F)
                    : 0xFFFFFFFF;
            labels.add(new NpcNameTagArt.Label(comp, PAD_LEFT, cursorY, size, color));
            maxW = Math.max(maxW, width);
            cursorY += 9.0F * size + LINE_GAP;
        }

        float w = Math.max(72.0F, PAD_LEFT + maxW + PAD_RIGHT);
        float h = cursorY - LINE_GAP + BOTTOM_PAD;
        float now = ((System.currentTimeMillis() % 600_000L) / 1000.0F)
                + (entity.getId() & 0x7F) * 0.13F;

        pose.pushPose();
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-NpcNameTagArt.SCALE, -NpcNameTagArt.SCALE, NpcNameTagArt.SCALE);
        NpcNameTagArt.drawPanel(pose, buffer, w, h, 0xFF62D7FF, 4.8F, now, labels);
        pose.popPose();
    }

    private static final float STYLED_MAX_WIDTH = 250.0F;

    private static void renderStyled(TextLabelEntity entity, PoseStack pose,
                                     MultiBufferSource buffer) {
        TitleDoc doc = entity.getDocument();
        if (doc.text == null || doc.text.isBlank()) return;
        Font font = Minecraft.getInstance().font;
        List<StyledLine> lines = layoutStyled(doc, font);
        if (lines.isEmpty()) return;
        List<NpcNameTagArt.Label> labels = new ArrayList<>();
        float maxW = 0.0F;
        float cursorY = FIRST_Y;
        for (StyledLine line : lines) {
            float x = PAD_LEFT;
            for (StyledPiece piece : line.pieces) {
                Style st = TitleFonts.styleFor(piece.style.font)
                        .withBold(piece.style.bold)
                        .withItalic(piece.style.italic);
                Component comp = Component.literal(piece.text).withStyle(st);
                labels.add(new NpcNameTagArt.Label(comp, x, cursorY,
                        piece.style.size, piece.style.color));
                x += piece.width;
            }
            maxW = Math.max(maxW, x - PAD_LEFT);
            cursorY += 9.0F * line.maxSize + LINE_GAP;
        }
        float w = Math.max(72.0F, PAD_LEFT + maxW + PAD_RIGHT);
        float h = cursorY - LINE_GAP + BOTTOM_PAD;
        float now = ((System.currentTimeMillis() % 600_000L) / 1000.0F)
                + (entity.getId() & 0x7F) * 0.13F;
        pose.pushPose();
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        pose.scale(-NpcNameTagArt.SCALE, -NpcNameTagArt.SCALE, NpcNameTagArt.SCALE);
        NpcNameTagArt.drawPanel(pose, buffer, w, h, 0xFF62D7FF, FIRST_Y, now, labels);
        pose.popPose();
    }

    private static List<StyledLine> layoutStyled(TitleDoc doc, Font font) {
        List<TitleDoc.CharStyle> chars = doc.perChar();
        String text = doc.text;
        List<StyledLine> lines = new ArrayList<>();
        int pos = 0;
        while (pos <= text.length()) {
            int nl = text.indexOf('\n', pos);
            int end = nl < 0 ? text.length() : nl;
            layoutStyledParagraph(text, pos, end, chars, font, lines);
            if (nl < 0) break;
            pos = nl + 1;
        }
        return lines;
    }

    private static void layoutStyledParagraph(String text, int start, int end,
                                               List<TitleDoc.CharStyle> chars, Font font,
                                               List<StyledLine> lines) {
        if (end <= start) return;
        StyledLine line = new StyledLine();
        float lineW = 0.0F;
        int i = start;
        while (i < end) {
            boolean hadSpace = false;
            TitleDoc.CharStyle spaceStyle = null;
            while (i < end && Character.isWhitespace(text.charAt(i))) {
                if (!hadSpace) spaceStyle = chars.get(i);
                hadSpace = true;
                i++;
            }
            if (i >= end) break;
            int ws = i;
            while (i < end && !Character.isWhitespace(text.charAt(i))) i++;
            int we = i;
            List<StyledPiece> word = new ArrayList<>();
            float wordW = 0.0F;
            float wordMax = 1.0F;
            int p = ws;
            while (p < we) {
                int q = p + 1;
                while (q < we && chars.get(q).sameAs(chars.get(p))) q++;
                TitleDoc.CharStyle st = chars.get(p);
                String s = text.substring(p, q);
                float w = measure(font, s, st);
                word.add(new StyledPiece(s, st, w));
                wordW += w;
                wordMax = Math.max(wordMax, st.size);
                p = q;
            }
            StyledPiece space = hadSpace && spaceStyle != null
                    ? new StyledPiece(" ", spaceStyle, measure(font, " ", spaceStyle)) : null;
            float spaceW = space == null ? 0.0F : space.width;
            if (!line.pieces.isEmpty() && lineW + spaceW + wordW > STYLED_MAX_WIDTH) {
                lines.add(line);
                line = new StyledLine();
                lineW = 0.0F;
                space = null;
                spaceW = 0.0F;
            }
            if (space != null) {
                appendPiece(line, space);
                lineW += spaceW;
            }
            for (StyledPiece wp : word) {
                appendPiece(line, wp);
                lineW += wp.width;
                line.maxSize = Math.max(line.maxSize, wp.style.size);
            }
            line.maxSize = Math.max(line.maxSize, wordMax);
        }
        if (!line.pieces.isEmpty()) lines.add(line);
    }

    private static void appendPiece(StyledLine line, StyledPiece piece) {
        if (!line.pieces.isEmpty()) {
            StyledPiece last = line.pieces.get(line.pieces.size() - 1);
            if (last.style.sameAs(piece.style)) {
                last.text += piece.text;
                last.width += piece.width;
                return;
            }
        }
        line.pieces.add(new StyledPiece(piece.text, piece.style.copy(), piece.width));
    }

    private static float measure(Font font, String text, TitleDoc.CharStyle st) {
        try {
            Style style = TitleFonts.styleFor(st.font)
                    .withBold(st.bold).withItalic(st.italic);
            return font.width(Component.literal(text).withStyle(style)) * st.size;
        } catch (Throwable ignored) {
            return font.width(text) * st.size;
        }
    }

    private static final class StyledLine {
        final List<StyledPiece> pieces = new ArrayList<>();
        float maxSize = 1.0F;
    }

    private static final class StyledPiece {
        String text;
        final TitleDoc.CharStyle style;
        float width;

        StyledPiece(String text, TitleDoc.CharStyle style, float width) {
            this.text = text;
            this.style = style;
            this.width = width;
        }
    }

    /** Parses heading markers ({@code #}, {@code ##}, {@code ###}) and wraps paragraphs into lines. */
    private static List<TagLine> layout(String raw) {
        String text = raw.replace("\\n", "\n");
        List<TagLine> out = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            String trimmed = paragraph.trim();
            if (trimmed.isEmpty()) continue;
            int level = 0;
            while (level < trimmed.length() && level < 3 && trimmed.charAt(level) == '#') {
                level++;
            }
            boolean heading = false;
            float scale = BODY_SIZE;
            if (level > 0 && !(level == 3 && trimmed.length() > 3 && trimmed.charAt(3) == '#')) {
                trimmed = trimmed.substring(level).trim();
                if (trimmed.isEmpty()) continue;
                heading = true;
                scale = level == 1 ? HEADING1_SIZE : level == 2 ? HEADING2_SIZE : HEADING3_SIZE;
            }
            Style base = heading ? BoardFonts.heading() : BoardFonts.body();
            String prefix = leadingPrefix(trimmed);
            String[] words = trimmed.split("\\s+");
            List<String> plain = new ArrayList<>();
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
            for (int i = 0; i < plain.size(); i++) {
                String chunk = plain.get(i);
                Component component = parse(i == 0 ? chunk : prefix + chunk, base);
                out.add(new TagLine(component, scale, heading));
            }
        }
        return out;
    }

    public static List<Component> lines(String raw) {
        return lines(raw, Style.EMPTY);
    }

    static List<Component> lines(String raw, Style baseStyle) {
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
            out.add(parse(i == 0 ? line : prefix + line, baseStyle));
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
        return parse(text, Style.EMPTY);
    }

    public static Component parse(String text, Style baseStyle) {
        MutableComponent out = Component.empty();
        StringBuilder buffer = new StringBuilder();
        Style style = baseStyle;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c == '&' || c == '\u00a7') && i + 1 < text.length()) {
                ChatFormatting formatting = ChatFormatting.getByCode(text.charAt(i + 1));
                if (formatting != null) {
                    flush(out, buffer, style);
                    style = formatting == ChatFormatting.RESET
                            ? baseStyle : style.applyFormat(formatting);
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

    private static final class TagLine {
        final Component text;
        final float scale;
        final boolean heading;

        TagLine(Component text, float scale, boolean heading) {
            this.text = text;
            this.scale = scale;
            this.heading = heading;
        }
    }
}
