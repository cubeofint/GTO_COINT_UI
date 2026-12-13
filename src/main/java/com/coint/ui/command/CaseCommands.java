package com.coint.ui.command;

import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.cases.CaseInventory;
import com.coint.ui.network.CaseNetwork;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** {@code /coint cases ...} — temporary local inventory while the website API is being built. */
public final class CaseCommands {
    private CaseCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> subtree() {
        return Commands.literal("cases")
                .requires(src -> src.hasPermission(2))
                .executes(CaseCommands::list)
                .then(Commands.literal("list").executes(CaseCommands::list))
                .then(Commands.literal("give")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("case", StringArgumentType.word())
                                        .suggests((ctx, builder) ->
                                                SharedSuggestionProvider.suggest(
                                                        CaseCatalog.all().stream()
                                                                .map(def -> def.id).toList(), builder))
                                        .then(Commands.argument("count",
                                                        IntegerArgumentType.integer(1, 999))
                                                .executes(CaseCommands::give)))))
                .then(Commands.literal("take")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("case", StringArgumentType.word())
                                        .suggests((ctx, builder) ->
                                                SharedSuggestionProvider.suggest(
                                                        CaseCatalog.all().stream()
                                                                .map(def -> def.id).toList(), builder))
                                        .then(Commands.argument("count",
                                                        IntegerArgumentType.integer(1, 999))
                                                .executes(CaseCommands::take)))))
                .then(Commands.literal("reload").executes(CaseCommands::reload))
                .then(Commands.literal("inspect")
                        .then(Commands.argument("case", StringArgumentType.word())
                                .executes(ctx -> inspect(ctx,
                                        StringArgumentType.getString(ctx, "case")))))
                .then(Commands.literal("debugrows").executes(CaseCommands::debugRows))
                .then(Commands.literal("export")
                        .executes(ctx -> export(ctx, null))
                        .then(Commands.literal("all").executes(ctx -> export(ctx, null)))
                        .then(Commands.argument("case", StringArgumentType.word())
                                .executes(ctx -> export(ctx,
                                        StringArgumentType.getString(ctx, "case")))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("case", StringArgumentType.word())
                                .executes(ctx -> remove(ctx,
                                        StringArgumentType.getString(ctx, "case")))))
                .then(Commands.literal("create")
                        .then(Commands.argument("name", StringArgumentType.string())
                                .then(Commands.argument("image", StringArgumentType.word())
                                        .executes(CaseCommands::createCard))))
                .then(Commands.literal("import")
                        .then(Commands.literal("new")
                                .then(Commands.argument("case", StringArgumentType.word())
                                        .executes(ctx -> create(ctx, null, true))
                                        .then(Commands.argument("grade", StringArgumentType.word())
                                                .executes(ctx -> create(ctx,
                                                        StringArgumentType.getString(ctx, "grade"),
                                                        true)))))
                        .then(Commands.argument("case", StringArgumentType.word())
                                .suggests((ctx, builder) ->
                                        SharedSuggestionProvider.suggest(
                                                CaseCatalog.all().stream()
                                                        .map(def -> def.id).toList(), builder))
                                .executes(ctx -> create(ctx, null, false))
                                .then(Commands.argument("grade", StringArgumentType.word())
                                        .suggests((ctx, builder) ->
                                                SharedSuggestionProvider.suggest(GRADES.stream(), builder))
                                        .executes(ctx -> create(ctx,
                                                StringArgumentType.getString(ctx, "grade"), false)))))
                .then(Commands.literal("hide")
                        .then(Commands.argument("case", StringArgumentType.word())
                                .suggests((ctx, builder) ->
                                        SharedSuggestionProvider.suggest(
                                                CaseCatalog.all().stream()
                                                        .map(def -> def.id).toList(), builder))
                                .executes(ctx -> setHidden(ctx, true))))
                .then(Commands.literal("show")
                        .then(Commands.argument("case", StringArgumentType.word())
                                .suggests((ctx, builder) ->
                                        SharedSuggestionProvider.suggest(
                                                CaseCatalog.all().stream()
                                                        .map(def -> def.id).toList(), builder))
                                .executes(ctx -> setHidden(ctx, false))))
                .then(Commands.literal("order")
                        .then(Commands.argument("case", StringArgumentType.word())
                                .suggests((ctx, builder) ->
                                        SharedSuggestionProvider.suggest(
                                                CaseCatalog.all().stream()
                                                        .map(def -> def.id).toList(), builder))
                                .then(Commands.argument("order",
                                                IntegerArgumentType.integer(0, 9999))
                                        .executes(CaseCommands::setOrder))));
    }

    /** {@code /coint case ...} alias for the online-reward testing commands. */
    public static LiteralArgumentBuilder<CommandSourceStack> aliasSubtree() {
        return Commands.literal("case")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("give_daily")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(CaseCommands::giveDaily)))
                .then(Commands.literal("reset_daily")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(CaseCommands::resetDaily)));
    }

    private static int giveDaily(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        com.coint.ui.event.PlayRewards.giveDaily(target.getServer(), target.getUUID());
        com.coint.ui.network.BpNetwork.sendPlayRewards(target,
                com.coint.ui.event.PlayRewards.snapshot(target.getServer(), target.getUUID()));
        ctx.getSource().sendSuccess(() -> Component.literal(
                        target.getGameProfile().getName()
                                + ": ежедневный кейс готов — забрать в меню (ESC)")
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int resetDaily(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        com.coint.ui.event.PlayRewards.resetDaily(target.getServer(), target.getUUID());
        com.coint.ui.network.BpNetwork.sendPlayRewards(target,
                com.coint.ui.event.PlayRewards.snapshot(target.getServer(), target.getUUID()));
        ctx.getSource().sendSuccess(() -> Component.literal(
                        target.getGameProfile().getName() + ": дневной прогресс наград сброшен")
                .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static final List<String> GRADES =
            List.of("common", "uncommon", "rare", "epic", "legendary", "mystical");

    /**
     * With a 144-slot chest open, its first six rows are read top-down as
     * mystical / legendary / epic / rare / uncommon / common.
     */
    private static final String[] CHEST_RARITY =
            {"mystical", "legendary", "epic", "rare", "uncommon", "common"};
    private static final int[] CHEST_WEIGHT = {1, 2, 5, 10, 20, 40};

    /** Fallback: inventory rows 9-17 / 18-26 / 27-35 map to these tiers. */
    private static final String[] ROW_RARITY = {"common", "rare", "legendary"};
    private static final int[] ROW_WEIGHT = {60, 30, 10};

    private static java.util.List<String> canonicalIds() {
        return CaseCatalog.CANONICAL_ORDER;
    }

    /* ------------------------------------------------------- dynamic cards */

    private static int createCard(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name").trim();
        String image = StringArgumentType.getString(ctx, "image").trim();
        if (name.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Укажи название кейса."));
            return 0;
        }
        if (image.endsWith(".png")) image = image.substring(0, image.length() - 4);
        String id = slug(name);
        String base = id;
        int suffix = 2;
        while (CaseCatalog.find(id) != null) {
            id = base + "-" + suffix++;
        }
        int order = 10;
        for (CaseDefinition existing : CaseCatalog.all()) {
            order = Math.max(order, existing.order + 1);
        }
        CaseDefinition def = new CaseDefinition();
        def.id = id;
        def.name = name;
        def.image = image;
        def.grade = "common";
        def.icon = "minecraft:chest";
        def.rolls = 1;
        def.order = order;
        CaseCatalog.put(def);
        CaseCatalog.save();
        broadcast(ctx);
        final String newId = id;
        final String newName = name;
        final String newImage = image;
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Кейс создан: " + newId + " («" + newName + "», картинка " + newImage + ".png). "
                        + "Наполнение добавляй через import/конфиг."), true);
        return 1;
    }

    private static int setHidden(CommandContext<CommandSourceStack> ctx, boolean hidden) {
        String id = StringArgumentType.getString(ctx, "case");
        CaseDefinition def = CaseCatalog.find(id);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Кейс не найден: " + id));
            return 0;
        }
        def.hidden = hidden;
        CaseCatalog.put(def);
        CaseCatalog.save();
        broadcast(ctx);
        final String caseId = def.id;
        ctx.getSource().sendSuccess(() -> Component.literal((hidden ? "Скрыт" : "Показан")
                + " кейс " + caseId), true);
        return 1;
    }

    private static int setOrder(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "case");
        int order = IntegerArgumentType.getInteger(ctx, "order");
        CaseDefinition def = CaseCatalog.find(id);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Кейс не найден: " + id));
            return 0;
        }
        def.order = order;
        CaseCatalog.put(def);
        CaseCatalog.save();
        broadcast(ctx);
        final String caseId = def.id;
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Порядок " + caseId + " = " + order), true);
        return 1;
    }

    private static void broadcast(CommandContext<CommandSourceStack> ctx) {
        var server = ctx.getSource().getServer();
        if (server == null) return;
        for (var player : server.getPlayerList().getPlayers()) {
            com.coint.ui.network.CaseNetwork.syncCatalog(player);
        }
    }

    /** Latin id from a display name: "Тессеракт" -> "tesserakt", spaces/punct -> '-'. */
    private static String slug(String name) {
        String[] from = {"а","б","в","г","д","е","ё","ж","з","и","й","к","л","м","н","о","п",
                "р","с","т","у","ф","х","ц","ч","ш","щ","ъ","ы","ь","э","ю","я"};
        String[] to = {"a","b","v","g","d","e","e","zh","z","i","y","k","l","m","n","o","p",
                "r","s","t","u","f","h","c","ch","sh","sch","","y","","e","yu","ya"};
        String lower = name.toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            int idx = -1;
            for (int k = 0; k < from.length; k++) {
                if (lower.startsWith(from[k], i)) { idx = k; break; }
            }
            if (idx >= 0) {
                out.append(to[idx]);
                i += from[idx].length() - 1;
            } else if (c < 128) {
                out.append(c);
            }
        }
        String id = out.toString().replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (id.length() > 24) id = id.substring(0, 24);
        if (id.length() < 2) id = "case";
        return id.replaceAll("-+$", "");
    }

    private static int create(CommandContext<CommandSourceStack> ctx, String gradeArg,
                              boolean allowNew)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String caseId = StringArgumentType.getString(ctx, "case").trim().toLowerCase(Locale.ROOT);
        if (!caseId.matches("[a-z0-9_\\-]{2,32}")) {
            ctx.getSource().sendFailure(Component.literal(
                    "id кейса: только a-z, 0-9, _ и -, 2-32 символа."));
            return 0;
        }
        if (!allowNew && !CaseCatalog.isCanonical(caseId)) {
            String hint = canonicalIds().stream()
                    .filter(id -> id.startsWith(caseId) || caseId.startsWith(id))
                    .findFirst()
                    .orElse(canonicalIds().get(0));
            ctx.getSource().sendFailure(Component.literal(
                    "Кейса '" + caseId + "' нет. Менять можно только: "
                            + String.join(", ", canonicalIds())
                            + ". Если хотел '" + hint + "', повтори с этим id. "
                            + "Новый кейс создаётся только через /coint cases create new <id>."));
            return 0;
        }
        String grade = gradeArg == null ? null : gradeArg.trim().toLowerCase(Locale.ROOT);
        if (grade != null && !GRADES.contains(grade)) {
            ctx.getSource().sendFailure(Component.literal(
                    "Редкость кейса: " + String.join(", ", GRADES)));
            return 0;
        }

        // Build the six rarity rows. Sources, in order:
        // 1. open container GUI geometry (slot Y -> row, X -> column);
        // 2. the container / item handler the player looks at (row width 18 for GT crates);
        // 3. player inventory rows 9-35.
        int sourceSlots = 0;
        java.util.function.IntFunction<ItemStack> getAt = null;
        java.util.List<java.util.List<ItemStack>> rowView = null;
        int rowWidth = 9;

        var menu = player.containerMenu;
        if (menu != null && menu != player.inventoryMenu && menu.slots.size() >= 54) {
            var byRow = new java.util.TreeMap<Integer, java.util.List<net.minecraft.world.inventory.Slot>>();
            for (var slot : menu.slots) {
                if (slot.container instanceof net.minecraft.world.entity.player.Inventory) continue;
                byRow.computeIfAbsent(slot.y, key -> new java.util.ArrayList<>()).add(slot);
            }
            var rows = new java.util.ArrayList<java.util.List<ItemStack>>();
            for (var entry : byRow.entrySet()) {
                entry.getValue().sort(java.util.Comparator.comparingInt(slot -> slot.x));
                var stacks = new java.util.ArrayList<ItemStack>();
                for (var slot : entry.getValue()) stacks.add(slot.getItem());
                rows.add(stacks);
                if (rows.size() == 6) break;
            }
            if (rows.size() >= 3) {
                rowView = rows;
                sourceSlots = rows.size() * 9;
            }
        }

        if (rowView == null) {
            var hit = player.pick(6.0D, 0.0F, false);
            if (hit instanceof net.minecraft.world.phys.BlockHitResult blockHit) {
                var blockEntity = player.level().getBlockEntity(blockHit.getBlockPos());
                if (blockEntity instanceof net.minecraft.world.Container container) {
                    sourceSlots = container.getContainerSize();
                    getAt = container::getItem;
                } else if (blockEntity != null) {
                    var handler = blockEntity.getCapability(
                            net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                            null).orElse(null);
                    if (handler != null) {
                        sourceSlots = handler.getSlots();
                        getAt = handler::getStackInSlot;
                    }
                }
            }
        }

        boolean useChest = rowView != null || (getAt != null && sourceSlots >= 54);
        if (rowView == null && getAt != null && sourceSlots % 18 == 0 && sourceSlots >= 108) {
            // GT storage crates are 18 columns wide, not 9.
            rowWidth = 18;
        }
        if (rowView == null && getAt != null && useChest) {
            var rows = new java.util.ArrayList<java.util.List<ItemStack>>();
            for (int row = 0; row < 6; row++) {
                var stacks = new java.util.ArrayList<ItemStack>(rowWidth);
                for (int col = 0; col < rowWidth; col++) {
                    int index = row * rowWidth + col;
                    stacks.add(index < sourceSlots ? getAt.apply(index) : ItemStack.EMPTY);
                }
                rows.add(stacks);
            }
            rowView = rows;
        }

        String[] rarities = useChest ? CHEST_RARITY : ROW_RARITY;
        int[] tierWeight = useChest ? CHEST_WEIGHT : ROW_WEIGHT;
        final java.util.List<java.util.List<ItemStack>> rows = rowView;

        List<CaseDefinition.Reward> pool = new ArrayList<>();
        int[] perRow = new int[rarities.length];
        int[][] rowRange = new int[rarities.length][2];
        for (int row = 0; row < rarities.length; row++) {
            rowRange[row][0] = pool.size();
            if (rows != null) {
                if (row < rows.size()) {
                    for (ItemStack stack : rows.get(row)) {
                        addReward(pool, stack, rarities[row]);
                        if (!stack.isEmpty()) perRow[row]++;
                    }
                }
            } else {
                for (int col = 0; col < 9; col++) {
                    ItemStack stack = player.getInventory().getItem(9 + row * 9 + col);
                    addReward(pool, stack, rarities[row]);
                    if (!stack.isEmpty()) perRow[row]++;
                }
            }
            rowRange[row][1] = pool.size();
        }
        // Row weights are the whole tier's share; split evenly across the row's items.
        for (int row = 0; row < rarities.length; row++) {
            if (perRow[row] <= 0) continue;
            int weight = Math.max(1, Math.round(tierWeight[row] / (float) perRow[row]));
            for (int k = rowRange[row][0]; k < rowRange[row][1]; k++) {
                pool.get(k).weight = weight;
            }
        }
        if (pool.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal(
                    "Пусто. Открой сундук/ящик с 6+ рядами (или наведись на него) и разложи призы "
                            + "сверху вниз: мифические, легендарные, эпические, редкие, необычные, обычные. "
                            + "Либо заполни слоты инвентаря 9-35 (обычные/редкие/легендарные)."));
            return 0;
        }

        CaseDefinition def = CaseCatalog.byId(caseId);
        boolean created = def == null;
        if (def == null) {
            def = new CaseDefinition();
            def.id = caseId;
            def.name = caseId;
            def.rolls = 1;
            def.grade = grade == null ? "common" : grade;
        } else if (grade != null) {
            def.grade = grade;
        }
        if (def.icon == null || def.icon.isBlank()) def.icon = pool.get(0).item;
        def.pool = new ArrayList<>(pool);
        CaseCatalog.put(def);
        CaseDefinition result = def;
        boolean saved = CaseCatalog.save();

        for (ServerPlayer online : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            CaseNetwork.syncCatalog(online);
            CaseNetwork.sync(online);
        }
        String verb = created ? "создан" : "обновлён";
        String tail = saved ? "" : " · ОШИБКА записи config/coint_ui/cases.json";
        StringBuilder summary = new StringBuilder();
        for (int row = 0; row < rarities.length; row++) {
            if (perRow[row] <= 0) continue;
            if (summary.length() > 0) summary.append(", ");
            summary.append(CaseCatalog.rewardLabel(rarities[row]).toLowerCase(Locale.ROOT))
                    .append(": ").append(perRow[row]);
        }
        String details = summary.toString();
        ctx.getSource().sendSuccess(() -> Component.literal(
                        "\u041a\u0435\u0439\u0441 " + result.id + " " + verb + ": " + details + tail)
                .withStyle(saved ? ChatFormatting.GREEN : ChatFormatting.RED), true);
        return 1;
    }

    private static int debugRows(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        var menu = player.containerMenu;
        if (menu == null) {
            ctx.getSource().sendFailure(Component.literal("no container menu"));
            return 0;
        }
        var byRow = new java.util.TreeMap<Integer, java.util.List<net.minecraft.world.inventory.Slot>>();
        for (var slot : menu.slots) {
            if (slot.container instanceof net.minecraft.world.entity.player.Inventory) continue;
            byRow.computeIfAbsent(slot.y, key -> new java.util.ArrayList<>()).add(slot);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "menu=" + menu.getClass().getSimpleName() + " slots=" + menu.slots.size()
                        + " containerRows=" + byRow.size()), false);
        int index = 0;
        for (var entry : byRow.entrySet()) {
            entry.getValue().sort(java.util.Comparator.comparingInt(slot -> slot.x));
            StringBuilder ids = new StringBuilder();
            for (var slot : entry.getValue()) {
                if (slot.getItem().isEmpty()) continue;
                if (ids.length() > 0) ids.append(", ");
                ids.append(slot.getItem().getItem()).append(" x").append(slot.getItem().getCount());
            }
            String line = "row " + (index++) + " y=" + entry.getKey()
                    + " slots=" + entry.getValue().size() + " items=[" + ids + "]";
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        // Also dump the storage we look at: its handler order is what create() falls back to.
        var hit = player.pick(6.0D, 0.0F, false);
        if (hit instanceof net.minecraft.world.phys.BlockHitResult blockHit) {
            var blockEntity = player.level().getBlockEntity(blockHit.getBlockPos());
            int slots = -1;
            java.util.function.IntFunction<ItemStack> get = null;
            String kind = "none";
            if (blockEntity instanceof net.minecraft.world.Container container) {
                slots = container.getContainerSize();
                get = container::getItem;
                kind = "Container";
            } else if (blockEntity != null) {
                var handler = blockEntity.getCapability(
                        net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                        null).orElse(null);
                if (handler != null) {
                    slots = handler.getSlots();
                    get = handler::getStackInSlot;
                    kind = "IItemHandler";
                }
            }
            String summary = "looked=" + kind + " slots=" + slots
                    + " be=" + (blockEntity == null ? "null" : blockEntity.getClass().getSimpleName());
            ctx.getSource().sendSuccess(() -> Component.literal(summary), false);
            if (get != null) {
                for (int row = 0; row < Math.min(6, (slots + 8) / 9); row++) {
                    StringBuilder ids = new StringBuilder();
                    for (int col = 0; col < 9; col++) {
                        int slotIndex = row * 9 + col;
                        if (slotIndex >= slots) break;
                        ItemStack stack = get.apply(slotIndex);
                        if (stack.isEmpty()) continue;
                        if (ids.length() > 0) ids.append(", ");
                        ids.append(stack.getItem()).append(" x").append(stack.getCount())
                                .append(" @").append(slotIndex);
                    }
                    int r = row;
                    String line = "idx row " + r + " items=[" + ids + "]";
                    ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                }
            }
        }
        return byRow.size();
    }

    private static void addReward(List<CaseDefinition.Reward> pool, ItemStack stack, String rarity) {
        if (stack.isEmpty()) return;
        ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (itemId == null) return;
        CaseDefinition.Reward reward = new CaseDefinition.Reward();
        reward.item = itemId.toString();
        if (stack.hasTag()) {
            reward.nbt = stack.getTag().toString();
        }
        reward.min = Math.max(1, Math.min(64, stack.getCount()));
        reward.max = reward.min;
        reward.weight = 1;
        reward.rarity = rarity;
        pool.add(reward);
    }

    private static int inspect(CommandContext<CommandSourceStack> ctx, String caseId) {
        CaseDefinition def = CaseCatalog.byId(caseId);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Нет такого кейса: " + caseId));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Кейс " + def.id + ": " + def.pool.size() + " приз(ов)"), false);
        int total = def.totalWeight();
        for (CaseDefinition.Reward reward : def.pool) {
            String nbt = reward.nbt == null || reward.nbt.isBlank()
                    ? "none" : "yes(" + reward.nbt.length() + ")";
            String line = "  " + reward.item + " x" + reward.min + "-" + reward.max
                    + " [" + CaseCatalog.rewardRarity(reward, total) + "] nbt=" + nbt;
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return def.pool.size();
    }

    private static int export(CommandContext<CommandSourceStack> ctx, String caseId) {
        try {
            int written = CaseCatalog.export(caseId);
            if (written == 0) {
                ctx.getSource().sendFailure(Component.literal(
                        "\u041d\u0435\u0442 \u0442\u0430\u043a\u043e\u0433\u043e \u043a\u0435\u0439\u0441\u0430: " + caseId));
                return 0;
            }
            ctx.getSource().sendSuccess(() -> Component.literal(
                            "\u042d\u043a\u0441\u043f\u043e\u0440\u0442\u0438\u0440\u043e\u0432\u0430\u043d\u043e " + written
                                    + " \u043a\u0435\u0439\u0441(\u043e\u0432) \u0432 config/coint_ui/out_case_*.json")
                    .withStyle(ChatFormatting.GREEN), true);
            return written;
        } catch (Throwable t) {
            ctx.getSource().sendFailure(Component.literal("Export failed: " + t));
            return 0;
        }
    }

    private static int remove(CommandContext<CommandSourceStack> ctx, String caseId) {
        String id = caseId.trim().toLowerCase(Locale.ROOT);
        if (CaseCatalog.isCanonical(id)) {
            ctx.getSource().sendFailure(Component.literal(
                    "'" + id + "' — один из базовых кейсов, удалять нельзя."));
            return 0;
        }
        boolean removed = CaseCatalog.remove(id);
        if (!removed) {
            ctx.getSource().sendFailure(Component.literal("Нет такого кейса: " + id));
            return 0;
        }
        CaseCatalog.save();
        for (ServerPlayer online : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            CaseNetwork.syncCatalog(online);
            CaseNetwork.sync(online);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Кейс " + id + " удалён")
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        var cases = CaseCatalog.all();
        if (cases.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("Кейсы не загружены."));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Кейсы (" + cases.size() + "):")
                .withStyle(ChatFormatting.GOLD), false);
        for (CaseDefinition def : cases) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "  " + def.id + " — " + def.name + " · " + CaseCatalog.gradeLabel(def.grade)
                            + " · " + def.pool.size() + " наград"), false);
        }
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String caseId = StringArgumentType.getString(ctx, "case");
        int count = IntegerArgumentType.getInteger(ctx, "count");
        CaseDefinition def = CaseCatalog.byId(caseId);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Неизвестный кейс: " + caseId));
            return 0;
        }
        CaseInventory.add(target, def.id, count);
        CaseNetwork.sync(target);
        ctx.getSource().sendSuccess(() -> Component.literal(
                target.getGameProfile().getName() + " +" + count + " × " + def.name)
                .withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int take(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String caseId = StringArgumentType.getString(ctx, "case");
        int count = IntegerArgumentType.getInteger(ctx, "count");
        CaseDefinition def = CaseCatalog.byId(caseId);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("Неизвестный кейс: " + caseId));
            return 0;
        }
        int owned = CaseInventory.count(target, def.id);
        int removed = Math.min(owned, count);
        if (removed <= 0) {
            ctx.getSource().sendFailure(Component.literal(
                    target.getGameProfile().getName() + " не имеет " + def.name));
            return 0;
        }
        CaseInventory.add(target, def.id, -removed);
        CaseNetwork.sync(target);
        int finalRemoved = removed;
        ctx.getSource().sendSuccess(() -> Component.literal(
                target.getGameProfile().getName() + " -" + finalRemoved + " × " + def.name)
                .withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        CaseCatalog.reload();
        for (ServerPlayer player : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            CaseNetwork.syncCatalog(player);
            CaseNetwork.sync(player);
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Кейсы перезагружены: " + CaseCatalog.all().size()).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }
}
