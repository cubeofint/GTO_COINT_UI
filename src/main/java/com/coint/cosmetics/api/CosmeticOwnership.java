package com.coint.cosmetics.api;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player ownership of cosmetics - the single source of truth for "did this player unlock
 * this cosmetic?". Battle pass, events, shop purchases all call {@link #grant} / {@link #revoke};
 * the cosmetics mod itself never depends on those systems.
 * <p>
 * Stored in the player's persistent NBT, so it survives death/respawn/dimension changes.
 * Legacy unlocks written by COINT_UI ({@code coint_ui_unlocked_cosmetics}) are migrated lazily.
 */
public final class CosmeticOwnership {
    /** NBT list of owned cosmetic ids. */
    public static final String KEY = "coint_cosmetics_owned";
    /** Unlocks written by older COINT_UI battle-pass rewards; imported on first read. */
    private static final String LEGACY_KEY = "coint_ui_unlocked_cosmetics";

    /** Players who test the menu as a regular player (no OP/creative bypass). */
    private static final Set<UUID> SIMULATED = ConcurrentHashMap.newKeySet();

    private CosmeticOwnership() {
    }

    public static boolean has(ServerPlayer player, String id) {
        migrate(player);
        return contains(player, id);
    }

    /** All owned ids, in insertion order. */
    public static List<String> owned(ServerPlayer player) {
        migrate(player);
        ListTag list = player.getPersistentData().getList(KEY, Tag.TAG_STRING);
        List<String> ids = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            ids.add(list.getString(i));
        }
        return ids;
    }

    public static void grant(ServerPlayer player, String id) {
        grant(player, id, "Выдача");
    }

    public static void grant(ServerPlayer player, String id, String source) {
        migrate(player);
        if (contains(player, id)) {
            return;
        }
        ListTag list = player.getPersistentData().getList(KEY, Tag.TAG_STRING).copy();
        list.add(StringTag.valueOf(id));
        player.getPersistentData().put(KEY, list);
        String name = com.coint.cosmetics.CosmeticMod.getCosmeticById(id)
                .map(com.coint.cosmetics.api.CosmeticNames::of)
                .orElse(id);
        com.coint.ui.discord.DiscordLog.cosmetic("Косметика получена",
                "Игрок: **" + player.getGameProfile().getName() + "**\n"
                        + "Косметика: **" + name + "**\n"
                        + "ID: `" + id + "`\n"
                        + "Причина: **" + (source == null || source.isBlank() ? "Выдача" : source) + "**");
    }

    public static void revoke(ServerPlayer player, String id) {
        migrate(player);
        var data = player.getPersistentData();
        ListTag old = data.getList(KEY, Tag.TAG_STRING);
        ListTag kept = new ListTag();
        for (int i = 0; i < old.size(); i++) {
            if (!id.equals(old.getString(i))) {
                kept.add(StringTag.valueOf(old.getString(i)));
            }
        }
        data.put(KEY, kept);

        // Also strip the id from the legacy list, otherwise the migration would bring it back.
        if (data.contains(LEGACY_KEY, Tag.TAG_LIST)) {
            ListTag legacy = data.getList(LEGACY_KEY, Tag.TAG_STRING);
            ListTag legacyKept = new ListTag();
            for (int i = 0; i < legacy.size(); i++) {
                if (!id.equals(legacy.getString(i))) {
                    legacyKept.add(StringTag.valueOf(legacy.getString(i)));
                }
            }
            data.put(LEGACY_KEY, legacyKept);
        }
    }

    // ---------- test mode ----------

    public static boolean isSimulated(ServerPlayer player) {
        return SIMULATED.contains(player.getUUID());
    }

    /** Toggles "act like a regular player" mode; returns the new state. */
    public static boolean toggleSimulated(ServerPlayer player) {
        UUID id = player.getUUID();
        if (!SIMULATED.remove(id)) {
            SIMULATED.add(id);
        }
        return SIMULATED.contains(id);
    }

    // ---------- internals ----------

    private static boolean contains(ServerPlayer player, String id) {
        ListTag list = player.getPersistentData().getList(KEY, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.getString(i))) {
                return true;
            }
        }
        return false;
    }

    private static void migrate(ServerPlayer player) {
        migrateLegacy(player);
        migrateVariants(player);
    }

    /**
     * Legacy standalone colour variants (e.g. {@code winter_wings_krasnoe_i_beloe}) grant the
     * canonical palette item, so a player who only owned the red wings keeps access after the
     * palette merge. Idempotent; the old id is kept so nothing is lost.
     */
    private static void migrateVariants(ServerPlayer player) {
        var data = player.getPersistentData();
        ListTag list = data.getList(KEY, Tag.TAG_STRING);
        if (list.isEmpty()) {
            return;
        }
        ListTag merged = list.copy();
        boolean changed = false;
        for (int i = 0; i < list.size(); i++) {
            String canonical = CosmeticVariants.canonicalId(list.getString(i));
            if (canonical == null) {
                continue;
            }
            boolean known = false;
            for (int j = 0; j < merged.size(); j++) {
                if (canonical.equals(merged.getString(j))) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                merged.add(StringTag.valueOf(canonical));
                changed = true;
            }
        }
        if (changed) {
            data.put(KEY, merged);
        }
    }

    /** Imports the old COINT_UI unlock list once (idempotent, keeps the old tag untouched). */
    private static void migrateLegacy(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(LEGACY_KEY, Tag.TAG_LIST)) {
            return;
        }
        ListTag legacy = data.getList(LEGACY_KEY, Tag.TAG_STRING);
        if (legacy.isEmpty()) {
            return;
        }
        ListTag merged = data.getList(KEY, Tag.TAG_STRING).copy();
        boolean changed = false;
        for (int i = 0; i < legacy.size(); i++) {
            String id = legacy.getString(i);
            boolean known = false;
            for (int j = 0; j < merged.size(); j++) {
                if (id.equals(merged.getString(j))) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                merged.add(StringTag.valueOf(id));
                changed = true;
            }
        }
        if (changed) {
            data.put(KEY, merged);
        }
        // One-shot migration: drop the legacy tag, otherwise revoked ids would come back.
        data.remove(LEGACY_KEY);
    }
}
