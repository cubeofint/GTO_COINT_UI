package com.coint.economy.trade;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.storage.MapStorage;

import com.coint.economy.economy.EconomyConfig;
import com.coint.economy.economy.GluonMath;
import com.coint.economy.economy.GluonStore;
import com.coint.economy.pricecalc.GtnhPrices;
import com.coint.ui.data.Wallet;
import com.coint.ui.discord.DiscordLog;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.forge.LegacyServer;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.CointNetwork;
import com.coint.ui.npc.NpcTiers;

import cpw.mods.fml.common.registry.GameRegistry;

/** Persistent terminal lots and buy orders, with stock held in escrow. Main thread only. */
public final class GtnhMarket extends WorldSavedData {

    private static final String DATA_ID = "coint_market";
    private static final int PAGE_SIZE = 12;
    private static final int MAX_ROWS = 5_000;
    private static final int MAX_QUANTITY = 4096;
    private static final int FEE_BPS = 300;
    private static GtnhMarket data;
    private static final Map<UUID, Position> OPEN_TERMINALS = new LinkedHashMap<>();

    public static final Block TERMINAL = new Terminal();
    private final Map<Long, Listing> rows = new LinkedHashMap<>();
    private final Map<UUID, List<NBTTagCompound>> deliveries = new LinkedHashMap<>();
    private final Map<UUID, Position> terminals = new LinkedHashMap<>();
    private long nextId = 1;

    record Position(int dimension, int x, int y, int z) {

        static Position of(TileEntity tile) {
            return new Position(tile.getWorldObj().provider.dimensionId, tile.xCoord, tile.yCoord, tile.zCoord);
        }

        static Position read(NBTTagCompound tag) {
            return new Position(tag.getInteger("dim"), tag.getInteger("x"), tag.getInteger("y"), tag.getInteger("z"));
        }

        void write(NBTTagCompound tag) {
            tag.setInteger("dim", dimension);
            tag.setInteger("x", x);
            tag.setInteger("y", y);
            tag.setInteger("z", z);
        }
    }

    private record Listing(long id, UUID owner, String name, ItemStack stack, long price, String tier, boolean order) {}

    public GtnhMarket(String name) {
        super(name);
    }

    public static void register() {
        GameRegistry.registerBlock(TERMINAL, "exchanger");
        GameRegistry.registerTileEntity(TerminalTile.class, "coint_ui:exchanger");
    }

    public static void load(MinecraftServer server) {
        OPEN_TERMINALS.clear();
        MapStorage storage = server.worldServerForDimension(0).mapStorage;
        data = (GtnhMarket) storage.loadData(GtnhMarket.class, DATA_ID);
        if (data == null) {
            data = new GtnhMarket(DATA_ID);
            storage.setData(DATA_ID, data);
        }
    }

    public static void unload() {
        OPEN_TERMINALS.clear();
        data = null;
    }

    public static void forget(EntityPlayerMP player) {
        OPEN_TERMINALS.remove(player.getUniqueID());
    }

