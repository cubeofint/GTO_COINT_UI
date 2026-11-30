package com.coint.economy.pricecalc.client;

import com.coint.economy.pricecalc.PriceCalcCommandPacket;
import com.coint.economy.pricecalc.PriceCalcStorage;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class PriceCalcClientPacketHandler {
   private PriceCalcClientPacketHandler() {
   }

   public static void handle(PriceCalcCommandPacket.Action action) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player != null) {
         try {
            PriceCalcClientEvents.setAccessAllowed(true);
            switch (action) {
               case CALC:
                  if (!net.minecraftforge.fml.ModList.get().isLoaded("emi")) {
                     minecraft.player.displayClientMessage(Component.literal("\u00a7e[PriceCalc] EMI \u043d\u0435 \u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d \u2014 \u043a\u0430\u043b\u044c\u043a\u0443\u043b\u044f\u0442\u043e\u0440 \u0440\u0435\u0446\u0435\u043f\u0442\u043e\u0432 \u043d\u0435\u0434\u043e\u0441\u0442\u0443\u043f\u0435\u043d."), false);
                     return;
                  }
                  if (!PriceCalcClientEvents.isSystemEnabled()) {
                     minecraft.player.displayClientMessage(Component.literal("\u00a7e[PriceCalc] \u0421\u0438\u0441\u0442\u0435\u043c\u0430 \u0440\u0430\u0441\u0447\u0451\u0442\u0430 \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u0430. \u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439 \u00a7f/coint price system on\u00a7e."), false);
                     return;
                  }

                  PriceCalcClient.calculateHoveredOrHeld();
                  break;
               case RELOAD:
                  PriceCalcStorage.ReloadResult pricecalcstorage$reloadresult = PriceCalcStorage.reloadSafely();
                  String s = pricecalcstorage$reloadresult.computedInvalidated() ? "\u00a7e[PriceCalc] \u041a\u043e\u043d\u0444\u0438\u0433\u0438 \u043f\u0435\u0440\u0435\u0447\u0438\u0442\u0430\u043d\u044b. \u0420\u0430\u0441\u0447\u0451\u0442\u043d\u044b\u0435 \u0434\u0430\u043d\u043d\u044b\u0435 \u0438\u0437\u043c\u0435\u043d\u0438\u043b\u0438\u0441\u044c, \u043a\u0435\u0448 \u0446\u0435\u043d \u043e\u0447\u0438\u0449\u0435\u043d. \u00a77\u0411\u0435\u043a\u0430\u043f: \u00a7f" : "\u00a7a[PriceCalc] \u041a\u043e\u043d\u0444\u0438\u0433\u0438 \u043f\u0435\u0440\u0435\u0447\u0438\u0442\u0430\u043d\u044b. \u041f\u043e\u0441\u0447\u0438\u0442\u0430\u043d\u043d\u044b\u0435 \u0446\u0435\u043d\u044b \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u044b. \u00a77\u0411\u0435\u043a\u0430\u043f: \u00a7f";
                  minecraft.player.displayClientMessage(Component.literal(s + String.valueOf((Object)pricecalcstorage$reloadresult.backup().toAbsolutePath().normalize())), false);
                  break;
               case CLEAR:
                  Path path = PriceCalcStorage.clearComputedSafely();
                  minecraft.player.displayClientMessage(Component.literal("\u00a7a[PriceCalc] \u0412\u044b\u0447\u0438\u0441\u043b\u0435\u043d\u043d\u044b\u0435 \u0446\u0435\u043d\u044b \u043e\u0447\u0438\u0449\u0435\u043d\u044b. \u00a77\u0411\u0435\u043a\u0430\u043f: \u00a7f" + String.valueOf((Object)path.toAbsolutePath().normalize())), false);
                  break;
               case TOGGLE_TOOLTIP:
                  if (!PriceCalcClientEvents.isSystemEnabled()) {
                     minecraft.player.displayClientMessage(Component.literal("\u00a7e[PriceCalc] \u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u0432\u043a\u043b\u044e\u0447\u0438 \u0441\u0438\u0441\u0442\u0435\u043c\u0443: \u00a7f/coint price system on"), false);
                     return;
                  }

                  boolean flag = PriceCalcClientEvents.toggleTooltip();
                  minecraft.player.displayClientMessage(Component.literal(flag ? "\u00a7a[PriceCalc] \u041f\u043e\u0434\u0441\u043a\u0430\u0437\u043a\u0430 \u0438 \u0446\u0435\u043d\u043e\u0432\u044b\u0435 \u043a\u043b\u0430\u0432\u0438\u0448\u0438 \u0432\u043a\u043b\u044e\u0447\u0435\u043d\u044b. \u00a77P \u2014 \u0440\u0430\u0441\u0447\u0451\u0442, O/\u0429 \u2014 \u043c\u0438\u043d\u0438\u043c\u0430\u043b\u044c\u043d\u0430\u044f \u0446\u0435\u043d\u0430." : "\u00a7e[PriceCalc] \u041f\u043e\u0434\u0441\u043a\u0430\u0437\u043a\u0430 \u0438 \u0446\u0435\u043d\u043e\u0432\u044b\u0435 \u043a\u043b\u0430\u0432\u0438\u0448\u0438 \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u044b."), false);
                  break;
               case TOGGLE_SYSTEM:
                  showSystemState(minecraft, PriceCalcClientEvents.toggleSystem());
                  break;
               case ENABLE_SYSTEM:
                  showSystemState(minecraft, PriceCalcClientEvents.setSystemEnabled(true));
                  break;
               case DISABLE_SYSTEM:
                  showSystemState(minecraft, PriceCalcClientEvents.setSystemEnabled(false));
                  break;
               case OPEN_BLACKLIST:
                  minecraft.setScreen(new PriceMachineBlacklistScreen(minecraft.screen));
                  break;
               case SHOW_STATUS:
                  showStatus(minecraft);
                   break;
                case RETRY:
                   PriceCalcClient.retryLast();
                   break;
            }
         } catch (Throwable throwable1) {
            minecraft.player.displayClientMessage(Component.literal("\u00a7c[PriceCalc] \u041e\u043f\u0435\u0440\u0430\u0446\u0438\u044f \u043d\u0435 \u0432\u044b\u043f\u043e\u043b\u043d\u0435\u043d\u0430. \u00a77" + safeMessage(throwable1)), false);
         }

      }
   }

   public static void setAccessAllowed(boolean allowed) {
      PriceCalcClientEvents.setAccessAllowed(allowed);
   }

   private static void showStatus(Minecraft minecraft) {
      if (minecraft.player != null) {
         PriceCalcStorage.ensureLoaded();
         minecraft.player.displayClientMessage(Component.literal("\u00a76[PriceCalc] \u00a7f\u0421\u0442\u0430\u0442\u0443\u0441"), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u0421\u0438\u0441\u0442\u0435\u043c\u0430: " + (PriceCalcClientEvents.isSystemEnabled() ? "\u00a7aON" : "\u00a7cOFF")), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u0422\u0443\u043b\u0442\u0438\u043f: " + (PriceCalcClientEvents.isTooltipEnabled() ? "\u00a7aON" : "\u00a7cOFF")), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u041a\u043b\u0430\u0432\u0438\u0448\u0438 P/O: " + (PriceCalcClientEvents.isTooltipEnabled() ? "\u00a7aON" : "\u00a7cOFF")), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u041f\u0440\u0430\u0432\u0430: \u00a7aOK"), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u041f\u043e\u0441\u0447\u0438\u0442\u0430\u043d\u043d\u044b\u0445 \u0446\u0435\u043d: \u00a7f" + PriceCalcStorage.getComputedPriceCount()), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u041f\u0440\u0435\u0434\u043f\u043e\u0447\u0442\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u0445 \u0440\u0435\u0446\u0435\u043f\u0442\u043e\u0432: \u00a7f" + PriceCalcStorage.getPreferredRecipeCount()), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u041c\u0430\u0448\u0438\u043d \u0432 \u0427\u0421: \u00a7f" + PriceCalcStorage.getMachineBlacklistCount()), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u0411\u0430\u0437\u043e\u0432\u044b\u0435 \u0446\u0435\u043d\u044b: \u00a7f" + PriceCalcStorage.getBaseItemPriceCount() + "\u00a77 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432, \u00a7f" + PriceCalcStorage.getBaseFluidPriceCount() + "\u00a77 \u0436\u0438\u0434\u043a\u043e\u0441\u0442\u0435\u0439, \u00a7f" + PriceCalcStorage.getBaseTagPriceCount() + "\u00a77 \u0442\u0435\u0433\u043e\u0432"), false);
         minecraft.player.displayClientMessage(Component.literal("\u00a77\u0426\u0435\u043d\u0430 EU: \u00a7f" + PriceCalcClient.formatPrice(PriceCalcStorage.getPricePerEu()) + " \u00a78| \u00a77\u041c\u0430\u043a\u0441. \u0433\u043b\u0443\u0431\u0438\u043d\u0430: \u00a7f" + PriceCalcStorage.getMaxDepth()), false);
      }
   }

   private static void showSystemState(Minecraft minecraft, boolean enabled) {
      if (minecraft.player != null) {
         minecraft.player.displayClientMessage(Component.literal(enabled ? "\u00a7a[PriceCalc] \u0421\u0438\u0441\u0442\u0435\u043c\u0430 \u0440\u0430\u0441\u0447\u0451\u0442\u0430 \u0432\u043a\u043b\u044e\u0447\u0435\u043d\u0430. \u00a77P \u0440\u0430\u0431\u043e\u0442\u0430\u0435\u0442 \u0432 \u0438\u0433\u0440\u0435 \u0438 \u043d\u0430\u0434 \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u0430\u043c\u0438 \u0432 \u0438\u043d\u0432\u0435\u043d\u0442\u0430\u0440\u0435/EMI." : "\u00a7e[PriceCalc] \u0421\u0438\u0441\u0442\u0435\u043c\u0430 \u0440\u0430\u0441\u0447\u0451\u0442\u0430 \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u0430. \u00a77PriceCalc \u043d\u0435 \u0440\u0435\u0430\u0433\u0438\u0440\u0443\u0435\u0442 \u043d\u0430 P."), false);
      }
   }

   private static String safeMessage(Throwable throwable) {
      String s = throwable.getMessage();
      return s != null && !s.isBlank() ? s : throwable.getClass().getSimpleName();
   }
}
