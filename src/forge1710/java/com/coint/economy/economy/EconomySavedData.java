package com.coint.economy.economy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.storage.MapStorage;

/**
 * World-scoped persistence for the gluon economy: balances, ledger tail and lifetime counters.
 *
 * <p>
 * Stored as {@code world/data/coint_economy.dat}. The file is written by the normal world
 * save; every mutation calls {@link #markDirty()} through {@link EconomyPersistence}. Only the
 * newest {@link Ledger#MAX_ENTRIES} transactions are kept, so the file stays bounded.
 * </p>
 */
public final class EconomySavedData extends WorldSavedData {

    private static final String ID = "coint_economy";
    private static final int VERSION = 1;

    private Map<UUID, Long> balances = new HashMap<>();
    private List<LedgerEntry> entries = new ArrayList<>();
    private long minted;
    private long burned;

    public EconomySavedData(String name) {
        super(name);
    }

    public static EconomySavedData get(MinecraftServer server) {
        MapStorage storage = server.worldServerForDimension(0).mapStorage;
        EconomySavedData saved = (EconomySavedData) storage.loadData(EconomySavedData.class, ID);
        if (saved == null) {
            saved = new EconomySavedData(ID);
            storage.setData(ID, saved);
        }
        return saved;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {

        NBTTagCompound balanceTag = tag.getCompoundTag("balances");
        for (Object keyValue : balanceTag.func_150296_c()) {
            try {
                balances.put(UUID.fromString((String) keyValue), balanceTag.getLong((String) keyValue));
            } catch (Throwable ignored) {}
        }

        NBTTagList ledger = tag.getTagList("ledger", 10);
        for (int i = 0; i < ledger.tagCount(); i++) {
            NBTTagCompound row = ledger.getCompoundTagAt(i);
            try {
                UUID from = row.hasKey("from") ? UUID.fromString(row.getString("from")) : null;
                UUID to = row.hasKey("to") ? UUID.fromString(row.getString("to")) : null;
                LedgerEntry.Type type = LedgerEntry.Type.valueOf(row.getString("type"));
                entries.add(
                    new LedgerEntry(
                        row.getLong("time"),
                        type,
                        from,
                        to,
                        row.getLong("amount"),
                        row.getString("reason")));
            } catch (Throwable ignored) {}
        }

        minted = tag.getLong("minted");
        burned = tag.getLong("burned");
        // older files may carry no counters: rebuild them from the restored rows
        if (!tag.hasKey("minted") && !entries.isEmpty()) {
            for (LedgerEntry entry : entries) {
                switch (entry.type()) {
                    case MINT -> minted += entry.amount();
                    case BURN -> burned += entry.amount();
                    case ADMIN -> {
                        if (entry.from() == null) minted += entry.amount();
                        else burned += entry.amount();
                    }
                    default -> {}
                }
            }
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        // always persist the live stores: markDirty() is called after every mutation
        balances = GluonStore.allBalances();
        entries = Ledger.last(Ledger.MAX_ENTRIES);
        minted = Ledger.mintedTotal();
        burned = Ledger.burnedTotal();

        tag.setInteger("dataVersion", VERSION);

        NBTTagCompound balanceTag = new NBTTagCompound();
        for (Map.Entry<UUID, Long> e : balances.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                balanceTag.setLong(
                    e.getKey()
                        .toString(),
                    e.getValue());
            }
        }
        tag.setTag("balances", balanceTag);

        NBTTagList ledger = new NBTTagList();
        for (LedgerEntry e : entries) {
            NBTTagCompound row = new NBTTagCompound();
            row.setLong("time", e.time());
            row.setString(
                "type",
                e.type()
                    .name());
            if (e.from() != null) row.setString(
                "from",
                e.from()
                    .toString());
            if (e.to() != null) row.setString(
                "to",
                e.to()
                    .toString());
            row.setLong("amount", e.amount());
            row.setString("reason", e.reason() == null ? "" : e.reason());
            ledger.appendTag(row);
        }
        tag.setTag("ledger", ledger);
        tag.setLong("minted", minted);
        tag.setLong("burned", burned);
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
