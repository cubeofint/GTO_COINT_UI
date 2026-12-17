package com.coint.ui.client;

import com.coint.ui.npc.TitleDoc;
import com.coint.ui.network.TitleEditPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small Shift+RMB editor for floating titles: text, selection, size, colour, bold/italic, font. */
public final class TitleEditorScreen extends Screen {
    private static final int PANEL_W = 400;
    private static final int PANEL_H = 302;
    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int LABEL = 0xFF8FC5F0;
    private static final int CYAN = 0xFF62D7FF;
    private static final int EDGE = 0xFF2F6BD8;
    private static final int CARD = 0xFF13264E;
    private static final int DARK = 0xFF04101F;
    private static final int PRIMARY = 0xFF164A78;

    private static final int[] PALETTE = {
            0xFFEAF0FF, 0xFF62D7FF, 0xFF4169F5, 0xFF2FE18A, 0xFFFFD166,
            0xFFFFA53A, 0xFFFF6B6B, 0xFFB07CFF, 0xFFFF7AD9, 0xFF8FA4C8,
            0xFF101420
    };

    private final int entityId;
    private String lastText;
    private List<TitleDoc.CharStyle> styles = new ArrayList<>();
    private List<TitleFonts.Option> fonts = new ArrayList<>();
    private EditBox editBox;
    private int px;
    private int py;
    private boolean closing;
    private String saveError = "";

    private TitleEditorScreen(int entityId, String text, String styleJson) {
        super(Component.literal("Редактор тайтла"));
        this.entityId = entityId;
        TitleDoc doc = TitleDoc.parse(text == null ? "" : text, styleJson);
        this.lastText = doc.text;
        this.styles = doc.perChar();
        if (this.styles.size() != this.lastText.length()) {
            this.styles = TitleDoc.normalizeChars(this.styles, this.lastText.length());
        }
    }

    public static void open(int entityId, String text, String styleJson) {
        try {
            Minecraft.getInstance().setScreen(new TitleEditorScreen(entityId, text, styleJson));
        } catch (Throwable ignored) {
            // never crash the game because of the editor
        }
    }

    @Override
    protected void init() {
        this.px = (this.width - PANEL_W) / 2;
        this.py = (this.height - PANEL_H) / 2;
        this.fonts = TitleFonts.options();
        int ex = px + 15;
        int ey = py + 25;
        this.editBox = new EditBox(this.font, ex, ey, 370, 16, Component.empty());
        this.editBox.setBordered(false);
        this.editBox.setTextColor(TEXT);
        this.editBox.setValue(this.lastText);
        this.editBox.setResponder(newText -> onTextChanged(newText));
        this.editBox.setFocused(true);
        addRenderableWidget(this.editBox);
        setInitialFocus(this.editBox);
    }

    @Override
    public void tick() {
        super.tick();
        if (editBox != null) editBox.tick();
    }

