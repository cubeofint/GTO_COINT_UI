package com.coint.cosmetics.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.coint.ui.discord.DiscordLog;
import com.coint.ui.forge.LegacyServer;
import com.coint.ui.forge.PlayerData;
import com.coint.ui.network.CointNetwork;

import cpw.mods.fml.common.registry.GameRegistry;

public final class CosmeticOwnership {

    public enum Slot {
        HEAD,
        ANTLERS,
        NECK,
        BACK,
        PET,
        MEDAL,
        LEGS,
        AURA
    }

    public enum Access {
        FREE,
        PREMIUM,
        STAFF
    }

    public record Cosmetic(String id, Slot slot, Access access, String geometry, List<String> textures) {}

    private static final String OWNED = "coint_cosmetics_owned";
    private static final String EQUIPPED = "coint_cosmetics_equipped";
    private static final Map<String, Cosmetic> CATALOG = new LinkedHashMap<>();
    private static final Map<Item, String> ITEMS = new LinkedHashMap<>();

    private CosmeticOwnership() {}

    public static void register() {
        add("medal_trainee", Slot.MEDAL, Access.STAFF, "medal_trainee", "medal_trainee");
        for (String rank : new String[] { "admin", "curator", "glmod", "moderator", "helper" }) {
            add("medal_" + rank, Slot.MEDAL, Access.STAFF, "medal_trainee", "medal_" + rank + "_v2");
        }
        add("snow_aura", Slot.AURA, Access.PREMIUM, "snow_aura", "snow_aura");
        add(
            "winter_wings",
            Slot.BACK,
            Access.PREMIUM,
            "winter_wings",
            "winter_wings",
            "winter_wings_krasnoe_i_beloe",
            "winter_wings_black_and_teal");
        add(
            "drone_backpack",
            Slot.BACK,
            Access.FREE,
            "drone_backpack",
            "drone_backpack",
            "drone_backpack_red",
            "drone_backpack_blue",
            "drone_backpack_black");
        add("winter_fox", Slot.PET, Access.PREMIUM, "winter_fox", "winter_fox");
        add("white_winter_scarf", Slot.NECK, Access.FREE, "white_winter_scarf", "white_winter_scarf");
        add("chris_antlers", Slot.ANTLERS, Access.FREE, "chris_antlers", "chris_antlers");
        add("robot_valera", Slot.PET, Access.PREMIUM, "robot_valera", "robot_valera");
        add("wrench_legs", Slot.LEGS, Access.FREE, "wrench_legs", "wrench_legs");
        add("coint_visor", Slot.HEAD, Access.PREMIUM, "coint_visor", "coint_visor");
        add("coint_thermovisor", Slot.HEAD, Access.PREMIUM, "coint_visor", "coint_thermovisor");
    }

    private static void add(String id, Slot slot, Access access, String geometry, String... textures) {
        CATALOG.put(id, new Cosmetic(id, slot, access, geometry, List.of(textures)));
        Item marker = new Item().setMaxStackSize(1)
            .setUnlocalizedName("coint_cosmetics." + id)
            .setTextureName("coint_cosmetics:" + switch (slot) {
            case HEAD, MEDAL, AURA -> id;
            case BACK -> "winter_wings";
            default -> "blank";
            });
        GameRegistry.registerItem(marker, "cosmetic_" + id);
        ITEMS.put(marker, id);
    }

    public static String idOf(ItemStack stack) {
        return stack == null ? null : ITEMS.get(stack.getItem());
    }

    public static Cosmetic get(String id) {
        return CATALOG.get(canonical(id));
    }

    private static String canonical(String id) {
        if (id == null) return "";
        return id.startsWith("winter_wings_") ? "winter_wings" : id;
    }

    public static List<String> owned(EntityPlayerMP player) {
        List<String> result = new ArrayList<>();
        NBTTagCompound root = PlayerData.persisted(player);
        for (String key : new String[] { OWNED, "coint_ui_unlocked_cosmetics" }) {
            NBTTagList list = root.getTagList(key, 8);
            for (int i = 0; i < list.tagCount(); i++) {
                String id = canonical(list.getStringTagAt(i));
                if (!result.contains(id)) result.add(id);
            }
        }
        return result;
    }

    public static boolean grant(EntityPlayerMP player, String id, String source) {
        Cosmetic cosmetic = get(id);
        if (cosmetic == null) return false;
        List<String> current = owned(player);
        if (current.contains(cosmetic.id)) return true;
        current.add(cosmetic.id);
        storeOwned(player, current);
        send(player);
        DiscordLog.cosmetic("Косметика получена", player.getCommandSenderName() + ": " + cosmetic.id + "\n" + source);
        return true;
    }

