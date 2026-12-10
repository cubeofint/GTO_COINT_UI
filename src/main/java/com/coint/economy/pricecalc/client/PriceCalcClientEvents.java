package com.coint.economy.pricecalc.client;

import com.coint.economy.pricecalc.PriceCalcNetwork;
import com.coint.economy.pricecalc.PriceCalcStorage;
import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.emi.emi.api.EmiApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.ForgeRegistries;

public final class PriceCalcClientEvents {
   public static final KeyMapping CALCULATE_PRICE = new KeyMapping("key.coint_economy.calculate_price", Type.KEYSYM, 80, "key.categories.coint_economy");
   public static final KeyMapping SET_MIN_PRICE = new KeyMapping("key.coint_economy.set_min_price", Type.KEYSYM, 79, "key.categories.coint_economy");
   private static final int ACCESS_REFRESH_TICKS = 100;
   private static boolean accessAllowed;
   private static boolean systemEnabled;
   private static boolean tooltipEnabled;
   private static int accessRefreshTicks;
   private static boolean defaultsApplied;

   private PriceCalcClientEvents() {
   }

   static void setAccessAllowed(boolean allowed) {
      accessAllowed = allowed;
      if (!allowed) {
         systemEnabled = false;
         tooltipEnabled = false;
         defaultsApplied = false;
         PriceCalcClient.cancelPendingChoice();
         drainCalculateClicks();
      } else if (!defaultsApplied) {
         defaultsApplied = true;
         systemEnabled = true;
         tooltipEnabled = true;
      }

   }

   static boolean isSystemEnabled() {
      return accessAllowed && systemEnabled;
   }

   static boolean setSystemEnabled(boolean enabled) {
      if (!accessAllowed) {
         systemEnabled = false;
         tooltipEnabled = false;
         drainCalculateClicks();
         return false;
      } else {
         systemEnabled = enabled;
         if (!enabled) {
            tooltipEnabled = false;
            PriceCalcClient.cancelPendingChoice();
         }

         drainCalculateClicks();
         return systemEnabled;
      }
   }

   static boolean toggleSystem() {
      return setSystemEnabled(!systemEnabled);
   }

   static boolean toggleTooltip() {
      if (!isSystemEnabled()) {
         tooltipEnabled = false;
         return false;
      } else {
         tooltipEnabled = !tooltipEnabled;
         return tooltipEnabled;
      }
   }

   static boolean isTooltipEnabled() {
      return accessAllowed && systemEnabled && tooltipEnabled;
   }

   private static Component formatPriceTooltip(String format, String amount) {
      String s1 = format == null ? "{price}" : format;
      if (s1.contains("{price}")) {
         s1 = s1.replace("{price}", amount);
      } else {
         s1 = s1 + " " + amount;
      }

      return Component.literal("\u00a76" + s1);
   }

   /** Public layer: the minimum unit price every player sees, in lime green. */
   private static Component minPriceTooltip(double rawPrice) {
      long units = Math.round(rawPrice * com.coint.economy.economy.GluonMath.UNITS_PER_GLUON);
      if (rawPrice > 0.0D && units <= 0L) units = 1L;
      return minPriceTooltip(units);
   }

   private static Component minPriceTooltip(long units) {
      return Component.literal("\u00a7a\u041c\u0438\u043d\u0438\u043c\u0430\u043b\u044c\u043d\u0430\u044f \u0446\u0435\u043d\u0430: "
              + com.coint.economy.economy.GluonMath.formatPlain(units) + " G");
   }

   /** Converts the calculator's raw gluon price into fixed-point units for display. */
   private static String gluons(double rawPrice) {
      long units = Math.round(rawPrice * com.coint.economy.economy.GluonMath.UNITS_PER_GLUON);
      if (rawPrice > 0.0D && units <= 0L) units = 1L;
      return "\u00a7f" + com.coint.economy.economy.GluonMath.formatPlain(units)
              + " \u00a76\u0433\u043b\u044e\u043e\u043d\u043e\u0432";
   }

   private static boolean isTextInputFocused(Screen screen) {
      if (screen.getFocused() instanceof EditBox) {
         return true;
      } else {
         try {
            return EmiApi.isSearchFocused();
         } catch (Throwable throwable) {
            return false;
         }
      }
   }

   private static void drainCalculateClicks() {
      while(CALCULATE_PRICE.consumeClick()) {
      }

   }

   @EventBusSubscriber(
      modid = "coint_ui",
      value = {Dist.CLIENT},
      bus = Bus.FORGE
   )
   public static final class ForgeEvents {
      private ForgeEvents() {
      }

      @SubscribeEvent
      public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
         PriceCalcClientEvents.accessAllowed = false;
         PriceCalcClientEvents.systemEnabled = false;
         PriceCalcClientEvents.tooltipEnabled = false;
         PriceCalcClientEvents.defaultsApplied = false;
         PriceCalcClientEvents.accessRefreshTicks = 20;
         PriceCalcClientEvents.drainCalculateClicks();
      }

