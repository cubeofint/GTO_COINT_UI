package com.coint.blocks.crafting;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.pattern.AEProcessingPattern;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gtolib.api.ae2.pattern.IDetails;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * AE2 pattern details for a Synthesis Horizon workbench recipe.
 *
 * <p>GTOLib's optimized crafting planner only knows the four vanilla AE2 pattern
 * detail classes, and GTOCore's optimized CPU casts every pattern to
 * {@link IDetails}. Extending {@link AEProcessingPattern} makes the planner treat
 * this pattern as a normal processing pattern, while we override its inputs,
 * outputs and sparse stacks with the workbench recipe and keep
 * {@code supportsPushInputsToExternalInventory() == false} so Pattern Providers
 * route it to our ME Auto-Workbench {@code ICraftingMachine} instead of trying to
 * insert ingredients into an adjacent inventory.</p>
 */
public final class WorkbenchPatternDetails extends AEProcessingPattern implements IDetails {
    private static volatile AEItemKey syntheticDefinition;

    private final AEItemKey definition;
    private final ResourceLocation recipeId;
    private final CraftingRecipe recipe;
    private final int minSize;
    private final ItemStack result;
    private final PatternInput[] inputs;
    private final GenericStack[] sparseInputs;
    private final GenericStack[] sparseOutputs;
    private final GenericStack[] outputs;

    private KeyCounter[] gtolib$inputHolder;

