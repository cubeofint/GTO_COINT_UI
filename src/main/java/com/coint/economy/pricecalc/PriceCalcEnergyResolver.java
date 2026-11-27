package com.coint.economy.pricecalc;

import com.coint.economy.pricecalc.RecipeEditorGtoSyncState;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.emi.emi.api.recipe.EmiRecipe;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class PriceCalcEnergyResolver {
   private static final Logger LOGGER = LogManager.getLogger("COINT Economy:PriceCalcEnergy");
   private static final String PREFIX = "server_sync/gto/";
   private static final String GT_RECIPE_CLASS = "com.gregtechceu.gtceu.api.recipe.GTRecipe";
   private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

   private PriceCalcEnergyResolver() {
   }

   public static double energyCost(EmiRecipe recipe, double pricePerEu) {
      if (recipe != null && pricePerEu > 0.0D && Double.isFinite(pricePerEu)) {
         Double d0 = syncedJsonEnergyCost(recipe, pricePerEu);
         if (d0 != null) {
            return d0;
         } else {
            Double d1 = nativeGtEnergyCost(recipe, pricePerEu);
            if (d1 != null) {
               return d1;
            } else {
               logUnresolvedGtRecipeOnce(recipe);
               return 0.0D;
            }
         }
      } else {
         return 0.0D;
      }
   }

   private static Double nativeGtEnergyCost(EmiRecipe recipe, double pricePerEu) {
      Object object = findNativeGtRecipe(recipe);
      if (object == null) {
         return null;
      } else {
         Long olong = readLong(object, new String[]{"getDuration", "duration"}, new String[]{"duration"});
         if (olong != null && olong > 0L) {
            Long olong1 = readInputEUt(object);
            if (olong1 == null) {
               return null;
            } else if (olong1 == 0L) {
               return 0.0D;
            } else {
               double d0 = Math.abs((double)olong1.longValue()) * (double)olong.longValue() * pricePerEu;
               if (Double.isFinite(d0) && !(d0 < 0.0D)) {
                  logResolvedOnce(recipe, "native", olong, olong1, pricePerEu, d0);
                  return d0;
               } else {
                  return null;
               }
            }
         } else {
            return null;
         }
      }
   }

   private static Object findNativeGtRecipe(EmiRecipe recipe) {
      ResourceLocation resourcelocation = recipe.getId();
      Object object = findRegisteredGtRecipe(resourcelocation);
      if (isGtRecipe(object)) {
         return object;
      } else {
         for(String s : new String[]{"getBackingRecipe", "getRecipe", "recipe"}) {
            Object object1 = invokeNoArg(recipe, s);
            Object object2 = unwrapOptional(object1);
            if (isGtRecipe(object2)) {
               return object2;
            }
         }

         for(Class<?> oclass = recipe.getClass(); oclass != null && oclass != Object.class; oclass = oclass.getSuperclass()) {
            for(Field field : oclass.getDeclaredFields()) {
               if (!Modifier.isStatic(field.getModifiers())) {
                  try {
                     if (field.canAccess(recipe) || field.trySetAccessible()) {
                        Object object3 = unwrapOptional(field.get(recipe));
                        if (isGtRecipe(object3)) {
                           return object3;
                        }
                     }
                  } catch (Throwable throwable) {
                  }
               }
            }
         }

         return null;
      }
   }

   private static Object unwrapOptional(Object value) {
      if (value instanceof Optional<?> optional) {
         return optional.orElse(null);
      } else {
         return value;
      }
   }

   private static Object findRegisteredGtRecipe(ResourceLocation id) {
      if (id == null) {
         return null;
      } else {
         try {
            ClassLoader classloader = PriceCalcEnergyResolver.class.getClassLoader();
            Class<?> oclass = Class.forName("com.gregtechceu.gtceu.api.registry.GTRegistries", false, classloader);
            Field field = oclass.getField("RECIPE_TYPES");
            Object object = field.get((Object)null);
            if (object == null) {
               return null;
            }

            Object object1;
            try {
               object1 = invokeNoArg(object, "values");
            } catch (Throwable throwable) {
               Object object2 = invokeNoArg(object, "registry");
               if (!(object2 instanceof Map)) {
                  return null;
               }

               Map<?, ?> map = (Map)object2;
               object1 = map.values();
            }

            if (!(object1 instanceof Iterable)) {
               return null;
            }

            for(Object object6 : (Iterable)object1) {
               if (object6 != null) {
                  Object object3 = readPublicField(object6, "recipes");
                  if (object3 instanceof Map) {
                     Map<?, ?> map1 = (Map)object3;
                     Object object4 = map1.get(id);
                     if (isGtRecipe(object4)) {
                        return object4;
                     }

                     for(Map.Entry<?, ?> entry : map1.entrySet()) {
                        Object object5 = entry.getValue();
                        if (isGtRecipe(object5)) {
                           if (resourceLocationEquals(entry.getKey(), id)) {
                              return object5;
                           }

                           ResourceLocation resourcelocation = readRecipeId(object5);
                           if (idsEquivalent(id, resourcelocation)) {
                              return object5;
                           }
                        }
                     }
                  }
               }
            }
         } catch (Throwable throwable1) {
         }

         return null;
      }
   }

   private static Object readPublicField(Object owner, String fieldName) {
      if (owner == null) {
         return null;
      } else {
         try {
            return owner.getClass().getField(fieldName).get(owner);
         } catch (Throwable throwable) {
            return null;
         }
      }
   }

   private static ResourceLocation readRecipeId(Object recipe) {
      Object object = invokeNoArg(recipe, "getId");
      if (object instanceof ResourceLocation resourcelocation1) {
         return resourcelocation1;
      } else {
         Object object1 = readPublicField(recipe, "id");
         ResourceLocation resourcelocation2;
         if (object1 instanceof ResourceLocation resourcelocation) {
            resourcelocation2 = resourcelocation;
         } else {
            resourcelocation2 = null;
         }

         return resourcelocation2;
      }
   }

   private static boolean resourceLocationEquals(Object value, ResourceLocation id) {
      if (value instanceof ResourceLocation resourcelocation1) {
         return idsEquivalent(id, resourcelocation1);
      } else if (value == null) {
         return false;
      } else {
         ResourceLocation resourcelocation = ResourceLocation.tryParse(value.toString());
         return idsEquivalent(id, resourcelocation);
      }
   }

   private static boolean idsEquivalent(ResourceLocation viewerId, ResourceLocation sourceOrRuntimeId) {
      if (viewerId != null && sourceOrRuntimeId != null) {
         if (viewerId.equals(sourceOrRuntimeId)) {
            return true;
         } else {
            String s = viewerId.getPath();
            String s1 = sourceOrRuntimeId.getPath();
            String s2 = viewerId.getNamespace() + "/" + s;
            String s3 = sourceOrRuntimeId.getNamespace() + "/" + s1;
            return s.equals(s3) || s1.equals(s2) || s.endsWith("/" + s3) || s1.endsWith("/" + s2);
         }
      } else {
         return false;
      }
   }

   private static boolean isGtRecipe(Object value) {
      return value != null && isGtRecipeClass(value.getClass());
   }

   private static boolean isGtRecipeClass(Class<?> type) {
      for(Class<?> oclass = type; oclass != null; oclass = oclass.getSuperclass()) {
         if ("com.gregtechceu.gtceu.api.recipe.GTRecipe".equals(oclass.getName())) {
            return true;
         }
      }

      return false;
   }

   private static Long readInputEUt(Object gtRecipe) {
      Object object = invokeNoArg(gtRecipe, "getInputEUt");
      if (object != null) {
         Long olong = numberValue(object);
         if (olong != null) {
            return olong;
         }

         Long olong1 = firstNumber(invokeNoArg(object, "getTotalEU"), invokeNoArg(object, "totalEU"), invokeNoArg(object, "getEUt"), invokeNoArg(object, "getEut"), invokeNoArg(object, "getEnergy"), invokeNoArg(object, "energy"));
         if (olong1 != null) {
            return olong1;
         }

         Long olong2 = firstNumber(invokeNoArg(object, "voltage"), invokeNoArg(object, "getVoltage"), readFieldNumber(object, "voltage"));
         Long olong3 = firstNumber(invokeNoArg(object, "amperage"), invokeNoArg(object, "getAmperage"), readFieldNumber(object, "amperage"));
         if (olong2 != null && olong3 != null) {
            return multiplySaturated(olong2, olong3);
         }

         Long olong4 = firstNumber(invokeNoArg(object, "value"), invokeNoArg(object, "getValue"), readFieldNumber(object, "value"));
         if (olong4 != null) {
            return olong4;
         }
      }

      return readLong(gtRecipe, new String[]{"getEUt", "getEut", "EUt", "eut"}, new String[]{"EUt", "eut"});
   }

   private static Long readFieldNumber(Object owner, String fieldName) {
      if (owner == null) {
         return null;
      } else {
         for(Class<?> oclass = owner.getClass(); oclass != null && oclass != Object.class; oclass = oclass.getSuperclass()) {
            try {
               Field field = oclass.getDeclaredField(fieldName);
               if (field.canAccess(owner) || field.trySetAccessible()) {
                  return numberValue(field.get(owner));
               }
            } catch (NoSuchFieldException nosuchfieldexception) {
            } catch (Throwable throwable) {
               return null;
            }
         }

         return null;
      }
   }

   private static Long readLong(Object owner, String[] methodNames, String[] fieldNames) {
      for(String s : methodNames) {
         Long olong = numberValue(invokeNoArg(owner, s));
         if (olong != null) {
            return olong;
         }
      }

      for(String s1 : fieldNames) {
         Long olong1 = readFieldNumber(owner, s1);
         if (olong1 != null) {
            return olong1;
         }
      }

      return null;
   }

   private static Object invokeNoArg(Object owner, String methodName) {
      if (owner == null) {
         return null;
      } else {
         for(Class<?> oclass = owner.getClass(); oclass != null; oclass = oclass.getSuperclass()) {
            try {
               Method method = oclass.getDeclaredMethod(methodName);
               if (method.canAccess(owner) || method.trySetAccessible()) {
                  return method.invoke(owner);
               }
            } catch (NoSuchMethodException nosuchmethodexception) {
            } catch (Throwable throwable) {
               return null;
            }
         }

         return null;
      }
   }

   private static Long firstNumber(Object... values) {
      for(Object object : values) {
         Long olong = numberValue(object);
         if (olong != null) {
            return olong;
         }
      }

      return null;
   }

   private static Long numberValue(Object value) {
      Long olong;
      if (value instanceof Number number) {
         olong = number.longValue();
      } else {
         olong = null;
      }

      return olong;
   }

   private static long multiplySaturated(long left, long right) {
      try {
         return Math.multiplyExact(left, right);
      } catch (ArithmeticException arithmeticexception) {
         return left < 0L ^ right < 0L ? Long.MIN_VALUE : Long.MAX_VALUE;
      }
   }

   private static Double syncedJsonEnergyCost(EmiRecipe recipe, double pricePerEu) {
      ResourceLocation resourcelocation = recipe.getId();
      if (resourcelocation == null) {
         return null;
      } else {
         JsonObject jsonobject = findSyncedRecipeForViewer(resourcelocation);
         if (jsonobject != null && jsonobject.has("duration")) {
            try {
               long i = jsonobject.get("duration").getAsLong();
               long j = jsonobject.has("eut") ? jsonobject.get("eut").getAsLong() : 0L;
               if (i <= 0L) {
                  return null;
               } else if (j == 0L) {
                  logResolvedOnce(recipe, "synced-json", i, j, pricePerEu, 0.0D);
                  return 0.0D;
               } else {
                  double d0 = Math.abs((double)j) * (double)i * pricePerEu;
                  if (Double.isFinite(d0) && !(d0 < 0.0D)) {
                     logResolvedOnce(recipe, "synced-json", i, j, pricePerEu, d0);
                     return d0;
                  } else {
                     return null;
                  }
               }
            } catch (Throwable throwable) {
               return null;
            }
         } else {
            return null;
         }
      }
   }

   private static JsonObject findSyncedRecipeForViewer(ResourceLocation viewerId) {
      ResourceLocation resourcelocation = originalIdFromViewer(viewerId);

      for(String s : RecipeEditorGtoSyncState.activeJson()) {
         try {
            JsonElement jsonelement = JsonParser.parseString(s);
            JsonObject jsonobject = findInElement(jsonelement, viewerId, resourcelocation);
            if (jsonobject != null) {
               return jsonobject;
            }
         } catch (Throwable throwable) {
         }
      }

      return null;
   }

   private static ResourceLocation originalIdFromViewer(ResourceLocation viewerId) {
      if (viewerId == null) {
         return null;
      } else {
         String s = viewerId.getPath();
         int i = s.indexOf("server_sync/gto/");
         if (i < 0) {
            return null;
         } else {
            String s1 = s.substring(i + "server_sync/gto/".length());
            int j = s1.indexOf(47);
            return j > 0 && j < s1.length() - 1 ? ResourceLocation.tryParse(s1.substring(0, j) + ":" + s1.substring(j + 1)) : null;
         }
      }
   }

   private static JsonObject findInElement(JsonElement element, ResourceLocation viewerId, ResourceLocation embeddedOriginal) {
      if (element == null) {
         return null;
      } else if (element.isJsonArray()) {
         for(JsonElement jsonelement : element.getAsJsonArray()) {
            JsonObject jsonobject1 = findInElement(jsonelement, viewerId, embeddedOriginal);
            if (jsonobject1 != null) {
               return jsonobject1;
            }
         }

         return null;
      } else if (!element.isJsonObject()) {
         return null;
      } else {
         JsonObject jsonobject = element.getAsJsonObject();
         if (jsonobject.has("recipes") && jsonobject.get("recipes").isJsonArray()) {
            return findInElement(jsonobject.get("recipes"), viewerId, embeddedOriginal);
         } else if (!jsonobject.has("id")) {
            return null;
         } else {
            ResourceLocation resourcelocation = ResourceLocation.tryParse(jsonobject.get("id").getAsString());
            if (resourcelocation == null) {
               return null;
            } else if (embeddedOriginal != null && embeddedOriginal.equals(resourcelocation)) {
               return jsonobject;
            } else {
               return viewerMatchesSource(viewerId, resourcelocation) ? jsonobject : null;
            }
         }
      }
   }

   private static boolean viewerMatchesSource(ResourceLocation viewerId, ResourceLocation sourceId) {
      if (viewerId != null && sourceId != null) {
         if (viewerId.equals(sourceId)) {
            return true;
         } else {
            String s = sourceId.getNamespace() + "/" + sourceId.getPath();
            String s1 = viewerId.getPath();
            return s1.equals(s) || s1.endsWith("/" + s);
         }
      } else {
         return false;
      }
   }

   private static void logResolvedOnce(EmiRecipe recipe, String source, long duration, long eut, double pricePerEu, double cost) {
      ResourceLocation resourcelocation = recipe.getId();
      String s = "ok:" + source + ":" + (resourcelocation == null ? recipe.getClass().getName() : resourcelocation.toString());
      if (LOGGED.add(s)) {
         if (isCointCoreGtoRecipe(recipe)) {
            LOGGER.info("PriceCalc energy resolved: source={}, recipe={}, duration={}, eut={}, pricePerEu={}, cost={}", source, resourcelocation, duration, eut, pricePerEu, cost);
         }

      }
   }

   private static void logUnresolvedGtRecipeOnce(EmiRecipe recipe) {
      if (isNativeGtViewer(recipe) && isCointCoreGtoRecipe(recipe)) {
         ResourceLocation resourcelocation = recipe.getId();
         String s = "miss:" + (resourcelocation == null ? recipe.getClass().getName() : resourcelocation.toString());
         if (LOGGED.add(s)) {
            LOGGER.warn("PriceCalc could not resolve GT energy for recipe={} wrapper={}", resourcelocation, recipe.getClass().getName());
         }

      }
   }

   private static boolean isNativeGtViewer(EmiRecipe recipe) {
      String s = recipe.getClass().getName();
      return s.endsWith("GTEmiRecipe") || s.contains(".gtceu.") || s.contains("gregtechceu");
   }

   private static boolean isCointCoreGtoRecipe(EmiRecipe recipe) {
      ResourceLocation resourcelocation = recipe.getId();
      if (resourcelocation == null) {
         return false;
      } else {
         return "coint_economy".equals(resourcelocation.getNamespace()) || resourcelocation.getPath().contains("coint_economy") || resourcelocation.getPath().contains("server_sync/gto/");
      }
   }
}
