package com.coint.economy.pricecalc.client;

import com.coint.economy.pricecalc.PriceCalcNetwork;
import com.coint.economy.pricecalc.PriceCalcResolver;
import com.coint.economy.pricecalc.PriceCalcResultEntry;
import com.coint.economy.pricecalc.PriceCalcStorage;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class PriceCalcClient {
   private static final DecimalFormat PRICE_FORMAT = new DecimalFormat("#,##0.####", DecimalFormatSymbols.getInstance(Locale.US));
   private static EmiStack pendingRoot;
   private static EmiStack pendingRetry;

   private PriceCalcClient() {
   }

   public static void calculateHoveredOrHeld() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft != null && minecraft.player != null) {
         PriceCalcStorage.ensureLoaded();
         EmiStack emistack = findTarget(minecraft);
         if (emistack != null && !emistack.isEmpty()) {
            pendingRoot = emistack.copy().setAmount(1L);
            pendingRetry = null;
            runPendingCalculation();
         } else {
            message("\u00a7c[PriceCalc] \u041d\u0430\u0432\u0435\u0434\u0438 \u043a\u0443\u0440\u0441\u043e\u0440 \u043d\u0430 \u043f\u0440\u0435\u0434\u043c\u0435\u0442/\u0436\u0438\u0434\u043a\u043e\u0441\u0442\u044c \u0432 EMI \u0438\u043b\u0438 \u0432\u043e\u0437\u044c\u043c\u0438 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0432 \u0440\u0443\u043a\u0443.");
         }
      }
   }

   public static void runPendingCalculation() {
      EmiStack emistack = pendingRoot;
      if (emistack != null && !emistack.isEmpty()) {
         PriceCalcResolver.PriceKey pricecalcresolver$pricekey = PriceCalcResolver.PriceKey.of(emistack);
         if (pricecalcresolver$pricekey == null) {
            message("\u00a7c[PriceCalc] \u042d\u0442\u043e\u0442 \u0442\u0438\u043f \u043d\u0435 \u043f\u043e\u0434\u0434\u0435\u0440\u0436\u0438\u0432\u0430\u0435\u0442\u0441\u044f.");
            pendingRoot = null;
         } else {
            PriceCalcResolver pricecalcresolver = new PriceCalcResolver();

            PriceCalcResolver.Resolution pricecalcresolver$resolution;
            try {
               pricecalcresolver$resolution = pricecalcresolver.resolve(emistack);
            } catch (Throwable throwable) {
               message("\u00a7c[PriceCalc] \u041e\u0448\u0438\u0431\u043a\u0430 \u0440\u0430\u0441\u0447\u0451\u0442\u0430: \u00a7f" + throwable.getClass().getSimpleName());
               pendingRoot = null;
               return;
            }

            if (pricecalcresolver$resolution.status == PriceCalcResolver.Status.NEEDS_CHOICE) {
               Minecraft minecraft = Minecraft.getInstance();
               minecraft.setScreen(new PriceRecipePickerScreen(minecraft.screen, pricecalcresolver$resolution.choiceTarget, pricecalcresolver$resolution.preferenceKey, pricecalcresolver$resolution.choices));
            } else if (pricecalcresolver$resolution.status == PriceCalcResolver.Status.SUCCESS) {
               Map<String, PriceCalcResultEntry> map = new LinkedHashMap<>(pricecalcresolver.getStagedResults());
               map.put(pricecalcresolver$pricekey.storageKey(), new PriceCalcResultEntry(pricecalcresolver$resolution.price, pricecalcresolver$resolution.recipeId));
               PriceCalcStorage.putComputedPrices(map);
               PriceCalcNetwork.sendComputed(map);
               // P also publishes the calculated value as the public minimum, so every player
               // sees the green tooltip line. O still allows a manual override.
               if (pricecalcresolver$resolution.price > 0.0D
                       && Double.isFinite(pricecalcresolver$resolution.price)) {
                  PriceCalcNetwork.setPublicPriceKeepComputed(
                          pricecalcresolver$pricekey.id().toString(),
                          pricecalcresolver$pricekey.kind() == PriceCalcResolver.Kind.FLUID,
                          pricecalcresolver$resolution.price);
               }
               message("\u00a76[PriceCalc] \u00a7f" + emistack.getName().getString() + "\u00a77: \u00a7a" + formatPrice(pricecalcresolver$resolution.price) + " \u00a77\u00b7 \u00a7a\u043c\u0438\u043d. \u0446\u0435\u043d\u0430 \u043e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0430");
               pendingRoot = null;
            } else {
               switch (pricecalcresolver$resolution.status) {
                  case MISSING_BASE: {
   String detail = pricecalcresolver$resolution.detail;
   boolean isFluid = detail != null && detail.startsWith("fluid:");
   String key = isFluid ? detail.substring("fluid:".length()) : detail;
   missingBase("\u041d\u0435 \u0445\u0432\u0430\u0442\u0430\u0435\u0442 \u0431\u0430\u0437\u043e\u0432\u043e\u0439 \u0446\u0435\u043d\u044b \u0434\u043b\u044f ", isFluid ? "fluid" : "item", key, key);
   pendingRetry = emistack;
   break;
}
                  case MISSING_TAG_BASE: {
   String detail = pricecalcresolver$resolution.detail;
   String key = detail != null && detail.startsWith("#") ? detail.substring(1) : detail;
   missingBase("\u041d\u0443\u0436\u043d\u0430 \u0440\u0443\u0447\u043d\u0430\u044f \u0446\u0435\u043d\u0430 \u0442\u0435\u0433\u0430 ", "tag", key, "#" + key);
   pendingRetry = emistack;
   break;
}
                  case CYCLE:
                     message("\u00a7c[PriceCalc] \u041e\u0431\u043d\u0430\u0440\u0443\u0436\u0435\u043d \u0446\u0438\u043a\u043b: \u00a7f" + pricecalcresolver$resolution.detail);
                     break;
                  case DEPTH_LIMIT:
                     message("\u00a7c[PriceCalc] " + pricecalcresolver$resolution.detail);
                     break;
                  case INVALID_RECIPE:
                     message("\u00a7c[PriceCalc] \u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 \u0440\u0435\u0446\u0435\u043f\u0442: \u00a7f" + pricecalcresolver$resolution.detail);
                     break;
                  default:
                     message("\u00a7c[PriceCalc] \u041d\u0435\u0432\u043e\u0437\u043c\u043e\u0436\u043d\u043e \u043f\u043e\u0441\u0447\u0438\u0442\u0430\u0442\u044c: \u00a7f" + pricecalcresolver$resolution.detail);
               }

               pendingRoot = null;
            }
         }
      }
   }

   public static void chooseRecipe(String preferenceKey, String recipeKey) {
      PriceCalcStorage.setPreferredRecipe(preferenceKey, recipeKey);
      runPendingCalculation();
   }

   public static void cancelPendingChoice() {
      pendingRoot = null;
      pendingRetry = null;
   }

   /** Re-runs the calculation after the admin filled in a missing base price. */
   public static void retryLast() {
      if (pendingRetry != null) {
         pendingRoot = pendingRetry.copy().setAmount(1L);
         pendingRetry = null;
         runPendingCalculation();
      }
   }

   public static String formatPrice(double price) {
      synchronized(PRICE_FORMAT) {
         return PRICE_FORMAT.format(price).replace(',', ' ');
      }
   }

    /** Opens the minimum-price prompt for the hovered EMI/slot stack or the held item. */
    public static void openMinPriceEditor() {
       Minecraft minecraft = Minecraft.getInstance();
       if (minecraft == null || minecraft.player == null) return;
       EmiStack stack = findTarget(minecraft);
       if (stack == null || stack.isEmpty()) {
          message("\u00a7c[PriceCalc] \u041d\u0430\u0432\u0435\u0434\u0438 \u043a\u0443\u0440\u0441\u043e\u0440 \u043d\u0430 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u0438\u043b\u0438 \u0432\u043e\u0437\u044c\u043c\u0438 \u0435\u0433\u043e \u0432 \u0440\u0443\u043a\u0443.");
          return;
       }
       PriceCalcResolver.PriceKey key = PriceCalcResolver.PriceKey.of(stack);
       if (key == null) {
          message("\u00a7c[PriceCalc] \u042d\u0442\u043e\u0442 \u0442\u0438\u043f \u043d\u0435 \u043f\u043e\u0434\u0434\u0435\u0440\u0436\u0438\u0432\u0430\u0435\u0442\u0441\u044f.");
          return;
       }
       PriceCalcStorage.ensureLoaded();
       double initial = 0.0D;
       try {
          Double base = key.kind() == PriceCalcResolver.Kind.ITEM
                  ? PriceCalcStorage.getItemUnitPrice(key.id())
                  : PriceCalcStorage.getFluidUnitPrice(key.id());
          if (base != null && Double.isFinite(base) && base > 0.0D) initial = base;
       } catch (Throwable ignored) {
       }
       if (initial <= 0.0D && key.kind() == PriceCalcResolver.Kind.ITEM) {
          long units = com.coint.economy.pricecalc.PublicPrices.priceOf(key.id().toString());
          if (units > 0L) {
             initial = units / (double) com.coint.economy.economy.GluonMath.UNITS_PER_GLUON;
          }
       }
       String name = stack.getName().getString();
       minecraft.setScreen(new SetPublicPriceScreen(minecraft.screen, key.id().toString(),
               name, key.kind() == PriceCalcResolver.Kind.FLUID, initial));
    }

   static boolean hasHoveredTarget() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft != null && minecraft.screen != null) {
         EmiStack emistack = findHoveredTarget(minecraft);
         return emistack != null && !emistack.isEmpty();
      } else {
         return false;
      }
   }

   private static EmiStack findTarget(Minecraft minecraft) {
      EmiStack emistack = findHoveredTarget(minecraft);
      if (emistack != null && !emistack.isEmpty()) {
         return emistack;
      } else {
         ItemStack itemstack = minecraft.player.getItemInHand(InteractionHand.MAIN_HAND);
         if (!itemstack.isEmpty()) {
            return EmiStack.of(itemstack);
         } else {
            ItemStack itemstack1 = minecraft.player.getItemInHand(InteractionHand.OFF_HAND);
            return !itemstack1.isEmpty() ? EmiStack.of(itemstack1) : null;
         }
      }
   }

   private static EmiStack findHoveredTarget(Minecraft minecraft) {
      try {
         EmiStackInteraction emistackinteraction = EmiApi.getHoveredStack(false);
         if (emistackinteraction != null && !emistackinteraction.isEmpty()) {
            EmiIngredient emiingredient = emistackinteraction.getStack();
            if (emiingredient instanceof EmiStack) {
               EmiStack emistack = (EmiStack)emiingredient;
               if (!emistack.isEmpty()) {
                  return emistack.copy();
               }
            }

            if (emiingredient != null && emiingredient.getEmiStacks().size() == 1) {
               EmiStack emistack1 = (EmiStack)emiingredient.getEmiStacks().get(0);
               if (!emistack1.isEmpty()) {
                  return emistack1.copy();
               }
            }
         }
      } catch (Throwable throwable) {
      }

      ItemStack itemstack = findVanillaHoveredSlotStack(minecraft.screen);
      return !itemstack.isEmpty() ? EmiStack.of(itemstack) : null;
   }

   private static ItemStack findVanillaHoveredSlotStack(Screen screen) {
      if (screen instanceof AbstractContainerScreen<?> abstractcontainerscreen) {
         Slot slot = findHoveredSlotByMousePosition(abstractcontainerscreen);
         if (slot != null && slot.isActive() && slot.hasItem()) {
            ItemStack itemstack = slot.getItem();
            return itemstack.isEmpty() ? ItemStack.EMPTY : itemstack.copy();
         } else {
            return ItemStack.EMPTY;
         }
      } else {
         return ItemStack.EMPTY;
      }
   }

   private static Slot findHoveredSlotByMousePosition(AbstractContainerScreen<?> screen) {
      Minecraft minecraft = Minecraft.getInstance();
      int i = getScaledMouseX(minecraft);
      int j = getScaledMouseY(minecraft);
      int k = getScreenInt(screen, "getGuiLeft", "leftPos", "leftPos");
      int l = getScreenInt(screen, "getGuiTop", "topPos", "topPos");

      for(Slot slot : screen.getMenu().slots) {
         if (slot != null && slot.isActive() && slot.hasItem()) {
            int i1 = k + slot.x;
            int j1 = l + slot.y;
            if (i >= i1 && i < i1 + 16 && j >= j1 && j < j1 + 16) {
               return slot;
            }
         }
      }

      return null;
   }

   private static int getScaledMouseX(Minecraft minecraft) {
      return (int)(minecraft.mouseHandler.xpos() * (double)minecraft.getWindow().getGuiScaledWidth() / (double)minecraft.getWindow().getScreenWidth());
   }

   private static int getScaledMouseY(Minecraft minecraft) {
      return (int)(minecraft.mouseHandler.ypos() * (double)minecraft.getWindow().getGuiScaledHeight() / (double)minecraft.getWindow().getScreenHeight());
   }

   private static int getScreenInt(AbstractContainerScreen<?> screen, String methodName, String fieldName, String obfuscatedFieldName) {
      try {
         Method method = AbstractContainerScreen.class.getMethod(methodName);
         Object object = method.invoke(screen);
         if (object instanceof Integer integer) {
            return integer;
         }
      } catch (Throwable throwable) {
      }

      Field field = findField(AbstractContainerScreen.class, fieldName, obfuscatedFieldName);
      if (field != null) {
         try {
            field.setAccessible(true);
            return field.getInt(screen);
         } catch (Throwable throwable1) {
         }
      }

      return 0;
   }

   private static Field findField(Class<?> startClass, String... names) {
      for(Class<?> oclass = startClass; oclass != null; oclass = oclass.getSuperclass()) {
         for(String s : names) {
            try {
               return oclass.getDeclaredField(s);
            } catch (NoSuchFieldException nosuchfieldexception) {
            }
         }
      }

      return null;
   }

   private static void message(String text) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft != null && minecraft.player != null) {
         minecraft.player.displayClientMessage(Component.literal(text), false);
      }

   }

   private static void message(Component text) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft != null && minecraft.player != null) {
         minecraft.player.displayClientMessage(text, false);
      }
   }

   /** Clickable "missing base price" line: the id is inserted into chat on click. */
   private static void missingBase(String prefix, String kind, String id, String display) {
      Component link = Component.literal(display).withStyle(style -> style
            .withColor(ChatFormatting.AQUA)
            .withUnderlined(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                  "/coint price base " + kind + " " + id + " "))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                  Component.literal("\u041a\u043b\u0438\u043a \u2014 \u043f\u043e\u0434\u0441\u0442\u0430\u0432\u0438\u0442\u044c \u043a\u043e\u043c\u0430\u043d\u0434\u0443 \u0432 \u0447\u0430\u0442"))));
      message(Component.literal(prefix).withStyle(ChatFormatting.YELLOW).append(link));
   }
}
