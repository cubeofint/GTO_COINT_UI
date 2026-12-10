package com.coint.ui.playerinfo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Local privilege overrides. Used when LuckPerms is not installed (dev/test servers) and for
 * manual grants; when empty, the card falls back to LuckPerms and then to the free tier.
 */
public final class PrivilegeOverrides extends SavedData {
    private static final String ID = "coint_privileges";

    private final Map<UUID, String> groups = new HashMap<>();

    public static PrivilegeOverrides get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(PrivilegeOverrides::load, PrivilegeOverrides::new, ID);
    }

    public static PrivilegeOverrides load(CompoundTag tag) {
        PrivilegeOverrides data = new PrivilegeOverrides();
        ListTag rows = tag.getList("groups", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            try {
                data.groups.put(UUID.fromString(row.getString("uuid")), row.getString("group"));
            } catch (Throwable ignored) { }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag rows = new ListTag();
        for (Map.Entry<UUID, String> entry : groups.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putString("uuid", entry.getKey().toString());
            row.putString("group", entry.getValue());
            rows.add(row);
        }
        tag.put("groups", rows);
        return tag;
    }

    public String group(UUID id) {
        return id == null ? null : groups.get(id);
    }

    public void set(UUID id, String group) {
        if (id == null) return;
        if (group == null || group.isBlank()) {
            groups.remove(id);
        } else {
            groups.put(id, group);
        }
        setDirty();
    }

    public Map<UUID, String> all() {
        return groups;
    }
}
