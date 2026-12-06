package com.coint.ui.forge;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

public final class PlayerData {

    private PlayerData() {}

    /** Forge copies this compound on death and dimension transfer. */
    public static NBTTagCompound persisted(EntityPlayer player) {
        NBTTagCompound forgeData = player.getEntityData();
        if (!forgeData.hasKey(EntityPlayer.PERSISTED_NBT_TAG, 10)) {
            forgeData.setTag(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
        }
        return forgeData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }

    public static NBTTagCompound section(EntityPlayer player, String key) {
        NBTTagCompound root = persisted(player);
        if (!root.hasKey(key, 10)) root.setTag(key, new NBTTagCompound());
        return root.getCompoundTag(key);
    }
}
