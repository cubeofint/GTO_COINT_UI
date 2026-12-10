package com.coint.ui.client.npc;

import com.coint.ui.CointUiMod;
import com.coint.ui.npc.NpcRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client renderer registration. */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class NpcClientSetup {

    private NpcClientSetup() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(NpcRegistry.NPC.get(), NpcRenderer::new);
        event.registerEntityRenderer(NpcRegistry.TEXT_LABEL.get(), TextLabelRenderer::new);
        event.registerEntityRenderer(NpcRegistry.LEADERBOARD.get(),
                com.coint.ui.client.leaderboard.LeaderboardRenderer::new);
    }
}
