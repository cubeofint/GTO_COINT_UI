package com.coint.ui.command;

import com.coint.blocks.crafting.SynthesisWorkbenchMenu;
import com.coint.blocks.crafting.WorkbenchRecipeBootstrap;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;

/** {@code /coint recipe ...} — live editing of the Synthesis Horizon workbench recipes. */
public final class RecipeCommand {
    private RecipeCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("recipe")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("reload").executes(RecipeCommand::reload))
                .then(Commands.literal("list").executes(RecipeCommand::list))
                .then(Commands.literal("check").executes(RecipeCommand::check))
                .then(Commands.literal("types").executes(RecipeCommand::types))
                .then(Commands.literal("db").executes(RecipeCommand::db))
                .then(Commands.literal("editor").executes(ctx -> openEditor(ctx)))
                .then(Commands.literal("gteditor").executes(ctx -> openGtEditor(ctx)))
                .then(Commands.literal("dump")
                        .executes(RecipeCommand::dumpAll)
                        .then(Commands.argument("id", ResourceLocationArgument.id())
                                .executes(ctx -> dumpOne(ctx,
                                        ResourceLocationArgument.getId(ctx, "id")))))
                .then(Commands.literal("save")
                        .executes(ctx -> saveFromOpenBench(ctx, null))
                        .then(Commands.argument("id", ResourceLocationArgument.id())
                                .executes(ctx -> saveFromOpenBench(ctx,
                                        ResourceLocationArgument.getId(ctx, "id").getPath()))))
                .then(Commands.literal("delete")
                        .then(Commands.argument("id", ResourceLocationArgument.id())
                                .executes(ctx -> delete(ctx,
                                        ResourceLocationArgument.getId(ctx, "id").getPath()))));
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        WorkbenchRecipeBootstrap.reload();
        int count = WorkbenchRecipeBootstrap.all().size();
        int gt = com.coint.recipes.CointMultiblockRecipes.reload();
        com.coint.recipes.CointMultiblockRecipes.refreshIndex();
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            WorkbenchRecipeBootstrap.applyToServer(server);
        }
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> com.coint.ui.emi.EmiClientHooks::reloadAll);
        String note = com.coint.recipes.CointMultiblockRecipes.isBaked()
                ? " (multiblock JSON refreshed; restart for machine index)"
                : "";
        ctx.getSource().sendSuccess(() -> Component.literal(
                "COINT recipes reloaded: " + count + " workbench, " + gt + " multiblock" + note), true);
        return count + gt;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        var ids = WorkbenchRecipeBootstrap.ids();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "COINT workbench recipes (" + ids.size() + "):"), false);
        for (ResourceLocation id : ids) {
            ctx.getSource().sendSuccess(() -> Component.literal("  " + id), false);
        }
        return ids.size();
    }

    private static int check(CommandContext<CommandSourceStack> ctx) {
        List<String> problems = new ArrayList<>();
        for (CraftingRecipe recipe : WorkbenchRecipeBootstrap.all()) {
            if (recipe.getResultItem(net.minecraft.core.RegistryAccess.EMPTY).isEmpty()) {
                problems.add(recipe.getId() + ": empty result");
            }
            if (recipe instanceof ShapedRecipe shaped) {
                int min = shaped instanceof com.coint.blocks.crafting.SynthesisShapedRecipe s
                        ? s.minSize() : -1;
                if (min > 0 && (shaped.getWidth() > min || shaped.getHeight() > min)) {
                    problems.add(recipe.getId() + ": pattern " + shaped.getWidth() + "x"
                            + shaped.getHeight() + " does not fit min_size " + min);
                }
                for (Ingredient ingredient : shaped.getIngredients()) {
                    if (!ingredient.isEmpty() && ingredient.getItems().length == 0) {
                        problems.add(recipe.getId() + ": unresolved ingredient");
                        break;
                    }
                }
            }
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "COINT recipe check: " + problems.size() + " problem(s)"), false);
        for (String problem : problems) {
            ctx.getSource().sendSuccess(() -> Component.literal("  " + problem), false);
        }
        List<String> gtErrors = com.coint.recipes.CointMultiblockRecipes.errors();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "COINT multiblock recipes: "
                        + com.coint.recipes.CointMultiblockRecipes.loadedIds().size()
                        + " loaded, " + gtErrors.size() + " error(s)"), false);
        for (String error : gtErrors) {
            ctx.getSource().sendSuccess(() -> Component.literal("  " + error), false);
        }
        return problems.size() + gtErrors.size();
    }

    private static int types(CommandContext<CommandSourceStack> ctx) {
        var lines = com.coint.recipes.CointMultiblockRecipes.typeReport();
        for (String line : lines) {
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return lines.size();
    }

    private static int db(CommandContext<CommandSourceStack> ctx) {
        var lines = com.coint.recipes.CointMultiblockRecipes.dbReport();
        for (String line : lines) {
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return lines.size();
    }

    private static int dumpAll(CommandContext<CommandSourceStack> ctx) {
        var ids = com.coint.recipes.CointMultiblockRecipes.loadedIds();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "COINT multiblock recipes (" + ids.size() + "):"), false);
        for (ResourceLocation id : ids) {
            ctx.getSource().sendSuccess(() -> Component.literal("  " + id), false);
        }
        return ids.size();
    }

    private static int dumpOne(CommandContext<CommandSourceStack> ctx, ResourceLocation id) {
        var json = com.coint.recipes.CointMultiblockRecipes.entries().get(id);
        if (json == null) {
            ctx.getSource().sendFailure(Component.literal("No such recipe: " + id));
            return 0;
        }
        String text = new com.google.gson.GsonBuilder().setPrettyPrinting()
                .create().toJson(json);
        for (String line : text.split("\n")) {
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    private static int openGtEditor(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("Player only"));
            return 0;
        }
        // The command runs on the server thread (possibly a remote dedicated server), so the
        // screen has to be opened by a packet rather than DistExecutor.
        com.coint.ui.network.EditorNetwork.openGtEditor(player);
        return 1;
    }

    private static int openEditor(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("Player only"));
            return 0;
        }
        com.coint.ui.network.EditorNetwork.openWorkbenchEditor(player, 9);
        return 1;
    }

    private static int saveFromOpenBench(CommandContext<CommandSourceStack> ctx, String idPath) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("Player only"));
            return 0;
        }
        if (!(player.containerMenu instanceof SynthesisWorkbenchMenu menu)) {
            ctx.getSource().sendFailure(Component.literal(
                    "Open a Synthesis Horizon workbench first"));
            return 0;
        }
        int tier = menu.gridSize();
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 1; i <= tier * tier; i++) {
            grid.add(menu.slots.get(i).getItem().copyWithCount(1));
        }
        ItemStack result = menu.slots.get(SynthesisWorkbenchMenu.RESULT_SLOT).getItem();
        if (result.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal(
                    "The result slot is empty — complete the recipe first"));
            return 0;
        }
        String id = idPath != null ? idPath : "crafting/custom_" + System.currentTimeMillis();
        try {
            WorkbenchRecipeBootstrap.save(id, grid, tier, result, result.getCount());
            WorkbenchRecipeBootstrap.applyToServer(ctx.getSource().getServer());
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "Saved coint_ui:" + id + " to config/coint_ui/recipes"), true);
            return 1;
        } catch (Throwable t) {
            ctx.getSource().sendFailure(Component.literal("Save failed: " + t));
            return 0;
        }
    }

    private static int delete(CommandContext<CommandSourceStack> ctx, String idPath) {
        try {
            boolean removed = WorkbenchRecipeBootstrap.delete(idPath);
            WorkbenchRecipeBootstrap.applyToServer(ctx.getSource().getServer());
            ctx.getSource().sendSuccess(() -> Component.literal(
                    removed ? "Deleted override coint_ui:" + idPath : "No override for coint_ui:" + idPath),
                    true);
            return removed ? 1 : 0;
        } catch (Throwable t) {
            ctx.getSource().sendFailure(Component.literal("Delete failed: " + t));
            return 0;
        }
    }
}
