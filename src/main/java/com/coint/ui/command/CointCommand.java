package com.coint.ui.command;

import com.coint.ui.data.BpData;
import com.coint.integration.EconomyBridge;
import com.coint.ui.npc.NpcEntity;
import com.coint.ui.npc.NpcQuests;
import com.coint.ui.npc.NpcTiers;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * One admin entry point: every COINT command lives under {@code /coint}.
 *
 * <p>The UI/BP/NPC/quest/misc nodes are built here. Economy, price-calculator and cosmetics
 * nodes are attached reflectively, so this mod keeps working even if one of them is missing.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui")
public final class CointCommand {

    private CointCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralCommandNode<CommandSourceStack> root = event.getDispatcher().register(
                Commands.literal("coint")
                        .executes(CointUiCommand::open)
                        .then(admin(help()))
                        .then(admin(status()))
                        .then(admin(who()))
                        .then(admin(com.coint.ui.npc.NpcCommands.subtree()))
                        .then(admin(CointBpCommand.subtree()))
                        .then(admin(quest()))
                        .then(admin(title()))
                        .then(admin(notifyNode()))
                        .then(admin(contracts()))
                        .then(admin(com.coint.ui.command.CaseCommands.subtree()))
                        .then(admin(com.coint.ui.command.CaseCommands.aliasSubtree()))
                        .then(admin(com.coint.ui.command.HologramCommand.subtree()))
                        .then(admin(com.coint.ui.command.StructureCommand.subtree()))
                        .then(admin(com.coint.ui.command.StargateCommand.subtree()))
                        .then(admin(com.coint.ui.command.RecipeCommand.subtree()))
                        .then(admin(com.coint.ui.command.PollCommand.subtree()))
                        .then(admin(com.coint.ui.command.ReputationCommand.subtree()))
                        .then(admin(com.coint.ui.command.BoardCommand.subtree()))
                        .then(admin(com.coint.ui.command.CardCommand.subtree()))
                        .then(admin(com.coint.ui.command.PrivilegeCommand.subtree()))
                        .then(admin(com.coint.ui.metrics.MetricsCommand.subtree()))
                        .then(admin(com.coint.ui.discord.WebhookCommand.subtree()))
        );
        attach(root, "com.coint.economy.command.EconomyCommands", "cointSubtree");
        attach(root, "com.coint.economy.pricecalc.PriceCalcCommands", "cointSubtree");
        attach(root, "com.coint.cosmetics.command.CosmeticCommands", "cointSubtree");
    }

    /**
     * Admin-only subtree: players keep the bare {@code /coint} (opens the menu) and never see
     * these nodes in tab completion or /help. Player actions live under {@code /trade} and {@code /pay}.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> admin(
            LiteralArgumentBuilder<CommandSourceStack> node) {
        return node.requires(src -> src.hasPermission(2));
    }

    /* ------------------------------------------------------------------- help */

    private static LiteralArgumentBuilder<CommandSourceStack> help() {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal("help");
        node.executes(ctx -> {
            header(ctx, "COINT — команды (админ)");
            line(ctx, "Игрокам: /coint — меню, /trade <игрок>, /pay <игрок> <сумма>", "/coint");
            header(ctx, "Прогресс");
            line(ctx, "  /coint help npc      — контракты и NPC", "/coint help npc");
            line(ctx, "  /coint help bp       — боевой пропуск", "/coint help bp");
            line(ctx, "  /coint help quest    — задания и достижения", "/coint help quest");
            line(ctx, "  /coint help cases    — кейсы и награды", "/coint help cases");
            line(ctx, "  /coint help rep      — репутация", "/coint help rep");
            line(ctx, "  /coint help board    — табло и стенды", "/coint help board");
            line(ctx, "  /coint help card     — карточка игрока", "/coint help card");
            header(ctx, "Экономика и косметика");
            line(ctx, "  /coint help econ     — глюоны, цены, торгоматы", "/coint help econ");
            line(ctx, "  /coint help price    — калькулятор цен", "/coint help price");
            line(ctx, "  /coint help cos      — косметика", "/coint help cos");
            header(ctx, "Рецепты и постройки");
            line(ctx, "  /coint help recipe    — GT-рецепты мультиблоков", "/coint help recipe");
            line(ctx, "  /coint help stargate  — звёздные врата и гизмо", "/coint help stargate");
            line(ctx, "  /coint help structure — экспорт структур", "/coint help structure");
            line(ctx, "  /coint help hologram  — голограммы", "/coint help hologram");
            header(ctx, "Сервис");
            line(ctx, "  /coint help poll     — опросы", "/coint help poll");
            line(ctx, "  /coint help priv     — привилегии", "/coint help priv");
            line(ctx, "  /coint help webhook  — Discord-вебхуки", "/coint help webhook");
            line(ctx, "  /coint help misc     — статус, надписи, уведомления", "/coint help misc");
            return 1;
        });
        node.then(Commands.literal("npc").executes(ctx -> module(ctx, "npc")));
        node.then(Commands.literal("bp").executes(ctx -> module(ctx, "bp")));
        node.then(Commands.literal("econ").executes(ctx -> module(ctx, "econ")));
        node.then(Commands.literal("price").executes(ctx -> module(ctx, "price")));
        node.then(Commands.literal("cos").executes(ctx -> module(ctx, "cos")));
        node.then(Commands.literal("quest").executes(ctx -> module(ctx, "quest")));
        node.then(Commands.literal("cases").executes(ctx -> module(ctx, "cases")));
        node.then(Commands.literal("recipe").executes(ctx -> module(ctx, "recipe")));
        node.then(Commands.literal("stargate").executes(ctx -> module(ctx, "stargate")));
        node.then(Commands.literal("structure").executes(ctx -> module(ctx, "structure")));
        node.then(Commands.literal("hologram").executes(ctx -> module(ctx, "hologram")));
        node.then(Commands.literal("poll").executes(ctx -> module(ctx, "poll")));
        node.then(Commands.literal("rep").executes(ctx -> module(ctx, "rep")));
        node.then(Commands.literal("board").executes(ctx -> module(ctx, "board")));
        node.then(Commands.literal("card").executes(ctx -> module(ctx, "card")));
        node.then(Commands.literal("priv").executes(ctx -> module(ctx, "priv")));
        node.then(Commands.literal("webhook").executes(ctx -> module(ctx, "webhook")));
        node.then(Commands.literal("misc").executes(ctx -> module(ctx, "misc")));
        return node;
    }

    private static int module(CommandContext<CommandSourceStack> ctx, String module) {
        switch (module) {
            case "npc" -> {
                line(ctx, "NPC и ежедневные контракты", "/coint npc list");
                line(ctx, "/coint npc spawn <id> — поставить NPC с предметом из руки", "/coint npc spawn Engineer");
                line(ctx, "/coint npc statue <ник> [подпись] — статуя игрока; &-цвета во 2-й строке", "/coint npc statue Dayni &3Модератор");
                line(ctx, "/coint npc remove <id> — удалить", "/coint npc remove Engineer");
                line(ctx, "/coint npc list — все NPC и координаты", "/coint npc list");
                line(ctx, "/coint npc tp <id> — телепорт к NPC", "/coint npc tp Engineer");
                line(ctx, "/coint npc reset [игрок|@a] [npc] — сбросить доски", "/coint npc reset @a");
            }
            case "bp" -> {
                line(ctx, "Боевой пропуск", "/coint bp set 50");
                line(ctx, "/coint bp set <lvl> [игрок|@a] — выставить уровень", "/coint bp set 50");
                line(ctx, "/coint bp add <n> [игрок|@a] — прибавить уровни", "/coint bp add 5");
                line(ctx, "/coint bp reset [игрок|@a] — полный сброс", "/coint bp reset @a");
                line(ctx, "/coint bp premium <on|off> [игрок|@a] — премиум-трек", "/coint bp premium on");
                line(ctx, "/coint bp award <lvl> [игрок|@a] [premium] [force] — повторно выдать награду уровня", "/coint bp award 30");
                line(ctx, "/coint bp unclaim <lvl> [игрок|@a] [premium] — снять отметку «получено»", "/coint bp unclaim 30");
                line(ctx, "/coint bp exp <n> [игрок|@a] — выдать XP", "/coint bp exp 1000");
                line(ctx, "/coint bp slot <free|prem> <lvl> <amount> — глюоны в награду уровня", "/coint bp slot free 10 100");
                line(ctx, "/coint bp pool <free|prem> — прочитать сундук перед тобой как пул наград", "/coint bp pool free");
                line(ctx, "/coint bp editor — графический редактор БП (2 трека, дата, предметы/кейсы/валюта/косметика)", "/coint bp editor");
            }
            case "econ" -> {
                line(ctx, "Экономика глюонов", "/coint econ balance");
                line(ctx, "/coint econ grant <сумма> [игрок|@a] — начислить глюоны", "/coint econ grant 100");
                line(ctx, "/coint econ take <сумма> [игрок|@a] — списать глюоны", "/coint econ take 100");
                line(ctx, "/coint econ balance [игрок] — показать баланс", "/coint econ balance");
                line(ctx, "/coint econ price set <item|hand> <цена> — задать ручную цену", "/coint econ price set hand 12.5");
                line(ctx, "/coint econ price remove <item|hand> — убрать ручную цену", "/coint econ price remove hand");
                line(ctx, "/coint econ terminal remove <игрок> — удалить торгомат и его лоты", "/coint econ terminal remove Steve");
                line(ctx, "/coint econ top [n] — богатейшие игроки", "/coint econ top 10");
            }
            case "price" -> {
                line(ctx, "Калькулятор цен (COINT Economy)", "/coint price status");
                line(ctx, "/coint price status — состояние расчёта", "/coint price status");
                line(ctx, "/coint price reload — пересчитать", "/coint price reload");
                line(ctx, "/coint price calc — запустить расчёт", "/coint price calc");
                line(ctx, "/coint price clear — очистить кэш", "/coint price clear");
                line(ctx, "/coint price tooltip — вкл/выкл подсказку и клавиши P/O", "/coint price tooltip");
                line(ctx, "Клавиши: P — рассчитать, O (Щ) — минимальная цена", "");
                line(ctx, "/coint price blacklist <item|hand> — редактор исключений", "/coint price blacklist hand");
                line(ctx, "/coint price system <on|off> — вкл/выкл расчёт", "/coint price system on");
                line(ctx, "/coint price base tag|item|fluid <id> <цена> — базовая цена", "/coint price base tag minecraft:planks 0.05");
            }
            case "cos" -> {
                line(ctx, "Косметика", "/coint cos list");
                line(ctx, "/coint cos list — все предметы", "/coint cos list");
                line(ctx, "/coint cos available [игрок] — доступное игроку", "/coint cos available");
                line(ctx, "/coint cos give <игрок|@a> <id> — выдать косметику", "/coint cos give Steve hat_party");
                line(ctx, "/coint cos take <игрок|@a> <id> — забрать косметику", "/coint cos take Steve hat_party");
                line(ctx, "/coint cos wear <игрок> <id> — надеть принудительно", "/coint cos wear Steve hat_party");
                line(ctx, "/coint cos tune <id> <значения> — отладка смещений", "/coint cos tune robot_valera 0 0 0");
                line(ctx, "/coint cos debug — отладочный вывод", "/coint cos debug");
            }
            case "quest" -> {
                line(ctx, "Ежедневные и недельные задания", "/coint quest reset daily");
                line(ctx, "/coint quest reset daily [игрок|@a] — сбросить ежедневные", "/coint quest reset daily @a");
                line(ctx, "/coint quest reset weekly [игрок|@a] — сбросить недельные", "/coint quest reset weekly @a");
                line(ctx, "/coint quest achievements <игрок|@a> — сброс достижений", "/coint quest achievements @a");
            }
            case "misc" -> {
                line(ctx, "Прочее", "/coint status");
                line(ctx, "/coint status — версии, протоколы, экономика", "/coint status");
                line(ctx, "/coint who [игрок] — карточка игрока", "/coint who");
                line(ctx, "/coint title set <текст> — надпись над головой", "/coint title set МЕТКА");
                line(ctx, "/coint title remove — убрать ближайшую", "/coint title remove");
                line(ctx, "/coint notify <игрок|@a> <текст> — уведомление игрокам", "/coint notify @a Привет");
                line(ctx, "/coint contracts — админ-редактор пула контрактов", "/coint contracts");
                line(ctx, "/trade <игрок> - запрос обмена", "/trade Steve");
                line(ctx, "/pay <игрок> <сумма> — перевод глюонов (короткий алиас)", "/pay Steve 10");
                line(ctx, "/trade <игрок> — запрос обмена (короткий алиас)", "/trade Steve");
            }
            case "cases" -> {
                line(ctx, "Кейсы и награды", "/coint cases");
                line(ctx, "/coint cases — список кейсов", "/coint cases");
                line(ctx, "/coint cases give <игрок> <id> [кол-во] — выдать", "/coint cases give Steve scrap");
                line(ctx, "/coint cases take <игрок> <id> [кол-во] — забрать", "/coint cases take Steve scrap");
                line(ctx, "/coint cases create <название> <арт> — новая карточка", "/coint cases create Мой куб mycase");
                line(ctx, "/coint cases remove <id> — удалить", "/coint cases remove mycase");
                line(ctx, "/coint cases inspect <id> — NBT и содержимое", "/coint cases inspect scrap");
                line(ctx, "/coint cases dump <id> — выложить пул в сундук перед тобой",
                        "/coint cases dump scrap");
                line(ctx, "/coint cases import <id> — собрать пул из сундука", "/coint cases import scrap");
                line(ctx, "/coint cases editor — графический редактор кейсов (привилегии/косметика/предметы)", "/coint cases editor");
                line(ctx, "/coint cases export [all|<id>] — выгрузить JSON", "/coint cases export all");
                line(ctx, "/coint cases reload — перечитать cases.json", "/coint cases reload");
                line(ctx, "/coint metrics — статистика покупок BP и кейсов (OP)", "/coint metrics");
                line(ctx, "/coint case give_daily|reset_daily <игрок> — ежедневный кейс",
                        "/coint case give_daily Steve");
            }
            case "recipe" -> {
                line(ctx, "GT-рецепты мультиблоков", "/coint recipe types");
                line(ctx, "/coint recipe types — типы, индекс, машины", "/coint recipe types");
                line(ctx, "/coint recipe list — загруженные рецепты", "/coint recipe list");
                line(ctx, "/coint recipe check — проверка JSON и ошибок", "/coint recipe check");
                line(ctx, "/coint recipe dump [id] — выгрузить JSON в файл", "/coint recipe dump");
                line(ctx, "/coint recipe reload — перечитать (машинам нужен рестарт)", "/coint recipe reload");
                line(ctx, "/coint recipe editor — редактор COINT-рецептов", "/coint recipe editor");
                line(ctx, "/coint recipe gteditor — редактор GT/GTO-рецептов", "/coint recipe gteditor");
            }
            case "stargate" -> {
                line(ctx, "Звёздные врата", "/coint stargate gizmo");
                line(ctx, "/coint stargate gizmo [show] — показать гизмо", "/coint stargate gizmo");
                line(ctx, "/coint stargate gizmo reset — сбросить настройки", "/coint stargate gizmo reset");
                line(ctx, "/coint stargate gizmo scale <v> — масштаб", "/coint stargate gizmo scale 0.95");
                line(ctx, "/coint stargate gizmo offset <x> <y> <z> — смещение", "/coint stargate gizmo offset 0.5 0 0.5");
                line(ctx, "/coint stargate gizmo rotate <yaw> <pitch> — поворот", "/coint stargate gizmo rotate 180 0");
                line(ctx, "/coint stargate gizmo ringtop <units> — верх кольца", "/coint stargate gizmo ringtop 109");
            }
            case "structure" -> {
                line(ctx, "Экспорт структур", "/coint structure export");
                line(ctx, "/coint structure export — выделение WorldEdit → JSON", "/coint structure export");
                line(ctx, "/coint structure export <from> <to> — по координатам", "/coint structure export ~ ~ ~ ~10 ~5 ~10");
            }
            case "hologram" -> {
                line(ctx, "Голограммы", "/coint hologram moon");
                line(ctx, "/coint hologram moon [scale] — голограмма Луны", "/coint hologram moon 0.15");
                line(ctx, "/coint hologram remove — убрать ближайшую", "/coint hologram remove");
                line(ctx, "/coint hologram remove all — убрать все", "/coint hologram remove all");
            }
            case "poll" -> {
                line(ctx, "Опросы", "/coint poll");
                line(ctx, "/coint poll — список опросов", "/coint poll");
                line(ctx, "/coint poll new <id> <заголовок> — создать", "/coint poll new vote1 Новый опрос");
                line(ctx, "/coint poll add <id> <вариант> — добавить вариант", "/coint poll add vote1 Да");
                line(ctx, "/coint poll desc <id> <текст> — описание", "/coint poll desc vote1 Подробности");
                line(ctx, "/coint poll mode <id> single|multi — режим", "/coint poll mode vote1 single");
                line(ctx, "/coint poll open|close <id> — открыть/закрыть", "/coint poll open vote1");
                line(ctx, "/coint poll results <id> — результаты", "/coint poll results vote1");
                line(ctx, "/coint poll export <id> — выгрузить", "/coint poll export vote1");
                line(ctx, "/coint poll builder — GUI-редактор", "/coint poll builder");
                line(ctx, "/coint poll reload — перечитать опросы", "/coint poll reload");
            }
            case "rep" -> {
                line(ctx, "Репутация", "/coint rep");
                line(ctx, "/coint rep rate <token> up|down — оценить игрока", "/coint rep rate token up");
                line(ctx, "/coint rep show [игрок] — показать репутацию", "/coint rep show");
                line(ctx, "/coint rep top — топ игроков", "/coint rep top");
                line(ctx, "/coint rep reset <игрок> — сбросить", "/coint rep reset Steve");
            }
            case "board" -> {
                line(ctx, "Табло и стенды", "/coint board list");
                line(ctx, "/coint board list — все табло", "/coint board list");
                line(ctx, "/coint board place <тип> — поставить перед собой", "/coint board place top");
                line(ctx, "/coint board trio [угол] [дистанция] — три табло", "/coint board trio 0 6");
                line(ctx, "/coint board remove — убрать ближайшее", "/coint board remove");
                line(ctx, "/coint board clear — убрать все", "/coint board clear");
                line(ctx, "/coint board refresh — обновить данные", "/coint board refresh");
            }
            case "card" -> {
                line(ctx, "Карточка игрока", "/coint card");
                line(ctx, "/coint card <игрок> — открыть карточку", "/coint card Steve");
            }
            case "priv" -> {
                line(ctx, "Привилегии (LuckPerms)", "/coint priv list");
                line(ctx, "/coint priv list — текущие привязки", "/coint priv list");
                line(ctx, "/coint priv set <игрок> <группа> — выдать группу", "/coint priv set Steve vip");
                line(ctx, "/coint priv clear <игрок> — снять привязку", "/coint priv clear Steve");
            }
            case "webhook" -> {
                line(ctx, "Discord-вебхуки", "/coint webhook list");
                line(ctx, "/coint webhook list — настроенные каналы", "/coint webhook list");
                line(ctx, "/coint webhook set <id> <url> — задать URL", "/coint webhook set chat https://discord.com/api/webhooks/...");
                line(ctx, "/coint webhook test <id> — тестовое сообщение", "/coint webhook test chat");
                line(ctx, "/coint webhook info — справка по каналам", "/coint webhook info");
                line(ctx, "/coint webhook remove <id> — удалить", "/coint webhook remove chat");
            }
            default -> {
                return 0;
            }
        }
        return 1;
    }

    private static void header(CommandContext<CommandSourceStack> ctx, String text) {
        ctx.getSource().sendSuccess(
                () -> Component.literal(text).withStyle(ChatFormatting.GOLD), false);
    }

    private static void line(CommandContext<CommandSourceStack> ctx, String text, String suggest) {
        Component component = Component.literal(text).withStyle(style -> style
                .withColor(ChatFormatting.GRAY)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, suggest))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.literal("Подставить: " + suggest))));
        ctx.getSource().sendSuccess(() -> component, false);
    }

    /* ----------------------------------------------------------------- status */

    private static LiteralArgumentBuilder<CommandSourceStack> status() {
        return Commands.literal("status").executes(ctx -> {
            CommandSourceStack source = ctx.getSource();
            source.sendSuccess(() -> Component.literal("COINT — статус")
                    .withStyle(ChatFormatting.GOLD), false);
            source.sendSuccess(() -> Component.literal("  UI: " + version("coint_ui")
                            + "   Economy: " + version("coint_economy")
                            + "   Cosmetics: " + version("coint_cosmetics"))
                    .withStyle(ChatFormatting.GRAY), false);
            source.sendSuccess(() -> Component.literal("  Протоколы — UI: " + protocolOf("com.coint.ui.network.BpNetwork")
                            + ", NPC: " + protocolOf("com.coint.ui.network.NpcNetwork")
                            + ", Economy: " + protocolOf("com.coint.economy.network.EconomyNetwork")
                            + ", Cosmetics: " + protocolOf("com.coint.cosmetics.network.CosmeticNetwork"))
                    .withStyle(ChatFormatting.GRAY), false);

            String mode = "недоступна";
            String prices = "—";
            if (EconomyBridge.available()) {
                try {
                    Class<?> cfg = Class.forName("com.coint.economy.economy.EconomyConfig");
                    boolean flat = (boolean) cfg.getMethod("flatMode").invoke(null);
                    mode = flat ? "flat" : "computed";
                    Class<?> registry = Class.forName("com.coint.economy.economy.PriceRegistry");
                    prices = String.valueOf(registry.getMethod("size").invoke(null));
                } catch (Throwable ignored) {
                    mode = "ошибка";
                }
            }
            final String modeText = mode;
            final String priceText = prices;
            source.sendSuccess(() -> Component.literal("  Экономика: " + modeText
                            + ", цен: " + priceText)
                    .withStyle(ChatFormatting.GRAY), false);

            int npc = 0;
            for (ServerLevel level : source.getServer().getAllLevels()) {
                for (Entity entity : level.getEntities().getAll()) {
                    if (entity instanceof NpcEntity) npc++;
                }
            }
            final int npcCount = npc;
            source.sendSuccess(() -> Component.literal("  NPC: " + npcCount
                            + ", онлайн: " + source.getServer().getPlayerList().getPlayerCount())
                    .withStyle(ChatFormatting.GRAY), false);
            return 1;
        });
    }

    private static String version(String modId) {
        return ModList.get().getModContainerById(modId)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("—");
    }

    private static String protocolOf(String className) {
        try {
            Field field = Class.forName(className).getDeclaredField("PROTOCOL");
            field.setAccessible(true);
            return String.valueOf(field.get(null));
        } catch (Throwable ignored) {
            return "—";
        }
    }

    /* -------------------------------------------------------------------- who */

    private static LiteralArgumentBuilder<CommandSourceStack> who() {
        return Commands.literal("who")
                .executes(ctx -> who(ctx, ctx.getSource().getPlayer()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> who(ctx, EntityArgument.getPlayer(ctx, "player"))));
    }

    private static int who(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("Укажи игрока."));
            return 0;
        }
        ServerPlayer sender = ctx.getSource().getPlayer();
        if (sender != null && sender != target && !ctx.getSource().hasPermission(2)) {
            ctx.getSource().sendFailure(Component.literal("Смотреть чужие карточки — только админ."));
            return 0;
        }
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.literal("Игрок: " + target.getGameProfile().getName()
                        + "  (" + target.getUUID() + ")")
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal("  Баланс: " + money(EconomyBridge.balance(target.getUUID()))
                        + "   Эпоха: " + NpcTiers.name(NpcTiers.of(target)))
                .withStyle(ChatFormatting.GRAY), false);
        source.sendSuccess(() -> Component.literal("  БП: уровень " + BpData.getLevel(target)
                        + (BpData.isPremium(target) ? " (premium)" : "")
                        + ", XP " + BpData.getXp(target))
                .withStyle(ChatFormatting.GRAY), false);
        source.sendSuccess(() -> Component.literal("  Контрактов сдано сегодня: "
                        + NpcQuests.doneToday(target))
                .withStyle(ChatFormatting.GRAY), false);
        source.sendSuccess(() -> Component.literal("  Мир: " + target.level().dimension().location()
                        + "  " + target.blockPosition().getX() + " "
                        + target.blockPosition().getY() + " "
                        + target.blockPosition().getZ())
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static String money(long units) {
        return String.format(Locale.ROOT, "%,.3f G", units / 1000.0D).replace(',', ' ');
    }

    /* ------------------------------------------------------------------ quest */

    private static LiteralArgumentBuilder<CommandSourceStack> quest() {
        LiteralArgumentBuilder<CommandSourceStack> reset = Commands.literal("reset")
                .then(Commands.literal("daily")
                        .executes(ctx -> resetQuests(ctx, true, self(ctx)))
                        .then(players("players", ctx -> resetQuests(ctx, true, players(ctx)))))
                .then(Commands.literal("weekly")
                        .executes(ctx -> resetQuests(ctx, false, self(ctx)))
                        .then(players("players", ctx -> resetQuests(ctx, false, players(ctx)))));

        return Commands.literal("quest")
                .requires(src -> src.hasPermission(2))
                .then(reset)
                .then(Commands.literal("achievements")
                        .executes(ctx -> resetAchievements(ctx, self(ctx)))
                        .then(players("players", ctx -> resetAchievements(ctx, players(ctx)))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> players(
            String name, CommandRunner run) {
        return Commands.argument(name, EntityArgument.players())
                .executes(ctx -> run.run(ctx));
    }

    private interface CommandRunner {
        int run(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException;
    }

    private static Collection<ServerPlayer> players(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return EntityArgument.getPlayers(ctx, "players");
    }

    private static Collection<ServerPlayer> self(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("Укажи игроков (@a) или запусти от игрока."));
            return List.of();
        }
        return List.of(player);
    }

    private static int resetQuests(CommandContext<CommandSourceStack> ctx, boolean daily,
                                   Collection<ServerPlayer> targets) {
        if (targets.isEmpty()) return 0;
        for (ServerPlayer target : targets) {
            if (daily) com.coint.ui.data.Quests.resetDaily(target);
            else com.coint.ui.data.Quests.resetWeekly(target);
            com.coint.ui.network.BpNetwork.sendQuests(target);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                        (daily ? "Ежедневные" : "Недельные") + " задания сброшены: "
                                + targets.size() + " игр.")
                .withStyle(ChatFormatting.GOLD), false);
        return targets.size();
    }

    private static int resetAchievements(CommandContext<CommandSourceStack> ctx,
                                         Collection<ServerPlayer> targets) {
        if (targets.isEmpty()) return 0;
        for (ServerPlayer target : targets) {
            com.coint.ui.data.Achievements.reset(target);
            com.coint.ui.network.BpNetwork.sendAchievements(target);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "Достижения сброшены: " + targets.size() + " игр.")
                .withStyle(ChatFormatting.GOLD), false);
        return targets.size();
    }

    /* ------------------------------------------------------------ title/notify */

    private static LiteralArgumentBuilder<CommandSourceStack> title() {
        return Commands.literal("title")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("set")
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(CointUiCommand::setTitle)))
                .then(Commands.literal("remove")
                        .executes(CointUiCommand::removeTitle));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> notifyNode() {
        return Commands.literal("notify")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    Collection<ServerPlayer> targets =
                                            EntityArgument.getPlayers(ctx, "players");
                                    String text = StringArgumentType.getString(ctx, "text");
                                    for (ServerPlayer target : targets) {
                                        com.coint.ui.network.BpNetwork.notify(target, text);
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "Уведомление отправлено: " + targets.size() + " игр.")
                                            .withStyle(ChatFormatting.GOLD), false);
                                    return targets.size();
                                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> contracts() {
        return Commands.literal("contracts")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayer();
                    if (player == null) {
                        ctx.getSource().sendFailure(Component.literal("Только для игрока."));
                        return 0;
                    }
                    com.coint.ui.network.NpcNetwork.requestAdmin();
                    return 1;
                })
                .then(Commands.literal("reload")
                        .executes(ctx -> {
                            com.coint.ui.npc.ContractStore.reload();
                            com.coint.ui.npc.NpcQuests.resetAllOnline(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Пул контрактов перечитан, доски пересобраны.")
                                    .withStyle(ChatFormatting.GOLD), true);
                            return 1;
                        }));
    }

    /* ---------------------------------------------------------------- attach */

    private static void attach(LiteralCommandNode<CommandSourceStack> root,
                               String className, String methodName) {
        try {
            Method method = Class.forName(className).getMethod(methodName);
            Object node = method.invoke(null);
            if (node instanceof CommandNode<?> commandNode) {
                @SuppressWarnings("unchecked")
                CommandNode<CommandSourceStack> child = (CommandNode<CommandSourceStack>) commandNode;
                // External module subtree: re-parent it under an OP-only wrapper so normal
                // players do not see economy/price/cosmetics commands in /coint completion.
                LiteralArgumentBuilder<CommandSourceStack> wrapper = Commands.literal(child.getName())
                        .requires(src -> src.hasPermission(2));
                if (child.getCommand() != null) {
                    wrapper.executes(child.getCommand());
                }
                for (CommandNode<CommandSourceStack> grandChild : child.getChildren()) {
                    wrapper.then(grandChild);
                }
                root.addChild(wrapper.build());
            }
        } catch (ClassNotFoundException ignored) {
            // Module not installed: the rest of the tree still works.
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[COINT] cannot attach command node {}#{}: {}",
                    className, methodName, t.toString());
        }
    }
}
