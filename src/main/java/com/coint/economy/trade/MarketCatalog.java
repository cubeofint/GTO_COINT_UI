package com.coint.economy.trade;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import com.coint.economy.economy.GluonStore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the global catalog a terminal shows: every console on the server, its live offers and the
 * live ME stock. Seller chunks that are not loaded are listed as OFFLINE instead of disappearing.
 *
 * <p>Rows carry opaque {@link LotSessions} ids instead of coordinates. Display names are computed
 * once for sorting, and the "fits in the buyer's ME" probe is cached per item, so a large catalog
 * does not turn into hundreds of duplicate AE simulations.</p>
 */
public final class MarketCatalog {
    private static final int MAX_ROWS = 1000;
    static final int MAX_BUY_ROWS = 256;

    private MarketCatalog() {
    }

    /** Catalog rows plus the opener's total number of ME item types and the lot-id session. */
    public record Catalog(List<CatalogEntry> entries, int meTypes,
                          Map<Long, LotSessions.Ref> session) {
    }

    private record Row(CatalogEntry entry, String sortName) {
    }

    private record BuyRow(BuyOrderEntry entry, String sortName) {
    }

    public static Catalog build(ServerPlayer viewer, ExchangerBlockEntity selfConsole) {
        List<Row> rows = new ArrayList<>();
        Map<Long, LotSessions.Ref> session = LotSessions.newSession();
        java.util.Set<String> seenConsoles = new java.util.HashSet<>();
        Map<String, Boolean> fitCache = new HashMap<>();
        int meTypes = 0;
        if (viewer == null || viewer.getServer() == null) {
            return new Catalog(List.of(), 0, session);
        }
        MinecraftServer server = viewer.getServer();
        MarketSavedData market = MarketSavedData.get(server.overworld());

        MEStorage receiver = null;
        if (selfConsole != null && selfConsole.canEdit(viewer)) {
            receiver = selfConsole.storage();
            meTypes = selfConsole.meTypeCount();
        }

        for (MarketSavedData.ConsoleLots console : market.all()) {
            if (console.pos() == null) {
                continue;   // orphaned seller: lots are dormant until a new console is placed
            }
            ServerLevel level = server.getLevel(
                    ResourceKey.create(Registries.DIMENSION, console.dimension()));
            boolean loaded = level != null && level.hasChunkAt(console.pos());
            ExchangerBlockEntity block = null;
            if (loaded) {
                if (level.getBlockEntity(console.pos()) instanceof ExchangerBlockEntity found) {
                    if (found.getOwnerUuid() != null
                            && found.getOwnerUuid().equals(console.owner())) {
                        block = found;
                    } else {
                        // Someone else's console now stands at the old address: the rows would
                        // show that console's goods under this seller. Forget the address.
                        market.orphan(console.owner());
                        continue;
                    }
                }
                // Console missing: keep the lots listed as OFFLINE.
            }
            if (block != null) {
                String key = console.dimension() + "@" + console.pos().asLong();
                if (!seenConsoles.add(key)) {
                    continue;   // the same console can only be listed once
                }
            }

            boolean offline = block == null || !block.isOnline();
            List<TradeOffer> offers = block != null ? block.offers() : console.offers();
            String seller = TradeText.clean(block != null ? block.getOwnerName() : "", 24);
            boolean own = console.owner().equals(viewer.getUUID())
                    || ConsoleAccess.sameTeam(console.owner(), viewer.getUUID());
            boolean here = block != null && block == selfConsole;

            for (int index = 0; index < offers.size() && rows.size() < MAX_ROWS; index++) {
                TradeOffer offer = offers.get(index);
                if (offer.isEmpty() || TradeRules.isBlocked(offer.item())) {
                    continue;
                }
                long stock = offline ? 0L : block.stockOf(index);
                boolean fits = !offline && !own && fits(receiver, offer.item(), "", fitCache);
                long lotId = LotSessions.add(session, console.dimension(), console.pos(), index,
                        offer.item());
                String sortName = ItemNames.display(offer.item()).toLowerCase(Locale.ROOT);
                CatalogEntry entry = new CatalogEntry(lotId, index, seller, own, here, offline,
                        fits, offer.display(), offer.price(), offer.tier(), offer.limit(), stock);
                rows.add(new Row(entry, sortName));
            }
        }

        rows.sort(Comparator
                // Own lots go last: a seller with a full page of offers must still see the
                // network's goods first, otherwise the shop looks empty for them.
                .comparing((Row row) -> row.entry().own())
                .thenComparing(Row::sortName)
                .thenComparingLong(row -> row.entry().price()));
        List<CatalogEntry> entries = new ArrayList<>(rows.size());
        for (Row row : rows) {
            entries.add(row.entry());
        }
        return new Catalog(entries, meTypes, session);
    }

