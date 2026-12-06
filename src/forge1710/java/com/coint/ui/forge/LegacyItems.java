package com.coint.ui.forge;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.oredict.OreDictionary;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.registry.GameData;
import cpw.mods.fml.common.registry.GameRegistry;

/** Stable registry names, metadata and tags at the Forge 1.7.10 boundary. */
public final class LegacyItems {

    public static final int INVENTORY_SIZE = 36;

    private LegacyItems() {}

    public static boolean empty(ItemStack stack) {
        return stack == null || stack.getItem() == null || stack.stackSize <= 0;
    }

    public static boolean matches(ItemStack first, ItemStack second) {
        return !empty(first) && !empty(second)
            && first.getItem() == second.getItem()
            && first.getItemDamage() == second.getItemDamage()
            && ItemStack.areItemStackTagsEqual(first, second);
    }

    public static ItemStack copy(ItemStack stack, int count) {
        if (empty(stack) || count <= 0) return null;
        ItemStack result = stack.copy();
        result.stackSize = count;
        return result;
    }

    public static String id(ItemStack stack) {
        if (empty(stack)) return "";
        String id = GameData.getItemRegistry()
            .getNameForObject(stack.getItem());
        if (id == null) return "";
        return stack.getItemDamage() == 0 ? id : id + "@" + stack.getItemDamage();
    }

    /** A literal registry name with optional @metadata, or an ore:key reference. */
    public static ItemStack resolve(String id, int quantity) {
        if (id == null || quantity <= 0) return null;
        if (id.startsWith("gtitem:")) return gregTechItem(id.substring(7), quantity);
        if (id.startsWith("ore:")) {
            for (ItemStack entry : OreDictionary.getOres(id.substring(4))) {
                if (!empty(entry) && entry.getItemDamage() != OreDictionary.WILDCARD_VALUE) {
                    return copy(entry, quantity);
                }
            }
            return null;
        }
        int separator = id.indexOf(':');
        int metaStart = id.indexOf('@', separator + 1);
        if (separator <= 0 || separator == id.length() - 1) return null;
        try {
            int meta = metaStart < 0 ? 0 : Integer.parseInt(id.substring(metaStart + 1));
            if (meta < 0 || meta >= OreDictionary.WILDCARD_VALUE) return null;
            String name = id.substring(separator + 1, metaStart < 0 ? id.length() : metaStart);
            Item item = GameRegistry.findItem(id.substring(0, separator), name);
            return item == null ? null : new ItemStack(item, quantity, meta);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static ItemStack gregTechItem(String name, int quantity) {
        if (!Loader.isModLoaded("gregtech")) return null;
        try {
            Class<?> itemList = Class.forName("gregtech.api.enums.ItemList");
            Object entry = itemList.getField(name)
                .get(null);
            Object result = itemList.getMethod("get", long.class, Object[].class)
                .invoke(entry, (long) quantity, new Object[0]);
            return result instanceof ItemStack stack ? stack : null;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    /** Vanilla 1.7 saves numeric IDs and a byte count. The mod uses names and int counts. */
    public static NBTTagCompound write(ItemStack stack) {
        NBTTagCompound tag = new NBTTagCompound();
        String id = id(stack);
        if (!id.isEmpty()) {
            tag.setString("id", id);
            tag.setInteger("Count", stack.stackSize);
            if (stack.hasTagCompound()) tag.setTag(
                "tag",
                stack.getTagCompound()
                    .copy());
        }
        return tag;
    }

    public static ItemStack read(NBTTagCompound tag) {
        ItemStack stack = resolve(tag.getString("id"), tag.getInteger("Count"));
        if (stack != null && tag.hasKey("tag", 10)) {
            stack.setTagCompound(
                (NBTTagCompound) tag.getCompoundTag("tag")
                    .copy());
        }
        return stack;
    }

    public static ItemStack[] inventory(EntityPlayer player) {
        ItemStack[] result = new ItemStack[INVENTORY_SIZE];
        for (int i = 0; i < result.length; i++) {
            ItemStack stack = player.inventory.mainInventory[i];
            if (!empty(stack)) result[i] = stack.copy();
        }
        return result;
    }

    public static boolean canGive(EntityPlayer player, ItemStack stack) {
        return insert(inventory(player), stack);
    }

    public static boolean give(EntityPlayer player, ItemStack stack) {
        ItemStack[] next = inventory(player);
        if (!insert(next, stack)) return false;
        setInventory(player, next);
        return true;
    }

    public static void setInventory(EntityPlayer player, ItemStack[] contents) {
        System.arraycopy(contents, 0, player.inventory.mainInventory, 0, INVENTORY_SIZE);
        player.inventory.markDirty();
        if (player.openContainer != null) player.openContainer.detectAndSendChanges();
    }

    /** Simulate a full insertion into a private copy before committing any changes. */
    public static boolean insert(ItemStack[] contents, ItemStack stack) {
        if (empty(stack)) return false;
        int left = stack.stackSize;
        int limit = Math.max(1, Math.min(64, stack.getMaxStackSize()));
        for (ItemStack item : contents) {
            if (!itemCanMerge(item, stack)) continue;
            int added = Math.min(left, Math.max(0, limit - item.stackSize));
            item.stackSize += added;
            left -= added;
            if (left == 0) return true;
        }
        for (int i = 0; i < contents.length && left > 0; i++) {
            if (!empty(contents[i])) continue;
            int added = Math.min(left, limit);
            contents[i] = copy(stack, added);
            left -= added;
        }
        return left == 0;
    }

    private static boolean itemCanMerge(ItemStack item, ItemStack offering) {
        return matches(item, offering) && item.isStackable();
    }

    public static List<ItemStack> registeredItems() {
        List<ItemStack> items = new ArrayList<>();
        for (Item item : GameData.getItemRegistry()
            .typeSafeIterable()) {
            items.add(new ItemStack(item));
        }
        return items;
    }
}
