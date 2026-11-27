package com.coint.economy.pricecalc;

import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

@EventBusSubscriber(
   modid = "coint_ui",
   bus = Bus.MOD
)
public final class PriceCalcNetwork {
   private static final String PROTOCOL_VERSION = "5";
   private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("coint_economy", "pricecalc"), () -> "5", "5"::equals, "5"::equals);
   private static int packetId;
   private static boolean initialized;

   private PriceCalcNetwork() {
   }

   @SubscribeEvent
   public static void onCommonSetup(FMLCommonSetupEvent event) {
      event.enqueueWork(PriceCalcNetwork::register);
   }

   private static synchronized void register() {
      if (!initialized) {
         initialized = true;
         CHANNEL.registerMessage(packetId++, PriceCalcCommandPacket.class, PriceCalcCommandPacket::encode, PriceCalcCommandPacket::decode, PriceCalcCommandPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
         CHANNEL.registerMessage(packetId++, PriceCalcAccessPacket.class, PriceCalcAccessPacket::encode, PriceCalcAccessPacket::decode, PriceCalcAccessPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
         CHANNEL.registerMessage(packetId++, PriceCalcRequestPacket.class, PriceCalcRequestPacket::encode, PriceCalcRequestPacket::decode, PriceCalcRequestPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
         CHANNEL.registerMessage(packetId++, PriceCalcSyncPacket.class, PriceCalcSyncPacket::encode, PriceCalcSyncPacket::decode, PriceCalcSyncPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
      }
   }

   public static void sendTo(ServerPlayer player, PriceCalcCommandPacket.Action action) {
      CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PriceCalcCommandPacket(action));
   }

   public static void sendAccess(ServerPlayer player, boolean allowed) {
      CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PriceCalcAccessPacket(allowed));
   }

   public static void requestCalculation() {
      CHANNEL.sendToServer(new PriceCalcRequestPacket(PriceCalcRequestPacket.Action.CALC));
   }

   public static void requestAccessState() {
      CHANNEL.sendToServer(new PriceCalcRequestPacket(PriceCalcRequestPacket.Action.QUERY_ACCESS));
   }

   /** Pushes client-side calculation results to the server (admin access is re-checked there). */
   public static void sendComputed(Map<String, PriceCalcResultEntry> prices) {
      CHANNEL.sendToServer(new PriceCalcSyncPacket(prices));
   }
}