    private void onTextChanged(String newText) {
        if (newText == null) newText = "";
        String old = this.lastText == null ? "" : this.lastText;
        if (newText.equals(old)) return;
        List<TitleDoc.CharStyle> oldStyles = this.styles;
        if (oldStyles.size() != old.length()) {
            oldStyles = TitleDoc.normalizeChars(oldStyles, old.length());
        }
        int pre = 0;
        int maxPre = Math.min(old.length(), newText.length());
        while (pre < maxPre && old.charAt(pre) == newText.charAt(pre)) pre++;
        int suf = 0;
        while (suf < old.length() - pre && suf < newText.length() - pre
                && old.charAt(old.length() - 1 - suf) == newText.charAt(newText.length() - 1 - suf)) {
            suf++;
        }
        List<TitleDoc.CharStyle> next = new ArrayList<>(newText.length());
        for (int i = 0; i < pre; i++) next.add(oldStyles.get(i).copy());
        int inserted = newText.length() - pre - suf;
        if (inserted > 0) {
            TitleDoc.CharStyle inherited = null;
            if (pre > 0 && pre - 1 < oldStyles.size()) inherited = oldStyles.get(pre - 1);
            else if (pre < old.length() && pre < oldStyles.size()) inherited = oldStyles.get(pre);
            if (inherited == null) inherited = new TitleDoc.CharStyle();
            for (int i = 0; i < inserted; i++) next.add(inherited.copy());
        }
        int oldSuffixStart = old.length() - suf;
        for (int i = oldSuffixStart; i < old.length(); i++) {
            next.add(i >= 0 && i < oldStyles.size() ? oldStyles.get(i).copy() : new TitleDoc.CharStyle());
        }
        this.lastText = newText;
        this.styles = next;
        this.saveError = "";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int x = px;
        int y = py;
        g.fillGradient(x, y, x + PANEL_W, y + PANEL_H, 0xFF0B1729, 0xFF070D18);
        g.renderOutline(x, y, PANEL_W, PANEL_H, EDGE);
        g.renderOutline(x + 1, y + 1, PANEL_W - 2, PANEL_H - 2, CARD);
        g.fill(x + 2, y + 2, x + PANEL_W - 2, y + 4, CYAN);
        drawText(g, "Редактор тайтла", x + 14, y + 8, TEXT);
        drawText(g, "ПКМ+Shift по тайтлу", x + PANEL_W - 14 - font.width("ПКМ+Shift по тайтлу"),
                y + 9, MUTED);

        g.fill(x + 13, y + 22, x + PANEL_W - 13, y + 44, DARK);
        g.renderOutline(x + 13, y + 22, PANEL_W - 26, 22, CARD);
        if (editBox != null) editBox.render(g, mouseX, mouseY, partialTick);

        boolean overAll = inRect(mouseX, mouseY, x + 14, y + 49, 84, 16);
        drawButton(g, x + 14, y + 49, 84, 16, "Выделить всё", overAll, false);
        int s = selStart();
        int e = selEnd();
        String selInfo = e > s ? "Выделено: " + (e - s) + " симв." : "Без выделения — стиль на весь текст";
        drawText(g, selInfo, x + 104, y + 53, MUTED);

        drawPreview(g, x + 14, y + 69, PANEL_W - 28, 68);

        // size row
        int rowY = y + 146;
        drawText(g, "Размер", x + 14, rowY + 5, LABEL);
        boolean hMinus = inRect(mouseX, mouseY, x + 70, rowY, 18, 18);
        boolean hPlus = inRect(mouseX, mouseY, x + 148, rowY, 18, 18);
        drawButton(g, x + 70, rowY, 18, 18, "−", hMinus, false);
        g.fill(x + 90, rowY, x + 146, rowY + 18, DARK);
        g.renderOutline(x + 90, rowY, 56, 18, CARD);
        String sizeText = String.format(Locale.ROOT, "%.2f×", currentSize());
        drawText(g, sizeText, x + 118 - font.width(sizeText) / 2, rowY + 5, TEXT);
        drawButton(g, x + 148, rowY, 18, 18, "+", hPlus, false);

        // colour row
        rowY = y + 170;
        drawText(g, "Цвет", x + 14, rowY + 4, LABEL);
        int currentColor = currentColor();
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = x + 70 + i * 20;
            boolean hov = inRect(mouseX, mouseY, sx, rowY, 16, 16);
            g.fill(sx, rowY, sx + 16, rowY + 16, PALETTE[i] | 0xFF000000);
            g.renderOutline(sx, rowY, 16, 16, hov ? CYAN : 0xFF173355);
            if ((PALETTE[i] | 0xFF000000) == (currentColor | 0xFF000000)) {
                g.renderOutline(sx - 2, rowY - 2, 20, 20, 0xFFFFD166);
            }
        }
        String hex = String.format("#%06X", currentColor & 0xFFFFFF);
        drawText(g, hex, x + PANEL_W - 16 - font.width(hex), rowY + 4, MUTED);

