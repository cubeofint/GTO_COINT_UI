package com.coint.cosmetics.event;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.network.CosmeticNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Slot synchronisation. Equipping and unequipping are handled only by the
 * {@code /cointcosmetics} menu; there are no right-click interactions.
 */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class CosmeticEvents {
    private static final String ROOT_KEY = "coint_cosmetics";

    private CosmeticEvents() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            com.coint.cosmetics.slot.CosmeticSlots.migrateSlots(player);
            CosmeticNetwork.broadcast(player);
            // Confirmed placements so tuned models look the same for everyone.
            CosmeticNetwork.sendPlacements(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CosmeticNetwork.broadcast(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CosmeticNetwork.broadcast(player);
        }
    }

    /** Keep the worn cosmetics when the player respawns or changes dimension. */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        CompoundTag original = event.getOriginal().getPersistentData();
        if (original.contains(ROOT_KEY, Tag.TAG_COMPOUND)) {
            event.getEntity().getPersistentData().put(ROOT_KEY, original.getCompound(ROOT_KEY).copy());
        }
        // Cosmetic ownership must survive death as well.
        if (original.contains(com.coint.cosmetics.api.CosmeticOwnership.KEY, Tag.TAG_LIST)) {
            event.getEntity().getPersistentData().put(com.coint.cosmetics.api.CosmeticOwnership.KEY,
                    original.getList(com.coint.cosmetics.api.CosmeticOwnership.KEY, Tag.TAG_STRING).copy());
        }
    }

    /** Newly visible players need the current cosmetic state. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer tracker && event.getTarget() instanceof ServerPlayer tracked) {
            CosmeticNetwork.sendTo(tracker, tracked);
        }
    }
}
