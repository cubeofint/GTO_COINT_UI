package com.coint.ui;

import java.nio.file.Path;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.economy.economy.EconomyConfig;
import com.coint.economy.economy.EconomyPersistence;
import com.coint.economy.pricecalc.GtnhPrices;
import com.coint.economy.trade.GtnhMarket;
import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.command.CointCommand;
import com.coint.ui.data.RewardPools;
import com.coint.ui.event.CointEvents;
import com.coint.ui.forge.CommonProxy;
import com.coint.ui.network.CointNetwork;
import com.coint.ui.npc.ContractStore;
import com.coint.ui.npc.GtnhNpc;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;

@Mod(modid = CointUiMod.MOD_ID, name = "COINT", useMetadata = true, acceptedMinecraftVersions = "[1.7.10]")
public final class CointUiMod {

    public static final String MOD_ID = "coint_ui";
    public static final Logger LOGGER = LogManager.getLogger("COINT");

    @Mod.Instance(MOD_ID)
    public static CointUiMod instance;
    @SidedProxy(clientSide = "com.coint.ui.client.ClientProxy", serverSide = "com.coint.ui.forge.CommonProxy")
    public static CommonProxy proxy;

    private static Path configDir;

    public static Path configDir() {
        return configDir;
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        configDir = event.getModConfigurationDirectory()
            .toPath();
        CointNetwork.register();
        GtnhNpc.register(this);
        GtnhMarket.register();
        CosmeticOwnership.register();
        CointEvents events = new CointEvents();
        FMLCommonHandler.instance()
            .bus()
            .register(events);
        MinecraftForge.EVENT_BUS.register(events);
        proxy.init();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        CointCommand.register(event);
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        RewardPools.load();
        CaseCatalog.reload();
        EconomyConfig.load();
        MinecraftServer server = MinecraftServer.getServer();
        EconomyPersistence.load(server);
        GtnhMarket.load(server);
        GtnhPrices.load();
        ContractStore.reload();
        LOGGER.info("COINT server ready");
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        CointEvents.clear();
        CointNetwork.clear();
        EconomyPersistence.unload();
        GtnhMarket.unload();
        GtnhPrices.unload();
    }
}
