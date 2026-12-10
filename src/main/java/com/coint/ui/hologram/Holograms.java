package com.coint.ui.hologram;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** World-scoped decorative holograms (the God Forge neutron star). */
public final class Holograms extends SavedData {
    private static final String ID = "coint_holograms";
    private static final int VERSION = 1;
    private static final int MAX = 64;

    public record Entry(String dimension, double x, double y, double z, float scale, float yaw) {}

    private final List<Entry> entries = new ArrayList<>();

    public static Holograms get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(Holograms::load, Holograms::new, ID);
    }

    public static Holograms load(CompoundTag tag) {
        Holograms data = new Holograms();
        ListTag rows = tag.getList("holograms", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            data.entries.add(new Entry(row.getString("dim"),
                    row.getDouble("x"), row.getDouble("y"), row.getDouble("z"),
                    row.contains("scale") ? row.getFloat("scale") : 0.6F,
                    row.getFloat("yaw")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("version", VERSION);
        ListTag rows = new ListTag();
        for (Entry entry : entries) {
            CompoundTag row = new CompoundTag();
            row.putString("dim", entry.dimension());
            row.putDouble("x", entry.x());
            row.putDouble("y", entry.y());
            row.putDouble("z", entry.z());
            row.putFloat("scale", entry.scale());
            row.putFloat("yaw", entry.yaw());
            rows.add(row);
        }
        tag.put("holograms", rows);
        return tag;
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public static Entry add(MinecraftServer server, ServerLevel level, Vec3 pos, float scale, float yaw) {
        Holograms data = get(server);
        if (data.entries.size() >= MAX) data.entries.remove(0);
        Entry entry = new Entry(level.dimension().location().toString(),
                pos.x, pos.y, pos.z, Math.max(0.05F, Math.min(20F, scale)), yaw);
        data.entries.add(entry);
        data.setDirty();
        return entry;
    }

    public static Entry removeNearest(MinecraftServer server, ServerLevel level, Vec3 pos, double radius) {
        Holograms data = get(server);
        String dim = level.dimension().location().toString();
        int best = -1;
        double bestDistance = radius * radius;
        for (int i = 0; i < data.entries.size(); i++) {
            Entry entry = data.entries.get(i);
            if (!entry.dimension().equals(dim)) continue;
            double dx = entry.x() - pos.x;
            double dy = entry.y() - pos.y;
            double dz = entry.z() - pos.z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        if (best < 0) return null;
        Entry removed = data.entries.remove(best);
        data.setDirty();
        return removed;
    }
}
