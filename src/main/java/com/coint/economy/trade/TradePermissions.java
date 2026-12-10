package com.coint.economy.trade;

import com.coint.economy.CointEconomyMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.permission.events.PermissionGatherEvent;

/**
 * Publishes the tier permission nodes to Forge (and therefore LuckPerms):
 * {@code coint_economy.progression.<tier>} for every tier in the config.
 */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TradePermissions {
    private TradePermissions() {
    }

    @SubscribeEvent
    public static void gather(PermissionGatherEvent.Nodes event) {
        event.addNodes(TradeTiers.allNodes());
    }
}