    public static boolean revoke(EntityPlayerMP player, String id) {
        List<String> current = owned(player);
        if (!current.remove(canonical(id))) return false;
        storeOwned(player, current);
        NBTTagCompound equipped = PlayerData.section(player, EQUIPPED);
        for (Slot slot : Slot.values()) {
            if (canonical(id).equals(
                equipped.getCompoundTag(slot.name())
                    .getString("id"))) {
                equipped.removeTag(slot.name());
            }
        }
        send(player);
        broadcast(player);
        return true;
    }

    private static void storeOwned(EntityPlayerMP player, List<String> ids) {
        NBTTagCompound root = PlayerData.persisted(player);
        NBTTagList list = new NBTTagList();
        for (String id : ids) list.appendTag(new net.minecraft.nbt.NBTTagString(id));
        root.setTag(OWNED, list);
        root.removeTag("coint_ui_unlocked_cosmetics");
    }

    private static boolean canUse(EntityPlayerMP player, Cosmetic cosmetic) {
        if (cosmetic.access == Access.FREE || owned(player).contains(cosmetic.id)) return true;
        if (player.canCommandSenderUseCommand(2, "coint") || player.capabilities.isCreativeMode) return true;
        if (cosmetic.access != Access.STAFF || player.getTeam() == null) return false;
        String rank = player.getTeam()
            .getRegisteredName()
            .toLowerCase(Locale.ROOT);
        return cosmetic.id.equals("medal_" + rank) || "medal_glmod".equals(cosmetic.id) && "headmoderator".equals(rank);
    }

    public static void select(EntityPlayerMP player, String id, int variant, boolean enable) {
        Cosmetic cosmetic = get(id);
        if (cosmetic == null || enable && !canUse(player, cosmetic)) return;
        NBTTagCompound equipped = PlayerData.section(player, EQUIPPED);
        if (enable) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setString("id", cosmetic.id);
            entry.setInteger("variant", Math.max(0, Math.min(variant, cosmetic.textures.size() - 1)));
            equipped.setTag(cosmetic.slot.name(), entry);
        } else if (cosmetic.id.equals(
            equipped.getCompoundTag(cosmetic.slot.name())
                .getString("id"))) {
                    equipped.removeTag(cosmetic.slot.name());
                }
        send(player);
        broadcast(player);
    }

    public static void clearEquipment(EntityPlayerMP player) {
        PlayerData.persisted(player)
            .removeTag(EQUIPPED);
        send(player);
        broadcast(player);
    }

    public static void send(EntityPlayerMP player) {
        NBTTagCompound root = new NBTTagCompound();
        NBTTagList rows = new NBTTagList();
        NBTTagCompound equipped = PlayerData.section(player, EQUIPPED);
        for (Cosmetic cosmetic : CATALOG.values()) {
            NBTTagCompound entry = equipped.getCompoundTag(cosmetic.slot.name());
            boolean selected = cosmetic.id.equals(entry.getString("id"));
            NBTTagCompound row = new NBTTagCompound();
            row.setString("id", cosmetic.id);
            row.setString("access", cosmetic.access.name());
            row.setString("slot", cosmetic.slot.name());
            row.setBoolean("available", canUse(player, cosmetic));
            row.setBoolean("equipped", selected);
            row.setInteger("variant", selected ? entry.getInteger("variant") : 0);
            row.setInteger("variants", cosmetic.textures.size());
            rows.appendTag(row);
        }
        root.setTag("entries", rows);
        CointNetwork.send(player, "cosmetics", root);
    }

    public static void sendEquipment(EntityPlayerMP receiver, EntityPlayerMP owner) {
        NBTTagCompound root = new NBTTagCompound();
        root.setString(
            "player",
            owner.getUniqueID()
                .toString());
        NBTTagCompound selected = new NBTTagCompound();
        NBTTagCompound equipped = PlayerData.section(owner, EQUIPPED);
        for (Slot slot : Slot.values()) {
            NBTTagCompound entry = equipped.getCompoundTag(slot.name());
            Cosmetic cosmetic = get(entry.getString("id"));
            if (cosmetic != null && cosmetic.slot == slot && canUse(owner, cosmetic)) {
                selected.setTag(slot.name(), entry.copy());
            }
        }
        root.setTag("equipped", selected);
        CointNetwork.send(receiver, "equipment", root);
    }

    private static void broadcast(EntityPlayerMP owner) {
        for (EntityPlayerMP receiver : LegacyServer.players()) {
            if (receiver.dimension == owner.dimension) sendEquipment(receiver, owner);
        }
    }
}