        // style row
        rowY = y + 194;
        drawText(g, "Стиль", x + 14, rowY + 5, LABEL);
        boolean boldOn = currentBold();
        boolean italicOn = currentItalic();
        drawButton(g, x + 70, rowY, 52, 18, "Жирный", inRect(mouseX, mouseY, x + 70, rowY, 52, 18), boldOn);
        drawButton(g, x + 126, rowY, 52, 18, "Курсив", inRect(mouseX, mouseY, x + 126, rowY, 52, 18), italicOn);
        drawButton(g, x + 182, rowY, 82, 18, "Сбросить стиль",
                inRect(mouseX, mouseY, x + 182, rowY, 82, 18), false);

        // font row
        rowY = y + 218;
        drawText(g, "Шрифт", x + 14, rowY + 5, LABEL);
        drawButton(g, x + 70, rowY, 18, 18, "<", inRect(mouseX, mouseY, x + 70, rowY, 18, 18), false);
        g.fill(x + 90, rowY, x + 306, rowY + 18, DARK);
        g.renderOutline(x + 90, rowY, 216, 18, CARD);
        String fontLabel = TitleFonts.labelFor(currentFont());
        int maxFontW = 208;
        while (font.width(fontLabel) > maxFontW && fontLabel.length() > 3) {
            fontLabel = fontLabel.substring(0, fontLabel.length() - 2) + "…";
        }
        drawText(g, fontLabel, x + 97, rowY + 5, TEXT);
        drawButton(g, x + 308, rowY, 18, 18, ">", inRect(mouseX, mouseY, x + 308, rowY, 18, 18), false);
        drawText(g, "из ModernUI / COINT UI", x + 332, rowY + 5, MUTED);

        drawText(g, "Выделяй фрагмент мышью или Shift+стрелками, затем меняй стиль.",
                x + 14, y + 246, MUTED);
        if (!saveError.isEmpty()) {
            drawText(g, saveError, x + 14, y + 259, 0xFFFF6B6B);
        }

