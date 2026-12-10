package com.coint.economy.pricecalc;

import com.coint.economy.pricecalc.client.PriceCalcClientPacketHandler;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record PriceCalcAccessPacket(boolean allowed) {
   public static void encode(PriceCalcAccessPacket packet, FriendlyByteBuf buffer) {
      buffer.writeBoolean(packet.allowed());
   }

   public static PriceCalcAccessPacket decode(FriendlyByteBuf buffer) {
      return new PriceCalcAccessPacket(buffer.readBoolean());
   }

   public static void handle(PriceCalcAccessPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
      NetworkEvent.Context context = (NetworkEvent.Context)contextSupplier.get();
      context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PriceCalcClientPacketHandler.setAccessAllowed(packet.allowed())));
      context.setPacketHandled(true);
   }
}
