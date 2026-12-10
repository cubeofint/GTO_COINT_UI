package com.coint.economy.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-wide index of trading consoles: {@code owner UUID -> console position}.
 *
 * <p>A console is the player's access point to the global market; the machine itself stores no
 * goods. The index lets a purchase resolve both ME networks (seller's console and buyer's
 * console) without scanning chunks. Consoles in other dimensions are kept with their dimension
 * so the catalog never looks up a nether console in the overworld.</p>
 */
public final class ConsoleRegistry extends SavedData {
    private static final String NAME = "coint_economy_consoles";
    private final Map<UUID, Entry> consoles = new HashMap<>();

    /** One registered console: owner, dimension and position. */
    public record Entry(UUID owner, ResourceLocation dimension, BlockPos pos) {
    }

    public static ConsoleRegistry get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                ConsoleRegistry::load, ConsoleRegistry::new, NAME);
    }

    private static ConsoleRegistry load(CompoundTag tag) {
        ConsoleRegistry data = new ConsoleRegistry();
        ListTag list = tag.getList("Consoles", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("Owner")) {
                continue;
            }
            ResourceLocation dimension = ResourceLocation.tryParse(
                    entry.contains("Dim") ? entry.getString("Dim") : "minecraft:overworld");
            if (dimension == null) {
                dimension = ResourceLocation.tryParse("minecraft:overworld");
            }
            data.consoles.put(entry.getUUID("Owner"), new Entry(entry.getUUID("Owner"), dimension,
                    new BlockPos(entry.getInt("X"), entry.getInt("Y"), entry.getInt("Z"))));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        consoles.forEach((owner, entry) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("Owner", owner);
            row.putString("Dim", entry.dimension().toString());
            row.putInt("X", entry.pos().getX());
            row.putInt("Y", entry.pos().getY());
            row.putInt("Z", entry.pos().getZ());
            list.add(row);
        });
        tag.put("Consoles", list);
        return tag;
    }

    public void register(UUID owner, ResourceLocation dimension, BlockPos pos) {
        if (owner == null || dimension == null || pos == null) {
            return;
        }
        Entry next = new Entry(owner, dimension, pos.immutable());
        Entry previous = consoles.put(owner, next);
        if (!next.equals(previous)) {
            setDirty();
        }
    }

    public void unregister(UUID owner, BlockPos pos) {
        Entry entry = owner == null ? null : consoles.get(owner);
        if (entry != null && pos != null && pos.equals(entry.pos())) {
            consoles.remove(owner);
            setDirty();
        }
    }

    public Entry consoleOf(UUID owner) {
        return owner == null ? null : consoles.get(owner);
    }

    /** Snapshot of every known console; used by the market catalog. */
    public Collection<Entry> all() {
        return new ArrayList<>(consoles.values());
    }

    /** Consoles of one player, newest first is not meaningful here: a player owns exactly one. */
    public List<Entry> ofPlayer(UUID owner) {
        Entry entry = consoleOf(owner);
        return entry == null ? List.of() : List.of(entry);
    }
}