    public WorkbenchPatternDetails(AEItemKey definition, ResourceLocation recipeId,
                                   CraftingRecipe recipe) {
        super(syntheticDefinition());
        this.definition = definition;
        this.recipeId = recipeId;
        this.recipe = recipe;
        this.minSize = WorkbenchRecipeUtil.minSize(recipe);
        if (minSize != 9 && minSize != 11 && minSize != 13) {
            throw new IllegalArgumentException("Not an extreme workbench recipe: " + recipeId);
        }
        ItemStack output = recipe.getResultItem(RegistryAccess.EMPTY).copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Workbench recipe has no result: " + recipeId);
        }
        this.result = output;
        GenericStack outputStack = GenericStack.fromItemStack(output);
        if (outputStack == null) {
            throw new IllegalArgumentException("Workbench result is not an AE item: " + recipeId);
        }
        this.outputs = new GenericStack[]{outputStack};
        this.sparseOutputs = new GenericStack[]{outputStack};
        this.inputs = buildInputs(recipe);
        this.sparseInputs = buildSparseInputs(this.inputs);
    }

    /**
     * AEProcessingPattern's constructor reads AE2 processing-pattern NBT from the
     * definition key. Our pattern item only stores the recipe id, so we feed the
     * superclass a tiny valid dummy definition and override every method that
     * exposes its parsed data with the real workbench recipe above.
     */
    private static AEItemKey syntheticDefinition() {
        AEItemKey existing = syntheticDefinition;
        if (existing != null) return existing;
        synchronized (WorkbenchPatternDetails.class) {
            existing = syntheticDefinition;
            if (existing != null) return existing;
            ItemStack stack = new ItemStack(CraftingRegistry.WORKBENCH_PATTERN_ITEM.get());
            AEItemKey stone = Objects.requireNonNull(AEItemKey.of(new ItemStack(Items.STONE)));
            GenericStack one = new GenericStack(stone, 1L);
            ItemStack encoded = PatternDetailsHelper.encodeProcessingPattern(
                    new GenericStack[]{one}, new GenericStack[]{one});
            var encodedTag = encoded.getTag();
            var tag = stack.getOrCreateTag();
            if (encodedTag != null) {
                if (encodedTag.contains("in")) tag.put("in", encodedTag.get("in"));
                if (encodedTag.contains("out")) tag.put("out", encodedTag.get("out"));
            }
            AEItemKey key = Objects.requireNonNull(AEItemKey.of(stack));
            syntheticDefinition = key;
            return key;
        }
    }

    private static PatternInput[] buildInputs(CraftingRecipe recipe) {
        Map<String, InputBuilder> groups = new LinkedHashMap<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) continue;
            ItemStack[] matches = ingredient.getItems();
            if (matches.length == 0) continue;
            ItemStack primary = matches[0];
            if (primary.isEmpty()) continue;
            String key = itemKey(primary);
            InputBuilder builder = groups.get(key);
            if (builder == null) {
                builder = new InputBuilder(primary);
                groups.put(key, builder);
            }
            builder.count++;
            builder.add(matches);
        }
        List<PatternInput> list = new ArrayList<>(groups.size());
        for (InputBuilder builder : groups.values()) {
            list.add(builder.build());
        }
        return list.toArray(new PatternInput[0]);
    }

    private static GenericStack[] buildSparseInputs(PatternInput[] inputs) {
        List<GenericStack> sparse = new ArrayList<>(inputs.length);
        for (PatternInput input : inputs) {
            if (input.possibleInputs.length == 0) continue;
            GenericStack primary = input.possibleInputs[0];
            sparse.add(new GenericStack(primary.what(),
                    primary.amount() * input.multiplier));
        }
        return sparse.toArray(new GenericStack[0]);
    }

    private static String itemKey(ItemStack stack) {
        ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        return (id == null ? "?" : id.toString()) + "|" + stack.getTag();
    }

    public ResourceLocation recipeId() {
        return recipeId;
    }

    public CraftingRecipe recipe() {
        return recipe;
    }

    public int minSize() {
        return minSize;
    }

    public ItemStack resultPreview() {
        return result.copy();
    }

    /* ------------------------------------------------- GTOLib / AE2 overrides */

    @Override
    public AEItemKey getDefinition() {
        return definition;
    }

    @Override
    public IInput[] getInputs() {
        return inputs;
    }

    @Override
    public GenericStack[] getOutputs() {
        return outputs;
    }

    @Override
    public GenericStack[] getSparseInputs() {
        return sparseInputs;
    }

    @Override
    public GenericStack[] getSparseOutputs() {
        return sparseOutputs;
    }

    @Override
    public boolean supportsPushInputsToExternalInventory() {
        return false;
    }

    @Override
    public KeyCounter[] gtolib$getInputHolder() {
        if (this.gtolib$inputHolder == null
                || this.gtolib$inputHolder.length != this.inputs.length) {
            KeyCounter[] holder = new KeyCounter[this.inputs.length];
            for (int i = 0; i < holder.length; i++) {
                holder[i] = new KeyCounter();
            }
            this.gtolib$inputHolder = holder;
        }
        return this.gtolib$inputHolder;
    }

    @Override
    public @Nullable GTRecipeDefinition getRecipe() {
        return null;
    }

    @Override
    public int hashCode() {
        return this.definition.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        return obj != null && obj.getClass() == this.getClass()
                && this.definition.equals(((WorkbenchPatternDetails) obj).definition);
    }

    /**
     * Consumes exactly one recipe's worth of items from the AE2 input counters.
     * Nothing is modified unless the whole table matches the recipe.
     *
     * @return the consumed stacks for drop-on-break safety, or {@code null} on mismatch
     */
    public @Nullable List<ItemStack> consumeInputs(KeyCounter[] table, Level level) {
        if (table == null) return null;
        List<SlotEntry> entries = new ArrayList<>();
        for (KeyCounter counter : table) {
            if (counter == null) continue;
            for (var entry : counter) {
                long amount = entry.getLongValue();
                if (amount > 0L) {
                    entries.add(new SlotEntry(counter, entry.getKey(), amount));
                }
            }
        }
        if (entries.isEmpty()) return null;

        long[] taken = new long[entries.size()];
        List<ItemStack> consumed = new ArrayList<>();
        for (PatternInput input : inputs) {
            long needed = input.getMultiplier();
            for (int i = 0; i < entries.size() && needed > 0L; i++) {
                SlotEntry entry = entries.get(i);
                long available = entry.amount - taken[i];
                if (available <= 0L) continue;
                if (!(entry.key instanceof AEItemKey itemKey)) continue;
                if (!input.isValid(itemKey, level)) continue;
                long use = Math.min(available, needed);
                taken[i] += use;
                needed -= use;
                addSplitStacks(consumed, itemKey, use);
            }
            if (needed > 0L) return null;
        }
        // Every item offered by the CPU must belong to this recipe; otherwise abort
        // instead of silently swallowing something we did not need.
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).amount - taken[i] > 0L) return null;
        }
        for (int i = 0; i < entries.size(); i++) {
            if (taken[i] > 0L) {
                entries.get(i).counter.remove(entries.get(i).key, taken[i]);
            }
        }
        return consumed;
    }

    private static void addSplitStacks(List<ItemStack> out, AEItemKey key, long amount) {
        long left = amount;
        while (left > 0L) {
            int count = (int) Math.min(left, 64L);
            out.add(key.toStack(count));
            left -= count;
        }
    }

    private record SlotEntry(KeyCounter counter, AEKey key, long amount) {}

    private static final class InputBuilder {
        private final ItemStack primary;
        private final List<ItemStack> templates = new ArrayList<>();
        private long count;

        private InputBuilder(ItemStack primary) {
            this.primary = primary;
            this.templates.add(primary.copyWithCount(1));
        }

        private void add(ItemStack[] stacks) {
            for (ItemStack stack : stacks) {
                if (stack.isEmpty()) continue;
                boolean exists = false;
                for (ItemStack template : templates) {
                    if (ItemStack.isSameItemSameTags(template, stack)) {
                        exists = true;
                        break;
                    }
                }
                if (!exists) templates.add(stack.copyWithCount(1));
            }
        }

        private PatternInput build() {
            GenericStack[] possible = new GenericStack[templates.size()];
            for (int i = 0; i < templates.size(); i++) {
                AEItemKey key = AEItemKey.of(templates.get(i));
                possible[i] = key == null ? null : new GenericStack(key, 1L);
            }
            List<GenericStack> nonNull = new ArrayList<>();
            for (GenericStack stack : possible) {
                if (stack != null) nonNull.add(stack);
            }
            return new PatternInput(primary, nonNull.toArray(new GenericStack[0]), count,
                    templates.toArray(new ItemStack[0]));
        }
    }

    static final class PatternInput implements IPatternDetails.IInput {
        private final ItemStack primary;
        private final GenericStack[] possibleInputs;
        private final long multiplier;
        private final ItemStack[] templates;

        private PatternInput(ItemStack primary, GenericStack[] possibleInputs, long multiplier,
                             ItemStack[] templates) {
            this.primary = primary;
            this.possibleInputs = possibleInputs;
            this.multiplier = multiplier;
            this.templates = templates;
        }

        @Override
        public GenericStack[] getPossibleInputs() {
            return possibleInputs;
        }

        @Override
        public long getMultiplier() {
            return multiplier;
        }

        @Override
        public boolean isValid(AEKey input, Level level) {
            if (!(input instanceof AEItemKey itemKey)) return false;
            for (ItemStack template : templates) {
                if (itemKey.matches(template)) return true;
            }
            return false;
        }

        @Override
        public @Nullable AEKey getRemainingKey(AEKey template) {
            return null;
        }
    }
}
