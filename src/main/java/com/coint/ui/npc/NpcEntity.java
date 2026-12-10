package com.coint.ui.npc;

import com.coint.ui.network.NpcNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * Stationary quest NPC or player statue. One entity type, many logical ids:
 * {@code /coint npc spawn Engineer} creates a contract NPC, {@code /coint npc statue Steve} creates
 * a statue with the player's skin and nameplate.
 */
public class NpcEntity extends PathfinderMob {

    private static final EntityDataAccessor<String> DATA_ID =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_STATUE =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DATA_STATUE_UUID =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_STATUE_NAME =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_STATUE_SUBTITLE =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);

    private static final String TAG_ID = "NpcId";
    private static final String TAG_STATUE = "Statue";
    private static final String TAG_STATUE_UUID = "StatueUuid";
    private static final String TAG_STATUE_NAME = "StatueName";
    private static final String TAG_STATUE_SUBTITLE = "StatueSubtitle";
    private static final String TAG_HELD = "HeldItem";

    private boolean nameTagVisible = true;

    public NpcEntity(EntityType<? extends NpcEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setPersistenceRequired();
        setInvulnerable(true);
        setCustomNameVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ID, "Engineer");
        entityData.define(DATA_STATUE, false);
        entityData.define(DATA_STATUE_UUID, "");
        entityData.define(DATA_STATUE_NAME, "");
        entityData.define(DATA_STATUE_SUBTITLE, "");
    }

    public String getNpcId() {
        return entityData.get(DATA_ID);
    }

    public void setNpcId(String id) {
        entityData.set(DATA_ID, id == null || id.isBlank() ? "Engineer" : id);
    }

    public boolean isStatue() {
        return entityData.get(DATA_STATUE);
    }

    public void setStatue(boolean statue) {
        entityData.set(DATA_STATUE, statue);
        applyStatuePhysics();
    }

    private void applyStatuePhysics() {
        if (isStatue()) {
            setNoGravity(true);
            setDeltaMovement(0.0D, 0.0D, 0.0D);
            this.noPhysics = true;
        } else {
            setNoGravity(false);
            this.noPhysics = false;
        }
    }

    @Override
    public void tick() {
        if (isStatue()) {
            // Statues are decoration: skip AI, navigation, effects and movement entirely.
            baseTick();
            return;
        }
        super.tick();
    }

    public String getStatueUuid() {
        return entityData.get(DATA_STATUE_UUID);
    }

    public String getStatueName() {
        return entityData.get(DATA_STATUE_NAME);
    }

    public String getStatueSubtitle() {
        return entityData.get(DATA_STATUE_SUBTITLE);
    }

    /** Sets the player identity used by the client skin resolver. */
    public void setStatueIdentity(UUID uuid, String name) {
        setStatueIdentity(uuid, name, "");
    }

    public void setStatueIdentity(UUID uuid, String name, String subtitle) {
        entityData.set(DATA_STATUE, true);
        entityData.set(DATA_STATUE_UUID, uuid == null ? "" : uuid.toString());
        entityData.set(DATA_STATUE_NAME, name == null ? "" : name);
        entityData.set(DATA_STATUE_SUBTITLE, subtitle == null ? "" : subtitle);
        setNpcId("statue_" + (name == null ? "player" : name));
        applyStatuePhysics();
    }

    public boolean isNameTagVisible() {
        return nameTagVisible;
    }

    public void setNameTagVisible(boolean visible) {
        this.nameTagVisible = visible;
    }

    /** F3 entity info uses the type name, not the custom name. */
    @Override
    public Component getTypeName() {
        if (isStatue() && !getStatueName().isBlank()) {
            return Component.literal(getStatueName());
        }
        String id = getNpcId();
        NpcKind kind = NpcKind.of(id);
        return kind.matches(id) ? Component.translatable(kind.nameKey()) : Component.literal(id);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString(TAG_ID, getNpcId());
        tag.putBoolean(TAG_STATUE, isStatue());
        tag.putString(TAG_STATUE_UUID, getStatueUuid());
        tag.putString(TAG_STATUE_NAME, getStatueName());
        tag.putString(TAG_STATUE_SUBTITLE, getStatueSubtitle());
        CompoundTag held = new CompoundTag();
        getMainHandItem().save(held);
        tag.put(TAG_HELD, held);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(TAG_ID)) setNpcId(tag.getString(TAG_ID));
        if (tag.contains(TAG_STATUE)) setStatue(tag.getBoolean(TAG_STATUE));
        if (tag.contains(TAG_STATUE_UUID)) {
            entityData.set(DATA_STATUE_UUID, tag.getString(TAG_STATUE_UUID));
        }
        if (tag.contains(TAG_STATUE_NAME)) {
            entityData.set(DATA_STATUE_NAME, tag.getString(TAG_STATUE_NAME));
        }
        if (tag.contains(TAG_STATUE_SUBTITLE)) {
            entityData.set(DATA_STATUE_SUBTITLE, tag.getString(TAG_STATUE_SUBTITLE));
        }
        applyStatuePhysics();
        if (tag.contains(TAG_HELD, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            setItemInHand(InteractionHand.MAIN_HAND,
                    ItemStack.of(tag.getCompound(TAG_HELD)));
        }
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        // Statues are decoration only: consume the click so no item/menu opens.
        if (isStatue()) return InteractionResult.FAIL;
        if (hand == InteractionHand.MAIN_HAND && !level().isClientSide && player instanceof ServerPlayer serverPlayer) {
            NpcNetwork.open(serverPlayer, this);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
