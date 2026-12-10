package com.coint.economy.pricecalc.client;

import com.coint.economy.pricecalc.PriceCalcStorage;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PriceMachineBlacklistScreen extends Screen {
   private static final int PAGE_SIZE = 8;
   private static final int ROW_HEIGHT = 24;
   private static final int SEARCH_TOP = 40;
   private static final int LIST_TOP = 72;
   private final Screen parent;
   private final List<Button> dynamicButtons = new ArrayList();
   private List<PriceMachineBlacklistScreen.CategoryEntry> categories = List.of();
   private List<PriceMachineBlacklistScreen.CategoryEntry> filtered = List.of();
   private EditBox searchBox;
   private String searchQuery = "";
   private String statusText = "";
   private int page;

   public PriceMachineBlacklistScreen(Screen parent) {
      super(Component.literal("\u0427\u0451\u0440\u043d\u044b\u0439 \u0441\u043f\u0438\u0441\u043e\u043a \u043c\u0430\u0448\u0438\u043d PriceCalc"));
      this.parent = parent;
   }

   protected void init() {
      this.dynamicButtons.clear();
      int i = Math.min(560, this.width - 40);
      int j = (this.width - i) / 2;
      this.searchBox = new EditBox(this.font, j, 40, i, 20, Component.literal("\u041f\u043e\u0438\u0441\u043a \u043c\u0430\u0448\u0438\u043d"));
      this.searchBox.setMaxLength(160);
      this.searchBox.setHint(Component.literal("\u041f\u043e\u0438\u0441\u043a \u043f\u043e \u043d\u0430\u0437\u0432\u0430\u043d\u0438\u044e \u0438\u043b\u0438 ID \u043a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u0438 EMI"));
      this.searchBox.setValue(this.searchQuery);
      this.searchBox.setResponder(this::setSearchQuery);
      this.addRenderableWidget(this.searchBox);
      this.addRenderableWidget(Button.builder(Component.literal("\u041d\u0430\u0437\u0430\u0434"), (button) -> this.closeToParent()).bounds(this.width / 2 - 50, this.height - 30, 100, 20).build());
      this.reloadCategories();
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

   private void reloadCategories() {
      Map<String, PriceMachineBlacklistScreen.CategoryEntry> map = new LinkedHashMap<>();

      try {
         for(EmiRecipeCategory emirecipecategory : EmiApi.getRecipeManager().getCategories()) {
            if (emirecipecategory != null && emirecipecategory.getId() != null) {
               String s = emirecipecategory.getId().toString();

               String s1;
               try {
                  s1 = emirecipecategory.getName().getString();
               } catch (Throwable throwable) {
                  s1 = s;
               }

               map.putIfAbsent(s, new PriceMachineBlacklistScreen.CategoryEntry(s, s1));
            }
         }
      } catch (Throwable throwable1) {
      }

      for(String s2 : PriceCalcStorage.getMachineBlacklist()) {
         map.putIfAbsent(s2, new PriceMachineBlacklistScreen.CategoryEntry(s2, s2));
      }

      ArrayList<PriceMachineBlacklistScreen.CategoryEntry> arraylist = new ArrayList<>(map.values());
      arraylist.sort(Comparator.<PriceMachineBlacklistScreen.CategoryEntry, String>comparing((entry) -> normalize(entry.name())).thenComparing(PriceMachineBlacklistScreen.CategoryEntry::id));
      this.categories = List.copyOf(arraylist);
   }

   private void applySearch() {
      String s = normalize(this.searchQuery).trim();
      if (s.isEmpty()) {
         this.filtered = this.categories;
      } else {
         this.filtered = this.categories.stream().filter((entry) -> normalize(entry.name() + " " + entry.id()).contains(s)).toList();
      }
   }

   private void rebuildButtons() {
      for(Button button : this.dynamicButtons) {
         this.removeWidget(button);
      }

      this.dynamicButtons.clear();
      int i1 = this.pageCount();
      this.page = Math.max(0, Math.min(i1 - 1, this.page));
      int j1 = this.page * 8;
      int i = Math.min(this.filtered.size(), j1 + 8);
      int j = Math.min(560, this.width - 40);
      int k = (this.width - j) / 2;

      for(int l = j1; l < i; ++l) {
         PriceMachineBlacklistScreen.CategoryEntry pricemachineblacklistscreen$categoryentry = this.filtered.get(l);
         boolean flag = PriceCalcStorage.isMachineCategoryBlacklisted(pricemachineblacklistscreen$categoryentry.id());
         String s = flag ? "\u00a7c[\u0418\u0421\u041a\u041b] \u00a7f" : "\u00a7a[\u0420\u0410\u0417\u0420] \u00a7f";
         String s1 = s + pricemachineblacklistscreen$categoryentry.name() + " \u00a78" + pricemachineblacklistscreen$categoryentry.id();
         Button button1 = Button.builder(Component.literal(s1), (ignored) -> this.toggle(pricemachineblacklistscreen$categoryentry)).bounds(k, 72 + (l - j1) * 24, j, 20).build();
         this.dynamicButtons.add(button1);
         this.addRenderableWidget(button1);
      }

      if (this.page > 0) {
         Button button2 = Button.builder(Component.literal("<"), (buttonx) -> this.changePage(-1)).bounds(this.width / 2 - 70, this.height - 54, 40, 20).build();
         this.dynamicButtons.add(button2);
         this.addRenderableWidget(button2);
      }

      if ((this.page + 1) * 8 < this.filtered.size()) {
         Button button3 = Button.builder(Component.literal(">"), (buttonx) -> this.changePage(1)).bounds(this.width / 2 + 30, this.height - 54, 40, 20).build();
         this.dynamicButtons.add(button3);
         this.addRenderableWidget(button3);
      }

   }

   private void toggle(PriceMachineBlacklistScreen.CategoryEntry entry) {
      boolean flag = PriceCalcStorage.isMachineCategoryBlacklisted(entry.id());

      try {
         Path path = PriceCalcStorage.setMachineCategoryBlacklistedSafely(entry.id(), !flag);
         this.statusText = flag ? "\u0420\u0430\u0437\u0440\u0435\u0448\u0435\u043d\u043e: " + entry.name() : "\u0418\u0441\u043a\u043b\u044e\u0447\u0435\u043d\u043e: " + entry.name();
         if (path != null) {
            this.statusText = this.statusText + " \u00b7 \u043a\u0435\u0448 \u0446\u0435\u043d \u043e\u0447\u0438\u0449\u0435\u043d";
         }

         this.reloadCategories();
         this.applySearch();
         this.rebuildButtons();
      } catch (Throwable throwable1) {
         String s = throwable1.getMessage();
         this.statusText = "\u041e\u0448\u0438\u0431\u043a\u0430: " + (s != null && !s.isBlank() ? s : throwable1.getClass().getSimpleName());
      }

   }

   private int pageCount() {
      return Math.max(1, (this.filtered.size() + 8 - 1) / 8);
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

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.renderBackground(graphics);
      graphics.drawCenteredString(this.font, this.title, this.width / 2, 10, 16777215);
      graphics.drawCenteredString(this.font, Component.literal("\u041d\u0430\u0436\u043c\u0438 \u043d\u0430 \u0442\u0438\u043f \u043c\u0430\u0448\u0438\u043d\u044b, \u0447\u0442\u043e\u0431\u044b \u0440\u0430\u0437\u0440\u0435\u0448\u0438\u0442\u044c \u0438\u043b\u0438 \u0438\u0441\u043a\u043b\u044e\u0447\u0438\u0442\u044c \u0435\u0433\u043e \u0438\u0437 \u0432\u0441\u0435\u0445 \u0440\u0430\u0441\u0447\u0451\u0442\u043e\u0432"), this.width / 2, 24, 12632256);
      int i = Math.min(560, this.width - 40);
      int j = (this.width - i) / 2;
      graphics.drawString(this.font, "\u041d\u0430\u0439\u0434\u0435\u043d\u043e: " + this.filtered.size() + " \u00b7 \u0412 \u0447\u0451\u0440\u043d\u043e\u043c \u0441\u043f\u0438\u0441\u043a\u0435: " + PriceCalcStorage.getMachineBlacklist().size(), j, 63, 10526880, false);
      if (this.filtered.isEmpty()) {
         graphics.drawCenteredString(this.font, Component.literal("\u041d\u0438\u0447\u0435\u0433\u043e \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u043e"), this.width / 2, 92, 11579568);
      }

      if (!this.statusText.isBlank()) {
         graphics.drawCenteredString(this.font, Component.literal(this.statusText), this.width / 2, this.height - 76, 14737632);
      }

      graphics.drawCenteredString(this.font, Component.literal(this.page + 1 + " / " + this.pageCount()), this.width / 2, this.height - 49, 10526880);
      super.render(graphics, mouseX, mouseY, partialTick);
   }

   public void onClose() {
      this.closeToParent();
   }

   public boolean isPauseScreen() {
      return false;
   }

   private void closeToParent() {
      Screen screen = this.parent;
      if (screen instanceof PriceRecipePickerScreen pricerecipepickerscreen) {
         pricerecipepickerscreen.resumeAfterBlacklistChange();
      } else {
         this.minecraft.setScreen(this.parent);
      }
   }

   private static String normalize(String value) {
      return value == null ? "" : value.toLowerCase(Locale.ROOT);
   }

   private static record CategoryEntry(String id, String name) {
   }
}
