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
   private static final String PROTOCOL_VERSION = "6";
   private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("coint_economy", "pricecalc"), () -> "6", NetworkRegistry.acceptMissingOr("6"), "6"::equals);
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
         CHANNEL.registerMessage(packetId++, PublicPricesPacket.class, PublicPricesPacket::encode, PublicPricesPacket::decode, PublicPricesPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
         CHANNEL.registerMessage(packetId++, SetPublicPricePacket.class, SetPublicPricePacket::encode, SetPublicPricePacket::decode, SetPublicPricePacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
      }
   }

   /** Prompted by the in-game "set minimum price" key; server-side permission is re-checked. */
   public static void setPublicPrice(String id, boolean fluid, double price) {
      if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
      CHANNEL.sendToServer(new SetPublicPricePacket(id, fluid, price, false));
   }

   /** Automatic variant used after P: keeps the freshly calculated value. */
   public static void setPublicPriceKeepComputed(String id, boolean fluid, double price) {
      if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
      CHANNEL.sendToServer(new SetPublicPricePacket(id, fluid, price, true));
   }

   /** Sends the public minimum prices to one player (login or manual resync). */
   public static void syncPublicPrices(ServerPlayer player) {
      CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PublicPricesPacket(publicPriceMap()));
   }

   /** Re-sends the public minimum prices to everyone online after an admin price change. */
   public static void broadcastPublicPrices() {
      CHANNEL.send(PacketDistributor.ALL.noArg(), new PublicPricesPacket(publicPriceMap()));
   }

   private static Map<String, Long> publicPriceMap() {
      Map<String, Long> out = new java.util.LinkedHashMap<>();
      for (Map.Entry<String, Double> e : PriceCalcStorage.itemUnitPrices().entrySet()) {
         Double value = e.getValue();
         if (value == null || !Double.isFinite(value) || value <= 0D) continue;
         long units = com.coint.economy.economy.GluonMath.fromDisplay(value);
         if (units > 0L) out.put(e.getKey(), units);
      }
      return out;
   }

   public static void sendTo(ServerPlayer player, PriceCalcCommandPacket.Action action) {
      CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PriceCalcCommandPacket(action));
   }

   public static void sendAccess(ServerPlayer player, boolean allowed) {
      CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PriceCalcAccessPacket(allowed));
   }

   public static void requestCalculation() {
      if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
      CHANNEL.sendToServer(new PriceCalcRequestPacket(PriceCalcRequestPacket.Action.CALC));
   }

   public static void requestAccessState() {
      if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
      CHANNEL.sendToServer(new PriceCalcRequestPacket(PriceCalcRequestPacket.Action.QUERY_ACCESS));
   }

   /** Pushes client-side calculation results to the server (admin access is re-checked there). */
   public static void sendComputed(Map<String, PriceCalcResultEntry> prices) {
      if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
      CHANNEL.sendToServer(new PriceCalcSyncPacket(prices));
   }
}
