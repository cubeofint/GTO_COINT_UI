package com.coint.economy.trade;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.util.AECableType;
import com.coint.economy.economy.EconomyConfig;
import com.coint.economy.economy.GluonMath;
import com.coint.economy.economy.GluonStore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Block entity of the trading console.
 *
 * <p>The machine is a <b>console</b>, not a chest: it stores no goods. It joins the owner's ME
 * network, publishes up to {@value #MAX_OFFERS} offers (item reference + gluon price + tier +
 * purchase limit) and moves goods directly between two ME networks when someone buys. Both the
 * withdrawal from the seller and the deposit into the buyer are simulated first, so a full ME
 * network fails the deal instead of dropping items on the floor.</p>
 */
public class ExchangerBlockEntity extends BlockEntity implements IInWorldGridNodeHost, IActionHost,
        GeoAnimatable {
    public static final int MAX_OFFERS = 8;
    public static final int MAX_PICKER_ITEMS = 512;
    private static final RawAnimation WORK = RawAnimation.begin().thenLoop("work");

    private static final IGridNodeListener<ExchangerBlockEntity> NODE_LISTENER =
            new IGridNodeListener<>() {
                @Override
                public void onSaveChanges(ExchangerBlockEntity owner, IGridNode node) {
                    owner.setChangedAndSync();
                }
            };

    private final IManagedGridNode mainNode;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final List<TradeOffer> offers = new ArrayList<>();
    private final List<BuyOrder> buys = new ArrayList<>();
    private UUID ownerUuid;
    private String ownerName = "";
    /** Client-display mirror pushed to the terminal board (syncDisplay). */
    private boolean meOnline;
    private long gluonBalance;
    private long goodsCount;

    public ExchangerBlockEntity(BlockPos pos, BlockState state) {
        super(TradeRegistry.EXCHANGER_BE.get(), pos, state);
        this.mainNode = GridHelper.createManagedNode(this, NODE_LISTENER)
                .setTagName("mainNode")
                .setInWorldNode(true)
                .setExposedOnSides(EnumSet.allOf(Direction.class))
                .setIdlePowerUsage(1.0D)
                .setVisualRepresentation(TradeRegistry.EXCHANGER_ITEM.get());
    }

    /* --------------------------------------------------------------- access */

    public void setOwner(Player player) {
        if (player != null && ownerUuid == null) {
            ownerUuid = player.getUUID();
            ownerName = player.getGameProfile().getName();
            mainNode.setOwningPlayer(player);
            registerConsole();
            adoptMarketLots();
            syncDisplay();
            setChangedAndSync();
        }
    }

    /**
     * Repairs the console when its owner opens it: the registry index may have been stolen by a
     * second console and the market entry may still point at an old address (that showed the
     * seller as offline and made "remove lot" target the wrong block).
     */
    public void ensureRegistered(Player player) {
        if (player != null && ownerUuid != null && ownerUuid.equals(player.getUUID())) {
            registerConsole();
            adoptMarketLots();
        }
    }

    /**
     * Lots and prices belong to the console owner only. Operators get no override here on purpose:
     * an admin must not be able to plant lots in someone else's shop just by opening it.
     */
    public boolean canEdit(Player player) {
        return player != null && ownerUuid != null && ownerUuid.equals(player.getUUID());
    }

    public String getOwnerName() {
        return ownerName == null ? "" : ownerName;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    /* ----------------------------------------------------------------- ME */

    /** The owner's ME network, or {@code null} when the console is unloaded/unpowered/offline. */
    public MEStorage storage() {
        if (!mainNode.isOnline()) {
            return null;
        }
        IGrid grid = mainNode.getGrid();
        return grid == null ? null : grid.getStorageService().getInventory();
    }

    public IActionSource actionSource() {
        return IActionSource.ofMachine(this);
    }

    public boolean isOnline() {
        return mainNode.isOnline();
    }

    /**
     * True only when the console is powered <b>and</b> attached to a real grid (at least one other
     * node). A freshly placed, uncabled console is a grid of one — it must not claim "МЭ в сети".
     */
    public boolean meConnected() {
        if (!mainNode.isOnline()) {
            return false;
        }
        IGrid grid = mainNode.getGrid();
        if (grid == null) {
            return false;
        }
        int nodes = 0;
        for (IGridNode ignored : grid.getNodes()) {
            if (++nodes > 1) {
                return true;
            }
        }
        return false;
    }

    /** Live amount of one offer in the owner's ME network. */
    public long stockOf(int index) {
        TradeOffer offer = offer(index);
        if (offer == null || offer.item().isEmpty()) {
            return 0L;
        }
        MEStorage storage = storage();
        if (storage == null) {
            return 0L;
        }
        AEItemKey key = AEItemKey.of(offer.item());
        return key == null ? 0L : storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, actionSource());
    }

    public boolean isFormed() {
        BlockState state = getBlockState();
        return state.hasProperty(ExchangerBlock.FORMED) && state.getValue(ExchangerBlock.FORMED);
    }

    public boolean isMeOnline() {
        return meOnline;
    }

    /** Owner's gluon balance in milli-gluons as shown on the terminal board. */
    public long getGluonBalance() {
        return gluonBalance;
    }

    /** Total amount of listed goods currently available in the owner's ME network. */
    public long getGoodsCount() {
        return goodsCount;
    }

    /**
     * Recomputes the numbers shown on the terminal's external board and pushes them to clients
     * when something changed. Runs on the server once per second from the block ticker.
     */
    public void syncDisplay() {
        if (level == null || level.isClientSide) {
            return;
        }
        boolean online = meConnected();
        long balance = ownerUuid == null ? 0L : GluonStore.balanceOf(ownerUuid);
        long goods = 0L;
        if (online) {
            MEStorage storage = storage();
            if (storage != null) {
                for (TradeOffer offer : offers) {
                    if (offer == null || offer.item().isEmpty()) {
                        continue;
                    }
                    AEItemKey key = AEItemKey.of(offer.item());
                    if (key == null) {
                        continue;
                    }
                    long amount = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE,
                            actionSource());
                    if (amount > 0L) {
                        goods = goods > Long.MAX_VALUE - amount ? Long.MAX_VALUE : goods + amount;
                    }
                }
            }
        }
        if (online != meOnline || balance != gluonBalance || goods != goodsCount) {
            meOnline = online;
            gluonBalance = balance;
            goodsCount = goods;
            setChangedAndSync();
        }
    }

    /** Number of distinct item types the console's ME network currently holds. */
    public int meTypeCount() {
        MEStorage storage = storage();
        if (storage == null) {
            return 0;
        }
        KeyCounter counter = storage.getAvailableStacks();
        int types = 0;
        for (var entry : counter) {
            if (entry.getKey() instanceof AEItemKey && entry.getLongValue() > 0L) {
                types++;
            }
        }
        return types;
    }

    /* --------------------------------------------------------------- offers */

    public List<TradeOffer> offers() {
        return List.copyOf(offers);
    }

    public TradeOffer offer(int index) {
        return index >= 0 && index < offers.size() ? offers.get(index) : null;
    }

    public enum AddResult {
        OK, NO_ME, NO_STOCK, NO_SPACE, DUPLICATE, FULL, BAD_ITEM, BAD_PRICE, BAD_QUANTITY,
        BLOCKED_ITEM, BELOW_MIN_PRICE
    }

    /**
     * Public minimum unit price in fixed gluon units, 0 when the item has no minimum.
     * Matches the green "Минимальная цена" line in the item tooltip.
     */
    public static long minimumPrice(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0L;
        }
        var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return 0L;
        }
        try {
            Double base = com.coint.economy.pricecalc.PriceCalcStorage.getItemUnitPrice(id);
            if (base != null && Double.isFinite(base) && base > 0D) {
                return GluonMath.fromDisplay(base);
            }
        } catch (Throwable ignored) {
            // No minimum is better than breaking the terminal.
        }
        return 0L;
    }

    private static AddResult checkPrice(ItemStack stack, long price) {
        if (price <= 0L) {
            return AddResult.BAD_PRICE;
        }
        long min = minimumPrice(stack);
        return min > 0L && price < min ? AddResult.BELOW_MIN_PRICE : AddResult.OK;
    }

    public AddResult addOffer(ServerPlayer player, ItemStack stack, long price, String tier,
                              int limit) {
        if (stack == null || stack.isEmpty()) {
            return AddResult.BAD_ITEM;
        }
        if (TradeRules.isBlocked(stack)) {
            return AddResult.BLOCKED_ITEM;
        }
        AddResult priceCheck = checkPrice(stack, price);
        if (priceCheck != AddResult.OK) {
            return priceCheck;
        }
        int cap = player == null ? MAX_OFFERS : TradeTiers.maxLots(player);
        if (offers.size() >= cap) {
            return AddResult.FULL;
        }
        for (TradeOffer offer : offers) {
            if (offer.sameItem(stack)) {
                return AddResult.DUPLICATE;
            }
        }
        MEStorage storage = storage();
        if (storage == null) {
            return AddResult.NO_ME;
        }
        AEItemKey key = AEItemKey.of(stack);
        if (key == null) {
            return AddResult.BAD_ITEM;
        }
        if (storage.extract(key, 1L, Actionable.SIMULATE, actionSource()) <= 0L) {
            return AddResult.NO_STOCK;
        }
        offers.add(new TradeOffer(stack, price, withItemEra(stack, tier), limit));
        setChangedAndSync();
        publishToMarket();
        return AddResult.OK;
    }

    /**
     * Publishes an item that is currently in the owner's inventory: the stack is moved into the
     * owner's ME network first (the block still stores nothing), then the lot is created.
     */
    public AddResult addOfferFromInventory(ServerPlayer player, ItemStack wanted, long price,
                                           String tier, int limit) {
        if (player == null || wanted == null || wanted.isEmpty()) {
            return AddResult.BAD_ITEM;
        }
        if (TradeRules.isBlocked(wanted)) {
            return AddResult.BLOCKED_ITEM;
        }
        AddResult priceCheck = checkPrice(wanted, price);
        if (priceCheck != AddResult.OK) {
            return priceCheck;
        }
        if (offers.size() >= TradeTiers.maxLots(player)) {
            return AddResult.FULL;
        }
        for (TradeOffer offer : offers) {
            if (offer.sameItem(wanted)) {
                return AddResult.DUPLICATE;
            }
        }
        MEStorage storage = storage();
        if (storage == null) {
            return AddResult.NO_ME;
        }
        var inventory = player.getInventory();
        int slot = -1;
        for (int i = 0; i < inventory.items.size(); i++) {
            ItemStack candidate = inventory.items.get(i);
            if (!candidate.isEmpty() && ItemStack.isSameItemSameTags(candidate, wanted)) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            for (int i = 0; i < inventory.offhand.size(); i++) {
                ItemStack candidate = inventory.offhand.get(i);
                if (!candidate.isEmpty() && ItemStack.isSameItemSameTags(candidate, wanted)) {
                    slot = inventory.items.size() + i;
                    break;
                }
            }
        }
        if (slot < 0) {
            return AddResult.NO_STOCK;
        }
        ItemStack source = slot < inventory.items.size()
                ? inventory.items.get(slot)
                : inventory.offhand.get(slot - inventory.items.size());
        int count = source.getCount();
        AEItemKey key = AEItemKey.of(source);
        if (key == null) {
            return AddResult.BAD_ITEM;
        }
        if (storage.insert(key, count, Actionable.SIMULATE, actionSource()) != count) {
            return AddResult.NO_SPACE;
        }
        long moved = storage.insert(key, count, Actionable.MODULATE, actionSource());
        if (moved <= 0L) {
            return AddResult.NO_SPACE;
        }
        source.shrink((int) moved);
        if (source.isEmpty()) {
            if (slot < inventory.items.size()) {
                inventory.items.set(slot, ItemStack.EMPTY);
            } else {
                inventory.offhand.set(slot - inventory.items.size(), ItemStack.EMPTY);
            }
        }
        ItemStack reference = source.isEmpty() ? wanted.copy() : source.copy();
        reference.setCount(1);
        offers.add(new TradeOffer(reference, price, withItemEra(reference, tier), limit));
        setChangedAndSync();
        publishToMarket();
        player.containerMenu.broadcastChanges();
        return AddResult.OK;
    }

    public boolean updateOffer(int index, long price, String tier, int limit) {
        TradeOffer offer = offer(index);
        if (offer == null) {
            return false;
        }
        if (checkPrice(offer.item(), price) != AddResult.OK) {
            return false;
        }
        offer.setPrice(price);
        if (tier != null) {
            offer.setTier(withItemEra(offer.item(), tier));
        }
        offer.setLimit(limit);
        setChangedAndSync();
        publishToMarket();
        return true;
    }

    /** An item that carries an era can never be listed below that era. */
    private static String withItemEra(ItemStack item, String tier) {
        String detected = TradeTiers.detect(item);
        if (detected.isEmpty()) {
            return tier;
        }
        int detectedIndex = TradeTiers.index(detected);
        int chosenIndex = TradeTiers.index(tier);
        return chosenIndex < detectedIndex ? detected : tier;
    }

    public boolean removeOffer(int index) {
        if (index < 0 || index >= offers.size()) {
            return false;
        }
        offers.remove(index);
        setChangedAndSync();
        publishToMarket();
        return true;
    }

    public void clearOffers() {
        if (offers.isEmpty()) {
            return;
        }
        offers.clear();
        setChangedAndSync();
        publishToMarket();
    }

    /* ----------------------------------------------------------- buy orders */

    /** Open buy orders of this console (скупка). */
    public List<BuyOrder> buys() {
        return List.copyOf(buys);
    }

    public BuyOrder buy(int index) {
        return index >= 0 && index < buys.size() ? buys.get(index) : null;
    }

    /**
     * Publishes a want-to-buy order. No goods move: the item is only a reference. Clothing the
     * order in the owner's ME is required so the goods have a destination when a seller fills it.
     */
    public AddResult addBuy(ServerPlayer player, ItemStack stack, long price, String tier,
                            int quantity) {
        if (stack == null || stack.isEmpty()) {
            return AddResult.BAD_ITEM;
        }
        if (TradeRules.isBlocked(stack)) {
            return AddResult.BLOCKED_ITEM;
        }
        AddResult priceCheck = checkPrice(stack, price);
        if (priceCheck != AddResult.OK) {
            return priceCheck;
        }
        if (quantity <= 0) {
            return AddResult.BAD_QUANTITY;
        }
        if (buys.size() >= TradeTiers.maxLots(player)) {
            return AddResult.FULL;
        }
        for (BuyOrder order : buys) {
            if (order.sameItem(stack)) {
                return AddResult.DUPLICATE;
            }
        }
        if (storage() == null || !meConnected()) {
            return AddResult.NO_ME;
        }
        buys.add(new BuyOrder(stack, price, withItemEra(stack, tier), quantity));
        setChangedAndSync();
        publishToMarket();
        return AddResult.OK;
    }

    public boolean updateBuy(int index, long price, String tier, int quantity) {
        BuyOrder order = buy(index);
        if (order == null) {
            return false;
        }
        if (checkPrice(order.item(), price) != AddResult.OK) {
            return false;
        }
        order.setPrice(price);
        if (tier != null) {
            order.setTier(withItemEra(order.item(), tier));
        }
        if (quantity > 0) {
            order.setRemaining(quantity);
        }
        setChangedAndSync();
        publishToMarket();
        return true;
    }

    public boolean removeBuy(int index) {
        if (index < 0 || index >= buys.size()) {
            return false;
        }
        buys.remove(index);
        setChangedAndSync();
        publishToMarket();
        return true;
    }

    /**
     * A seller fills this buy order: goods travel from the seller's ME into the buyer's ME
     * (this console), payment travels from the buyer's balance to the seller.
     *
     * <p>The whole amount is checked before anything moves: if the buyer cannot pay for the
     * requested quantity, the seller is told so and the deal is aborted (no partial silent
     * fill). Prices are paid in full — era discounts are a buyer perk, not a seller tax.</p>
     */
    public boolean sellTo(ServerPlayer seller, ExchangerBlockEntity sellerConsole, int orderIndex,
                          int quantity) {
        if (seller == null) {
            return false;
        }
        BuyOrder order = buy(orderIndex);
        if (order == null || order.isEmpty()) {
            fail(seller, "Заявка больше не активна.");
            return false;
        }
        if (ownerUuid == null) {
            fail(seller, "У заявки нет владельца.");
            return false;
        }
        if (ownerUuid.equals(seller.getUUID())) {
            fail(seller, "Это твоя собственная заявка.");
            return false;
        }
        if (sellerConsole == null || sellerConsole == this || !sellerConsole.canEdit(seller)) {
            fail(seller, "Нужен свой терминал, подключённый к МЭ.");
            return false;
        }
        MEStorage buyerStorage = storage();
        if (buyerStorage == null || !meConnected()) {
            fail(seller, "Терминал скупщика не в сети: его МЭ недоступна.");
            return false;
        }
        MEStorage sellerStorage = sellerConsole.storage();
        if (sellerStorage == null || !sellerConsole.meConnected()) {
            fail(seller, "Твой терминал не подключён к МЭ.");
            return false;
        }

        int cap = Math.min(order.remaining(), BuyOrder.MAX_QUANTITY);
        int amount = Math.max(1, Math.min(quantity, cap));
        long price = order.price();
        if (price <= 0L) {
            fail(seller, "У заявки не задана цена.");
            return false;
        }

        TradeTiers.Quote quote;
        try {
            quote = TradeTiers.quote(seller, order.tier(), price, amount);
        } catch (ArithmeticException e) {
            fail(seller, "Слишком большое количество.");
            return false;
        }
        if (!quote.allowed()) {
            if (quote.status() == TradeTiers.Status.INVALID_REQUIRED_TIER) {
                fail(seller, "У заявки указан неизвестный тир.");
            } else {
                fail(seller, "Нужен тир " + TradeTiers.name(quote.requiredTierIndex()) + " или выше.");
            }
            return false;
        }

        long totalPrice;
        try {
            totalPrice = Math.multiplyExact(price, (long) amount);
        } catch (ArithmeticException e) {
            fail(seller, "Слишком большое количество.");
            return false;
        }
        long buyerBalance = GluonStore.balanceOf(ownerUuid);
        if (buyerBalance < totalPrice) {
            String buyerName = ownerName.isBlank() ? "скупщика" : ownerName;
            fail(seller, "У " + buyerName + " не хватает глюонов: нужно "
                    + GluonMath.format(totalPrice) + ", на балансе "
                    + GluonMath.format(buyerBalance) + ". Продажа отменена.");
            return false;
        }

        AEItemKey key = AEItemKey.of(order.item());
        if (key == null) {
            fail(seller, "Этот предмет нельзя продать через МЭ.");
            return false;
        }

        IActionSource sellerSource = sellerConsole.actionSource();
        IActionSource buyerSource = actionSource();
        if (sellerStorage.extract(key, amount, Actionable.SIMULATE, sellerSource) != amount) {
            fail(seller, "В твоей МЭ не хватает товара: нужно " + amount + " шт.");
            return false;
        }
        if (buyerStorage.insert(key, amount, Actionable.SIMULATE, buyerSource) != amount) {
            fail(seller, "В МЭ скупщика нет места под " + amount + " шт.");
            return false;
        }

        if (!GluonStore.transfer(ownerUuid, seller.getUUID(), totalPrice, "console")) {
            fail(seller, "Не удалось провести оплату: у скупщика нет глюонов.");
            return false;
        }

        long extracted = sellerStorage.extract(key, amount, Actionable.MODULATE, sellerSource);
        if (extracted != amount) {
            if (extracted > 0L) {
                sellerStorage.insert(key, extracted, Actionable.MODULATE, sellerSource);
            }
            GluonStore.transfer(seller.getUUID(), ownerUuid, totalPrice, "console-refund");
            fail(seller, "Не удалось снять товар из твоей МЭ. Сделка отменена.");
            return false;
        }

        long inserted = buyerStorage.insert(key, amount, Actionable.MODULATE, buyerSource);
        if (inserted != amount) {
            if (inserted > 0L) {
                buyerStorage.extract(key, inserted, Actionable.MODULATE, buyerSource);
            }
            sellerStorage.insert(key, extracted, Actionable.MODULATE, sellerSource);
            GluonStore.transfer(seller.getUUID(), ownerUuid, totalPrice, "console-refund");
            fail(seller, "Не удалось положить товар в МЭ скупщика. Сделка отменена.");
            return false;
        }

        order.setRemaining(order.remaining() - amount);
        if (order.remaining() <= 0) {
            buys.remove(orderIndex);
        }
        setChangedAndSync();
        publishToMarket();

        com.coint.economy.network.EconomyNetwork.syncBalance(seller);
        com.coint.economy.network.EconomyNetwork.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> seller),
                new S2CBuySoundPacket());
        seller.sendSystemMessage(Component.literal("Продано: " + amount + " × "
                        + ItemNames.display(order.item()) + " за " + GluonMath.format(totalPrice)
                        + " глюонов")
                .withStyle(ChatFormatting.GREEN));
        com.coint.economy.network.EconomyNetwork.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> seller),
                new S2CPurchasePopupPacket(order.item(), amount, totalPrice, true));

        if (seller.getServer() != null) {
            ServerPlayer owner = seller.getServer().getPlayerList().getPlayer(ownerUuid);
            if (owner != null) {
                com.coint.economy.network.EconomyNetwork.syncBalance(owner);
                owner.sendSystemMessage(Component.literal("Заявка исполнена: " + amount + " × "
                                + ItemNames.display(order.item()) + " за "
                                + GluonMath.format(totalPrice) + " глюонов от "
                                + seller.getGameProfile().getName())
                        .withStyle(ChatFormatting.AQUA));
            }
        }
        com.coint.ui.discord.DiscordLog.economy("Продажа в терминале",
                "Продавец: **" + seller.getGameProfile().getName() + "**\n"
                        + "Покупатель: **" + (ownerName.isBlank() ? "консоль" : ownerName) + "**\n"
                        + "Товар: " + amount + " × " + ItemNames.display(order.item()) + "\n"
                        + "Сумма: **" + GluonMath.format(totalPrice) + " G**");
        com.coint.economy.risk.WashTradeDetector.recordSell(seller, ownerUuid,
                ownerName.isBlank() ? "консоль" : ownerName, order.item(), amount, totalPrice);
        return true;
    }

    /* ----------------------------------------------------------------- buy */

    /**
     * ME -> ME purchase: withdraw from the seller's ME, deposit into the buyer's ME.
     *
     * @param buyer        the player paying
     * @param buyerConsole the buyer's own console (source of the deposit network)
     * @param offerIndex   index of the seller's offer
     * @param quantity     how many single items to buy
     */
    public boolean buy(ServerPlayer buyer, ExchangerBlockEntity buyerConsole,
                       int offerIndex, int quantity) {
        if (buyer == null) {
            return false;
        }
        if (ownerUuid != null && ownerUuid.equals(buyer.getUUID())) {
            fail(buyer, "Это твой собственный лот.");
            return false;
        }
        if (buyerConsole == null || buyerConsole == this || !buyerConsole.canEdit(buyer)) {
            fail(buyer, "Нужен свой терминал, подключённый к МЭ.");
            return false;
        }
        TradeOffer offer = offer(offerIndex);
        if (offer == null || offer.isEmpty()) {
            fail(buyer, "Лот больше не существует.");
            return false;
        }
        MEStorage sellerStorage = storage();
        if (sellerStorage == null) {
            fail(buyer, "Терминал продавца офлайн: его МЭ недоступна.");
            return false;
        }
        MEStorage buyerStorage = buyerConsole.storage();
        if (buyerStorage == null) {
            fail(buyer, "Твой терминал не подключён к МЭ.");
            return false;
        }

        int cap = offer.limit() > 0 ? offer.limit() : Integer.MAX_VALUE;
        int amount = Math.max(1, Math.min(Math.min(quantity, cap), 65_536));
        long price = offer.price();
        if (price <= 0L) {
            fail(buyer, "У лота не задана цена.");
            return false;
        }

        TradeTiers.Quote quote;
        try {
            quote = TradeTiers.quote(buyer, offer.tier(), price, amount);
        } catch (ArithmeticException e) {
            fail(buyer, "Слишком большое количество.");
            return false;
        }
        if (!quote.allowed()) {
            if (quote.status() == TradeTiers.Status.INVALID_REQUIRED_TIER) {
                fail(buyer, "У лота указан неизвестный тир.");
            } else {
                fail(buyer, "Нужен тир " + TradeTiers.name(quote.requiredTierIndex()) + " или выше.");
            }
            return false;
        }

        AEItemKey key = AEItemKey.of(offer.item());
        if (key == null) {
            fail(buyer, "Этот предмет нельзя продавать через МЭ.");
            return false;
        }

        IActionSource sellerSource = actionSource();
        IActionSource buyerSource = buyerConsole.actionSource();
        if (sellerStorage.extract(key, amount, Actionable.SIMULATE, sellerSource) != amount) {
            fail(buyer, "В МЭ продавца не хватает товара.");
            return false;
        }
        if (buyerStorage.insert(key, amount, Actionable.SIMULATE, buyerSource) != amount) {
            fail(buyer, "В твоей МЭ нет места под " + amount + " шт. Освободи сеть и повтори.");
            return false;
        }

        long totalPrice = quote.effectiveTotal();
        if (GluonStore.balanceOf(buyer.getUUID()) < totalPrice) {
            fail(buyer, "Не хватает глюонов: нужно " + GluonMath.format(totalPrice) + ".");
            return false;
        }
        if (totalPrice > 0L && ownerUuid != null
                && !GluonStore.transfer(buyer.getUUID(), ownerUuid, totalPrice, "console")) {
            fail(buyer, "Не удалось провести оплату.");
            return false;
        }

        long extracted = sellerStorage.extract(key, amount, Actionable.MODULATE, sellerSource);
        if (extracted != amount) {
            if (extracted > 0L) {
                sellerStorage.insert(key, extracted, Actionable.MODULATE, sellerSource);
            }
            refund(buyer, totalPrice);
            fail(buyer, "Не удалось снять товар из МЭ продавца.");
            return false;
        }

        long inserted = buyerStorage.insert(key, amount, Actionable.MODULATE, buyerSource);
        if (inserted != amount) {
            // Roll the whole deal back: nothing leaves either network.
            if (inserted > 0L) {
                buyerStorage.extract(key, inserted, Actionable.MODULATE, buyerSource);
            }
            sellerStorage.insert(key, extracted, Actionable.MODULATE, sellerSource);
            refund(buyer, totalPrice);
            fail(buyer, "Не удалось положить товар в твою МЭ. Сделка отменена.");
            return false;
        }

        com.coint.economy.network.EconomyNetwork.syncBalance(buyer);
        com.coint.economy.network.EconomyNetwork.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> buyer),
                new S2CBuySoundPacket());
        String buyerName = buyer.getGameProfile().getName();
        if (ownerUuid != null) {
            ServerPlayer owner = buyer.getServer() == null ? null
                    : buyer.getServer().getPlayerList().getPlayer(ownerUuid);
            if (owner != null) {
                com.coint.economy.network.EconomyNetwork.syncBalance(owner);
                var saleLine = S2CSaleNotificationPacket.line(offer.item(), amount,
                        totalPrice, buyerName);
                owner.sendSystemMessage(saleLine.copy().withStyle(ChatFormatting.GOLD));
                if (!CointUiNotify.send(owner, S2CSaleNotificationPacket.markup(
                        offer.item(), amount, totalPrice, buyerName))) {
                    com.coint.economy.network.EconomyNetwork.CHANNEL.send(
                            net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> owner),
                            new S2CSaleNotificationPacket(offer.item(), amount, totalPrice,
                                    buyerName));
                }
            } else if (level instanceof ServerLevel serverLevel) {
                SaleNotifications.get(serverLevel).push(ownerUuid, offer.item(), amount,
                        totalPrice, buyerName);
            }
        }
        buyer.sendSystemMessage(Component.literal(
                        "Куплено: " + amount + " × " + ItemNames.display(offer.item())
                                + " за " + GluonMath.format(totalPrice) + " глюонов")
                .withStyle(ChatFormatting.AQUA));
        com.coint.economy.network.EconomyNetwork.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> buyer),
                new S2CPurchasePopupPacket(offer.item(), amount, totalPrice, false));
        com.coint.ui.discord.DiscordLog.economy("Покупка в терминале",
                "Покупатель: **" + buyerName + "**\n"
                        + "Продавец: **" + (ownerName.isBlank() ? "консоль" : ownerName) + "**\n"
                        + "Товар: " + amount + " × " + ItemNames.display(offer.item()) + "\n"
                        + "Сумма: **" + GluonMath.format(totalPrice) + " G**");
        com.coint.economy.risk.WashTradeDetector.recordBuy(buyer, ownerUuid,
                ownerName.isBlank() ? "консоль" : ownerName, offer.item(), amount, totalPrice);
        return true;
    }

    private static void refund(ServerPlayer buyer, long totalPrice) {
        if (totalPrice > 0L) {
            GluonStore.credit(buyer.getUUID(), totalPrice, "console-refund");
        }
    }

    /* --------------------------------------------------------------- plumbing */

    public Component getDisplayName() {
        return Component.translatable("block.coint_economy.exchanger");
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            mainNode.create(level, worldPosition);
            registerConsole();
            adoptMarketLots();
        }
    }

    @Override
    public void setRemoved() {
        // A chunk unload also calls setRemoved; the registry and the catalog must survive it so
        // offline lots stay listed as OFFLINE. Real removal is handled by ExchangerBlock#onRemove.
        mainNode.destroy();
        super.setRemoved();
    }

    /** Mirrors this console's offers and buy orders into the server catalog (works offline). */
    public void publishToMarket() {
        if (level instanceof ServerLevel server && ownerUuid != null) {
            MarketSavedData.get(server).publish(ownerUuid, level.dimension().location(),
                    worldPosition, offers, buys);
        }
    }

    /**
     * The catalog is keyed by the seller, so a new console picks the owner's lots back up.
     * Called both on chunk load and right after placement (owner is known then).
     */
    private void adoptMarketLots() {
        if (!(level instanceof ServerLevel server) || ownerUuid == null) {
            return;
        }
        MarketSavedData market = MarketSavedData.get(server);
        if (offers.isEmpty()) {
            MarketSavedData.ConsoleLots saved = market.ofOwner(ownerUuid);
            if (saved != null) {
                for (TradeOffer offer : saved.offers()) {
                    offers.add(new TradeOffer(offer.item(), offer.price(), offer.tier(),
                            offer.limit()));
                }
            }
        }
        if (buys.isEmpty()) {
            MarketSavedData.ConsoleLots saved = market.ofOwner(ownerUuid);
            if (saved != null) {
                for (BuyOrder order : saved.buys()) {
                    buys.add(new BuyOrder(order.item(), order.price(), order.tier(),
                            order.remaining()));
                }
            }
        }
        market.publish(ownerUuid, level.dimension().location(), worldPosition, offers, buys);
    }

    /** Called from {@link ExchangerBlock#onRemove} when the block really leaves the world. */
    public void forgetConsole() {
        if (level instanceof ServerLevel server && ownerUuid != null) {
            // Only the access point goes away: the seller's lots stay in the server catalog and
            // show up as OFFLINE until a new console is placed.
            ConsoleRegistry.get(server).unregister(ownerUuid, worldPosition);
        }
    }

    @Override
    public IGridNode getGridNode(Direction direction) {
        return mainNode.getNode();
    }

    @Override
    public IGridNode getActionableNode() {
        return mainNode.getNode();
    }

    @Override
    public AECableType getCableConnectionType(Direction direction) {
        return AECableType.SMART;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "work", 0,
                state -> state.setAndContinue(WORK)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public double getTick(Object object) {
        return level == null ? 0D : level.getGameTime();
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        writeDisplaySync(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void writeDisplaySync(CompoundTag tag) {
        tag.putBoolean("DispSync", true);
        tag.putString("OwnerName", ownerName == null ? "" : ownerName);
        tag.putBoolean("MeOnline", meOnline);
        tag.putLong("GluonBalance", gluonBalance);
        tag.putLong("GoodsCount", goodsCount);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        mainNode.saveToNBT(tag);
        if (ownerUuid != null) {
            tag.putUUID("OwnerUuid", ownerUuid);
        }
        tag.putString("OwnerName", ownerName == null ? "" : ownerName);

        ListTag list = new ListTag();
        for (TradeOffer offer : offers) {
            list.add(offer.save());
        }
        tag.put("Offers", list);
        ListTag buyList = new ListTag();
        for (BuyOrder order : buys) {
            buyList.add(order.save());
        }
        tag.put("Buys", buyList);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.getBoolean("DispSync")) {
            ownerName = tag.getString("OwnerName");
            meOnline = tag.getBoolean("MeOnline");
            gluonBalance = tag.getLong("GluonBalance");
            goodsCount = tag.getLong("GoodsCount");
            return;
        }
        mainNode.loadFromNBT(tag);
        ownerUuid = tag.hasUUID("OwnerUuid") ? tag.getUUID("OwnerUuid") : null;
        ownerName = tag.getString("OwnerName");

        offers.clear();
        if (tag.contains("Offers", Tag.TAG_LIST)) {
            ListTag list = tag.getList("Offers", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size() && offers.size() < MAX_OFFERS; i++) {
                TradeOffer offer = TradeOffer.load(list.getCompound(i));
                if (!offer.item().isEmpty()) {
                    offers.add(offer);
                }
            }
        } else {
            migrateLegacyOffer(tag);
        }
        buys.clear();
        if (tag.contains("Buys", Tag.TAG_LIST)) {
            ListTag buyList = tag.getList("Buys", Tag.TAG_COMPOUND);
            for (int i = 0; i < buyList.size() && buys.size() < 512; i++) {
                BuyOrder order = BuyOrder.load(buyList.getCompound(i));
                if (!order.isEmpty()) {
                    buys.add(order);
                }
            }
        }
    }

    /** 0.4.1 stored exactly one template in an {@code Items} handler. Keep that lot. */
    private void migrateLegacyOffer(CompoundTag tag) {
        if (!tag.contains("Items", Tag.TAG_COMPOUND)) {
            return;
        }
        CompoundTag items = tag.getCompound("Items");
        ListTag list = items.getList("Items", Tag.TAG_COMPOUND);
        if (list.isEmpty()) {
            return;
        }
        ItemStack stack = ItemStack.of(list.getCompound(0));
        long price = tag.getLong("PricePerDeal");
        if (!stack.isEmpty() && price > 0L) {
            TradeOffer offer = new TradeOffer(stack, price, tag.getString("RequiredTierId"),
                    TradeOffer.DEFAULT_LIMIT);
            offers.add(offer);
        }
    }

    private void registerConsole() {
        if (level instanceof ServerLevel server && ownerUuid != null) {
            ConsoleRegistry.get(server).register(ownerUuid, level.dimension().location(), worldPosition);
        }
    }

    private static void fail(ServerPlayer player, String message) {
        Notices.error(player, message);
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }
}
