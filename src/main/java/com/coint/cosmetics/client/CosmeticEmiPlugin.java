package com.coint.cosmetics.client;

import com.coint.cosmetics.CosmeticMod;
import com.coint.ui.CointUiMod;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Removes every COINT cosmetic item from EMI's index. Cosmetics are managed through the COINT
 * menu only and must not be browsable as obtainable items in EMI.
 *
 * <p>GTOLib ships a mixin ({@code EmiStackListMixin}) that overwrites
 * {@code EmiStackList.reload/bake/bakeFiltered} and replaces {@code stacks}/{@code filteredStacks}
 * with its own native list, bypassing both {@code removeEmiStacks} invalidators and the
 * {@code hidden_from_recipe_viewers} item tag. Scrub that list in place during plugin registration
 * (which EMI runs after {@code EmiStackList.reload()} and before {@code bake()}), and keep the
 * standard invalidator for packs without GTOLib.</p>
 */
@EmiEntrypoint
public final class CosmeticEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        registry.removeEmiStacks(CosmeticEmiPlugin::isCosmetic);
        scrubEmiIndex();
        // Belt-and-braces: re-run after the reload worker finishes bake() so a replaced
        // filteredStacks list is scrubbed as well.
        try {
            net.minecraft.client.Minecraft.getInstance().execute(CosmeticEmiPlugin::scrubEmiIndex);
        } catch (Throwable ignored) {
        }
    }

    private static boolean isCosmetic(EmiStack stack) {
        if (stack == null) return false;
        try {
            ResourceLocation id = stack.getId();
            return id != null && CosmeticMod.MOD_ID.equals(id.getNamespace());
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void scrubEmiIndex() {
        try {
            Class<?> stackList = Class.forName("dev.emi.emi.registry.EmiStackList");
            Field stacksField = stackList.getField("stacks");
            Field filteredField = stackList.getField("filteredStacks");
            int removed = scrubField(stacksField);
            Object stacks = stacksField.get(null);
            Object filtered = filteredField.get(null);
            if (filtered != stacks) {
                removed += scrubField(filteredField);
            }
            if (removed > 0) {
                CointUiMod.LOGGER.info("[COINT] hid {} cosmetic stack(s) from EMI", removed);
            }
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[COINT] EMI cosmetic scrub failed: {}", t.toString());
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int scrubField(Field field) throws Exception {
        Object value = field.get(null);
        if (!(value instanceof List<?> raw)) return 0;
        // The GTOLib list is shared by both fields; mutate it in place so its native index sees
        // the removal too.
        try {
            int before = raw.size();
            ((List<EmiStack>) raw).removeIf(CosmeticEmiPlugin::isCosmetic);
            return before - raw.size();
        } catch (UnsupportedOperationException immutable) {
            List<Object> kept = new ArrayList<>(raw.size());
            int removed = 0;
            for (Object stack : raw) {
                if (isCosmetic((EmiStack) stack)) removed++;
                else kept.add(stack);
            }
            if (removed > 0) field.set(null, kept);
            return removed;
        }
    }
}
