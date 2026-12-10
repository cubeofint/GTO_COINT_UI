package com.coint.economy.client.mui;

import icyllis.modernui.text.SpannableString;
import icyllis.modernui.text.Spanned;
import icyllis.modernui.text.style.ForegroundColorSpan;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Converts legacy Minecraft colour codes ({@code §} and {@code &}) into ModernUI spans. */
public final class McText {
    private static final int[] COLORS = {
            0xFF000000, 0xFF0000AA, 0xFF00AA00, 0xFF00AAAA,
            0xFFAA0000, 0xFFAA00AA, 0xFFFFAA00, 0xFFAAAAAA,
            0xFF555555, 0xFF5555FF, 0xFF55FF55, 0xFF55FFFF,
            0xFFFF5555, 0xFFFF55FF, 0xFFFFFF55, 0xFFFFFFFF
    };

    private McText() {}

    public static CharSequence of(Component component) {
        return component == null ? "" : format(component.getString());
    }

    /** @param raw text that may contain {@code §7} / {@code &7} style codes */
    public static CharSequence format(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        if (raw.indexOf('§') < 0 && raw.indexOf('&') < 0) return raw;

        StringBuilder text = new StringBuilder(raw.length());
        List<int[]> spans = new ArrayList<>();   // {start, end, color}
        int spanStart = -1;
        int spanColor = 0;

        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c == '§' || c == '&') && i + 1 < raw.length()) {
                char code = Character.toLowerCase(raw.charAt(i + 1));
                if (code == 'r') {
                    if (spanStart >= 0) {
                        spans.add(new int[]{spanStart, text.length(), spanColor});
                        spanStart = -1;
                    }
                    i++;
                    continue;
                }
                int color = colorOf(code);
                if (color != 0) {
                    if (spanStart >= 0) spans.add(new int[]{spanStart, text.length(), spanColor});
                    spanStart = text.length();
                    spanColor = color;
                    i++;
                    continue;
                }
                if ("klmno".indexOf(code) >= 0) {
                    i++;   // style codes are stripped, colour only
                    continue;
                }
            }
            text.append(c);
        }
        if (spanStart >= 0 && spanStart < text.length()) {
            spans.add(new int[]{spanStart, text.length(), spanColor});
        }
        if (spans.isEmpty()) return text.toString();

        SpannableString out = new SpannableString(text.toString());
        for (int[] span : spans) {
            if (span[0] < span[1]) {
                out.setSpan(new ForegroundColorSpan(span[2]), span[0], span[1],
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return out;
    }

    private static int colorOf(char code) {
        int index = "0123456789abcdef".indexOf(code);
        return index < 0 ? 0 : COLORS[index];
    }
}
