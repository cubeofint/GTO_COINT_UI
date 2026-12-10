package com.coint.economy.pricecalc;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.ListEmiIngredient;
import dev.emi.emi.api.stack.TagEmiIngredient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

public final class PriceCalcResolver {
   private final EmiRecipeManager manager;
   private final Map<String, PriceCalcResolver.Resolution> memo = new HashMap<>();
   private final Map<String, PriceCalcResultEntry> stagedResults = new LinkedHashMap<>();
   private final Set<String> path = new HashSet<>();

   public PriceCalcResolver() {
      this.manager = EmiApi.getRecipeManager();
   }

   public PriceCalcResolver.Resolution resolve(EmiStack target) {
      if (target != null && !target.isEmpty()) {
         PriceCalcResolver.PriceKey pricecalcresolver$pricekey = PriceCalcResolver.PriceKey.of(target);
         return pricecalcresolver$pricekey == null ? PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.UNSUPPORTED, "\u041f\u043e\u0434\u0434\u0435\u0440\u0436\u0438\u0432\u0430\u044e\u0442\u0441\u044f \u0442\u043e\u043b\u044c\u043a\u043e \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u044b \u0438 \u0436\u0438\u0434\u043a\u043e\u0441\u0442\u0438") : this.resolveStackUnit(target.copy().setAmount(1L), 0);
      } else {
         return PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.UNSUPPORTED, "\u041f\u0443\u0441\u0442\u0430\u044f \u0446\u0435\u043b\u044c");
      }
   }

   public Map<String, PriceCalcResultEntry> getStagedResults() {
      return new LinkedHashMap<>(this.stagedResults);
   }

   private PriceCalcResolver.Resolution resolveStackUnit(EmiStack stack, int depth) {
      PriceCalcResolver.PriceKey pricecalcresolver$pricekey = PriceCalcResolver.PriceKey.of(stack);
      if (pricecalcresolver$pricekey == null) {
         return PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.UNSUPPORTED, "\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 \u0442\u0438\u043f: " + String.valueOf((Object)stack.getId()));
      } else if (depth > PriceCalcStorage.getMaxDepth()) {
         return PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.DEPTH_LIMIT, "\u041f\u0440\u0435\u0432\u044b\u0448\u0435\u043d\u0430 \u0433\u043b\u0443\u0431\u0438\u043d\u0430 \u0434\u0435\u0440\u0435\u0432\u0430 \u0432\u043e\u0437\u043b\u0435 " + pricecalcresolver$pricekey.storageKey());
      } else {
         Double d0 = pricecalcresolver$pricekey.kind == PriceCalcResolver.Kind.ITEM ? PriceCalcStorage.getItemUnitPrice(pricecalcresolver$pricekey.id) : PriceCalcStorage.getFluidUnitPrice(pricecalcresolver$pricekey.id);
         if (d0 != null) {
            return PriceCalcResolver.Resolution.success(d0, "base");
         } else {
            PriceCalcStorage.ComputedPrice pricecalcstorage$computedprice = PriceCalcStorage.getComputedPrice(pricecalcresolver$pricekey.storageKey());
            if (pricecalcstorage$computedprice != null && Double.isFinite(pricecalcstorage$computedprice.price) && pricecalcstorage$computedprice.price >= 0.0D) {
               return PriceCalcResolver.Resolution.success(pricecalcstorage$computedprice.price, pricecalcstorage$computedprice.recipeId);
            } else {
               PriceCalcResolver.Resolution pricecalcresolver$resolution = this.memo.get(pricecalcresolver$pricekey.storageKey());
               if (pricecalcresolver$resolution != null) {
                  return pricecalcresolver$resolution;
               } else if (!this.path.add(pricecalcresolver$pricekey.storageKey())) {
                  return PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.CYCLE, "\u0426\u0438\u043a\u043b \u0440\u0435\u0446\u0435\u043f\u0442\u043e\u0432 \u0432\u043e\u0437\u043b\u0435 " + pricecalcresolver$pricekey.storageKey());
               } else {
                  PriceCalcResolver.Resolution selected;
                  try {
                     List<EmiRecipe> list = this.collectCandidates(stack);
                     if (!list.isEmpty()) {
                        EmiRecipe emirecipe;
                        if (list.size() == 1) {
                           emirecipe = (EmiRecipe)list.get(0);
                        } else {
                           String s = PriceCalcStorage.getPreferredRecipe(pricecalcresolver$pricekey.preferenceKey());
                           emirecipe = s == null ? null : findByRecipeKey(list, s);
                           if (emirecipe == null) {
                              if (s != null) {
                                 PriceCalcStorage.removePreferredRecipe(pricecalcresolver$pricekey.preferenceKey());
                              }

                              return PriceCalcResolver.Resolution.needsChoice(stack.copy().setAmount(1L), pricecalcresolver$pricekey.preferenceKey(), list);
                           }
                        }

                        PriceCalcResolver.Resolution pricecalcresolver$resolution2 = this.resolveRecipeForTarget(emirecipe, stack, depth + 1);
                        if (pricecalcresolver$resolution2.status == PriceCalcResolver.Status.SUCCESS) {
                           this.memo.put(pricecalcresolver$pricekey.storageKey(), pricecalcresolver$resolution2);
                           this.stagedResults.put(pricecalcresolver$pricekey.storageKey(), new PriceCalcResultEntry(pricecalcresolver$resolution2.price, pricecalcresolver$resolution2.recipeId));
                        }

                        return pricecalcresolver$resolution2;
                     }

                     selected = PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.MISSING_BASE, pricecalcresolver$pricekey.storageKey());
                  } finally {
                     this.path.remove(pricecalcresolver$pricekey.storageKey());
                  }

                  return selected;
               }
            }
         }
      }
   }

   private PriceCalcResolver.Resolution resolveRecipeForTarget(EmiRecipe recipe, EmiStack target, int depth) {
      double d0 = 0.0D;

      for(EmiIngredient emiingredient : recipe.getInputs()) {
         PriceCalcResolver.Resolution pricecalcresolver$resolution = this.resolveIngredient(emiingredient, depth);
         if (pricecalcresolver$resolution.status != PriceCalcResolver.Status.SUCCESS) {
            return pricecalcresolver$resolution;
         }

         d0 += pricecalcresolver$resolution.price;
      }

      double d2 = expectedTargetOutput(recipe, target);
      if (d2 > 0.0D && Double.isFinite(d2)) {
         double d3 = PriceCalcEnergyResolver.energyCost(recipe, PriceCalcStorage.getPricePerEu());
         double d1 = (d0 + d3) / d2;
         return Double.isFinite(d1) && !(d1 < 0.0D) ? PriceCalcResolver.Resolution.success(d1, recipeKey(recipe)) : PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.INVALID_RECIPE, recipeKey(recipe));
      } else {
         return PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.INVALID_RECIPE, recipeKey(recipe));
      }
   }

   private PriceCalcResolver.Resolution resolveIngredient(EmiIngredient ingredient, int depth) {
      if (ingredient != null && !ingredient.isEmpty()) {
         double d0 = (double)Math.max(0L, ingredient.getAmount());
         double d1 = normalizedChance(ingredient.getChance());
         double d2 = d0 * d1;
         if (ingredient instanceof TagEmiIngredient) {
            TagEmiIngredient tagemiingredient = (TagEmiIngredient)ingredient;
            ResourceLocation resourcelocation = tagemiingredient.key.location();
            Double d3 = PriceCalcStorage.getTagUnitPrice(resourcelocation);
            return d3 != null ? PriceCalcResolver.Resolution.success(d3 * d2, "tag:" + String.valueOf((Object)resourcelocation)) : PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.MISSING_TAG_BASE, "#" + String.valueOf((Object)resourcelocation));
         } else if (ingredient instanceof ListEmiIngredient) {
            ListEmiIngredient listemiingredient = (ListEmiIngredient)ingredient;
            return this.resolveAlternatives(listemiingredient.getIngredients(), d2, depth);
         } else {
            List<EmiStack> list = ingredient.getEmiStacks();
            if (list != null && !list.isEmpty()) {
               if (list.size() > 1) {
                  return this.resolveStackAlternatives(list, d2, depth);
               } else {
                  EmiStack emistack = (EmiStack)list.get(0);
                  PriceCalcResolver.Resolution pricecalcresolver$resolution = this.resolveStackUnit(emistack.copy().setAmount(1L), depth + 1);
                  return pricecalcresolver$resolution.status != PriceCalcResolver.Status.SUCCESS ? pricecalcresolver$resolution : PriceCalcResolver.Resolution.success(pricecalcresolver$resolution.price * d2, pricecalcresolver$resolution.recipeId);
               }
            } else {
               return PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.UNSUPPORTED, "\u041f\u0443\u0441\u0442\u043e\u0439 \u0438\u043d\u0433\u0440\u0435\u0434\u0438\u0435\u043d\u0442");
            }
         }
      } else {
         return PriceCalcResolver.Resolution.success(0.0D, "empty");
      }
   }

   private PriceCalcResolver.Resolution resolveAlternatives(List<? extends EmiIngredient> alternatives, double multiplier, int depth) {
      PriceCalcResolver.BranchState pricecalcresolver$branchstate = this.snapshotState();
      PriceCalcResolver.Resolution pricecalcresolver$resolution = null;
      PriceCalcResolver.BranchState pricecalcresolver$branchstate1 = null;
      PriceCalcResolver.Resolution pricecalcresolver$resolution1 = null;

      for(EmiIngredient emiingredient : alternatives) {
         this.restoreState(pricecalcresolver$branchstate);
         PriceCalcResolver.Resolution pricecalcresolver$resolution2 = this.resolveIngredientAsUnitAlternative(emiingredient, depth + 1);
         if (pricecalcresolver$resolution2.status == PriceCalcResolver.Status.SUCCESS) {
            if (pricecalcresolver$resolution == null || pricecalcresolver$resolution2.price < pricecalcresolver$resolution.price) {
               pricecalcresolver$resolution = pricecalcresolver$resolution2;
               pricecalcresolver$branchstate1 = this.snapshotState();
            }
         } else if (pricecalcresolver$resolution1 == null) {
            pricecalcresolver$resolution1 = pricecalcresolver$resolution2;
         }
      }

      if (pricecalcresolver$resolution != null) {
         this.restoreState(pricecalcresolver$branchstate1);
         return PriceCalcResolver.Resolution.success(pricecalcresolver$resolution.price * multiplier, pricecalcresolver$resolution.recipeId);
      } else {
         this.restoreState(pricecalcresolver$branchstate);
         return pricecalcresolver$resolution1 != null ? pricecalcresolver$resolution1 : PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.UNSUPPORTED, "\u041d\u0435\u0442 \u0432\u0430\u0440\u0438\u0430\u043d\u0442\u043e\u0432 \u0438\u043d\u0433\u0440\u0435\u0434\u0438\u0435\u043d\u0442\u0430");
      }
   }

   private PriceCalcResolver.Resolution resolveIngredientAsUnitAlternative(EmiIngredient ingredient, int depth) {
      if (ingredient instanceof TagEmiIngredient tagemiingredient) {
         Double d0 = PriceCalcStorage.getTagUnitPrice(tagemiingredient.key.location());
         return d0 != null ? PriceCalcResolver.Resolution.success(d0, "tag:" + String.valueOf((Object)tagemiingredient.key.location())) : PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.MISSING_TAG_BASE, "#" + String.valueOf((Object)tagemiingredient.key.location()));
      } else {
         List<EmiStack> list = ingredient.getEmiStacks();
         if (list != null && !list.isEmpty()) {
            PriceCalcResolver.BranchState pricecalcresolver$branchstate = this.snapshotState();
            PriceCalcResolver.Resolution pricecalcresolver$resolution = null;
            PriceCalcResolver.BranchState pricecalcresolver$branchstate1 = null;
            PriceCalcResolver.Resolution pricecalcresolver$resolution1 = null;

            for(EmiStack emistack : list) {
               this.restoreState(pricecalcresolver$branchstate);
               PriceCalcResolver.Resolution pricecalcresolver$resolution2 = this.resolveStackUnit(emistack.copy().setAmount(1L), depth + 1);
               if (pricecalcresolver$resolution2.status == PriceCalcResolver.Status.SUCCESS) {
                  if (pricecalcresolver$resolution == null || pricecalcresolver$resolution2.price < pricecalcresolver$resolution.price) {
                     pricecalcresolver$resolution = pricecalcresolver$resolution2;
                     pricecalcresolver$branchstate1 = this.snapshotState();
                  }
               } else if (pricecalcresolver$resolution1 == null) {
                  pricecalcresolver$resolution1 = pricecalcresolver$resolution2;
               }
            }

            if (pricecalcresolver$resolution != null) {
               this.restoreState(pricecalcresolver$branchstate1);
               return pricecalcresolver$resolution;
            } else {
               this.restoreState(pricecalcresolver$branchstate);
               return pricecalcresolver$resolution1 != null ? pricecalcresolver$resolution1 : PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.UNSUPPORTED, "\u041d\u0435\u0442 \u0432\u0430\u0440\u0438\u0430\u043d\u0442\u043e\u0432 \u0438\u043d\u0433\u0440\u0435\u0434\u0438\u0435\u043d\u0442\u0430");
            }
         } else {
            return PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.UNSUPPORTED, "\u041f\u0443\u0441\u0442\u043e\u0439 \u0432\u0430\u0440\u0438\u0430\u043d\u0442 \u0438\u043d\u0433\u0440\u0435\u0434\u0438\u0435\u043d\u0442\u0430");
         }
      }
   }

   private PriceCalcResolver.Resolution resolveStackAlternatives(List<EmiStack> stacks, double multiplier, int depth) {
      PriceCalcResolver.BranchState pricecalcresolver$branchstate = this.snapshotState();
      PriceCalcResolver.Resolution pricecalcresolver$resolution = null;
      PriceCalcResolver.BranchState pricecalcresolver$branchstate1 = null;
      PriceCalcResolver.Resolution pricecalcresolver$resolution1 = null;

      for(EmiStack emistack : stacks) {
         this.restoreState(pricecalcresolver$branchstate);
         PriceCalcResolver.Resolution pricecalcresolver$resolution2 = this.resolveStackUnit(emistack.copy().setAmount(1L), depth + 1);
         if (pricecalcresolver$resolution2.status == PriceCalcResolver.Status.SUCCESS) {
            if (pricecalcresolver$resolution == null || pricecalcresolver$resolution2.price < pricecalcresolver$resolution.price) {
               pricecalcresolver$resolution = pricecalcresolver$resolution2;
               pricecalcresolver$branchstate1 = this.snapshotState();
            }
         } else if (pricecalcresolver$resolution1 == null) {
            pricecalcresolver$resolution1 = pricecalcresolver$resolution2;
         }
      }

      if (pricecalcresolver$resolution != null) {
         this.restoreState(pricecalcresolver$branchstate1);
         return PriceCalcResolver.Resolution.success(pricecalcresolver$resolution.price * multiplier, pricecalcresolver$resolution.recipeId);
      } else {
         this.restoreState(pricecalcresolver$branchstate);
         return pricecalcresolver$resolution1 != null ? pricecalcresolver$resolution1 : PriceCalcResolver.Resolution.failure(PriceCalcResolver.Status.UNSUPPORTED, "\u041d\u0435\u0442 \u0432\u0430\u0440\u0438\u0430\u043d\u0442\u043e\u0432 \u0438\u043d\u0433\u0440\u0435\u0434\u0438\u0435\u043d\u0442\u0430");
      }
   }

   private PriceCalcResolver.BranchState snapshotState() {
      return new PriceCalcResolver.BranchState(new HashMap<>(this.memo), new LinkedHashMap<>(this.stagedResults));
   }

   private void restoreState(PriceCalcResolver.BranchState state) {
      this.memo.clear();
      this.memo.putAll(state.memo);
      this.stagedResults.clear();
      this.stagedResults.putAll(state.stagedResults);
   }

   private List<EmiRecipe> collectCandidates(EmiStack target) {
      List<EmiRecipe> list = this.manager.getRecipesByOutput(target);
      if (list != null && !list.isEmpty()) {
         Map<String, EmiRecipe> map = new LinkedHashMap<>();

         for(EmiRecipe emirecipe : list) {
            if (emirecipe != null && emirecipe.supportsRecipeTree() && !isRecipeBlacklisted(emirecipe) && expectedTargetOutput(emirecipe, target) > 0.0D) {
               map.putIfAbsent(recipeKey(emirecipe), emirecipe);
            }
         }

         ArrayList<EmiRecipe> arraylist = new ArrayList(map.values());
         arraylist.sort(Comparator.comparing(PriceCalcResolver::recipeKey));
         return arraylist;
      } else {
         return List.of();
      }
   }

   public static String machineCategoryKey(EmiRecipe recipe) {
      return recipe != null && recipe.getCategory() != null && recipe.getCategory().getId() != null ? recipe.getCategory().getId().toString() : "";
   }

   public static boolean isRecipeBlacklisted(EmiRecipe recipe) {
      String s = machineCategoryKey(recipe);
      return !s.isEmpty() && PriceCalcStorage.isMachineCategoryBlacklisted(s);
   }

   private static EmiRecipe findByRecipeKey(List<EmiRecipe> recipes, String key) {
      for(EmiRecipe emirecipe : recipes) {
         if (recipeKey(emirecipe).equals(key)) {
            return emirecipe;
         }
      }

      return null;
   }

   private static double expectedTargetOutput(EmiRecipe recipe, EmiStack target) {
      double d0 = 0.0D;

      for(EmiStack emistack : recipe.getOutputs()) {
         if (emistack != null && !emistack.isEmpty() && samePriceKey(emistack, target)) {
            d0 += (double)Math.max(0L, emistack.getAmount()) * normalizedChance(emistack.getChance());
         }
      }

      return d0;
   }

   private static boolean samePriceKey(EmiStack a, EmiStack b) {
      PriceCalcResolver.PriceKey pricecalcresolver$pricekey = PriceCalcResolver.PriceKey.of(a);
      PriceCalcResolver.PriceKey pricecalcresolver$pricekey1 = PriceCalcResolver.PriceKey.of(b);
      return pricecalcresolver$pricekey != null && pricecalcresolver$pricekey.equals(pricecalcresolver$pricekey1);
   }

   private static double normalizedChance(float chance) {
      return Float.isFinite(chance) && !(chance <= 0.0F) ? Math.min(1.0D, (double)chance) : 1.0D;
   }

   public static String recipeKey(EmiRecipe recipe) {
      ResourceLocation resourcelocation = recipe.getId();
      if (resourcelocation != null) {
         return resourcelocation.toString();
      } else {
         StringBuilder stringbuilder = new StringBuilder();
         stringbuilder.append((Object)recipe.getCategory().getId()).append('|');
         appendIngredientSignature(stringbuilder, recipe.getInputs());
         stringbuilder.append("->");

         for(EmiStack emistack : recipe.getOutputs()) {
            PriceCalcResolver.PriceKey pricecalcresolver$pricekey = PriceCalcResolver.PriceKey.of(emistack);
            stringbuilder.append(pricecalcresolver$pricekey == null ? emistack.getId() : pricecalcresolver$pricekey.storageKey()).append('@').append(emistack.getAmount()).append('@').append(emistack.getChance()).append(';');
         }

         return "synthetic:" + String.valueOf((Object)recipe.getCategory().getId()) + ":" + sha1(stringbuilder.toString()).substring(0, 16);
      }
   }

   private static void appendIngredientSignature(StringBuilder builder, List<EmiIngredient> ingredients) {
      for(EmiIngredient emiingredient : ingredients) {
         if (emiingredient instanceof TagEmiIngredient tagemiingredient) {
            builder.append('#').append((Object)tagemiingredient.key.location());
         } else {
            for(EmiStack emistack : emiingredient.getEmiStacks()) {
               PriceCalcResolver.PriceKey pricecalcresolver$pricekey = PriceCalcResolver.PriceKey.of(emistack);
               builder.append(pricecalcresolver$pricekey == null ? emistack.getId() : pricecalcresolver$pricekey.storageKey()).append(',');
            }
         }

         builder.append('@').append(emiingredient.getAmount()).append(';');
      }

   }

   private static String sha1(String text) {
      try {
         MessageDigest messagedigest = MessageDigest.getInstance("SHA-1");
         byte[] abyte = messagedigest.digest(text.getBytes(StandardCharsets.UTF_8));
         StringBuilder stringbuilder = new StringBuilder();

         for(byte b0 : abyte) {
            stringbuilder.append(String.format("%02x", b0));
         }

         return stringbuilder.toString();
      } catch (Throwable throwable) {
         return Integer.toUnsignedString(text.hashCode(), 16) + "0000000000000000";
      }
   }

   private static record BranchState(Map<String, PriceCalcResolver.Resolution> memo, Map<String, PriceCalcResultEntry> stagedResults) {
   }

   public static enum Kind {
      ITEM,
      FLUID;

      private Kind() {
      }
   }

   public static record PriceKey(PriceCalcResolver.Kind kind, ResourceLocation id) {
      public static PriceCalcResolver.PriceKey of(EmiStack stack) {
         Object object = stack.getKey();
         if (object instanceof Item) {
            return new PriceCalcResolver.PriceKey(PriceCalcResolver.Kind.ITEM, stack.getId());
         } else {
            return object instanceof Fluid ? new PriceCalcResolver.PriceKey(PriceCalcResolver.Kind.FLUID, stack.getId()) : null;
         }
      }

      public String storageKey() {
         return this.kind == PriceCalcResolver.Kind.ITEM ? this.id.toString() : "fluid:" + String.valueOf((Object)this.id);
      }

      public String preferenceKey() {
         return this.storageKey();
      }
   }

   public static final class Resolution {
      public final PriceCalcResolver.Status status;
      public final double price;
      public final String recipeId;
      public final String detail;
      public final EmiStack choiceTarget;
      public final String preferenceKey;
      public final List<EmiRecipe> choices;

      private Resolution(PriceCalcResolver.Status status, double price, String recipeId, String detail, EmiStack choiceTarget, String preferenceKey, List<EmiRecipe> choices) {
         this.status = status;
         this.price = price;
         this.recipeId = recipeId;
         this.detail = detail;
         this.choiceTarget = choiceTarget;
         this.preferenceKey = preferenceKey;
         this.choices = choices;
      }

      public static PriceCalcResolver.Resolution success(double price, String recipeId) {
         return new PriceCalcResolver.Resolution(PriceCalcResolver.Status.SUCCESS, price, recipeId, (String)null, (EmiStack)null, (String)null, List.of());
      }

      public static PriceCalcResolver.Resolution failure(PriceCalcResolver.Status status, String detail) {
         return new PriceCalcResolver.Resolution(status, 0.0D, (String)null, detail, (EmiStack)null, (String)null, List.of());
      }

      public static PriceCalcResolver.Resolution needsChoice(EmiStack target, String preferenceKey, List<EmiRecipe> choices) {
         return new PriceCalcResolver.Resolution(PriceCalcResolver.Status.NEEDS_CHOICE, 0.0D, (String)null, (String)null, target, preferenceKey, List.copyOf(choices));
      }
   }

   public static enum Status {
      SUCCESS,
      NEEDS_CHOICE,
      MISSING_BASE,
      MISSING_TAG_BASE,
      CYCLE,
      DEPTH_LIMIT,
      INVALID_RECIPE,
      UNSUPPORTED;

      private Status() {
      }
   }
}
