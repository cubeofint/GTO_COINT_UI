package com.coint.ui.command;

import com.coint.ui.polls.Poll;
import com.coint.ui.polls.PollStore;
import com.coint.ui.polls.PollVotes;
import com.coint.ui.polls.Polls;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Admin subtree: {@code /coint poll ...}. The full builder also lives in the menu (OP 2). */
public final class PollCommand {
    private PollCommand() {}

    private static final SuggestionProvider<CommandSourceStack> IDS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(
                    PollStore.all().stream().map(poll -> poll.cleanId()).filter(id -> !id.isEmpty()).toList(),
                    builder);

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        LiteralArgumentBuilder<CommandSourceStack> poll =
                Commands.literal("poll").requires(src -> src.hasPermission(2));

        poll.executes(PollCommand::list)
                .then(Commands.literal("list").executes(PollCommand::list))
                .then(Commands.literal("new")
                        .then(id()
                                .then(Commands.argument("title", StringArgumentType.greedyString())
                                        .executes(PollCommand::create))))
                .then(Commands.literal("add")
                        .then(id()
                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                        .executes(PollCommand::addOption))))
                .then(Commands.literal("desc")
                        .then(id()
                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                        .executes(PollCommand::setDescription))))
                .then(Commands.literal("mode")
                        .then(id()
                                .then(Commands.literal("single")
                                        .executes(ctx -> setMode(ctx, false)))
                                .then(Commands.literal("multi")
                                        .executes(ctx -> setMode(ctx, true)))))
                .then(Commands.literal("flag")
                        .then(id()
                                .then(Commands.literal("anonymous").executes(ctx -> flag(ctx, "anonymous")))
                                .then(Commands.literal("live").executes(ctx -> flag(ctx, "live")))
                                .then(Commands.literal("change").executes(ctx -> flag(ctx, "change")))))
                .then(Commands.literal("audience")
                        .then(id()
                                .then(Commands.literal("all").executes(ctx -> audience(ctx, "all")))
                                .then(Commands.literal("premium").executes(ctx -> audience(ctx, "premium")))))
                .then(Commands.literal("time")
                        .then(id()
                                .then(Commands.argument("minutes", IntegerArgumentType.integer(0, 60 * 24 * 30))
                                        .executes(PollCommand::setTime))))
                .then(Commands.literal("open").then(id().executes(PollCommand::open)))
                .then(Commands.literal("close").then(id().executes(PollCommand::close)))
                .then(Commands.literal("delete").then(id().executes(PollCommand::delete)))
                .then(Commands.literal("results").then(id().executes(PollCommand::results)))
                .then(Commands.literal("export").then(id().executes(PollCommand::export)))
                .then(Commands.literal("builder").executes(PollCommand::builder))
                .then(Commands.literal("reload").executes(PollCommand::reload));
        return poll;
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> id() {
        return Commands.argument("id", StringArgumentType.word()).suggests(IDS);
    }

    private static Poll poll(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id");
        Poll poll = PollStore.byId(id);
        if (poll == null) {
            ctx.getSource().sendFailure(Component.literal("Опрос не найден: " + id)
                    .withStyle(ChatFormatting.RED));
        }
        return poll;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        List<Poll> polls = PollStore.all();
        if (polls.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "Опросов нет. /coint poll new <id> <вопрос>"), false);
            return 1;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Опросы (" + polls.size() + "):")
                .withStyle(ChatFormatting.GOLD), false);
        for (Poll poll : polls) {
            String meta = poll.open ? "ИДЁТ" : "ЗАКРЫТ";
            String flags = (poll.multi ? " multi" : "") + (poll.anonymous ? " anon" : "")
                    + (poll.live ? " live" : "") + (poll.changeable ? " change" : "");
            ctx.getSource().sendSuccess(() -> Component.literal(" " + poll.cleanId() + " [" + meta + "] "
                    + poll.cleanTitle() + " · " + poll.cleanOptions().size() + " вар."
                    + (poll.premiumOnly() ? " · premium" : "") + flags), false);
        }
        return 1;
    }

    private static int create(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id").toLowerCase(Locale.ROOT);
        String title = StringArgumentType.getString(ctx, "title");
        if (!id.matches("[a-z0-9_\\-]{2,32}")) {
            ctx.getSource().sendFailure(Component.literal(
                    "id: только a-z, 0-9, _ и -, 2-32 символа."));
            return 0;
        }
        if (PollStore.byId(id) != null) {
            ctx.getSource().sendFailure(Component.literal("Такой опрос уже есть."));
            return 0;
        }
        Poll poll = Polls.create(id, title);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Создан черновик " + poll.cleanId() + ". Добавь варианты: "
                        + "/coint poll add " + poll.cleanId() + " <текст>"), true);
        return 1;
    }

    private static int addOption(CommandContext<CommandSourceStack> ctx) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        String text = StringArgumentType.getString(ctx, "text");
        if (!Polls.addOption(poll, text)) {
            ctx.getSource().sendFailure(Component.literal(
                    "Не добавлено: пустой вариант или уже 8 штук."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Добавлен вариант: " + text.trim()), true);
        return 1;
    }

    private static int setDescription(CommandContext<CommandSourceStack> ctx) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        poll.description = StringArgumentType.getString(ctx, "text").trim();
        PollStore.touch();
        ctx.getSource().sendSuccess(() -> Component.literal("Описание обновлено."), true);
        return 1;
    }

    private static int setMode(CommandContext<CommandSourceStack> ctx, boolean multi) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        Polls.setMode(poll, multi);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Режим: " + (multi ? "несколько ответов" : "один ответ")), true);
        return 1;
    }

    private static int flag(CommandContext<CommandSourceStack> ctx, String flag) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        Polls.toggleFlag(poll, flag);
        boolean value = switch (flag) {
            case "anonymous" -> poll.anonymous;
            case "live" -> poll.live;
            default -> poll.changeable;
        };
        ctx.getSource().sendSuccess(() -> Component.literal(flag + ": " + (value ? "вкл" : "выкл")), true);
        return 1;
    }

    private static int audience(CommandContext<CommandSourceStack> ctx, String audience) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        Polls.setAudience(poll, audience);
        ctx.getSource().sendSuccess(() -> Component.literal("Аудитория: " + audience), true);
        return 1;
    }

    private static int setTime(CommandContext<CommandSourceStack> ctx) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        int minutes = IntegerArgumentType.getInteger(ctx, "minutes");
        Polls.applyDuration(poll, minutes);
        ctx.getSource().sendSuccess(() -> Component.literal(minutes <= 0
                ? "Дедлайн убран." : "Дедлайн: " + minutes + " мин."), true);
        return 1;
    }

    private static int open(CommandContext<CommandSourceStack> ctx) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        MinecraftServer server = ctx.getSource().getServer();
        if (!Polls.open(poll, server, true)) {
            ctx.getSource().sendFailure(Component.literal(
                    "Не открыто: нужен вопрос и минимум два варианта (или уже открыто)."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Опрос открыт: " + poll.cleanTitle()), true);
        return 1;
    }

    private static int close(CommandContext<CommandSourceStack> ctx) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        MinecraftServer server = ctx.getSource().getServer();
        if (!Polls.close(poll, server, true)) {
            ctx.getSource().sendFailure(Component.literal("Опрос уже закрыт."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Опрос закрыт: " + poll.cleanTitle()), true);
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> ctx) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        String id = poll.cleanId();
        PollStore.remove(id);
        MinecraftServer server = ctx.getSource().getServer();
        if (server != null) PollVotes.get(server).dropPoll(id);
        Polls.broadcast(server);
        ctx.getSource().sendSuccess(() -> Component.literal("Опрос удалён: " + id), true);
        return 1;
    }

    private static int results(CommandContext<CommandSourceStack> ctx) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        for (String line : Polls.resultLines(poll, ctx.getSource().getServer())) {
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    private static int export(CommandContext<CommandSourceStack> ctx) {
        Poll poll = poll(ctx);
        if (poll == null) return 0;
        Path path = Polls.export(poll, ctx.getSource().getServer());
        if (path == null) {
            ctx.getSource().sendFailure(Component.literal("Не удалось записать CSV."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("CSV: " + path), true);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        PollStore.reload();
        Polls.broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "polls.json перечитан: " + PollStore.all().size() + " опрос(ов)."), true);
        return 1;
    }

    /** Opens the COINT menu and the in-game constructor for an operator. */
    private static int builder(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Команда доступна только игроку."));
            return 0;
        }
        com.coint.ui.network.BpNetwork.openUi(player);
        com.coint.ui.network.PollNetwork.openBuilder(player);
        ctx.getSource().sendSuccess(() -> Component.literal("Конструктор опросов открыт."), false);
        return 1;
    }
}
