package com.coint.ui.npc;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Invisible anchor for a floating text label created by {@code /cointui set_label}.
 * The whole rendering happens in {@code TextLabelRenderer}; this entity only stores the raw
 * text (with legacy {@code &} colour codes) and survives a restart.
 */
public class TextLabelEntity extends Entity {

    private static final EntityDataAccessor<String> DATA_TEXT =
            SynchedEntityData.defineId(TextLabelEntity.class, EntityDataSerializers.STRING);

    private static final String TAG_TEXT = "Text";

    public TextLabelEntity(EntityType<? extends TextLabelEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
        setSilent(true);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_TEXT, "");
    }

    public String getText() {
        return entityData.get(DATA_TEXT);
    }

    public void setText(String text) {
        entityData.set(DATA_TEXT, text == null ? "" : text);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString(TAG_TEXT, getText());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains(TAG_TEXT)) setText(tag.getString(TAG_TEXT));
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(0.0D, 0.0D, 0.0D);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64.0D * 64.0D;
    }

    /** The billboard is much wider than the tiny anchor; do not cull it by the anchor box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(4.0D, 2.0D, 4.0D);
    }

    @Override
    public Component getTypeName() {
        return Component.literal("Надпись");
    }
}
