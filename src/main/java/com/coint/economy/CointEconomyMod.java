package com.coint.economy;

import com.coint.economy.network.EconomyNetwork;
import net.minecraftforge.eventbus.api.IEventBus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * COINT Economy — gluon-based virtual economy (merged into the COINT jar).
 *
 * <p>Registries keep the {@code coint_economy} namespace so existing worlds, blocks, items and
 * terminal data stay valid after the merge. Only the Forge mod id is now {@code coint_ui}.</p>
 */
public final class CointEconomyMod {
    public static final String MOD_ID = "coint_economy";
    public static final Logger LOGGER = LoggerFactory.getLogger("COINT Economy");

    private CointEconomyMod() {}

    /** Called from {@code CointUiMod} once the shared mod event bus exists. */
    public static void init(IEventBus modBus) {
        EconomyNetwork.register();
        com.coint.economy.trade.TradeRegistry.register(modBus);
        LOGGER.info("COINT Economy loaded!");
    }
}
