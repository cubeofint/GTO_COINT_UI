package com.coint.ui.mixin;

import com.coint.ui.CointUiMod;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Map;

/**
 * Architectury 9.2.14 builds its sync-ids packet with {@code new ArrayList<>(C2S.keySet())}.
 * On an integrated server another thread can register a network receiver during login, which
 * makes {@code HashMap.keysToArray} throw {@code ArrayIndexOutOfBoundsException}; Forge treats
 * the failed {@code PlayerLoggedInEvent} as "Invalid player data" and kicks the player out of
 * singleplayer. Iterating the keys with a normal iterator avoids the size-preallocated copy;
 * CME retries cover a registration racing the iterator.
 *
 * <p>Fields are read reflectively on purpose: shadowing Architectury's static final maps risks
 * generating an initializer in the target class that would wipe them during mod construction.</p>
 */
@Pseudo
@Mixin(targets = "dev.architectury.networking.forge.NetworkManagerImpl", remap = false)
public abstract class ArchitecturyNetworkSyncFix {
    private static volatile Field coint$c2sField;
    private static volatile Field coint$syncIdsField;
    private static volatile Method coint$sendToPlayer;

    @Inject(method = "loggedIn", at = @At("HEAD"), cancellable = true, remap = false)
    private static void coint$safeLoggedIn(PlayerEvent.PlayerLoggedInEvent event, CallbackInfo ci) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ci.cancel();
        try {
            Class<?> impl = Class.forName("dev.architectury.networking.forge.NetworkManagerImpl");
            Field c2sField = coint$c2sField;
            if (c2sField == null) {
                c2sField = impl.getDeclaredField("C2S");
                c2sField.setAccessible(true);
                coint$c2sField = c2sField;
            }
            Field syncField = coint$syncIdsField;
            if (syncField == null) {
                syncField = impl.getDeclaredField("SYNC_IDS");
                syncField.setAccessible(true);
                coint$syncIdsField = syncField;
            }
            Map<?, ?> c2s = (Map<?, ?>) c2sField.get(null);
            ResourceLocation syncId = (ResourceLocation) syncField.get(null);
            if (c2s == null || syncId == null) {
                return;
            }
            List<ResourceLocation> ids = new ArrayList<>();
            for (int attempt = 0; attempt < 8; attempt++) {
                try {
                    ids.clear();
                    for (Object key : c2s.keySet()) {
                        if (key instanceof ResourceLocation id) {
                            ids.add(id);
                        }
                    }
                    break;
                } catch (ConcurrentModificationException retry) {
                    if (attempt == 7) throw retry;
                    Thread.yield();
                }
            }
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            buf.writeInt(ids.size());
            for (ResourceLocation id : ids) {
                buf.writeResourceLocation(id);
            }
            Method send = coint$sendToPlayer;
            if (send == null) {
                Class<?> manager = Class.forName("dev.architectury.networking.NetworkManager");
                send = manager.getMethod("sendToPlayer", ServerPlayer.class,
                        ResourceLocation.class, FriendlyByteBuf.class);
                coint$sendToPlayer = send;
            }
            send.invoke(null, player, syncId, buf);
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[COINT] Architectury sync-ids packet failed: {}", t.toString());
        }
    }
}
