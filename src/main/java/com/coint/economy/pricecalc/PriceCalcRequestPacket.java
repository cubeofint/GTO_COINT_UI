package com.coint.economy.pricecalc;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record PriceCalcRequestPacket(PriceCalcRequestPacket.Action action) {
   public static void encode(PriceCalcRequestPacket packet, FriendlyByteBuf buffer) {
      buffer.writeEnum(packet.action());
   }

   public static PriceCalcRequestPacket decode(FriendlyByteBuf buffer) {
      return new PriceCalcRequestPacket((PriceCalcRequestPacket.Action)buffer.readEnum(PriceCalcRequestPacket.Action.class));
   }

   public static void handle(PriceCalcRequestPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
      NetworkEvent.Context context = (NetworkEvent.Context)contextSupplier.get();
      ServerPlayer serverplayer = context.getSender();
      context.enqueueWork(() -> {
         if (serverplayer != null) {
            boolean flag = PriceCalcCommands.hasAccess(serverplayer);
            PriceCalcNetwork.sendAccess(serverplayer, flag);
            if (flag && packet.action() == PriceCalcRequestPacket.Action.CALC) {
               PriceCalcNetwork.sendTo(serverplayer, PriceCalcCommandPacket.Action.CALC);
            }

         }
      });
      context.setPacketHandled(true);
   }

   public static enum Action {
      CALC,
      QUERY_ACCESS;

      private Action() {
      }
   }
}