    /** One-unit space probe on the receiver's ME network, cached per key for this build. */
    private static boolean fits(MEStorage receiver, ItemStack item, String prefix,
                                Map<String, Boolean> cache) {
        if (receiver == null || item == null || item.isEmpty()) {
            return false;
        }
        var id = ForgeRegistries.ITEMS.getKey(item.getItem());
        String key = prefix + (id == null ? item.getItem().getDescriptionId() : id.toString());
        Boolean cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        AEItemKey aeKey = AEItemKey.of(item);
        boolean fits = aeKey != null
                && receiver.insert(aeKey, 1L, Actionable.SIMULATE, IActionSource.empty()) == 1L;
        cache.put(key, fits);
        return fits;
    }

    /**
     * The global buy-order board: every console's open orders, with the buyer's ME probe so a
     * seller sees "no space" before clicking. Rows carry opaque ids resolved server-side.
     */
    public static List<BuyOrderEntry> buildBuyOrders(ServerPlayer viewer,
                                                     Map<Long, LotSessions.Ref> session) {
        if (viewer == null || viewer.getServer() == null) {
            return List.of();
        }
        MinecraftServer server = viewer.getServer();
        MarketSavedData market = MarketSavedData.get(server.overworld());
        List<BuyRow> rows = new ArrayList<>();
        Map<String, Boolean> fitCache = new HashMap<>();

        for (MarketSavedData.ConsoleLots console : market.all()) {
            if (console.pos() == null || console.buys().isEmpty()) {
                continue;   // orphaned owner: orders come back with the next console
            }
            ServerLevel level = server.getLevel(
                    ResourceKey.create(Registries.DIMENSION, console.dimension()));
            boolean loaded = level != null && level.hasChunkAt(console.pos());
            ExchangerBlockEntity block = null;
            if (loaded) {
                if (level.getBlockEntity(console.pos()) instanceof ExchangerBlockEntity found) {
                    if (console.owner().equals(found.getOwnerUuid())) {
                        block = found;
                    } else {
                        market.orphan(console.owner());
                        continue;
                    }
                }
            }

            boolean offline = block == null || !block.isOnline();
            MEStorage ownerStorage = block == null || !block.meConnected() ? null : block.storage();
            String buyer = TradeText.clean(block != null ? block.getOwnerName() : "", 24);
            boolean own = console.owner().equals(viewer.getUUID())
                    || ConsoleAccess.sameTeam(console.owner(), viewer.getUUID());
            String netKey = console.dimension() + "@" + console.pos().asLong() + "#";

            for (int index = 0; index < console.buys().size() && rows.size() < MAX_BUY_ROWS; index++) {
                BuyOrder order = console.buys().get(index);
                if (order.isEmpty() || TradeRules.isBlocked(order.item())) {
                    continue;
                }
                boolean fits = !offline && ownerStorage != null
                        && fits(ownerStorage, order.item(), netKey, fitCache);
                boolean funded = !offline && funded(console.owner(), order);
                long id = LotSessions.addBuy(session, console.dimension(), console.pos(), index,
                        order.item());
                BuyOrderEntry entry = new BuyOrderEntry(id, buyer, own, offline, fits, funded,
                        order.display(), order.price(), order.tier(), order.remaining());
                rows.add(new BuyRow(entry, ItemNames.display(order.item()).toLowerCase(Locale.ROOT)));
            }
        }

        rows.sort(Comparator
                .comparing((BuyRow row) -> row.entry().own())
                .thenComparing(BuyRow::sortName)
                .thenComparingLong(row -> -row.entry().price()));
        List<BuyOrderEntry> entries = new ArrayList<>(rows.size());
        for (BuyRow row : rows) {
            entries.add(row.entry());
        }
        return entries;
    }

    /** Can the buyer pay for the whole remaining order right now? */
    private static boolean funded(java.util.UUID owner, BuyOrder order) {
        long balance = GluonStore.balanceOf(owner);
        if (order.price() <= 0L || order.remaining() <= 0) {
            return false;
        }
        if (order.price() > Long.MAX_VALUE / order.remaining()) {
            return false;
        }
        return balance >= order.price() * order.remaining();
    }
}
