package com.coint.ui.npc;

import java.util.Locale;

/**
 * Identity of a contract NPC: which board it hands out, its localized labels and its skin.
 *
 * <p>Personal names (second nameplate line): Engineer — Игорь, Chemist — Александр,
 * Geologist — Константин, Witch — Яна.</p>
 *
 * <p>The entity type is shared; the logical NPC id decides everything else. Unknown ids fall back
 * to the engineer board so old worlds keep working.</p>
 */
public enum NpcKind {

    ENGINEER("Engineer", "coint_ui.npc.engineer.name", "coint_ui.npc.engineer.subtitle",
            0xFFFFE066, 0xFFFF8A3D, "textures/entity/npc/engineer.png"),
    CHEMIST("Chemist", "coint_ui.npc.chemist.name", "coint_ui.npc.chemist.subtitle",
            0xFFB9FFD9, 0xFF5FE0A0, "textures/entity/npc/chemist.png"),
    GEOLOGIST("Geologist", "coint_ui.npc.geologist.name", "coint_ui.npc.geologist.subtitle",
            0xFFFFE0A8, 0xFFE8B45A, "textures/entity/npc/geologist.png"),
    WITCH("Witch", "coint_ui.npc.witch.name", "coint_ui.npc.witch.subtitle",
            0xFFF0CCFF, 0xFFC98BFF, "textures/entity/npc/witch.png");

    private final String id;
    private final String nameKey;
    private final String subtitleKey;
    private final int nameColor;
    private final int accent;
    private final String texture;

    NpcKind(String id, String nameKey, String subtitleKey, int nameColor, int accent,
            String texture) {
        this.id = id;
        this.nameKey = nameKey;
        this.subtitleKey = subtitleKey;
        this.nameColor = nameColor;
        this.accent = accent;
        this.texture = texture;
    }

    public String id() {
        return id;
    }

    public String nameKey() {
        return nameKey;
    }

    public String subtitleKey() {
        return subtitleKey;
    }

    /** Accent colour used for the role line and the board header. */
    public int accent() {
        return accent;
    }

    /** Brighter colour for the NPC name on the nameplate and in the preview plate. */
    public int nameColor() {
        return nameColor;
    }

    public String texture() {
        return texture;
    }

    public boolean matches(String raw) {
        return raw != null && id.equalsIgnoreCase(raw.trim());
    }

    public static NpcKind of(String raw) {
        if (raw != null) {
            String value = raw.trim().toLowerCase(Locale.ROOT);
            for (NpcKind kind : values()) {
                if (kind.id.toLowerCase(Locale.ROOT).equals(value)) return kind;
            }
        }
        return ENGINEER;
    }

    /** True only for the four standard NPC ids (custom admin ids are not "known"). */
    public static boolean known(String raw) {
        if (raw == null) return false;
        String value = raw.trim().toLowerCase(Locale.ROOT);
        for (NpcKind kind : values()) {
            if (kind.id.toLowerCase(Locale.ROOT).equals(value)) return true;
        }
        return false;
    }

    /** Stable per-NPC key for saved boards (works for custom admin ids too). */
    public static String key(String raw) {
        if (raw == null || raw.isBlank()) return "engineer";
        return raw.trim().toLowerCase(Locale.ROOT);
    }
}
