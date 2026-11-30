package com.coint.ui.discord;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * {@code /coint webhook ...} — server-only administration of Discord log webhooks.
 *
 * <p>Available on a dedicated server only, for operators (permission level 4). The URL is
 * accepted once and never echoed back: every response shows a masked form.</p>
 */
public final class WebhookCommand {

    private WebhookCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("webhook")
                .requires(src -> src.getServer() != null && src.hasPermission(4))
                .executes(WebhookCommand::help)
                .then(Commands.literal("set")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(WebhookStore.KNOWN_IDS, builder))
                                .then(Commands.argument("url", StringArgumentType.greedyString())
                                        .executes(WebhookCommand::set))))
                .then(Commands.literal("list").executes(WebhookCommand::list))
                .then(Commands.literal("test")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(WebhookStore.KNOWN_IDS, builder))
                                .executes(WebhookCommand::test)))
                .then(Commands.literal("info")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(WebhookStore.KNOWN_IDS, builder))
                                .executes(WebhookCommand::info)))
                .then(Commands.literal("remove")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(WebhookStore.KNOWN_IDS, builder))
                                .executes(WebhookCommand::remove)));
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        line(ctx, "/coint webhook set <id> <url> — сохранить вебхук (только на сервере)");
        line(ctx, "/coint webhook list — что настроено (маска, имя канала)");
        line(ctx, "/coint webhook test <id> — отправить тестовое сообщение");
        line(ctx, "/coint webhook info <id> — перечитать имя и канал из Discord");
        line(ctx, "/coint webhook remove <id> — убрать из конфига (вебхук в Discord остаётся)");
        line(ctx, "id: economy, trade, cosmetic, quests, admin");
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id");
        String url = StringArgumentType.getString(ctx, "url");
        try {
            WebhookStore.Hook hook = WebhookStore.set(id, url);
            success(ctx, "✅ " + hookName(id) + " сохранён: " + hook.masked());

            // Metadata is fetched off-thread: Discord may be slow and the server tick must not wait.
            Thread thread = new Thread(() -> {
                WebhookStore.Meta meta = DiscordNotifier.info(url);
                if (meta != null) {
                    WebhookStore.updateMeta(id, meta);
                }
            }, "coint-webhook-meta");
            thread.setDaemon(true);
            thread.start();
        } catch (IllegalArgumentException e) {
            failure(ctx, "❌ " + e.getMessage());
            return 0;
        } catch (Exception e) {
            failure(ctx, "❌ не сохранил: " + e.getClass().getSimpleName());
            return 0;
        }
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        List<String> ids = WebhookStore.configuredIds();
        if (ids.isEmpty()) {
            line(ctx, "вебхуки не настроены: /coint webhook set economy <url>");
            return 1;
        }
        for (String id : ids) {
            WebhookStore.Hook hook = WebhookStore.get(id);
            if (!hook.configured()) {
                line(ctx, hookName(id) + " — пусто");
                continue;
            }
            line(ctx, hookName(id) + "  " + hook.masked()
                    + "  «" + hook.label() + "»"
                    + (hook.channelId().isBlank() ? "" : "  #" + hook.channelId()));
        }
        return 1;
    }

    private static int test(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id");
        WebhookStore.Hook hook = WebhookStore.get(id);
        if (!hook.configured()) {
            failure(ctx, "❌ " + hookName(id) + " не настроен");
            return 0;
        }
        DiscordNotifier.Result result = DiscordNotifier.test(hook.url(), id);
        if (result.ok()) {
            success(ctx, "✅ тест отправлен в " + hookName(id) + " (" + result.status() + ")");
        } else {
            failure(ctx, "❌ " + hookName(id) + ": " + result.detail());
        }
        return result.ok() ? 1 : 0;
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id");
        WebhookStore.Hook hook = WebhookStore.get(id);
        if (!hook.configured()) {
            failure(ctx, "❌ " + hookName(id) + " не настроен");
            return 0;
        }
        WebhookStore.Meta meta = DiscordNotifier.info(hook.url());
        if (meta == null) {
            failure(ctx, "❌ Discord не ответил по " + hookName(id));
            return 0;
        }
        WebhookStore.Hook updated = WebhookStore.updateMeta(id, meta);
        success(ctx, "✅ " + hookName(id) + ": «" + updated.label() + "»"
                + (updated.channelId().isBlank() ? "" : "  #" + updated.channelId()));
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id");
        if (!WebhookStore.remove(id)) {
            failure(ctx, "❌ " + hookName(id) + " и так не настроен");
            return 0;
        }
        success(ctx, "✅ " + hookName(id) + " убран из конфига (вебхук в Discord остался)");
        return 1;
    }

    private static String hookName(String id) {
        return switch (id) {
            case "economy" -> "economy-logs";
            case "trade" -> "trade-logs";
            case "cosmetic" -> "cosmetic-logs";
            case "quests" -> "quests-achieves-npc-logs";
            case "admin" -> "admin-logs";
            default -> id;
        };
    }

    private static void line(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GRAY), false);
    }

    private static void success(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GREEN), false);
    }

    private static void failure(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendFailure(Component.literal(text).withStyle(ChatFormatting.RED));
    }
}
