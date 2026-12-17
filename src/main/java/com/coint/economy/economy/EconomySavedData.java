package com.coint.economy.economy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * World-scoped persistence for the gluon economy: balances, ledger tail and lifetime counters.
 *
 * <p>Stored as {@code world/data/coint_economy.dat}. The file is written by the normal world
 * save; every mutation calls {@link #setDirty()} through {@link EconomyPersistence}. Only the
 * newest {@link Ledger#MAX_ENTRIES} transactions are kept, so the file stays bounded.</p>
 */
public final class EconomySavedData extends SavedData {
    private static final String ID = "coint_economy";
    private static final int VERSION = 1;

    private Map<UUID, Long> balances = new HashMap<>();
    private List<LedgerEntry> entries = new ArrayList<>();
    private long minted;
    private long burned;
    // Keep the paid watermark in the same NBT snapshot as the balance. A repeated SQL
    // snapshot after reconnect or crash can then credit only the as-yet unpaid delta.
    private CompoundTag gatePayments = new CompoundTag();

    public int creditGateTotal(UUID player, UUID run, int total) {
        if (total < 0 || total > 11750) return -1;
        String key = run + "/" + player;
        int delta = total - gatePayments.getInt(key);
        if (delta <= 0) return 0;
        if (!GluonStore.credit(player, delta * GluonMath.UNITS_PER_GLUON, "Ремонт Параллакса " + run)) return -1;
        gatePayments.putInt(key, total);
        setDirty();
        return delta;
    }

    public static EconomySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(EconomySavedData::load, EconomySavedData::new, ID);
    }

    public static EconomySavedData load(CompoundTag tag) {
        EconomySavedData data = new EconomySavedData();
        data.gatePayments = tag.getCompound("gatePayments").copy();

        CompoundTag balanceTag = tag.getCompound("balances");
        for (String key : balanceTag.getAllKeys()) {
            try {
                data.balances.put(UUID.fromString(key), balanceTag.getLong(key));
            } catch (Throwable ignored) { }
        }

        ListTag ledger = tag.getList("ledger", Tag.TAG_COMPOUND);
        for (int i = 0; i < ledger.size(); i++) {
            CompoundTag row = ledger.getCompound(i);
            try {
                UUID from = row.contains("from") ? UUID.fromString(row.getString("from")) : null;
                UUID to = row.contains("to") ? UUID.fromString(row.getString("to")) : null;
                LedgerEntry.Type type = LedgerEntry.Type.valueOf(row.getString("type"));
                data.entries.add(new LedgerEntry(row.getLong("time"), type, from, to,
                        row.getLong("amount"), row.getString("reason")));
            } catch (Throwable ignored) { }
        }

        data.minted = tag.getLong("minted");
        data.burned = tag.getLong("burned");
        // older files may carry no counters: rebuild them from the restored rows
        if (!tag.contains("minted") && !data.entries.isEmpty()) {
            for (LedgerEntry entry : data.entries) {
                switch (entry.type()) {
                    case MINT -> data.minted += entry.amount();
                    case BURN -> data.burned += entry.amount();
                    case ADMIN -> {
                        if (entry.from() == null) data.minted += entry.amount();
                        else data.burned += entry.amount();
                    }
                    default -> { }
                }
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        // always persist the live stores: setDirty() is called after every mutation
        balances = GluonStore.allBalances();
        entries = Ledger.last(Ledger.MAX_ENTRIES);
        minted = Ledger.mintedTotal();
        burned = Ledger.burnedTotal();

        tag.putInt("dataVersion", VERSION);
        tag.put("gatePayments", gatePayments.copy());

        CompoundTag balanceTag = new CompoundTag();
        for (Map.Entry<UUID, Long> e : balances.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                balanceTag.putLong(e.getKey().toString(), e.getValue());
            }
        }
        tag.put("balances", balanceTag);

        ListTag ledger = new ListTag();
        for (LedgerEntry e : entries) {
            CompoundTag row = new CompoundTag();
            row.putLong("time", e.time());
            row.putString("type", e.type().name());
            if (e.from() != null) row.putString("from", e.from().toString());
            if (e.to() != null) row.putString("to", e.to().toString());
            row.putLong("amount", e.amount());
            row.putString("reason", e.reason() == null ? "" : e.reason());
            ledger.add(row);
        }
        tag.put("ledger", ledger);
        tag.putLong("minted", minted);
        tag.putLong("burned", burned);
        return tag;
    }

    /** Balances loaded from the world file. */
    public Map<UUID, Long> balances() {
        return balances;
    }

    /** Ledger rows loaded from the world file, newest first. */
    public List<LedgerEntry> entries() {
        return entries;
    }

    public long minted() {
        return minted;
    }

    public long burned() {
        return burned;
    }
}
