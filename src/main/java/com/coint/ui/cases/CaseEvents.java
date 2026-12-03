package com.coint.ui.cases;

import com.coint.ui.network.CaseNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Case sync and persistence hooks. */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class CaseEvents {
    private CaseEvents() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CaseNetwork.syncCatalog(player);
            CaseNetwork.sync(player);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getEntity() instanceof ServerPlayer to) {
            CaseInventory.copy(event.getOriginal(), to);
            CaseNetwork.syncCatalog(to);
            CaseNetwork.sync(to);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CaseService.grantPending(player);
        }
    }
}
