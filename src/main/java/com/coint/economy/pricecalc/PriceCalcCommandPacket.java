package com.coint.economy.pricecalc;

import com.coint.economy.pricecalc.client.PriceCalcClientPacketHandler;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record PriceCalcCommandPacket(PriceCalcCommandPacket.Action action) {
   public static void encode(PriceCalcCommandPacket packet, FriendlyByteBuf buffer) {
      buffer.writeEnum(packet.action());
   }

   public static PriceCalcCommandPacket decode(FriendlyByteBuf buffer) {
      return new PriceCalcCommandPacket((PriceCalcCommandPacket.Action)buffer.readEnum(PriceCalcCommandPacket.Action.class));
   }

   public static void handle(PriceCalcCommandPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
      NetworkEvent.Context context = (NetworkEvent.Context)contextSupplier.get();
      context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PriceCalcClientPacketHandler.handle(packet.action())));
      context.setPacketHandled(true);
   }

   public static enum Action {
      CALC,
      RELOAD,
      CLEAR,
      TOGGLE_TOOLTIP,
      TOGGLE_SYSTEM,
      ENABLE_SYSTEM,
      DISABLE_SYSTEM,
      OPEN_BLACKLIST,
      SHOW_STATUS,
      RETRY;

      private Action() {
      }
   }
}
