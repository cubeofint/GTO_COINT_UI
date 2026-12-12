package com.coint.ui.branding;

import com.coint.ui.CointUiMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Sends the per-server branding to every joining player. */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BrandingEvents {
    private BrandingEvents() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        try {
            var packet = new BrandingPacket(ServerBranding.badge(), ServerBranding.serverLine(),
                    ServerBranding.edition());
            com.coint.ui.network.BpNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player), packet);
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[Branding] cannot send menu branding: {}", t.toString());
        }
    }
}
