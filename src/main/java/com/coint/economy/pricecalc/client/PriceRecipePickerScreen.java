package com.coint.economy.pricecalc.client;

import com.coint.economy.pricecalc.PriceCalcResolver;
import com.coint.economy.pricecalc.PriceCalcStorage;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PriceRecipePickerScreen extends Screen {
   private static final int PAGE_SIZE = 4;
   private static final int CARD_HEIGHT = 54;
   private static final int ICON_STEP = 20;
   private static final int MAX_MACHINE_ICONS = 2;
   private static final int MAX_INPUT_ICONS = 8;
   private static final int SEARCH_TOP = 50;
   private static final int CARDS_TOP = 86;
   private final Screen parent;
   private final EmiStack target;
   private final String preferenceKey;
   private final List<EmiRecipe> recipes;
   private final List<Button> dynamicButtons = new ArrayList();
   private List<PriceRecipePickerScreen.SearchEntry> indexedRecipes = List.of();
   private List<PriceRecipePickerScreen.SearchEntry> filteredRecipes = List.of();
   private EditBox searchBox;
   private Button blacklistButton;
   private String searchQuery = "";
   private int page;
   private boolean chosen;
   private Component hoveredIconTooltip;

   public PriceRecipePickerScreen(Screen parent, EmiStack target, String preferenceKey, List<EmiRecipe> recipes) {
      super(Component.literal("\u0412\u044b\u0431\u043e\u0440 \u0440\u0435\u0446\u0435\u043f\u0442\u0430 \u0434\u043b\u044f \u0440\u0430\u0441\u0447\u0451\u0442\u0430 \u0446\u0435\u043d\u044b"));
      this.parent = parent;
      this.target = target;
      this.preferenceKey = preferenceKey;
      this.recipes = List.copyOf(recipes);
   }

   protected void init() {
      this.dynamicButtons.clear();
      int i = Math.min(430, this.width - 32);
      int j = (this.width - i) / 2;
      int k = 78;
      this.searchBox = new EditBox(this.font, j, 50, i - k - 4, 20, Component.literal("\u041f\u043e\u0438\u0441\u043a \u0440\u0435\u0446\u0435\u043f\u0442\u043e\u0432"));
      this.searchBox.setMaxLength(160);
      this.searchBox.setHint(Component.literal("\u041f\u043e\u0438\u0441\u043a \u043f\u043e \u043c\u0430\u0448\u0438\u043d\u0435, \u0432\u0445\u043e\u0434\u0430\u043c, \u0432\u044b\u0445\u043e\u0434\u0430\u043c, \u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u0443 \u0438\u043b\u0438 ID"));
      this.searchBox.setValue(this.searchQuery);
      this.searchBox.setResponder(this::setSearchQuery);
      this.addRenderableWidget(this.searchBox);
      this.blacklistButton = Button.builder(this.blacklistButtonText(), (button) -> this.minecraft.setScreen(new PriceMachineBlacklistScreen(this))).bounds(j + i - k, 50, k, 20).build();
      this.addRenderableWidget(this.blacklistButton);
      this.indexedRecipes = this.recipes.stream().map(this::indexRecipe).toList();
      this.applySearch();
      this.rebuildButtons();
   }

   public void tick() {
      super.tick();
      if (this.searchBox != null) {
         this.searchBox.tick();
      }

   }

   private void setSearchQuery(String value) {
      String s = value == null ? "" : value;
      if (!s.equals(this.searchQuery)) {
         this.searchQuery = s;
         this.page = 0;
         this.applySearch();
         this.rebuildButtons();
      }
   }

   private void applySearch() {
      String s = normalize(this.searchQuery).trim();
      this.filteredRecipes = this.indexedRecipes.stream().filter((entry) -> !PriceCalcResolver.isRecipeBlacklisted(entry.recipe())).filter((entry) -> s.isEmpty() || this.matchesSearch(entry, s)).toList();
   }

   void resumeAfterBlacklistChange() {
      this.chosen = true;
      this.minecraft.setScreen(this.parent);
      PriceCalcClient.runPendingCalculation();
   }

   private Component blacklistButtonText() {
      return Component.literal("\u0427\u0421: " + PriceCalcStorage.getMachineBlacklist().size());
   }

   private boolean matchesSearch(PriceRecipePickerScreen.SearchEntry entry, String query) {
      String[] astring = query.split("\\s+");

      for(String s : astring) {
         if (!s.isEmpty()) {
            int i = s.indexOf(58);
            String s1 = i > 0 ? s.substring(0, i) : "";
            String s2 = i > 0 ? s.substring(i + 1) : s;
            if (!s2.isEmpty()) {
               String s4;
               switch (s1) {
                  case "machine":
                  case "m":
                  case "\u043c\u0430\u0448\u0438\u043d\u0430":
                  case "\u0441\u0442\u0430\u043d\u043e\u043a":
                  case "\u0442\u0438\u043f":
                  case "category":
                     s4 = entry.machine();
                     break;
                  case "input":
                  case "in":
                  case "\u0432\u0445\u043e\u0434":
                  case "\u0438\u043d\u0433\u0440\u0435\u0434\u0438\u0435\u043d\u0442":
                  case "ingredient":
                     s4 = entry.input();
                     break;
                  case "output":
                  case "out":
                  case "\u0432\u044b\u0445\u043e\u0434":
                  case "\u0440\u0435\u0437\u0443\u043b\u044c\u0442\u0430\u0442":
                  case "result":
                     s4 = entry.output();
                     break;
                  case "id":
                  case "recipe":
                  case "\u0440\u0435\u0446\u0435\u043f\u0442":
                     s4 = entry.id();
                     break;
                  case "count":
                  case "amount":
                  case "qty":
                  case "\u043a\u043e\u043b":
                  case "\u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e":
                     s4 = entry.amount();
                     break;
                  case "incount":
                  case "inputcount":
                  case "\u0432\u0445\u043e\u0434\u043a\u043e\u043b":
                     s4 = entry.inputAmount();
                     break;
                  case "outcount":
                  case "outputcount":
                  case "\u0432\u044b\u0445\u043e\u0434\u043a\u043e\u043b":
                     s4 = entry.outputAmount();
                     break;
                  default:
                     s4 = entry.all();
               }

               String s3 = s4;
               if (!s3.contains(s2)) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private PriceRecipePickerScreen.SearchEntry indexRecipe(EmiRecipe recipe) {
      String s = normalize(PriceCalcResolver.recipeKey(recipe));
      StringBuilder stringbuilder = new StringBuilder();
      StringBuilder stringbuilder1 = new StringBuilder();
      StringBuilder stringbuilder2 = new StringBuilder();
      StringBuilder stringbuilder3 = new StringBuilder();
      StringBuilder stringbuilder4 = new StringBuilder();

      try {
         append(stringbuilder, recipe.getCategory().getName().getString());
      } catch (Throwable throwable3) {
      }

      try {
         List<EmiIngredient> list = EmiApi.getRecipeManager().getWorkstations(recipe.getCategory());
         appendIngredients(stringbuilder, (StringBuilder)null, list);
      } catch (Throwable throwable2) {
      }

      try {
         appendIngredients(stringbuilder1, stringbuilder3, recipe.getInputs());
      } catch (Throwable throwable1) {
      }

      try {
         appendStacks(stringbuilder2, stringbuilder4, recipe.getOutputs());
      } catch (Throwable throwable) {
      }

      String s2 = normalize(String.valueOf((Object)stringbuilder3) + " " + String.valueOf((Object)stringbuilder4));
      String s1 = normalize(s + " " + String.valueOf((Object)stringbuilder) + " " + String.valueOf((Object)stringbuilder1) + " " + String.valueOf((Object)stringbuilder2) + " " + s2);
      return new PriceRecipePickerScreen.SearchEntry(recipe, s1, normalize(stringbuilder.toString()), normalize(stringbuilder1.toString()), normalize(stringbuilder2.toString()), s, s2, normalize(stringbuilder3.toString()), normalize(stringbuilder4.toString()));
   }

   private static void appendIngredients(StringBuilder text, StringBuilder amounts, List<EmiIngredient> ingredients) {
      if (ingredients != null) {
         for(EmiIngredient emiingredient : ingredients) {
            if (emiingredient != null && !emiingredient.isEmpty()) {
               try {
                  appendStacks(text, amounts, emiingredient.getEmiStacks());
               } catch (Throwable throwable) {
               }
            }
         }

      }
   }

   private static void appendStacks(StringBuilder text, StringBuilder amounts, List<EmiStack> stacks) {
      if (stacks != null) {
         for(EmiStack emistack : stacks) {
            if (emistack != null && !emistack.isEmpty()) {
               try {
                  append(text, emistack.getName().getString());
               } catch (Throwable throwable2) {
               }

               try {
                  append(text, emistack.getId().toString());
               } catch (Throwable throwable1) {
               }

               try {
                  String s = Long.toString(emistack.getAmount());
                  append(text, s);
                  if (amounts != null) {
                     append(amounts, s);
                  }
               } catch (Throwable throwable) {
               }
            }
         }

      }
   }

   private static void append(StringBuilder builder, String value) {
      if (value != null && !value.isBlank()) {
         if (!builder.isEmpty()) {
            builder.append(' ');
         }

         builder.append(value);
      }
   }

   private static String normalize(String value) {
      return value == null ? "" : value.toLowerCase(Locale.ROOT);
   }

   private void rebuildButtons() {
      for(Button button : this.dynamicButtons) {
         this.removeWidget(button);
      }

      this.dynamicButtons.clear();
      int l1 = this.pageCount();
      this.page = Math.max(0, Math.min(l1 - 1, this.page));
      int i2 = this.page * 4;
      int i = Math.min(this.filteredRecipes.size(), i2 + 4);
      int j = Math.min(430, this.width - 32);
      int k = (this.width - j) / 2;

      for(int l = i2; l < i; ++l) {
         PriceRecipePickerScreen.SearchEntry pricerecipepickerscreen$searchentry = this.filteredRecipes.get(l);
         EmiRecipe emirecipe = pricerecipepickerscreen$searchentry.recipe();
         int i1 = 86 + (l - i2) * 54;
         String s = emirecipe.getCategory().getName().getString();
         String s1 = PriceCalcResolver.recipeKey(emirecipe);
         int j1 = Math.max(16, Math.min(54, (j - 110) / 6));
         if (s1.length() > j1) {
            s1 = s1.substring(0, Math.max(1, j1 - 3)) + "...";
         }

         int k1 = 34;
         Button button1 = Button.builder(Component.literal(s + "  \u00a78" + s1), (ignored) -> this.select(emirecipe)).bounds(k, i1, j - k1 - 4, 20).build();
         this.dynamicButtons.add(button1);
         this.addRenderableWidget(button1);
         Button button2 = Button.builder(Component.literal("\u00a7c\u0427\u0421"), (ignored) -> this.blacklist(emirecipe)).bounds(k + j - k1, i1, k1, 20).build();
         this.dynamicButtons.add(button2);
         this.addRenderableWidget(button2);
      }

      if (this.page > 0) {
         Button button3 = Button.builder(Component.literal("<"), (buttonx) -> this.changePage(-1)).bounds(this.width / 2 - 70, this.height - 32, 40, 20).build();
         this.dynamicButtons.add(button3);
         this.addRenderableWidget(button3);
      }

      if ((this.page + 1) * 4 < this.filteredRecipes.size()) {
         Button button4 = Button.builder(Component.literal(">"), (buttonx) -> this.changePage(1)).bounds(this.width / 2 + 30, this.height - 32, 40, 20).build();
         this.dynamicButtons.add(button4);
         this.addRenderableWidget(button4);
      }

   }

   private int pageCount() {
      return Math.max(1, (this.filteredRecipes.size() + 4 - 1) / 4);
   }

   private boolean changePage(int direction) {
      int i = Math.max(0, Math.min(this.pageCount() - 1, this.page + direction));
      if (i == this.page) {
         return false;
      } else {
         this.page = i;
         this.rebuildButtons();
         return true;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      if (delta > 0.0D && this.changePage(-1)) {
         return true;
      } else {
         return delta < 0.0D && this.changePage(1) ? true : super.mouseScrolled(mouseX, mouseY, delta);
      }
   }

   private void select(EmiRecipe recipe) {
      this.chosen = true;
      this.minecraft.setScreen(this.parent);
      PriceCalcClient.chooseRecipe(this.preferenceKey, PriceCalcResolver.recipeKey(recipe));
   }

   private void blacklist(EmiRecipe recipe) {
      String s = PriceCalcResolver.machineCategoryKey(recipe);
      if (!s.isEmpty()) {
         try {
            PriceCalcStorage.setMachineCategoryBlacklistedSafely(s, true);
         } catch (Throwable throwable) {
            if (this.minecraft.player != null) {
               String s1 = throwable.getMessage();
               this.minecraft.player.displayClientMessage(Component.literal("\u00a7c[PriceCalc] \u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0434\u043e\u0431\u0430\u0432\u0438\u0442\u044c \u043c\u0430\u0448\u0438\u043d\u0443 \u0432 \u0447\u0451\u0440\u043d\u044b\u0439 \u0441\u043f\u0438\u0441\u043e\u043a: \u00a77" + (s1 != null && !s1.isBlank() ? s1 : throwable.getClass().getSimpleName())), false);
            }

            return;
         }

         this.chosen = true;
         this.minecraft.setScreen(this.parent);
         PriceCalcClient.runPendingCalculation();
      }
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.hoveredIconTooltip = null;
      this.renderBackground(graphics);
      graphics.drawCenteredString(this.font, this.title, this.width / 2, 8, 16777215);
      graphics.drawCenteredString(this.font, Component.literal("\u0412\u044b\u0431\u0435\u0440\u0438\u0442\u0435 \u0441\u043f\u043e\u0441\u043e\u0431 \u043f\u043e\u043b\u0443\u0447\u0435\u043d\u0438\u044f: " + this.target.getName().getString()), this.width / 2, 21, 14737632);
      graphics.drawCenteredString(this.font, Component.literal("\u0412\u044b\u0431\u043e\u0440 \u0441\u043e\u0445\u0440\u0430\u043d\u0438\u0442\u0441\u044f \u0432 preferred_recipes.json"), this.width / 2, 34, 9474192);
      int i = Math.min(430, this.width - 32);
      int j = (this.width - i) / 2;
      String s = "\u041d\u0430\u0439\u0434\u0435\u043d\u043e: " + this.filteredRecipes.size() + " / " + this.recipes.size();
      graphics.drawString(this.font, s, j, 73, 10526880, false);
      int k = this.page * 4;
      int l = Math.min(this.filteredRecipes.size(), k + 4);

      for(int i1 = k; i1 < l; ++i1) {
         EmiRecipe emirecipe = this.filteredRecipes.get(i1).recipe();
         int j1 = 86 + (i1 - k) * 54;
         this.renderRecipePreview(graphics, emirecipe, j + 5, j1 + 24, i - 10, mouseX, mouseY);
      }

      if (this.filteredRecipes.isEmpty()) {
         graphics.drawCenteredString(this.font, Component.literal("\u041d\u0438\u0447\u0435\u0433\u043e \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u043e"), this.width / 2, 106, 11579568);
      }

      graphics.drawCenteredString(this.font, Component.literal(this.page + 1 + " / " + this.pageCount()), this.width / 2, this.height - 27, 10526880);
      super.render(graphics, mouseX, mouseY, partialTick);
      if (this.hoveredIconTooltip != null) {
         graphics.renderTooltip(this.font, this.hoveredIconTooltip, mouseX, mouseY);
      }

   }

   private void renderRecipePreview(GuiGraphics graphics, EmiRecipe recipe, int x, int y, int availableWidth, int mouseX, int mouseY) {
      int i = x;

      List<EmiIngredient> list;
      try {
         list = EmiApi.getRecipeManager().getWorkstations(recipe.getCategory());
      } catch (Throwable throwable) {
         list = List.of();
      }

      boolean flag = false;
      if (list != null && !list.isEmpty()) {
         int j = 0;

         for(EmiIngredient emiingredient : list) {
            if (j >= 2) {
               graphics.drawString(this.font, "\u2026", i, y + 4, 11579568, false);
               i += 10;
               break;
            }

            renderIngredientSafe(emiingredient, graphics, i, y);
            this.captureIngredientHover(emiingredient, i, y, mouseX, mouseY);
            i += 20;
            ++j;
            flag = true;
         }
      }

      if (flag && !recipe.getInputs().isEmpty()) {
         i += 6;
      }

      int l = 44;
      int i1 = Math.max(1, (availableWidth - (i - x) - l) / 20);
      int j1 = Math.min(8, i1);
      int k = 0;

      for(EmiIngredient emiingredient1 : recipe.getInputs()) {
         if (k >= j1) {
            graphics.drawString(this.font, "\u2026", i, y + 4, 11579568, false);
            i += 10;
            break;
         }

         renderIngredientSafe(emiingredient1, graphics, i, y);
         this.captureIngredientHover(emiingredient1, i, y, mouseX, mouseY);
         i += 20;
         ++k;
      }

      graphics.drawString(this.font, "\u2192", i + 2, y + 4, 16777215, false);
      i += 20;
      this.renderTargetOutput(graphics, recipe, i, y, mouseX, mouseY);
   }

   private void captureIngredientHover(EmiIngredient ingredient, int x, int y, int mouseX, int mouseY) {
      if (this.hoveredIconTooltip == null && isInsideIcon(mouseX, mouseY, x, y)) {
         try {
            if (ingredient == null || ingredient.isEmpty()) {
               return;
            }

            List<EmiStack> list = ingredient.getEmiStacks();
            if (list == null || list.isEmpty()) {
               return;
            }

            EmiStack emistack = (EmiStack)list.get(0);
            if (emistack != null && !emistack.isEmpty()) {
               this.hoveredIconTooltip = emistack.getName();
            }
         } catch (Throwable throwable) {
         }

      }
   }

   private static boolean isInsideIcon(int mouseX, int mouseY, int x, int y) {
      return mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16;
   }

   private static void renderIngredientSafe(EmiIngredient ingredient, GuiGraphics graphics, int x, int y) {
      try {
         if (ingredient != null && !ingredient.isEmpty()) {
            ingredient.render(graphics, x, y, 0.0F, 3);
         }
      } catch (Throwable throwable) {
      }

   }

   private void renderTargetOutput(GuiGraphics graphics, EmiRecipe recipe, int x, int y, int mouseX, int mouseY) {
      PriceCalcResolver.PriceKey pricecalcresolver$pricekey = PriceCalcResolver.PriceKey.of(this.target);
      if (pricecalcresolver$pricekey != null) {
         try {
            for(EmiStack emistack : recipe.getOutputs()) {
               PriceCalcResolver.PriceKey pricecalcresolver$pricekey1 = PriceCalcResolver.PriceKey.of(emistack);
               if (pricecalcresolver$pricekey.equals(pricecalcresolver$pricekey1)) {
                  emistack.render(graphics, x, y, 0.0F, 3);
                  if (this.hoveredIconTooltip == null && isInsideIcon(mouseX, mouseY, x, y)) {
                     this.hoveredIconTooltip = emistack.getName();
                  }

                  return;
               }
            }
         } catch (Throwable throwable) {
         }

      }
   }

   public void onClose() {
      if (!this.chosen) {
         PriceCalcClient.cancelPendingChoice();
      }

      this.minecraft.setScreen(this.parent);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private static record SearchEntry(EmiRecipe recipe, String all, String machine, String input, String output, String id, String amount, String inputAmount, String outputAmount) {
   }
}
