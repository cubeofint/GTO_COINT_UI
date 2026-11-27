package com.coint.economy.trade;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import com.coint.economy.api.GluonApi;
import com.coint.economy.network.EconomyNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * C2S: ask for one page of the "sell" picker.
 *
 * <p>Filtering and paging happen on the server, so a network with tens of thousands of item types
 * costs the client nothing: it only ever receives {@value #PAGE_SIZE} rows. The ME list is sorted
 * by amount (most plentiful first) and then by name. Rows also carry the base gluon price, which
 * the terminal uses to pre-fill the price field. Search matches the localized name, the registry
 * id and the translation key — so both RU and EN words hit the same item.</p>
 */
public final class TerminalPickPacket {
    public static final int PAGE_SIZE = 36;
    public static final int SOURCE_ME = 0;
    public static final int SOURCE_INVENTORY = 1;

    private final BlockPos pos;
    private final int source;
    private final int page;
    private final String query;

    public TerminalPickPacket(BlockPos pos, int source, int page, String query) {
        this.pos = pos;
        this.source = source;
        this.page = Math.max(0, page);
        this.query = query == null ? "" : query;
    }

    public static void request(BlockPos pos, int source, int page, String query) {
        EconomyNetwork.CHANNEL.sendToServer(new TerminalPickPacket(pos, source, page, query));
    }

    public static void encode(TerminalPickPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeVarInt(m.source);
        buf.writeVarInt(m.page);
        buf.writeUtf(m.query, 64);
    }

    public static TerminalPickPacket decode(FriendlyByteBuf buf) {
        return new TerminalPickPacket(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(64));
    }

    public static void handle(TerminalPickPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) {
                return;
            }
            if (!PacketGuard.allow(player, "pick", 200L)) {
                return;
            }
            if (player.distanceToSqr(m.pos.getX() + 0.5, m.pos.getY() + 0.5,
                    m.pos.getZ() + 0.5) > 64.0D) {
                return;
            }
            BlockEntity be = player.level().getBlockEntity(m.pos);
            if (!(be instanceof ExchangerBlockEntity console) || !console.canEdit(player)) {
                return;
            }

            List<MEContent> all = m.source == SOURCE_INVENTORY
                    ? inventoryContents(player) : meContents(console);
            String query = TradeText.query(m.query);
            List<MEContent> filtered = new ArrayList<>();
            for (MEContent content : all) {
                if (content.item().isEmpty()) {
                    if (query.isEmpty()) {
                        filtered.add(content);
                    }
                    continue;
                }
                if (TradeRules.isBlocked(content.item())) {
                    continue;
                }
                if (query.isEmpty() || ItemSearch.matches(content.item(), query, player)) {
                    filtered.add(content);
                }
            }
            all = filtered;

            int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
            int page = Math.min(m.page, pages - 1);
            int from = Math.min(all.size(), page * PAGE_SIZE);
            int to = Math.min(all.size(), from + PAGE_SIZE);
            List<MEContent> rows = all.isEmpty() ? List.of() : all.subList(from, to);

            EconomyNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new S2CPickerPacket(m.pos, m.source, page, pages, all.size(),
                            new ArrayList<>(rows)));
        });
        c.setPacketHandled(true);
    }

    /** ME contents, sorted by amount desc then name. */
    private static List<MEContent> meContents(ExchangerBlockEntity console) {
        MEStorage storage = console.storage();
        if (storage == null) {
            return List.of();
        }
        KeyCounter counter = storage.getAvailableStacks();
        List<MEContent> result = new ArrayList<>(counter.size());
        for (var entry : counter) {
            AEKey key = entry.getKey();
            long amount = entry.getLongValue();
            if (!(key instanceof AEItemKey itemKey) || amount <= 0L) {
                continue;
            }
            ItemStack display = itemKey.getReadOnlyStack().copyWithCount(1);
            if (!display.isEmpty() && !TradeRules.isBlocked(display)) {
                result.add(new MEContent(display, amount, basePrice(display)));
            }
        }
        java.util.Map<MEContent, String> names = new java.util.IdentityHashMap<>();
        for (MEContent content : result) {
            names.put(content, ItemNames.display(content.item()).toLowerCase(Locale.ROOT));
        }
        result.sort(Comparator.comparingLong(MEContent::amount).reversed()
                .thenComparing(content -> names.getOrDefault(content, "")));
        return result;
    }

    /**
     * 36 fixed slots: main inventory 9..35 first, hotbar 0..8 on the bottom row, so the picker
     * keeps the familiar 9×4 shape. Empty slots are sent as empty stacks to hold the position.
     */
    private static List<MEContent> inventoryContents(ServerPlayer player) {
        var inventory = player.getInventory();
        List<MEContent> result = new ArrayList<>(36);
        for (int slot = 9; slot < 36; slot++) {
            result.add(inventoryRow(inventory.items.get(slot)));
        }
        for (int slot = 0; slot < 9; slot++) {
            result.add(inventoryRow(inventory.items.get(slot)));
        }
        return result;
    }

    private static MEContent inventoryRow(ItemStack stack) {
        if (stack == null || stack.isEmpty() || TradeRules.isBlocked(stack)) {
            return new MEContent(ItemStack.EMPTY, 0L, 0L);
        }
        return new MEContent(stack.copyWithCount(1), stack.getCount(), basePrice(stack));
    }

    private static long basePrice(ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return 0L;
        }
        try {
            return Math.max(0L, GluonApi.itemPrice(id.toString()));
        } catch (Throwable ignored) {
            return 0L;
        }
    }
}
