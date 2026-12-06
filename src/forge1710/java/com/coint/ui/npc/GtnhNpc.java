package com.coint.ui.npc;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.coint.ui.network.BpNetwork;

import cpw.mods.fml.common.registry.EntityRegistry;

/** Persistent, stationary contract NPC or decorative statue. */
public final class GtnhNpc extends EntityLiving {

    public GtnhNpc(World world) {
        super(world);
        setSize(0.6F, 1.8F);
        setAlwaysRenderNameTag(true);
    }

    public static void register(Object mod) {
        EntityRegistry.registerModEntity(GtnhNpc.class, "contract_npc", 0, mod, 64, 10, true);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(20, NpcKind.ENGINEER.id());
        dataWatcher.addObject(21, "");
        dataWatcher.addObject(22, "");
    }

    public String board() {
        return dataWatcher.getWatchableObjectString(20);
    }

    public String skinOwner() {
        return dataWatcher.getWatchableObjectString(21);
    }

    public boolean isLabel() {
        return "label".equals(board());
    }

    public boolean isBoard() {
        return !"statue".equals(board()) && !isLabel();
    }

    public void configure(String board, String skin, String label, ItemStack prop) {
        dataWatcher.updateObject(20, board);
        dataWatcher.updateObject(21, skin);
        dataWatcher.updateObject(22, label);
        setCustomNameTag(
            label.isEmpty() ? NpcKind.of(board)
                .id() : label);
        if (prop != null) setCurrentItemOrArmor(0, prop.copy());
    }

    @Override
    public String getCommandSenderName() {
        String label = dataWatcher.getWatchableObjectString(22);
        return label.isEmpty() ? StatCollector.translateToLocal(
            NpcKind.of(board())
                .nameKey())
            : label;
    }

    @Override
    protected boolean interact(EntityPlayer player) {
        if (!isBoard()) return false;
        if (player instanceof EntityPlayerMP serverPlayer) {
            BpNetwork.open(serverPlayer, "npc");
            NpcQuests.send(serverPlayer, this);
        }
        return true;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public void applyEntityCollision(net.minecraft.entity.Entity entity) {}

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setString("Board", board());
        tag.setString("Skin", skinOwner());
        tag.setString("Label", dataWatcher.getWatchableObjectString(22));
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        configure(
            tag.hasKey("Board") ? tag.getString("Board") : NpcKind.ENGINEER.id(),
            tag.getString("Skin"),
            tag.getString("Label"),
            null);
    }
}