        drawDangerButton(g, x + 14, y + 274, 100, 20, "Удалить",
                inRect(mouseX, mouseY, x + 14, y + 274, 100, 20));
        drawButton(g, x + 150, y + 274, 120, 20, "Сохранить",
                inRect(mouseX, mouseY, x + 150, y + 274, 120, 20), true);
        drawButton(g, x + 282, y + 274, 104, 20, "Отмена",
                inRect(mouseX, mouseY, x + 282, y + 274, 104, 20), false);
    }

    @Override
    public void renderBackground(GuiGraphics g) {
        g.fill(0, 0, this.width, this.height, 0xB803070C);
    }

    private void drawPreview(GuiGraphics g, int bx, int by, int bw, int bh) {
        g.fill(bx, by, bx + bw, by + bh, DARK);
        g.renderOutline(bx, by, bw, bh, CARD);
        if (lastText.isBlank()) {
            drawText(g, "Предпросмотр", bx + 8, by + 8, MUTED);
            return;
        }
        g.enableScissor(bx + 1, by + 1, bx + bw - 1, by + bh - 1);
        g.pose().pushPose();
        g.pose().translate(bx + 7.0F, by + 6.0F, 0.0F);
        g.pose().scale(0.78F, 0.78F, 1.0F);
        int maxW = (int) ((bw - 14) / 0.78F);
        int maxH = (int) ((bh - 8) / 0.78F);
        List<PreviewLine> lines = layoutPreview(maxW);
        int y = 0;
        for (PreviewLine line : lines) {
            if (y + line.maxSize * 9 > maxH) break;
            float x = 0.0F;
            for (PreviewPiece piece : line.pieces) {
                Style st = TitleFonts.styleFor(piece.style.font)
                        .withBold(piece.style.bold).withItalic(piece.style.italic);
                float size = TitleDoc.clampSize(piece.style.size);
                g.pose().pushPose();
                g.pose().translate(x, y, 0.0F);
                g.pose().scale(size, size, 1.0F);
                g.drawString(this.font, Component.literal(piece.text).withStyle(st),
                        0, 0, piece.style.color | 0xFF000000, false);
                g.pose().popPose();
                x += piece.width;
            }
            y += Math.round(line.maxSize * 9 + 2);
        }
        g.pose().popPose();
        g.disableScissor();
    }

    private List<PreviewLine> layoutPreview(int maxWidth) {
        List<PreviewLine> lines = new ArrayList<>();
        List<TitleDoc.CharStyle> chars = TitleDoc.normalizeChars(styles, lastText.length());
        PreviewLine line = new PreviewLine();
        float lineW = 0.0F;
        int i = 0;
        int len = lastText.length();
        while (i <= len) {
            int nl = lastText.indexOf('\n', i);
            int end = nl < 0 ? len : nl;
            if (end > i) {
                int p = i;
                while (p < end) {
                    boolean space = false;
                    TitleDoc.CharStyle spaceSt = null;
                    while (p < end && Character.isWhitespace(lastText.charAt(p))) {
                        if (!space) spaceSt = chars.get(p);
                        space = true;
                        p++;
                    }
                    if (p >= end) break;
                    int ws = p;
                    while (p < end && !Character.isWhitespace(lastText.charAt(p))) p++;
                    int we = p;
                    List<PreviewPiece> word = new ArrayList<>();
                    float wordW = 0.0F;
                    float wordMax = 1F;
                    int q = ws;
                    while (q < we) {
                        int r = q + 1;
                        while (r < we && chars.get(r).sameAs(chars.get(q))) r++;
                        TitleDoc.CharStyle st = chars.get(q);
                        String text = lastText.substring(q, r);
                        float w = measurePreview(text, st);
                        word.add(new PreviewPiece(text, st, w));
                        wordW += w;
                        wordMax = Math.max(wordMax, st.size);
                        q = r;
                    }
                    float spaceW = space && spaceSt != null ? measurePreview(" ", spaceSt) : 0;
                    if (!line.pieces.isEmpty() && lineW + spaceW + wordW > maxWidth) {
                        lines.add(line);
                        line = new PreviewLine();
                        lineW = 0;
                        space = false;
                        spaceW = 0;
                    }
                    if (space && spaceSt != null) {
                        appendPreview(line, new PreviewPiece(" ", spaceSt, spaceW));
                        lineW += spaceW;
                    }
                    for (PreviewPiece wp : word) {
                        appendPreview(line, wp);
                        lineW += wp.width;
                        line.maxSize = Math.max(line.maxSize, wp.style.size);
                    }
                    line.maxSize = Math.max(line.maxSize, wordMax);
                }
                if (!line.pieces.isEmpty()) {
                    lines.add(line);
                    line = new PreviewLine();
                    lineW = 0;
                }
            }
            if (nl < 0) break;
            i = nl + 1;
        }
        return lines;
    }

    private float measurePreview(String text, TitleDoc.CharStyle st) {
        try {
            Style style = TitleFonts.styleFor(st.font).withBold(st.bold).withItalic(st.italic);
            return this.font.width(Component.literal(text).withStyle(style)) * st.size;
        } catch (Throwable ignored) {
            return this.font.width(text) * st.size;
        }
    }

    private static void appendPreview(PreviewLine line, PreviewPiece piece) {
        if (!line.pieces.isEmpty()) {
            PreviewPiece last = line.pieces.get(line.pieces.size() - 1);
            if (last.style.sameAs(piece.style)) {
                last.text += piece.text;
                last.width += piece.width;
                return;
            }
        }
        line.pieces.add(new PreviewPiece(piece.text, piece.style.copy(), piece.width));
    }

    private static final class PreviewLine {
        final List<PreviewPiece> pieces = new ArrayList<>();
        float maxSize = 1F;
    }

    private static final class PreviewPiece {
        String text;
        final TitleDoc.CharStyle style;
        float width;

        PreviewPiece(String text, TitleDoc.CharStyle style, float width) {
            this.text = text;
            this.style = style;
            this.width = width;
        }
    }

    private boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void drawText(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(this.font, text, x, y, color | 0xFF000000, false);
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String text,
                            boolean hovered, boolean active) {
        int bg = active ? 0xFF1C5C92 : hovered ? 0xFF17365A : PRIMARY;
        if (!active && !hovered) bg = 0xFF0F2340;
        g.fill(x, y, x + w, y + h, bg);
        g.renderOutline(x, y, w, h, active || hovered ? CYAN : EDGE);
        int color = active ? 0xFFFFFFFF : TEXT;
        g.drawString(this.font, text, x + (w - this.font.width(text)) / 2,
                y + (h - 8) / 2, color, false);
    }

    private void drawDangerButton(GuiGraphics g, int x, int y, int w, int h, String text,
                                  boolean hovered) {
        g.fill(x, y, x + w, y + h, hovered ? 0xFF5A1E2A : 0xFF3A1420);
        g.renderOutline(x, y, w, h, hovered ? 0xFFFF6B6B : 0xFF7A2E3A);
        g.drawString(this.font, text, x + (w - this.font.width(text)) / 2,
                y + (h - 8) / 2, 0xFFFFD6D6, false);
    }

    private int selStart() {
        if (editBox == null) return 0;
        int c = editBox.getCursorPosition();
        String hl = editBox.getHighlighted();
        if (hl == null || hl.isEmpty()) return c;
        String value = editBox.getValue();
        int len = Math.min(hl.length(), value.length());
        if (c >= len && value.substring(Math.max(0, c - len), c).equals(hl)) return c - len;
        return Math.min(c, Math.max(0, value.length() - len));
    }

    private int selEnd() {
        if (editBox == null) return 0;
        int c = editBox.getCursorPosition();
        String hl = editBox.getHighlighted();
        if (hl == null || hl.isEmpty()) return c;
        int s = selStart();
        return Math.min(editBox.getValue().length(), s + hl.length());
    }

    private int[] range() {
        int a = selStart();
        int b = selEnd();
        if (a > b) {
            int t = a;
            a = b;
            b = t;
        }
        if (a == b) {
            return new int[]{0, Math.min(lastText.length(), styles.size())};
        }
        return new int[]{Math.max(0, Math.min(a, styles.size())),
                Math.max(0, Math.min(b, styles.size()))};
    }

    private TitleDoc.CharStyle firstSelected() {
        int[] r = range();
        if (r[1] <= r[0] || styles.isEmpty()) return new TitleDoc.CharStyle();
        return styles.get(Math.min(r[0], styles.size() - 1));
    }

    private float currentSize() {
        return TitleDoc.clampSize(firstSelected().size);
    }

    private int currentColor() {
        return firstSelected().color | 0xFF000000;
    }

    private boolean currentBold() {
        return firstSelected().bold;
    }

    private boolean currentItalic() {
        return firstSelected().italic;
    }

    private String currentFont() {
        String f = firstSelected().font;
        return f == null ? "" : f;
    }

    private void applyRange(java.util.function.Consumer<TitleDoc.CharStyle> action) {
        if (styles.size() != lastText.length()) {
            styles = TitleDoc.normalizeChars(styles, lastText.length());
        }
        int[] r = range();
        for (int i = r[0]; i < r[1] && i < styles.size(); i++) {
            action.accept(styles.get(i));
            styles.get(i).size = TitleDoc.clampSize(styles.get(i).size);
        }
        saveError = "";
        UiSounds.click();
    }

    private void applyColor(int color) {
        applyRange(st -> st.color = color | 0xFF000000);
    }

    private void adjustSize(float delta) {
        applyRange(st -> st.size = TitleDoc.clampSize(st.size + delta));
    }

    private void toggleBold() {
        boolean target = !currentBold();
        applyRange(st -> st.bold = target);
    }

    private void toggleItalic() {
        boolean target = !currentItalic();
        applyRange(st -> st.italic = target);
    }

    private void resetStyle() {
        applyRange(st -> {
            st.color = TitleDoc.DEFAULT_COLOR;
            st.size = TitleDoc.DEFAULT_SIZE;
            st.bold = false;
            st.italic = false;
            st.font = "";
        });
    }

    private void cycleFont(int dir) {
        if (fonts.isEmpty()) return;
        String cur = currentFont();
        int idx = 0;
        for (int i = 0; i < fonts.size(); i++) {
            if (fonts.get(i).id().equals(cur)) {
                idx = i;
                break;
            }
        }
        idx = (idx + dir + fonts.size()) % fonts.size();
        String id = fonts.get(idx).id();
        applyRange(st -> st.font = id);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int x = px;
        int y = py;
        if (editBox != null && editBox.mouseClicked(mouseX, mouseY, button)) {
            editBox.setFocused(true);
            return true;
        }
        if (inRect(mouseX, mouseY, x + 14, y + 49, 84, 16)) {
            if (editBox != null) {
                editBox.setFocused(true);
                editBox.moveCursorToEnd();
                editBox.setHighlightPos(0);
            }
            UiSounds.click();
            return true;
        }
        int rowY = y + 146;
        if (inRect(mouseX, mouseY, x + 70, rowY, 18, 18)) {
            adjustSize(-0.1F);
            return true;
        }
        if (inRect(mouseX, mouseY, x + 148, rowY, 18, 18)) {
            adjustSize(0.1F);
            return true;
        }
        rowY = y + 170;
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = x + 70 + i * 20;
            if (inRect(mouseX, mouseY, sx, rowY, 16, 16)) {
                applyColor(PALETTE[i]);
                return true;
            }
        }
        rowY = y + 194;
        if (inRect(mouseX, mouseY, x + 70, rowY, 52, 18)) {
            toggleBold();
            return true;
        }
        if (inRect(mouseX, mouseY, x + 126, rowY, 52, 18)) {
            toggleItalic();
            return true;
        }
        if (inRect(mouseX, mouseY, x + 182, rowY, 82, 18)) {
            resetStyle();
            return true;
        }
        rowY = y + 218;
        if (inRect(mouseX, mouseY, x + 70, rowY, 18, 18)) {
            cycleFont(-1);
            return true;
        }
        if (inRect(mouseX, mouseY, x + 308, rowY, 18, 18)) {
            cycleFont(1);
            return true;
        }
        if (inRect(mouseX, mouseY, x + 14, y + 274, 100, 20)) {
            deleteTitle();
            return true;
        }
        if (inRect(mouseX, mouseY, x + 150, y + 274, 120, 20)) {
            save();
            return true;
        }
        if (inRect(mouseX, mouseY, x + 282, y + 274, 104, 20)) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (editBox != null && editBox.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (editBox != null && editBox.mouseReleased(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editBox != null && editBox.isFocused()
                && editBox.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (editBox != null && editBox.isFocused()
                && editBox.charTyped(codePoint, modifiers)) {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    private void deleteTitle() {
        try {
            TitleEditPackets.delete(entityId);
            closing = true;
            onClose();
        } catch (Throwable t) {
            saveError = "Ошибка удаления.";
        }
    }

    private void save() {
        if (lastText == null || lastText.trim().isEmpty()) {
            saveError = "Текст не может быть пустым.";
            return;
        }
        try {
            TitleDoc out = TitleDoc.of(lastText, TitleDoc.normalizeChars(styles, lastText.length()));
            TitleEditPackets.save(entityId, out.text, out.toJson());
            closing = true;
            onClose();
        } catch (Throwable t) {
            saveError = "Ошибка сохранения.";
        }
    }

    @Override
    public void onClose() {
        if (!closing) closing = true;
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
