package com.coint.economy.trade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import com.coint.ui.forge.LegacyItems;
import com.coint.ui.network.CointNetwork;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import cpw.mods.fml.common.Loader;

/** Optional AE2 adapter. The storage and permissions are resolved again on every extraction. */
public final class GtnhAeStock {

    private static final int PAGE_SIZE = 12;
    private static final Map<UUID, Selection> SELECTIONS = new HashMap<>();
    private static long nextSelection = 1;

    private record Selection(long revision, List<ItemStack> items) {}

    private GtnhAeStock() {}

    private static boolean installed() {
        return Loader.isModLoaded("appliedenergistics2");
    }

    public static boolean available(EntityPlayerMP player) {
        return installed() && Adapter.connect(player) != null;
    }

    public static ItemStack extract(EntityPlayerMP player, ItemStack stack, int quantity) {
        return installed() ? Adapter.extract(player, stack, quantity) : null;
    }

    public static void send(EntityPlayerMP player, String filter, int page) {
        NBTTagCompound response = new NBTTagCompound();
        Selection selection = installed() ? Adapter.list(player, filter, Math.max(0, Math.min(20_000, page)), response)
            : null;
        if (selection == null) SELECTIONS.remove(player.getUniqueID());
        else SELECTIONS.put(player.getUniqueID(), selection);
        CointNetwork.send(player, "me", response);
    }

    public static void list(EntityPlayerMP player, int index, int amount, long price, long revision, String tier) {
        Selection selection = SELECTIONS.get(player.getUniqueID());
        if (selection == null || selection.revision != revision || index < 0 || index >= selection.items.size()) return;
        GtnhMarket.listMe(player, selection.items.get(index), amount, price, tier);
        SELECTIONS.remove(player.getUniqueID());
    }

    public static void forget(EntityPlayerMP player) {
        SELECTIONS.remove(player.getUniqueID());
    }

    public static void clear() {
        SELECTIONS.clear();
    }

    private static final class Adapter {

        private record Link(IMEMonitor<IAEItemStack> inventory, PlayerSource source) {}

        private static Link connect(EntityPlayerMP player) {
            GtnhMarket.TerminalTile tile = GtnhMarket.ownTerminal(player);
            if (tile == null) return null;
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                int x = tile.xCoord + side.offsetX;
                int y = tile.yCoord + side.offsetY;
                int z = tile.zCoord + side.offsetZ;
                if (!tile.getWorldObj()
                    .blockExists(x, y, z)) continue;
                TileEntity adjacent = tile.getWorldObj()
                    .getTileEntity(x, y, z);
                if (!(adjacent instanceof IGridHost host) || !(adjacent instanceof IActionHost actions)) continue;
                IGridNode node = host.getGridNode(side.getOpposite());
                if (node == null || !node.isActive()) continue;
                IGrid grid = node.getGrid();
                if (grid == null) continue;
                ISecurityGrid security = grid.getCache(ISecurityGrid.class);
                if (security == null || !security.hasPermission(player, SecurityPermissions.EXTRACT)) continue;
                IStorageGrid storage = grid.getCache(IStorageGrid.class);
                if (storage != null) return new Link(storage.getItemInventory(), new PlayerSource(player, actions));
            }
            return null;
        }

        private static ItemStack extract(EntityPlayerMP player, ItemStack stack, int quantity) {
            Link link = connect(player);
            if (link == null) return null;
            IAEItemStack request = AEApi.instance()
                .storage()
                .createItemStack(LegacyItems.copy(stack, 1));
            if (request == null) return null;
            request.setStackSize(quantity);
            IAEItemStack simulated = link.inventory.extractItems(request, Actionable.SIMULATE, link.source);
            if (simulated == null || simulated.getStackSize() != quantity) return null;
            IAEItemStack result = link.inventory.extractItems(request, Actionable.MODULATE, link.source);
            if (result == null || result.getStackSize() <= 0L) return null;
            return LegacyItems.copy(result.getItemStack(), (int) Math.min(quantity, result.getStackSize()));
        }

        private static Selection list(EntityPlayerMP player, String filter, int page, NBTTagCompound response) {
            Link link = connect(player);
            if (link == null) return null;
            String query = filter.toLowerCase(Locale.ROOT);
            List<ItemStack> selected = new ArrayList<>();
            NBTTagList list = new NBTTagList();
            int seen = 0;
            boolean more = false;
            for (IAEItemStack item : link.inventory.getStorageList()) {
                if (item.getStackSize() <= 0) continue;
                ItemStack stack = item.getItemStack();
                if (GtnhMarket.blocked(stack)) continue;
                if (!query.isBlank() && !LegacyItems.id(stack)
                    .toLowerCase(Locale.ROOT)
                    .contains(query)
                    && !stack.getDisplayName()
                        .toLowerCase(Locale.ROOT)
                        .contains(query))
                    continue;
                if (seen++ < page * PAGE_SIZE) continue;
                if (selected.size() == PAGE_SIZE) {
                    more = true;
                    break;
                }
                selected.add(LegacyItems.copy(stack, 1));
                NBTTagCompound row = LegacyItems.write(stack);
                row.setLong("quantity", item.getStackSize());
                list.appendTag(row);
            }
            long revision = nextSelection++;
            response.setBoolean("available", true);
            response.setBoolean("more", more);
            response.setInteger("page", page);
            response.setLong("revision", revision);
            response.setTag("entries", list);
            return new Selection(revision, selected);
        }
    }
}
