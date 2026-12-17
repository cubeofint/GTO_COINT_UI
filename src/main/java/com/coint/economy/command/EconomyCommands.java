package com.coint.economy.command;

import com.coint.economy.economy.PriceImporter;
import com.coint.economy.economy.EconomyConfig;
import com.coint.economy.economy.GluonMath;
import com.coint.economy.economy.GluonStore;
import com.coint.economy.economy.Payments;
import com.coint.economy.economy.PriceRegistry;
import com.coint.economy.network.EconomyNetwork;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Player + admin commands for the gluon economy.
 *
 * <pre>
 * /pay &lt;player&gt; &lt;amount&gt;                 — transfer gluons to another player
 * /cointeconomy balance                   — show your balance
 * /cointeconomy dashboard                 — open the admin dashboard (permission 2)
 * /cointeconomy grant &lt;player&gt; &lt;amount&gt;   — mint gluons to a player      (permission 2)
 * /cointeconomy price set &lt;item&gt; &lt;price&gt;  — set an item price            (permission 2)
 * /cointeconomy price remove &lt;item&gt;       — drop an item price             (permission 2)
 * </pre>
 *
 * <p>Planned: {@code /trade} lives in COINT_UI, and a {@code coint_economy.admin} LuckPerms
 * node will replace the hardcoded permission level.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class EconomyCommands {
    private static final SuggestionProvider<CommandSourceStack> ITEM_IDS = (ctx, builder) -> {
        builder.suggest("hand");
        return SharedSuggestionProvider.suggestResource(ForgeRegistries.ITEMS.getKeys(), builder);
    };

    private EconomyCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("pay")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("amount",
                                                DoubleArgumentType.doubleArg(0.001D, GluonStore.MAX_GLUONS))
                                        .executes(EconomyCommands::pay)))
        );
    }

    /** Node attached to the unified {@code /coint} tree. */
    public static com.mojang.brigadier.tree.LiteralCommandNode<CommandSourceStack> cointSubtree() {
        com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> econ =
                Commands.literal("econ").requires(src -> src.hasPermission(2));

        econ.then(Commands.literal("balance")
                .executes(ctx -> showBalance(ctx, ctx.getSource().getPlayer()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> showBalance(ctx, EntityArgument.getPlayer(ctx, "player")))));

        econ.then(amountNode("grant", true));
        econ.then(amountNode("take", false));

        econ.then(Commands.literal("price")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("set")
                        .then(Commands.argument("item", StringArgumentType.string())
                                .suggests(ITEM_IDS)
                                .then(Commands.argument("price",
                                                DoubleArgumentType.doubleArg(0D, GluonStore.MAX_GLUONS))
                                        .executes(ctx -> priceEdit(ctx, true)))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("item", StringArgumentType.string())
                                .suggests(ITEM_IDS)
                                .executes(ctx -> priceEdit(ctx, false)))));

        econ.then(Commands.literal("terminal")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("remove")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests(EconomyCommands::suggestPlayers)
                                .executes(EconomyCommands::deleteTerminal))));

        econ.then(Commands.literal("top")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> top(ctx, 10))
                .then(Commands.argument("n", IntegerArgumentType.integer(1, 50))
                        .executes(ctx -> top(ctx, IntegerArgumentType.getInteger(ctx, "n")))));

        econ.then(Commands.literal("dashboard")
                .requires(src -> src.hasPermission(2))
                .executes(EconomyCommands::openDashboard));

        econ.then(Commands.literal("reload")
                .requires(src -> src.hasPermission(2))
                .executes(EconomyCommands::reloadPrices));

        econ.then(Commands.literal("mode")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("flat").executes(ctx -> setPriceMode(ctx, true)))
                .then(Commands.literal("computed").executes(ctx -> setPriceMode(ctx, false))));

        econ.then(TradeBoardDebugCommand.subtree("exchange"));
        econ.then(TradeBoardDebugCommand.subtree("echange"));

        return econ.build();
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> amountNode(
            String name, boolean grant) {
        return Commands.literal(name)
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("amount",
                                DoubleArgumentType.doubleArg(0.001D, GluonStore.MAX_GLUONS))
                        .executes(ctx -> adjust(ctx, targets(ctx), amount(ctx), grant))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(ctx -> adjust(ctx, EntityArgument.getPlayers(ctx, "players"),
                                        amount(ctx), grant))));
    }

    private static double amount(CommandContext<CommandSourceStack> ctx) {
        return DoubleArgumentType.getDouble(ctx, "amount");
    }

    private static java.util.Collection<ServerPlayer> targets(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Укажи игроков (@a) или запусти от игрока."));
            return java.util.List.of();
        }
        return java.util.List.of(player);
    }

    /* ------------------------------------------------------------------- pay */

    private static int pay(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer from = ctx.getSource().getPlayerOrException();
        ServerPlayer to = EntityArgument.getPlayer(ctx, "target");
        long units = GluonMath.fromDisplay(DoubleArgumentType.getDouble(ctx, "amount"));

        Payments.Result result = Payments.pay(from, to, units, "pay");
        if (result != Payments.Result.OK) {
            String text = switch (result) {
                case SELF -> "Нельзя перевести глюоны самому себе.";
                case BAD_AMOUNT -> "Неверная сумма перевода.";
                case NO_FUNDS -> "Недостаточно глюонов: нужно " + GluonMath.formatPlain(units) + ".";
                default -> "Не удалось выполнить перевод.";
            };
            ctx.getSource().sendFailure(Component.literal(text));
            return 0;
        }
        return 1;
    }

    /* ----------------------------------------------------------- delterminal */

    /** Admin: removes a player's console and its market lots, so a new one can be placed. */
    private static int deleteTerminal(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        java.util.UUID owner = null;
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            owner = online.getUUID();
        } else if (server.getProfileCache() != null) {
            owner = server.getProfileCache().get(name)
                    .map(com.mojang.authlib.GameProfile::getId).orElse(null);
        }
        if (owner == null) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден."));
            return 0;
        }
        com.coint.economy.trade.ConsoleRegistry registry =
                com.coint.economy.trade.ConsoleRegistry.get(server.overworld());
        com.coint.economy.trade.ConsoleRegistry.Entry entry = registry.consoleOf(owner);
        if (entry == null) {
            ctx.getSource().sendFailure(Component.literal("У игрока нет торгомата."));
            return 0;
        }
        net.minecraft.server.level.ServerLevel level = server.getLevel(
                net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.DIMENSION, entry.dimension()));
        if (level == null || !level.hasChunkAt(entry.pos())) {
            ctx.getSource().sendFailure(Component.literal(
                    "Терминал в незагруженном чанке — подойди к нему или загрузи чанк."));
            return 0;
        }
        if (level.getBlockEntity(entry.pos())
                instanceof com.coint.economy.trade.ExchangerBlockEntity console) {
            level.removeBlock(entry.pos(), false);
            console.forgetConsole();
        } else {
            registry.unregister(owner, entry.pos());
        }
        com.coint.economy.trade.MarketSavedData.get(server.overworld()).remove(owner);
        String who = online == null ? name : online.getGameProfile().getName();
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Терминал игрока " + who + " удалён.").withStyle(ChatFormatting.GOLD),
                true);
        return 1;
    }

    /* --------------------------------------------------------------- balance */

    private static int showBalance(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Только для игрока."));
            return 0;
        }
        long balance = GluonStore.balanceOf(player.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Ваш баланс: " + GluonMath.format(balance) + " глюонов")
                .withStyle(ChatFormatting.GOLD), false);
        EconomyNetwork.syncBalance(player);
        return 1;
    }

    /* ------------------------------------------------------------- dashboard */

    private static int openDashboard(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Только для игрока."));
            return 0;
        }
        EconomyNetwork.openDashboard(player);
        ctx.getSource().sendSuccess(() -> Component.literal("Открываю админ-дэшборд экономики")
                .withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    /* ------------------------------------------------------------- rmbalance */

    /** Admin: drops a player's balance to zero (works for offline players too). */
    private static int removeBalance(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        java.util.UUID id = online != null ? online.getUUID() : resolveUuid(server, name);
        if (id == null) {
            ctx.getSource().sendFailure(Component.literal("Игрок не найден: " + name));
            return 0;
        }

        long balance = GluonStore.balanceOf(id);
        if (balance <= 0L) {
            ctx.getSource().sendFailure(Component.literal(
                    "У игрока " + name + " и так пустой баланс."));
            return 0;
        }
        if (!GluonStore.debit(id, balance, "admin rmbalance")) {
            ctx.getSource().sendFailure(Component.literal("Не удалось обнулить баланс."));
            return 0;
        }

        if (online != null) {
            EconomyNetwork.syncBalance(online);
            online.sendSystemMessage(Component.literal(
                            "Администратор обнулил ваш баланс глюонов.")
                    .withStyle(ChatFormatting.RED));
        }
        pushToCaller(ctx);
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Баланс " + name + " обнулён (списано "
                                + GluonMath.format(balance) + " глюонов)")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    /** Player-name suggestions for the admin commands that accept a nickname. */
    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions>
    suggestPlayers(CommandContext<CommandSourceStack> ctx,
                   com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        for (ServerPlayer p : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            builder.suggest(p.getGameProfile().getName());
        }
        return builder.buildFuture();
    }

    /** UUID by nickname: online first, then the profile cache (works for offline players). */
    private static java.util.UUID resolveUuid(net.minecraft.server.MinecraftServer server,
                                              String name) {
        if (server.getProfileCache() == null) return null;
        return server.getProfileCache().get(name)
                .map(com.mojang.authlib.GameProfile::getId).orElse(null);
    }

    /* ----------------------------------------------------------------- grant */
    private static int grant(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        long units = GluonMath.fromDisplay(DoubleArgumentType.getDouble(ctx, "amount"));
        if (!GluonStore.credit(target.getUUID(), units, "admin grant")) {
            ctx.getSource().sendFailure(Component.literal("Не удалось начислить глюоны."));
            return 0;
        }
        EconomyNetwork.syncBalance(target);
        pushToCaller(ctx);

        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Начислено " + GluonMath.format(units) + " глюонов игроку "
                                + target.getGameProfile().getName()
                                + " (баланс: " + GluonMath.format(GluonStore.balanceOf(target.getUUID()))
                                + ")")
                .withStyle(ChatFormatting.GOLD), true);
        target.sendSystemMessage(Component.literal(
                        "Вам начислено " + GluonMath.format(units) + " глюонов")
                .withStyle(ChatFormatting.GOLD));
        return 1;
    }

    /* ----------------------------------------------------------------- price */

    private static int setPrice(CommandContext<CommandSourceStack> ctx) {
        String item = StringArgumentType.getString(ctx, "item").toLowerCase(Locale.ROOT);
        long price = GluonMath.fromDisplay(DoubleArgumentType.getDouble(ctx, "price"));
        PriceRegistry.set(item, price, "command");
        pushToCaller(ctx);
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Цена " + item + " = " + GluonMath.format(price) + " глюонов")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int removePrice(CommandContext<CommandSourceStack> ctx) {
        String item = StringArgumentType.getString(ctx, "item").toLowerCase(Locale.ROOT);
        boolean removed = PriceRegistry.remove(item);
        if (!removed) {
            ctx.getSource().sendFailure(Component.literal("Цена для " + item + " не найдена."));
            return 0;
        }
        pushToCaller(ctx);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Цена " + item + " удалена").withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    /* ---------------------------------------------------------------- prices */

    private static int reloadPrices(CommandContext<CommandSourceStack> ctx) {
        int count = PriceImporter.reload();
        pushToCaller(ctx);
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Цены перезагружены: " + count + " позиций · источник "
                                + PriceRegistry.computedSource())
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int priceStatus(CommandContext<CommandSourceStack> ctx) {
        for (String line : PriceImporter.describe()) {
            String text = line;
            ctx.getSource().sendSuccess(() -> Component.literal(text)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    private static int setPriceMode(CommandContext<CommandSourceStack> ctx, boolean flat) {
        EconomyConfig.setFlatMode(flat);
        EconomyConfig.persist();
        int count = PriceImporter.reload();
        pushToCaller(ctx);
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Режим цен: " + (flat
                                ? "flat " + GluonMath.formatPlain(GluonMath.fromDisplay(
                                        EconomyConfig.flatPrice())) + " глюонов"
                                : "computed") + " · " + count + " позиций")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    /* --------------------------------------------------------- unified tree */

    private static int showBalance(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("Укажи игрока."));
            return 0;
        }
        ServerPlayer sender = ctx.getSource().getPlayer();
        if (sender != null && sender != target && !ctx.getSource().hasPermission(2)) {
            ctx.getSource().sendFailure(Component.literal("Смотреть чужой баланс — только админ."));
            return 0;
        }
        long balance = GluonStore.balanceOf(target.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal(
                        target.getGameProfile().getName() + ": " + GluonMath.format(balance))
                .withStyle(ChatFormatting.GOLD), false);
        EconomyNetwork.syncBalance(target);
        return 1;
    }

    private static int adjust(CommandContext<CommandSourceStack> ctx,
                              Collection<ServerPlayer> targets, double display, boolean grant) {
        if (targets.isEmpty()) return 0;
        long units = GluonMath.fromDisplay(display);
        int ok = 0;
        int skipped = 0;
        for (ServerPlayer target : targets) {
            boolean done = grant
                    ? GluonStore.credit(target.getUUID(), units, "admin grant")
                    : GluonStore.debit(target.getUUID(), units, "admin take");
            if (done) {
                ok++;
                EconomyNetwork.syncBalance(target);
                target.sendSystemMessage(Component.literal(
                                (grant ? "Вам начислено " : "У вас списано ") + GluonMath.format(units))
                        .withStyle(grant ? ChatFormatting.GOLD : ChatFormatting.RED));
            } else {
                skipped++;
            }
        }
        pushToCaller(ctx);
        if (ok > 0) {
            StringBuilder names = new StringBuilder();
            for (ServerPlayer target : targets) {
                if (names.length() > 0) names.append(", ");
                names.append(target.getGameProfile().getName());
            }
            com.coint.ui.discord.DiscordLog.admin(
                    grant ? "Админ-начисление" : "Админ-списание",
                    "Оператор: **" + ctx.getSource().getTextName() + "**\n"
                            + "Игрок: " + names + "\n"
                            + "Сумма: **" + GluonMath.format(units) + " G**");
        }
        final int done = ok;
        final int missed = skipped;
        ctx.getSource().sendSuccess(() -> Component.literal(
                        (grant ? "Начислено " : "Списано ") + GluonMath.format(units)
                                + ": " + done + " игр."
                                + (missed > 0 ? " Пропущено (нет средств): " + missed : ""))
                .withStyle(ChatFormatting.GOLD), true);
        return ok;
    }

    private static int priceEdit(CommandContext<CommandSourceStack> ctx, boolean set) {
        String raw = StringArgumentType.getString(ctx, "item").trim();
        String item = resolveItemId(ctx, raw);
        if (item == null) return 0;

        if (set) {
            long price = GluonMath.fromDisplay(DoubleArgumentType.getDouble(ctx, "price"));
            PriceRegistry.set(item, price, "command");
            pushToCaller(ctx);
            ctx.getSource().sendSuccess(() -> Component.literal(
                            "Цена " + item + " = " + GluonMath.format(price))
                    .withStyle(ChatFormatting.GOLD), true);
            return 1;
        }
        if (!PriceRegistry.remove(item)) {
            ctx.getSource().sendFailure(Component.literal("Цена для " + item + " не задана."));
            return 0;
        }
        pushToCaller(ctx);
        ctx.getSource().sendSuccess(() -> Component.literal("Цена " + item + " удалена")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    /** {@code hand} means the item in the main hand; otherwise a namespaced (or vanilla) item id. */
    private static String resolveItemId(CommandContext<CommandSourceStack> ctx, String raw) {
        if ("hand".equalsIgnoreCase(raw)) {
            ServerPlayer player = ctx.getSource().getPlayer();
            if (player == null || player.getMainHandItem().isEmpty()) {
                ctx.getSource().sendFailure(Component.literal("Возьми предмет в руку."));
                return null;
            }
            return ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem()).toString();
        }
        String id = raw.toLowerCase(Locale.ROOT);
        if (!id.contains(":")) id = "minecraft:" + id;
        if (ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)) == null) {
            ctx.getSource().sendFailure(Component.literal("Неизвестный предмет: " + id));
            return null;
        }
        return id;
    }

    private static int top(CommandContext<CommandSourceStack> ctx, int limit) {
        Map<UUID, Long> all = GluonStore.allBalances();
        List<Map.Entry<UUID, Long>> rows = new ArrayList<>(all.entrySet());
        rows.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        int count = Math.min(limit, rows.size());
        ctx.getSource().sendSuccess(() -> Component.literal("Топ балансов: " + count)
                .withStyle(ChatFormatting.GOLD), false);
        for (int i = 0; i < count; i++) {
            Map.Entry<UUID, Long> row = rows.get(i);
            int rank = i + 1;
            String name = nameOf(ctx, row.getKey());
            String money = GluonMath.format(row.getValue());
            ctx.getSource().sendSuccess(() -> Component.literal(
                            "  " + rank + ". " + name + " — " + money)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return count;
    }

    private static String nameOf(CommandContext<CommandSourceStack> ctx, UUID id) {
        ServerPlayer online = ctx.getSource().getServer().getPlayerList().getPlayer(id);
        if (online != null) return online.getGameProfile().getName();
        return ctx.getSource().getServer().getProfileCache() == null
                ? id.toString().substring(0, 8)
                : ctx.getSource().getServer().getProfileCache().get(id)
                .map(com.mojang.authlib.GameProfile::getName)
                .orElse(id.toString().substring(0, 8));
    }

    /** Refreshes the caller's own dashboard, if any, without a manual "Refresh" click. */
    private static void pushToCaller(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player != null && player.hasPermissions(2)) {
            EconomyNetwork.pushSnapshot(player);
        }
    }
}
