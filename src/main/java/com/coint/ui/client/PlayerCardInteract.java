package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Shift + right click on a player opens their card. */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class PlayerCardInteract {
    private PlayerCardInteract() {}

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!event.getEntity().level().isClientSide) return;
        if (!event.getEntity().isShiftKeyDown()) return;
        if (!(event.getTarget() instanceof Player target)) return;
        if (target == event.getEntity()) return;
        event.setCanceled(true);
        try {
            com.coint.ui.network.BpNetwork.requestCard(target.getGameProfile().getName());
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.warn("[Card] shift-click request failed: {}", throwable.toString());
        }
    }
}