      @SubscribeEvent
      public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
         PriceCalcClientEvents.accessAllowed = false;
         PriceCalcClientEvents.systemEnabled = false;
         PriceCalcClientEvents.tooltipEnabled = false;
         PriceCalcClientEvents.defaultsApplied = false;
         PriceCalcClientEvents.accessRefreshTicks = 0;
         com.coint.economy.pricecalc.PublicPrices.clear();
         PriceCalcClientEvents.drainCalculateClicks();
      }

      @SubscribeEvent
      public static void onClientTick(TickEvent.ClientTickEvent event) {
         if (event.phase == Phase.END) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null && minecraft.player != null && minecraft.level != null && minecraft.getConnection() != null) {
               if (PriceCalcClientEvents.accessRefreshTicks > 0) {
                  --PriceCalcClientEvents.accessRefreshTicks;
               } else {
                  PriceCalcNetwork.requestAccessState();
                  PriceCalcClientEvents.accessRefreshTicks = 100;
               }

               if (PriceCalcClientEvents.isTooltipEnabled() && minecraft.screen == null) {
                  while(PriceCalcClientEvents.CALCULATE_PRICE.consumeClick()) {
                     PriceCalcNetwork.requestCalculation();
                  }

               } else {
                  PriceCalcClientEvents.drainCalculateClicks();
               }

               if (minecraft.screen == null) {
                  while (PriceCalcClientEvents.SET_MIN_PRICE.consumeClick()) {
                     if (PriceCalcClientEvents.isTooltipEnabled()) {
                        PriceCalcClient.openMinPriceEditor();
                     }
                  }
               } else {
                  while (PriceCalcClientEvents.SET_MIN_PRICE.consumeClick()) {
                  }
               }
            } else {
               PriceCalcClientEvents.drainCalculateClicks();
            }
         }
      }

      @SubscribeEvent
      public static void onScreenKey(ScreenEvent.KeyPressed.Pre event) {
         if (!PriceCalcClientEvents.accessAllowed) {
            return;
         }
         if (event.getScreen() instanceof ChatScreen
                 || event.getScreen() instanceof PriceRecipePickerScreen
                 || event.getScreen() instanceof SetPublicPriceScreen) {
            return;
         }
         if (PriceCalcClientEvents.isTextInputFocused(event.getScreen())) {
            return;
         }

         if (PriceCalcClientEvents.isTooltipEnabled()
                 && PriceCalcClientEvents.CALCULATE_PRICE.matches(event.getKeyCode(), event.getScanCode())) {
            if (PriceCalcClient.hasHoveredTarget()) {
               PriceCalcNetwork.requestCalculation();
               event.setCanceled(true);
            }
         }

         if (PriceCalcClientEvents.isTooltipEnabled()
                 && PriceCalcClientEvents.SET_MIN_PRICE.matches(event.getKeyCode(), event.getScanCode())) {
            if (PriceCalcClient.hasHoveredTarget()) {
               PriceCalcClient.openMinPriceEditor();
               event.setCanceled(true);
            }
         }
      }

      @SubscribeEvent
      public static void onTooltip(ItemTooltipEvent event) {
         if (event.getItemStack().isEmpty()) {
            return;
         }
         PriceCalcStorage.ensureLoaded();
         ResourceLocation resourcelocation = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
         if (resourcelocation == null) {
            return;
         }

         // Public layer: minimum unit price is visible to everyone. Prefer the server-synced
         // value; fall back to the local calculator config in single-player / offline.
         long publicUnits = com.coint.economy.pricecalc.PublicPrices.priceOf(resourcelocation.toString());
         Double base = PriceCalcStorage.getItemUnitPrice(resourcelocation);
         if (publicUnits <= 0L && base != null && Double.isFinite(base) && base > 0.0D) {
            publicUnits = Math.round(base * com.coint.economy.economy.GluonMath.UNITS_PER_GLUON);
         }
         if (publicUnits > 0L) {
            event.getToolTip().add(PriceCalcClientEvents.minPriceTooltip(publicUnits));
         }

         // Admin layer: the precise calculated value, gated by price-calculator access.
         if (!(PriceCalcClientEvents.accessAllowed && PriceCalcClientEvents.systemEnabled && PriceCalcClientEvents.tooltipEnabled)) {
            return;
         }
         PriceCalcStorage.ComputedPrice pricecalcstorage$computedprice = PriceCalcStorage.getComputedPrice(resourcelocation.toString());
         if (pricecalcstorage$computedprice != null && Double.isFinite(pricecalcstorage$computedprice.price) && pricecalcstorage$computedprice.price >= 0.0D) {
            event.getToolTip().add(PriceCalcClientEvents.formatPriceTooltip(PriceCalcStorage.getTooltipPriceFormat(), PriceCalcClientEvents.gluons(pricecalcstorage$computedprice.price)));
         } else if (publicUnits <= 0L) {
            event.getToolTip().add(Component.literal("\u00a78" + PriceCalcStorage.getTooltipUncalculatedText()));
         }
      }
   }

   @EventBusSubscriber(
      modid = "coint_ui",
      value = {Dist.CLIENT},
      bus = Bus.MOD
   )
   public static final class ModEvents {
      private ModEvents() {
      }

      @SubscribeEvent
      public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
         PriceCalcStorage.ensureLoaded();
         event.register(PriceCalcClientEvents.CALCULATE_PRICE);
         event.register(PriceCalcClientEvents.SET_MIN_PRICE);
      }
   }
}
