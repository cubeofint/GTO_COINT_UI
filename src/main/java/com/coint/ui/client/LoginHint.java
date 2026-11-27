package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One-time chat hint on player login: which key opens the COINT MENU. */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LoginHint {
    private LoginHint() {}

    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        // Show the English key name (RU layout maps physical N to "T", so use explicit "N").
        String key = "N";

        Component message = Component.literal("[COINT] ")
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal(L10n.tr("coint_ui.login.hint", key))
                        .withStyle(ChatFormatting.WHITE));

        event.getPlayer().sendSystemMessage(message);
    }

    /** A stale wallet must never leak into the next server. */
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientWallet.clear();
    }
}
