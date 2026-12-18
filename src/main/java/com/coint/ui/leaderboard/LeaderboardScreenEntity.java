package com.coint.ui.leaderboard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Invisible anchor for a flat leaderboard panel. The renderer draws the vector glass panel on
 * the wall (procedurally, in the shared COINT board style); the server keeps the payload fresh
 * and pushes each viewer their own rank.
 */
public class LeaderboardScreenEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_TYPE =
            SynchedEntityData.defineId(LeaderboardScreenEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_PAYLOAD =
            SynchedEntityData.defineId(LeaderboardScreenEntity.class, EntityDataSerializers.STRING);
    private static final String TAG_TYPE = "BoardType";
    private static final String TAG_PAYLOAD = "BoardPayload";

    /** Server-side registry so refreshes never scan the whole world for screens. */
    private static final Set<LeaderboardScreenEntity> TRACKED =
            Collections.newSetFromMap(new WeakHashMap<>());

    public LeaderboardScreenEntity(EntityType<? extends LeaderboardScreenEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
        setSilent(true);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_TYPE, LeaderboardPayload.COMBINED);
        entityData.define(DATA_PAYLOAD, "");
    }

    public String getBoardType() {
        return entityData.get(DATA_TYPE);
    }

    public String getPayload() {
        return entityData.get(DATA_PAYLOAD);
    }

    public void setBoardType(String type) {
        entityData.set(DATA_TYPE, type == null ? LeaderboardPayload.COMBINED : type);
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!level().isClientSide) {
            synchronized (TRACKED) {
                TRACKED.add(this);
            }
        }
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        synchronized (TRACKED) {
            TRACKED.remove(this);
        }
    }

    /** Pushes a freshly built JSON payload; identical content stays untouched (no client rebake). */
    public void applyPayload(String json) {
        if (json != null && !json.isBlank() && !json.equals(getPayload())) {
            entityData.set(DATA_PAYLOAD, json);
        }
    }

    public void rebuild() {
        ServerLevel serverLevel = serverLevel();
        if (serverLevel == null) return;
        applyPayload(LeaderboardPayload.GSON.toJson(
                LeaderboardService.buildAll(serverLevel.getServer(), 15)));
    }

    private ServerLevel serverLevel() {
        return level() instanceof ServerLevel server ? server : null;
    }

    /** Every known screen, skipping the ones already removed from the world. */
    public static List<LeaderboardScreenEntity> tracked() {
        List<LeaderboardScreenEntity> out = new ArrayList<>();
        synchronized (TRACKED) {
            for (LeaderboardScreenEntity board : TRACKED) {
                if (board != null && !board.isRemoved()) out.add(board);
            }
        }
        return out;
    }

    /**
     * Rebuilds every screen once and pushes each online player their own place in the boards.
     * Called by the 5-minute timer and by the OP {@code /coint board refresh} command.
     */
    public static void refreshAll(MinecraftServer server) {
        if (server == null) return;
        List<LeaderboardScreenEntity> boards = tracked();
        if (!boards.isEmpty()) {
            String json = LeaderboardPayload.GSON.toJson(
                    LeaderboardService.buildAll(server, 15));
            for (LeaderboardScreenEntity board : boards) {
                board.applyPayload(json);
            }
        }
        Map<UUID, LeaderboardService.Self> selves = LeaderboardService.selfStats(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            LeaderboardService.Self self = selves.get(player.getUUID());
            if (self == null) self = new LeaderboardService.Self();
            com.coint.ui.network.BpNetwork.sendBoardSelf(player, self);
        }
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(0.0D, 0.0D, 0.0D);
        // The screen is baked once per payload change; refreshAll() drives the updates.
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString(TAG_TYPE, getBoardType());
        tag.putString(TAG_PAYLOAD, getPayload());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains(TAG_TYPE)) setBoardType(tag.getString(TAG_TYPE));
        if (tag.contains(TAG_PAYLOAD)) entityData.set(DATA_PAYLOAD, tag.getString(TAG_PAYLOAD));
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0D * 96.0D;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // Main panel is 11x7 blocks and the self plate hangs below it; inflate generously so
        // frustum culling never drops a visible edge.
        return super.getBoundingBoxForCulling().inflate(7.0D, 8.0D, 7.0D);
    }

    @Override
    public Component getTypeName() {
        return Component.literal("Рейтинг COINT");
    }
}
