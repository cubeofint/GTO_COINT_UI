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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-wide catalog of lots, keyed by the <b>seller</b>, not by the block.
 *
 * <p>A console is only an access point: breaking it must not wipe the shop. The lots stay here
 * (item references, prices, tiers, limits — never goods) and come back with the next console the
 * player places. While no console is loaded the rows are listed as OFFLINE.</p>
 */
public final class MarketSavedData extends SavedData {
    private static final String NAME = "coint_economy_market";
    private final Map<UUID, ConsoleLots> lots = new LinkedHashMap<>();

    public record ConsoleLots(UUID owner, ResourceLocation dimension, BlockPos pos,
                              List<TradeOffer> offers, List<BuyOrder> buys) {
    }

    public static MarketSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                MarketSavedData::load, MarketSavedData::new, NAME);
    }

    private static MarketSavedData load(CompoundTag tag) {
        MarketSavedData data = new MarketSavedData();
        ListTag list = tag.getList("Sellers", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag seller = list.getCompound(i);
            if (!seller.hasUUID("Owner")) {
                continue;
            }
            UUID owner = seller.getUUID("Owner");
            ResourceLocation dimension = ResourceLocation.tryParse(seller.getString("Dim"));
            if (dimension == null) {
                dimension = ResourceLocation.tryParse("minecraft:overworld");
            }
            BlockPos pos = seller.contains("X")
                    ? new BlockPos(seller.getInt("X"), seller.getInt("Y"), seller.getInt("Z"))
                    : null;
            List<TradeOffer> offers = new ArrayList<>();
            ListTag offerList = seller.getList("Offers", Tag.TAG_COMPOUND);
            for (int j = 0; j < offerList.size(); j++) {
                TradeOffer offer = TradeOffer.load(offerList.getCompound(j));
                if (!offer.item().isEmpty()) {
                    offers.add(offer);
                }
            }
            List<BuyOrder> buys = new ArrayList<>();
            ListTag buyList = seller.getList("Buys", Tag.TAG_COMPOUND);
            for (int j = 0; j < buyList.size(); j++) {
                BuyOrder order = BuyOrder.load(buyList.getCompound(j));
                if (!order.isEmpty()) {
                    buys.add(order);
                }
            }
            if (!offers.isEmpty() || !buys.isEmpty()) {
                data.lots.put(owner,
                        new ConsoleLots(owner, dimension, pos, List.copyOf(offers), List.copyOf(buys)));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (ConsoleLots console : lots.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("Owner", console.owner());
            row.putString("Dim", console.dimension().toString());
            if (console.pos() != null) {
                row.putInt("X", console.pos().getX());
                row.putInt("Y", console.pos().getY());
                row.putInt("Z", console.pos().getZ());
            }
            ListTag offerList = new ListTag();
            for (TradeOffer offer : console.offers()) {
                offerList.add(offer.save());
            }
            row.put("Offers", offerList);
            ListTag buyList = new ListTag();
            for (BuyOrder order : console.buys()) {
                buyList.add(order.save());
            }
            row.put("Buys", buyList);
            list.add(row);
        }
        tag.put("Sellers", list);
        return tag;
    }

    /** Mirrors the seller's current lots and buy orders; empty lists remove the console. */
    public void publish(UUID owner, ResourceLocation dimension, BlockPos pos,
                        List<TradeOffer> offers, List<BuyOrder> buys) {
        if (owner == null || dimension == null || pos == null) {
            return;
        }
        List<TradeOffer> offerCopy = new ArrayList<>();
        if (offers != null) {
            for (TradeOffer offer : offers) {
                if (!offer.isEmpty()) {
                    offerCopy.add(new TradeOffer(offer.item(), offer.price(), offer.tier(),
                            offer.limit()));
                }
            }
        }
        List<BuyOrder> buyCopy = new ArrayList<>();
        if (buys != null) {
            for (BuyOrder order : buys) {
                if (!order.isEmpty()) {
                    BuyOrder copy = new BuyOrder(order.item(), order.price(), order.tier(),
                            order.remaining());
                    buyCopy.add(copy);
                }
            }
        }
        if (offerCopy.isEmpty() && buyCopy.isEmpty()) {
            if (lots.remove(owner) != null) {
                setDirty();
            }
            return;
        }
        ConsoleLots current = lots.get(owner);
        if (current != null && pos.equals(current.pos())
                && dimension.equals(current.dimension())
                && sameState(current, offerCopy, buyCopy)) {
            return;   // nothing changed: keep the world save quiet
        }
        lots.put(owner, new ConsoleLots(owner, dimension, pos, List.copyOf(offerCopy),
                List.copyOf(buyCopy)));
        setDirty();
    }

    private static boolean sameState(ConsoleLots current, List<TradeOffer> offers,
                                     List<BuyOrder> buys) {
        return sameOffers(current.offers(), offers) && sameBuys(current.buys(), buys);
    }

    private static boolean sameBuys(List<BuyOrder> a, List<BuyOrder> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            BuyOrder left = a.get(i);
            BuyOrder right = b.get(i);
            if (left.price() != right.price()
                    || left.remaining() != right.remaining()
                    || !left.tier().equals(right.tier())
                    || !net.minecraft.world.item.ItemStack.isSameItemSameTags(
                    left.item(), right.item())) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameOffers(List<TradeOffer> a, List<TradeOffer> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            TradeOffer left = a.get(i);
            TradeOffer right = b.get(i);
            if (left.price() != right.price()
                    || left.limit() != right.limit()
                    || !left.tier().equals(right.tier())
                    || !net.minecraft.world.item.ItemStack.isSameItemSameTags(
                    left.item(), right.item())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Keeps the seller's lots but forgets the block address. Used when the old coordinates are
     * occupied by someone else's console — the lots must not follow the address and show up
     * under a foreign seller (that was the "one lot, two rows" bug).
     */
    public void orphan(UUID owner) {
        ConsoleLots current = owner == null ? null : lots.get(owner);
        if (current == null || current.pos() == null) {
            return;
        }
        lots.put(owner, new ConsoleLots(current.owner(), current.dimension(), null,
                current.offers(), current.buys()));
        setDirty();
    }

    public void remove(UUID owner) {
        if (owner != null && lots.remove(owner) != null) {
            setDirty();
        }
    }

    public ConsoleLots ofOwner(UUID owner) {
        return owner == null ? null : lots.get(owner);
    }

    public Collection<ConsoleLots> all() {
        return new ArrayList<>(lots.values());
    }
}
