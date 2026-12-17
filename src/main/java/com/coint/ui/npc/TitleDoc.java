package com.coint.ui.npc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Styled text document of a floating title. {@code /coint title set} labels start with plain
 * text and an empty style payload; the Shift+RMB editor saves per-character formatting as
 * compact runs (start/end, ARGB colour, size multiplier, bold, italic, ModernUI font id).
 */
public final class TitleDoc {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    public static final int DEFAULT_COLOR = 0xFFFFFFFF;
    public static final float DEFAULT_SIZE = 1.0F;

    public String text = "";
    public List<Run> runs = new ArrayList<>();

    public static final class Run {
        public int start;
        public int end;
        public int color = DEFAULT_COLOR;
        public float size = DEFAULT_SIZE;
        public boolean bold;
        public boolean italic;
        public String font = "";

        public Run() {}

        public Run(int start, int end, CharStyle st) {
            this.start = start;
            this.end = end;
            this.color = st.color;
            this.size = st.size;
            this.bold = st.bold;
            this.italic = st.italic;
            this.font = st.font == null ? "" : st.font;
        }

        public CharStyle style() {
            CharStyle s = new CharStyle();
            s.color = color;
            s.size = size;
            s.bold = bold;
            s.italic = italic;
            s.font = font == null ? "" : font;
            return s;
        }
    }

    public static final class CharStyle {
        public int color = DEFAULT_COLOR;
        public float size = DEFAULT_SIZE;
        public boolean bold;
        public boolean italic;
        public String font = "";

        public CharStyle copy() {
            CharStyle s = new CharStyle();
            s.color = color;
            s.size = size;
            s.bold = bold;
            s.italic = italic;
            s.font = font;
            return s;
        }

        public boolean sameAs(CharStyle o) {
            return o != null && color == o.color && Math.abs(size - o.size) < 0.0001F
                    && bold == o.bold && italic == o.italic
                    && (font == null ? "" : font).equals(o.font == null ? "" : o.font);
        }
    }

    /** Parses a stored payload; legacy labels without payload get a plain default-styled doc. */
    public static TitleDoc parse(String entityText, String json) {
        TitleDoc doc = new TitleDoc();
        doc.text = entityText == null ? "" : entityText;
        if (json != null && !json.isBlank()) {
            try {
                TitleDoc parsed = GSON.fromJson(json, TitleDoc.class);
                if (parsed != null && parsed.runs != null) {
                    doc.runs = parsed.runs;
                }
            } catch (Throwable ignored) {
                doc.runs = new ArrayList<>();
            }
        }
        doc.runs = normalizeRuns(doc.runs, doc.text.length());
        return doc;
    }

    public static TitleDoc of(String text, List<CharStyle> chars) {
        TitleDoc doc = new TitleDoc();
        doc.text = text == null ? "" : text;
        List<CharStyle> safe = normalizeChars(chars, doc.text.length());
        List<Run> out = new ArrayList<>();
        int i = 0;
        while (i < doc.text.length()) {
            int j = i + 1;
            while (j < doc.text.length() && safe.get(j).sameAs(safe.get(i))) j++;
            out.add(new Run(i, j, safe.get(i)));
            i = j;
        }
        doc.runs = out;
        return doc;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public List<CharStyle> perChar() {
        List<CharStyle> out = new ArrayList<>(text.length());
        CharStyle def = new CharStyle();
        for (int i = 0; i < text.length(); i++) out.add(def.copy());
        for (Run run : normalizeRuns(runs, text.length())) {
            CharStyle st = run.style();
            for (int i = Math.max(0, run.start); i < Math.min(text.length(), run.end); i++) {
                out.set(i, st.copy());
            }
        }
        return out;
    }

    public static List<CharStyle> normalizeChars(List<CharStyle> chars, int len) {
        List<CharStyle> out = new ArrayList<>(len);
        for (int i = 0; i < len; i++) {
            CharStyle st = chars != null && i < chars.size() && chars.get(i) != null
                    ? chars.get(i).copy() : new CharStyle();
            st.size = clampSize(st.size);
            if (st.font == null) st.font = "";
            out.add(st);
        }
        return out;
    }

    public static List<Run> normalizeRuns(List<Run> input, int len) {
        List<Run> out = new ArrayList<>();
        if (len <= 0) return out;
        CharStyle def = new CharStyle();
        if (input != null) {
            List<Run> sorted = new ArrayList<>();
            for (Run r : input) {
                if (r != null && r.end > r.start) sorted.add(r);
            }
            sorted.sort(Comparator.comparingInt(r -> r.start));
            int pos = 0;
            for (Run r : sorted) {
                int a = Math.max(0, Math.min(len, r.start));
                int b = Math.max(0, Math.min(len, r.end));
                if (b <= pos) continue;
                if (a > pos) {
                    out.add(rangeRun(pos, a, def));
                }
                int start = Math.max(a, pos);
                if (b > start) {
                    CharStyle st = r.style();
                    st.size = clampSize(st.size);
                    out.add(rangeRun(start, b, st));
                    pos = b;
                }
            }
            if (pos < len) out.add(rangeRun(pos, len, def));
        } else {
            out.add(rangeRun(0, len, def));
        }
        return merge(out);
    }

    private static Run rangeRun(int start, int end, CharStyle st) {
        return new Run(start, end, st);
    }

    private static List<Run> merge(List<Run> runs) {
        List<Run> out = new ArrayList<>();
        for (Run r : runs) {
            if (r.end <= r.start) continue;
            if (!out.isEmpty() && out.get(out.size() - 1).end == r.start
                    && out.get(out.size() - 1).style().sameAs(r.style())) {
                out.get(out.size() - 1).end = r.end;
            } else {
                out.add(new Run(r.start, r.end, r.style()));
            }
        }
        return out;
    }

    public static float clampSize(float size) {
        if (Float.isNaN(size)) return DEFAULT_SIZE;
        return Math.max(0.5F, Math.min(3.0F, size));
    }
}