    public static void send(EntityPlayerMP player, String filter, int page, boolean own) {
        if (data == null) return;
        String query = filter.toLowerCase(Locale.ROOT);
        List<Listing> filtered = new ArrayList<>();
        for (Listing listing : data.rows.values()) {
            if (own && !listing.owner.equals(player.getUniqueID())) continue;
            if (!own && !data.terminals.containsKey(listing.owner)) continue;
            if (!query.isBlank() && !LegacyItems.id(listing.stack)
                .toLowerCase(Locale.ROOT)
                .contains(query)
                && !listing.stack.getDisplayName()
                    .toLowerCase(Locale.ROOT)
                    .contains(query)
                && !listing.name.toLowerCase(Locale.ROOT)
                    .contains(query))
                continue;
            filtered.add(listing);
        }
        int pages = Math.max(1, (filtered.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.max(0, Math.min(page, pages - 1));
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("page", page);
        tag.setInteger("pages", pages);
        tag.setBoolean("owner", atOwnTerminal(player));
        tag.setBoolean("me", GtnhAeStock.available(player));
        tag.setInteger(
            "deliveries",
            data.deliveries.getOrDefault(player.getUniqueID(), List.of())
                .size());
        NBTTagList list = new NBTTagList();
        for (Listing listing : filtered.subList(page * PAGE_SIZE, Math.min(filtered.size(), (page + 1) * PAGE_SIZE))) {
            NBTTagCompound row = writeListing(listing);
            row.setLong("quote", quote(player, listing));
            row.setBoolean("own", listing.owner.equals(player.getUniqueID()));
            list.appendTag(row);
        }
        tag.setTag("entries", list);
        CointNetwork.send(player, "market", tag);
    }

    private static boolean canList(EntityPlayerMP player, ItemStack stack, long price) {
        if (data == null || !atOwnTerminal(player) || blocked(stack) || price <= 0 || price > GluonStore.MAX_BALANCE) {
            fail(player, "Подойдите к своему торгомату и выберите разрешённый предмет и цену.");
            return false;
        }
        int era = NpcTiers.of(player);
        int max = Math.min(64, 4 + era * 2);
        if (data.rows.size() >= MAX_ROWS || data.rows.values()
            .stream()
            .filter(r -> r.owner.equals(player.getUniqueID()))
            .count() >= max) {
            fail(player, "Достигнут лимит лотов торгомата.");
            return false;
        }
        return true;
    }

    public static void list(EntityPlayerMP player, int slot, int quantity, long price, boolean order, String tier) {
        if (slot < 0 || slot >= LegacyItems.INVENTORY_SIZE || quantity <= 0 || quantity > MAX_QUANTITY) return;
        ItemStack held = player.inventory.getStackInSlot(slot);
        if (!canList(player, held, price)) return;
        if (!EconomyConfig.tradeOwnersCanSetTier() || NpcTiers.index(tier) < 0) tier = detectTier(held);
        if (!order && quantity > held.stackSize) {
            fail(player, "В выбранной ячейке недостаточно предметов.");
            return;
        }
        ItemStack stock = LegacyItems.copy(held, quantity);
        if (!order) {
            player.inventory.setInventorySlotContents(slot, LegacyItems.copy(held, held.stackSize - quantity));
            player.openContainer.detectAndSendChanges();
        }
        add(player, stock, price, tier, order);
    }

    public static void listMe(EntityPlayerMP player, ItemStack prototype, int quantity, long price, String tier) {
        if (quantity <= 0 || quantity > MAX_QUANTITY || !canList(player, prototype, price)) return;
        if (!EconomyConfig.tradeOwnersCanSetTier() || NpcTiers.index(tier) < 0) tier = detectTier(prototype);
        ItemStack stock = GtnhAeStock.extract(player, prototype, quantity);
        if (LegacyItems.empty(stock)) {
            fail(player, "ME не может выдать нужное количество предметов.");
            return;
        }
        if (stock.stackSize != quantity) {
            delivery(player.getUniqueID(), stock);
            data.markDirty();
            fail(player, "Количество изменилось. Извлечённые предметы возвращены в выдачу.");
            return;
        }
        add(player, stock, price, tier, false);
    }

    private static void add(EntityPlayerMP player, ItemStack stack, long price, String tier, boolean order) {
        long id = data.nextId++;
        data.rows
            .put(id, new Listing(id, player.getUniqueID(), player.getCommandSenderName(), stack, price, tier, order));
        data.markDirty();
        BpNetwork.notice(player, (order ? "Заявка" : "Лот") + " #" + id + " опубликован.");
        send(player, "", 0, true);
    }

    public static void deal(EntityPlayerMP player, long id) {
        if (data == null) return;
        Listing listing = data.rows.get(id);
        UUID actor = player.getUniqueID();
        if (listing == null || actor.equals(listing.owner) || !data.terminals.containsKey(listing.owner)) {
            fail(player, "Лот уже недоступен.");
            return;
        }
        long cost = quote(player, listing);
        if (cost <= 0) {
            fail(player, "Не хватает уровня прогрессии для этой сделки.");
            return;
        }
        ItemStack[] next = LegacyItems.inventory(player);
        if (listing.order ? !take(next, listing.stack) : !LegacyItems.insert(next, listing.stack)) {
            fail(player, listing.order ? "Не хватает предметов для заявки." : "Не хватает места в инвентаре.");
            return;
        }
        if (listing.order && data.deliveries.getOrDefault(listing.owner, List.of())
            .size() >= MAX_ROWS) {
            fail(player, "Покупатель должен забрать предыдущие выдачи.");
            return;
        }
        UUID buyer = listing.order ? listing.owner : actor;
        UUID seller = listing.order ? actor : listing.owner;
        if (!GluonStore.sale(buyer, seller, cost, cost * FEE_BPS / 10_000L, "terminal #" + id)) {
            fail(player, "Не удалось оплатить сделку. Проверьте баланс и предел кошелька.");
            return;
        }
        data.rows.remove(id);
        if (listing.order) delivery(listing.owner, listing.stack);
        data.markDirty();
        LegacyItems.setInventory(player, next);
        Wallet.sendState(player);
        EntityPlayerMP owner = LegacyServer.player(listing.owner);
        if (owner != null) {
            Wallet.pushBalance(owner);
            BpNetwork.notice(owner, "Сделка торгомата #" + id + ": " + GluonMath.format(cost) + " G");
        }
        BpNetwork.notice(player, "Сделка #" + id + " завершена.");
        DiscordLog.trade(
            "Сделка торгомата #" + id,
            player.getCommandSenderName() + " ↔ "
                + listing.name
                + "\n"
                + listing.stack.stackSize
                + " × "
                + LegacyItems.id(listing.stack)
                + "\nЦена: "
                + GluonMath.format(cost)
                + " G");
        long reference = GtnhPrices.unitPrice(LegacyItems.id(listing.stack));
        if (reference > 0 && cost / listing.stack.stackSize > reference * 5L) {
            DiscordLog.risk("Цена торгомата выше расчётной", "Лот #" + id + ", " + LegacyItems.id(listing.stack));
        }
        send(player, "", 0, false);
    }

    private static boolean take(ItemStack[] next, ItemStack wanted) {
        int remaining = wanted.stackSize;
        for (int i = 0; i < next.length && remaining > 0; i++) {
            if (!LegacyItems.matches(next[i], wanted)) continue;
            int n = Math.min(remaining, next[i].stackSize);
            remaining -= n;
            next[i] = LegacyItems.copy(next[i], next[i].stackSize - n);
        }
        return remaining == 0;
    }

    public static void withdraw(EntityPlayerMP player, long id) {
        if (data == null) return;
        Listing listing = data.rows.get(id);
        if (listing == null || !listing.owner.equals(player.getUniqueID())) return;
        if (!listing.order && !LegacyItems.give(player, listing.stack)) {
            fail(player, "Освободите место для возврата лота.");
            return;
        }
        data.rows.remove(id);
        data.markDirty();
        send(player, "", 0, true);
    }

    private static void delivery(UUID owner, ItemStack item) {
        data.deliveries.computeIfAbsent(owner, ignored -> new ArrayList<>())
            .add(LegacyItems.write(item));
    }

    public static void collect(EntityPlayerMP player) {
        if (data == null) return;
        List<NBTTagCompound> list = data.deliveries.get(player.getUniqueID());
        if (list == null) return;
        Iterator<NBTTagCompound> iterator = list.iterator();
        int collected = 0;
        while (iterator.hasNext()) {
            ItemStack stack = LegacyItems.read(iterator.next());
            if (!LegacyItems.empty(stack) && LegacyItems.give(player, stack)) {
                iterator.remove();
                collected++;
            }
        }
        if (list.isEmpty()) data.deliveries.remove(player.getUniqueID());
        if (collected > 0) data.markDirty();
        BpNetwork.notice(player, "Выдач получено: " + collected);
        send(player, "", 0, false);
    }

    public static void removeTerminal(UUID owner) {
        if (data != null && data.terminals.remove(owner) != null) data.markDirty();
    }

    private static long quote(EntityPlayerMP player, Listing listing) {
        if (listing.order) return listing.price;
        int needed = NpcTiers.index(listing.tier);
        int actual = NpcTiers.of(player);
        if (needed < 0) return listing.price;
        if (actual < needed) return 0L;
        int discount = EconomyConfig.tradeTierDiscounts() ? EconomyConfig.tradeDiscount(actual - needed) : 0;
        return Math.max(1L, listing.price * (10_000L - Math.max(0, Math.min(9_000, discount))) / 10_000L);
    }

    private static String detectTier(ItemStack stack) {
        String title = stack.getDisplayName()
            .toLowerCase(Locale.ROOT);
        for (String tier : EconomyConfig.tradeTiers()) if (title.contains("(" + tier + ")")) return tier;
        return "";
    }

    public static boolean blocked(ItemStack stack) {
        String name = LegacyItems.id(stack)
            .toLowerCase(Locale.ROOT);
        return name.isBlank() || name.contains("virtual_item_provider")
            || name.contains("virtual_fluid_provider")
            || name.startsWith("coint_ui:cosmetic_")
            || name.startsWith("gtmthings:virtual_");
    }

    private static void fail(EntityPlayerMP player, String text) {
        BpNetwork.notice(player, text);
    }

    static TerminalTile ownTerminal(EntityPlayerMP player) {
        if (data == null) return null;
        Position pos = OPEN_TERMINALS.get(player.getUniqueID());
        if (pos == null || !pos.equals(data.terminals.get(player.getUniqueID()))
            || pos.dimension != player.dimension
            || player.getDistanceSq(pos.x + .5, pos.y + .5, pos.z + .5) > 64
            || !player.worldObj.blockExists(pos.x, pos.y, pos.z)) return null;
        TileEntity tile = player.worldObj.getTileEntity(pos.x, pos.y, pos.z);
        return tile instanceof TerminalTile terminal && player.getUniqueID()
            .equals(terminal.owner) ? terminal : null;
    }

    private static boolean atOwnTerminal(EntityPlayerMP player) {
        return ownTerminal(player) != null;
    }

    private static NBTTagCompound writeListing(Listing listing) {
        NBTTagCompound row = new NBTTagCompound();
        row.setLong("id", listing.id);
        row.setString("owner", listing.owner.toString());
        row.setString("seller", listing.name);
        row.setTag("stack", LegacyItems.write(listing.stack));
        row.setLong("price", listing.price);
        row.setString("tier", listing.tier);
        row.setBoolean("order", listing.order);
        return row;
    }

    @Override
    public void readFromNBT(NBTTagCompound root) {
        rows.clear();
        deliveries.clear();
        terminals.clear();
        nextId = Math.max(1, root.getLong("next"));
        NBTTagList lots = root.getTagList("lots", 10);
        for (int i = 0; i < lots.tagCount(); i++) {
            NBTTagCompound row = lots.getCompoundTagAt(i);
            ItemStack item = LegacyItems.read(row.getCompoundTag("stack"));
            long id = row.getLong("id");
            long price = row.getLong("price");
            if (LegacyItems.empty(item) || id < 1 || price < 1 || price > GluonStore.MAX_BALANCE) continue;
            UUID owner = uuid(row.getString("owner"));
            if (owner == null) continue;
            rows.put(
                id,
                new Listing(
                    id,
                    owner,
                    row.getString("seller"),
                    item,
                    price,
                    row.getString("tier"),
                    row.getBoolean("order")));
            nextId = Math.max(nextId, id + 1L);
        }
        NBTTagList orders = root.getTagList("deliveries", 10);
        for (int i = 0; i < orders.tagCount(); i++) {
            NBTTagCompound row = orders.getCompoundTagAt(i);
            UUID owner = uuid(row.getString("owner"));
            if (owner == null) continue;
            List<NBTTagCompound> items = new ArrayList<>();
            NBTTagList list = row.getTagList("contents", 10);
            for (int j = 0; j < list.tagCount(); j++) items.add(list.getCompoundTagAt(j));
            deliveries.put(owner, items);
        }
        NBTTagList blocks = root.getTagList("terminals", 10);
        for (int i = 0; i < blocks.tagCount(); i++) {
            NBTTagCompound row = blocks.getCompoundTagAt(i);
            UUID owner = uuid(row.getString("owner"));
            if (owner != null) terminals.put(owner, Position.read(row));
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound root) {
        root.setLong("next", nextId);
        NBTTagList lots = new NBTTagList();
        for (Listing listing : rows.values()) lots.appendTag(writeListing(listing));
        root.setTag("lots", lots);
        NBTTagList orders = new NBTTagList();
        deliveries.forEach((owner, stock) -> {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("owner", owner.toString());
            NBTTagList list = new NBTTagList();
            for (NBTTagCompound item : stock) list.appendTag(item);
            row.setTag("contents", list);
            orders.appendTag(row);
        });
        root.setTag("deliveries", orders);
        NBTTagList blocks = new NBTTagList();
        terminals.forEach((owner, pos) -> {
            NBTTagCompound row = new NBTTagCompound();
            row.setString("owner", owner.toString());
            pos.write(row);
            blocks.appendTag(row);
        });
        root.setTag("terminals", blocks);
    }

    private static UUID uuid(String string) {
        try {
            return UUID.fromString(string);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static final class TerminalTile extends TileEntity {

        UUID owner;

        public TerminalTile() {}

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            owner = uuid(tag.getString("Owner"));
        }

        @Override
        public void writeToNBT(NBTTagCompound tag) {
            super.writeToNBT(tag);
            if (owner != null) tag.setString("Owner", owner.toString());
        }
    }

    private static final class Terminal extends BlockContainer {

        private Terminal() {
            super(Material.iron);
            setBlockName("coint_ui.exchanger");
            setBlockTextureName("coint_economy:exchanger");
            setCreativeTab(CreativeTabs.tabRedstone);
            setHardness(3.0F);
        }

        @Override
        public int getRenderType() {
            return 0;
        }

        @Override
        public TileEntity createNewTileEntity(World world, int metadata) {
            return new TerminalTile();
        }

        @Override
        public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
            if (world.isRemote || data == null
                || !(placer instanceof EntityPlayerMP player)
                || !(world.getTileEntity(x, y, z) instanceof TerminalTile tile)) return;
            UUID owner = player.getUniqueID();
            Position pos = Position.of(tile);
            Position existing = data.terminals.putIfAbsent(owner, pos);
            tile.owner = owner;
            tile.markDirty();
            if (existing == null || existing.equals(pos)) data.markDirty();
            else fail(player, "Активный торгомат уже установлен.");
        }

        @Override
        public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
            float hitY, float hitZ) {
            if (player instanceof EntityPlayerMP serverPlayer && data != null
                && world.getTileEntity(x, y, z) instanceof TerminalTile tile) {
                Position pos = Position.of(tile);
                if (serverPlayer.getUniqueID()
                    .equals(tile.owner)) {
                    if (data.terminals.putIfAbsent(tile.owner, pos) == null) data.markDirty();
                    OPEN_TERMINALS.put(tile.owner, pos);
                }
                BpNetwork.open(serverPlayer, "market");
                send(serverPlayer, "", 0, false);
            }
            return true;
        }

        @Override
        public void breakBlock(World world, int x, int y, int z, Block block, int metadata) {
            if (!world.isRemote && data != null
                && world.getTileEntity(x, y, z) instanceof TerminalTile tile
                && tile.owner != null
                && data.terminals.remove(tile.owner, Position.of(tile))) {
                OPEN_TERMINALS.remove(tile.owner);
                data.markDirty();
            }
            super.breakBlock(world, x, y, z, block, metadata);
        }
    }
}
