package com.coint.cosmetics.command;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticAccess;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.cosmetics.api.CosmeticPlacement;
import com.coint.cosmetics.api.CosmeticPlacementKey;
import com.coint.cosmetics.api.PaletteCosmetic;
import com.coint.cosmetics.network.CosmeticNetwork;
import com.coint.cosmetics.network.S2CTuneCosmeticPacket;
import com.coint.cosmetics.slot.CosmeticSlots;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Cosmetic commands under {@code /coint cos}. Ownership (grants/revokes) lives here in the
 * cosmetics mod - the battle pass or events simply call {@link CosmeticOwnership#grant}.
 */
public final class CosmeticCommands {
    private static final String COMMAND = "cointcosmetics";

    private CosmeticCommands() {
    }

    /** Node attached to the unified {@code /coint} tree. */
    public static com.mojang.brigadier.tree.LiteralCommandNode<CommandSourceStack> cointSubtree() {
        return Commands.literal("cos")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("give")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("cosmetic", StringArgumentType.word())
                                        .suggests(CosmeticCommands::suggestItems)
                                        .executes(ctx -> setOwnedMany(ctx, true)))))
                .then(Commands.literal("take")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(Commands.argument("cosmetic", StringArgumentType.word())
                                        .suggests(CosmeticCommands::suggestItems)
                                        .executes(ctx -> setOwnedMany(ctx, false)))))
                .then(Commands.literal("wear")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("cosmetic", StringArgumentType.word())
                                        .suggests(CosmeticCommands::suggestItems)
                                        .executes(CosmeticCommands::forceWear))))
                .then(Commands.literal("list")
                        .requires(source -> source.hasPermission(2))
                        .executes(CosmeticCommands::listAll))
                .then(Commands.literal("available")
                        .requires(source -> source.hasPermission(2))
                        .executes(ctx -> listAvailable(ctx, ctx.getSource().getPlayer()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> listAvailable(ctx,
                                        EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("tune")
                        .requires(CosmeticCommands::canDebug)
                        .then(Commands.argument("item", StringArgumentType.string())
                                .suggests(CosmeticCommands::suggestTuneKeys)
                                .executes(ctx -> tune(ctx, ""))
                                .then(Commands.argument("values", StringArgumentType.greedyString())
                                        .executes(ctx -> tune(ctx,
                                                StringArgumentType.getString(ctx, "values"))))))
                .then(Commands.literal("debug")
                        .requires(CosmeticCommands::canDebug)
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayer();
                            if (player == null) return 0;
                            CosmeticNetwork.sendOpenMenu(player, true);
                            return 1;
                        })
                        .then(Commands.literal("confirm")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayer();
                                    if (player == null) return 0;
                                    CosmeticNetwork.requestConfirm(player);
                                    return 1;
                                }))
                        .then(Commands.argument("item", StringArgumentType.string())
                                .suggests(CosmeticCommands::suggestTuneKeys)
                                .executes(ctx -> tune(ctx, ""))
                                .then(Commands.argument("values", StringArgumentType.greedyString())
                                        .executes(ctx -> tune(ctx,
                                                StringArgumentType.getString(ctx, "values"))))))
                .build();
    }

    /** Bulk grant/revoke; the cosmetic id argument is shared with the old single-player path. */
    private static int setOwnedMany(CommandContext<CommandSourceStack> ctx, boolean grant) {
        java.util.Collection<ServerPlayer> targets;
        try {
            targets = EntityArgument.getPlayers(ctx, "players");
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "cosmetic");
        Item item = CosmeticMod.getCosmeticById(id).orElse(null);
        if (item == null) {
            ctx.getSource().sendFailure(Component.literal("Неизвестная косметика: " + id)
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        for (ServerPlayer target : targets) {
            if (grant) {
                CosmeticOwnership.grant(target, id,
                        ctx.getSource().getEntity() instanceof ServerPlayer
                                ? "Выдача (админ)" : "Покупка (магазин)");
            } else {
                CosmeticOwnership.revoke(target, id);
                if (item instanceof CosmeticItem cosmetic) {
                    CosmeticSlots.unequip(target, cosmetic.category());
                    CosmeticNetwork.broadcast(target);
                }
            }
        }
        String verb = grant ? "Выдано" : "Забрано";
        ctx.getSource().sendSuccess(() -> Component.literal(
                        verb + ": " + id + " × " + targets.size() + " игр.")
                .withStyle(ChatFormatting.GOLD), true);
        return targets.size();
    }

    // ---------- ownership ----------

    private static int give(CommandContext<CommandSourceStack> ctx) {
        return setOwned(ctx, true);
    }

    private static int revoke(CommandContext<CommandSourceStack> ctx) {
        return setOwned(ctx, false);
    }

    private static int setOwned(CommandContext<CommandSourceStack> ctx, boolean grant) {
        ServerPlayer target;
        try {
            target = EntityArgument.getPlayer(ctx, "player");
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден.").withStyle(ChatFormatting.RED));
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "cosmetic");
        Item item = CosmeticMod.getCosmeticById(id).orElse(null);
        if (item == null) {
            ctx.getSource().sendFailure(Component.literal("Неизвестная косметика: " + id)
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        if (grant) {
            CosmeticOwnership.grant(target, id,
                    ctx.getSource().getEntity() instanceof ServerPlayer
                            ? "Выдача (админ)" : "Покупка (магазин)");
        } else {
            CosmeticOwnership.revoke(target, id);
            // If it is currently worn, take it off so it stops rendering.
            if (item instanceof CosmeticItem cosmetic) {
                CosmeticSlots.unequip(target, cosmetic.category());
                CosmeticNetwork.broadcast(target);
            }
        }
        String verb = grant ? "Выдано" : "Забрано";
        ctx.getSource().sendSuccess(() -> Component.literal(String.format("%s: %s -> %s", verb, id,
                target.getScoreboardName())).withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int testPlayer(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден.").withStyle(ChatFormatting.RED));
            return 0;
        }
        boolean simulated = CosmeticOwnership.toggleSimulated(target);
        ctx.getSource().sendSuccess(() -> Component.literal(
                simulated
                        ? "Симуляция обычного игрока ВКЛ для " + target.getScoreboardName()
                        + " (OP/креатив больше не дают косметику)."
                        : "Симуляция ВЫКЛ для " + target.getScoreboardName() + ".")
                .withStyle(ChatFormatting.AQUA), true);
        return 1;
    }

    /**
     * Force-equips a cosmetic on a target, bypassing ownership/premium checks. Admin/testing
     * tool: the slot is virtual, so it simply replaces whatever was worn in that category.
     */
    private static int forceWear(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer target;
        try {
            target = EntityArgument.getPlayer(ctx, "player");
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "cosmetic");
        Item item = CosmeticMod.getCosmeticById(id).orElse(null);
        if (!(item instanceof CosmeticItem cosmetic)) {
            ctx.getSource().sendFailure(Component.literal("Неизвестная косметика: " + id)
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        if (!CosmeticSlots.equip(target, cosmetic.category(), new ItemStack(item))) {
            ctx.getSource().sendFailure(Component.literal("Не удалось надеть: " + id)
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        CosmeticNetwork.broadcast(target);
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Надето: " + id + " -> " + target.getScoreboardName()
                                + " (" + cosmetic.category().id() + ")")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int listAll(CommandContext<CommandSourceStack> ctx) {
        List<Item> items = CosmeticMod.allCosmetics();
        ctx.getSource().sendSuccess(() -> Component.literal("Косметика: " + items.size())
                .withStyle(ChatFormatting.GOLD), false);
        for (Item item : items) {
            String id = ForgeRegistries.ITEMS.getKey(item).getPath();
            CosmeticItem cosmetic = (CosmeticItem) item;
            String line = String.format("%-20s %-14s %s", id, cosmetic.category().id(),
                    cosmetic.rarity().name());
            ctx.getSource().sendSuccess(() -> Component.literal(line)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int listAvailable(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден.").withStyle(ChatFormatting.RED));
            return 0;
        }
        boolean simulated = CosmeticOwnership.isSimulated(target);
        CosmeticAccess.invalidateRank(target.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal("Доступно для " + target.getScoreboardName()
                + (simulated ? " (симуляция обычного игрока)" : "")).withStyle(ChatFormatting.GOLD), false);
        for (Item item : CosmeticMod.allCosmetics()) {
            String id = ForgeRegistries.ITEMS.getKey(item).getPath();
            CosmeticItem cosmetic = (CosmeticItem) item;
            boolean allowed = cosmetic.rarity() == com.coint.cosmetics.api.CosmeticRarity.STAFF
                    ? CosmeticAccess.canUseMedal(target, id)
                    : CosmeticAccess.canUse(target, cosmetic);
            String tag = switch (cosmetic.rarity()) {
                case STAFF -> "[staff]";
                case DONATE -> "[premium]";
                case FREE -> "[free]";
            };
            Component line = Component.literal((allowed ? "✔ " : "✖ ") + id + " " + tag)
                    .withStyle(allowed ? ChatFormatting.GREEN : ChatFormatting.RED);
            ctx.getSource().sendSuccess(() -> line, false);
        }
        return 1;
    }

    // ---------- dev tuner ----------

    private static boolean canDebug(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return player != null && (player.hasPermissions(2) || player.isCreative());
    }

    private static int tune(CommandContext<CommandSourceStack> ctx, String rawValues) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            return 0;
        }
        String rawKey = StringArgumentType.getString(ctx, "item");
        String itemId = CosmeticPlacementKey.itemId(rawKey);
        String variantId = CosmeticPlacementKey.variantId(rawKey);
        Item item = CosmeticMod.getCosmeticById(itemId).orElse(null);
        if (item == null) {
            player.displayClientMessage(Component.literal("[XYZ] Unknown cosmetic: " + itemId)
                    .withStyle(ChatFormatting.RED), false);
            return 0;
        }

        // Palette cosmetics (pet seats: head / left / right) tune a specific variant; the plain
        // item id targets the default variant (right shoulder for pets) and keeps old keys working.
        String key = itemId;
        CosmeticPlacement base = CosmeticItem.class.isInstance(item)
                ? ((CosmeticItem) item).placement() : CosmeticPlacement.NONE;
        if (item instanceof PaletteCosmetic palette) {
            if (variantId.isEmpty()) {
                PaletteCosmetic.Variant def = palette.defaultVariant();
                variantId = def == null ? "" : def.id();
            } else {
                boolean found = false;
                for (PaletteCosmetic.Variant variant : palette.palette()) {
                    if (variant.id().equals(variantId)) {
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    StringBuilder options = new StringBuilder();
                    for (PaletteCosmetic.Variant variant : palette.palette()) {
                        if (options.length() > 0) options.append(", ");
                        options.append(variant.id());
                    }
                    player.displayClientMessage(Component.literal("[XYZ] Unknown variant '"
                                    + variantId + "' for " + itemId + " (use: " + options + ")")
                            .withStyle(ChatFormatting.RED), false);
                    return 0;
                }
            }
            if (!variantId.isEmpty()) {
                key = CosmeticPlacementKey.of(itemId, variantId);
                base = ((CosmeticItem) item).placementForVariant(variantId);
            }
        } else if (!variantId.isEmpty()) {
            player.displayClientMessage(Component.literal("[XYZ] " + itemId
                            + " has no variants; use /coint cos debug " + itemId + " ...")
                    .withStyle(ChatFormatting.RED), false);
            return 0;
        }

        String values = rawValues == null ? "" : rawValues.trim();
        if (values.equalsIgnoreCase("clear")) {
            CosmeticNetwork.sendTune(player, new S2CTuneCosmeticPacket(key, true, 0, 0, 0, 0));
            return 1;
        }

        if (values.isEmpty()) {
            CosmeticNetwork.sendTune(player, new S2CTuneCosmeticPacket(key, false, 0, 0, 0, 0));
            return 1;
        }

        String[] parts = values.split("\\s+");
        if (parts.length < 3 || parts.length > 4) {
            player.displayClientMessage(Component.literal(
                            "[XYZ] Usage: /coint cos debug <item>[@seat] [x y z [scale] | clear]")
                    .withStyle(ChatFormatting.RED), false);
            return 0;
        }
        try {
            float x = Float.parseFloat(parts[0]);
            float y = Float.parseFloat(parts[1]);
            float z = Float.parseFloat(parts[2]);
            float scale = parts.length == 4 ? Float.parseFloat(parts[3]) : base.scale();
            CosmeticNetwork.sendTune(player, new S2CTuneCosmeticPacket(key, false, x, y, z, scale));
            return 1;
        } catch (NumberFormatException e) {
            player.displayClientMessage(Component.literal("[XYZ] Numbers expected: x y z [scale]")
                    .withStyle(ChatFormatting.RED), false);
            return 0;
        }
    }

    /** Suggestions for the debug tuner: plain ids plus item@variant keys for palette cosmetics. */
    private static CompletableFuture<Suggestions> suggestTuneKeys(CommandContext<CommandSourceStack> ctx,
                                                                   SuggestionsBuilder builder) {
        List<String> keys = new ArrayList<>();
        for (Item item : CosmeticMod.allCosmetics()) {
            String id = ForgeRegistries.ITEMS.getKey(item).getPath();
            keys.add(id);
            if (item instanceof PaletteCosmetic palette) {
                for (PaletteCosmetic.Variant variant : palette.palette()) {
                    keys.add(CosmeticPlacementKey.of(id, variant.id()));
                }
            }
        }
        keys.sort(String::compareTo);
        return SharedSuggestionProvider.suggest(keys, builder);
    }

    private static CompletableFuture<Suggestions> suggestItems(CommandContext<CommandSourceStack> ctx,
                                                               SuggestionsBuilder builder) {
        List<String> ids = new ArrayList<>();
        for (Item item : CosmeticMod.allCosmetics()) {
            ids.add(ForgeRegistries.ITEMS.getKey(item).getPath());
        }
        ids.sort(String::compareTo);
        return SharedSuggestionProvider.suggest(ids, builder);
    }
}
