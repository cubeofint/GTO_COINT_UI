package com.coint.ui.command;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.WorldServer;

import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.economy.api.GluonApi;
import com.coint.economy.economy.EconomyConfig;
import com.coint.economy.economy.GluonMath;
import com.coint.economy.economy.GluonStore;
import com.coint.economy.pricecalc.GtnhPrices;
import com.coint.economy.trade.GtnhMarket;
import com.coint.ui.cases.CaseCatalog;
import com.coint.ui.cases.CaseDefinition;
import com.coint.ui.cases.CaseInventory;
import com.coint.ui.cases.CaseService;
import com.coint.ui.data.Achievements;
import com.coint.ui.data.BpData;
import com.coint.ui.data.Quests;
import com.coint.ui.data.RewardPools;
import com.coint.ui.data.TradeRequests;
import com.coint.ui.data.Wallet;
import com.coint.ui.discord.DiscordLog;
import com.coint.ui.discord.WebhookStore;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.forge.LegacyServer;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.ServerActions;
import com.coint.ui.npc.ContractStore;
import com.coint.ui.npc.GtnhNpc;
import com.coint.ui.npc.NpcQuests;

import cpw.mods.fml.common.event.FMLServerStartingEvent;

public final class CointCommand extends CommandBase {

    private static final String[] ROOT = { "help", "status", "who", "bp", "quest", "cases", "cos", "trade", "econ",
        "price", "npc", "contracts", "title", "notify", "webhook" };

    public static void register(FMLServerStartingEvent event) {
        event.registerServerCommand(new CointCommand());
        event.registerServerCommand(new Shortcut("pay"));
        event.registerServerCommand(new Shortcut("trade"));
    }

    @Override
    public String getCommandName() {
        return "coint";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/coint help";
    }

    @Override
    public List<String> getCommandAliases() {
        return List.of("cointui");
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] a) {
        try {
            if (a.length == 0) {
                open(player(sender), "profile");
                return;
            }
            switch (a[0]) {
                case "help" -> help(sender, arg(a, 1));
                case "status" -> say(sender, "COINT Forge 1.7.10 · " + GtnhPrices.status());
                case "who" -> who(sender, a);
                case "bp" -> {
                    op(sender, 2);
                    battlePass(sender, a);
                }
                case "quest" -> {
                    op(sender, 2);
                    quest(sender, a);
                }
                case "cases" -> {
                    op(sender, 2);
                    cases(sender, a);
                }
                case "cos" -> cosmetics(sender, a);
                case "trade" -> trade(sender, Arrays.copyOfRange(a, 1, a.length));
                case "econ" -> economy(sender, a);
                case "price" -> {
                    op(sender, 2);
                    prices(sender, a);
                }
                case "npc", "title", "contracts" -> {
                    op(sender, 2);
                    npc(sender, a);
                }
                case "notify" -> {
                    op(sender, 2);
                    for (EntityPlayerMP target : targets(sender, arg(a, 1))) BpNetwork.notice(target, tail(a, 2));
                }
                case "webhook" -> {
                    op(sender, 4);
                    webhook(sender, a);
                }
                default -> help(sender, "");
            }
        } catch (IllegalArgumentException | ArithmeticException e) {
            throw new CommandException("Проверьте аргументы команды. /coint help");
        } catch (IOException e) {
            throw new CommandException("Не удалось сохранить конфигурацию COINT.");
        }
    }

    private static void open(EntityPlayerMP player, String tab) {
        BpNetwork.open(player, tab);
        ServerActions.view(player, tab);
    }

    private static void who(ICommandSender sender, String[] a) {
        EntityPlayerMP target = a.length > 1 ? getPlayer(sender, a[1]) : player(sender);
        if (target != sender) op(sender, 2);
        say(
            sender,
            target.getCommandSenderName() + " · БП "
                + BpData.getLevel(target)
                + (BpData.isPremium(target) ? " premium" : "")
                + " · XP "
                + BpData.getXp(target)
                + " · "
                + GluonMath.format(GluonStore.balanceOf(target.getUniqueID()))
                + " G");
    }

    private static void battlePass(ICommandSender sender, String[] a) {
        String verb = arg(a, 1);
        if (verb.equals("pool")) {
            EntityPlayerMP admin = player(sender);
            ItemStack[] pool = readPool(admin);
            if (track(arg(a, 2))) RewardPools.setPremium(pool);
            else RewardPools.setFree(pool);
            refreshRewards();
            say(sender, "Пул прочитан. Предметы в контейнере сохранены.");
            return;
        }
        if (verb.equals("slot")) {
            boolean premium = track(arg(a, 2));
            RewardPools.setGluons(premium, amount(arg(a, 3), 1, 144), money(arg(a, 4), true));
            refreshRewards();
            say(sender, "Награда обновлена.");
            return;
        }
        boolean premium = contains(a, "premium", 3);
        boolean force = contains(a, "force", 3);
        String target = verb.equals("reset") ? arg(a, 2) : arg(a, 3);
        if (target.equals("premium") || target.equals("force")) target = "";
        List<EntityPlayerMP> players = targets(sender, target);
        for (EntityPlayerMP player : players) {
            switch (verb) {
                case "premium" -> {
                    BpData.setPremium(player, onOff(arg(a, 2)));
                    BpNetwork.notice(player, BpData.isPremium(player) ? "Премиум активирован." : "Премиум отключён.");
                }
                case "reset" -> BpData.reset(player);
                case "set" -> BpData.setLevel(player, amount(arg(a, 2), 1, 144));
                case "add" -> BpData.setLevel(player, BpData.getLevel(player) + amount(arg(a, 2), -144, 144));
                case "exp" -> BpData.addXp(player, amount(arg(a, 2), 1, 1_000_000));
                case "award" -> {
                    if (!BpNetwork.grantTier(player, amount(arg(a, 2), 1, 144), premium, force)) {
                        say(sender, "Не выдано игроку " + player.getCommandSenderName());
                        continue;
                    }
                }
                case "unclaim" -> {
                    int tier = amount(arg(a, 2), 1, 144);
                    if (RewardPools.reward(tier, premium)
                        .isGluons()) {
                        throw new CommandException("Отметку денежной награды нельзя снять.");
                    }
                    BpData.unclaim(player, tier, premium);
                }
                default -> throw new CommandException("/coint help bp");
            }
            BpNetwork.sync(player);
        }
        say(sender, "Боевой пропуск обновлён. Игроков: " + players.size());
    }

    private static ItemStack[] readPool(EntityPlayerMP admin) {
        MovingObjectPosition hit = admin.rayTrace(6.0D, 1.0F);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || !(admin.worldObj.getTileEntity(hit.blockX, hit.blockY, hit.blockZ) instanceof IInventory inv)) {
            throw new CommandException("Посмотрите на контейнер с наградами.");
        }
        ItemStack[] slots = new ItemStack[Math.min(144, inv.getSizeInventory())];
        boolean found = false;
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (!LegacyItems.empty(stack)) {
                slots[i] = stack.copy();
                found = true;
            }
        }
        if (!found) throw new CommandException("Контейнер пуст.");
        return slots;
    }

    private static void refreshRewards() {
        for (EntityPlayerMP target : LegacyServer.players()) {
            BpNetwork.sync(target);
            BpNetwork.sendRewards(target);
        }
    }

    private static boolean track(String name) {
        return switch (name) {
            case "free" -> false;
            case "prem", "premium" -> true;
            default -> throw new IllegalArgumentException();
        };
    }

    private static void quest(ICommandSender sender, String[] a) {
        String verb = arg(a, 1);
        for (EntityPlayerMP target : targets(sender, arg(a, verb.equals("reset") ? 3 : 2))) {
            if (verb.equals("achievements")) {
                Achievements.reset(target);
                BpNetwork.sendAchievements(target);
            } else if (verb.equals("reset")) {
                if (arg(a, 2).equals("daily")) Quests.resetDaily(target);
                else if (arg(a, 2).equals("weekly")) Quests.resetWeekly(target);
                else throw new IllegalArgumentException();
                BpNetwork.sendQuests(target);
            } else throw new IllegalArgumentException();
        }
        say(sender, "Прогресс обновлён.");
    }

    private static void cases(ICommandSender sender, String[] a) {
        String verb = arg(a, 1);
        switch (verb) {
            case "", "list" -> CaseCatalog.all()
                .forEach(def -> say(sender, def.id + " · " + def.name));
            case "reload" -> {
                CaseCatalog.reload();
                LegacyServer.players()
                    .forEach(CaseService::send);
                say(sender, "Каталог перезагружен.");
            }
            case "give", "take" -> {
                String id = arg(a, 3);
                if (CaseCatalog.byId(id) == null) throw new CommandException("Неизвестный кейс.");
                int count = amount(arg(a, 4), 1, 999);
                for (EntityPlayerMP target : targets(sender, arg(a, 2))) {
                    CaseInventory.add(target, id, verb.equals("give") ? count : -count);
                    CaseService.send(target);
                }
                say(sender, "Кейсы обновлены.");
            }
            case "create" -> {
                String id = arg(a, 2).toLowerCase(Locale.ROOT);
                if (!id.matches("[a-z0-9_-]{2,32}")) throw new IllegalArgumentException();
                String grade = a.length > 3 ? a[3] : "common";
                if (!List.of("common", "uncommon", "rare", "epic", "legendary")
                    .contains(grade)) throw new IllegalArgumentException();
                EntityPlayerMP admin = player(sender);
                CaseDefinition result = new CaseDefinition();
                result.id = id;
                result.name = id;
                result.grade = grade;
                result.icon = LegacyItems.id(admin.getHeldItem());
                for (int slot = 9; slot < 36; slot++) {
                    ItemStack stack = admin.inventory.getStackInSlot(slot);
                    if (LegacyItems.empty(stack)) continue;
                    CaseDefinition.Reward reward = new CaseDefinition.Reward();
                    reward.item = LegacyItems.id(stack);
                    reward.min = reward.max = Math.min(64, stack.stackSize);
                    reward.weight = slot < 18 ? 60 : slot < 27 ? 12 : 2;
                    reward.rarity = slot < 18 ? "common" : slot < 27 ? "rare" : "legendary";
                    result.pool.add(reward);
                }
                if (result.pool.isEmpty()) throw new CommandException("Положите награды в основные ряды инвентаря.");
                CaseCatalog.put(result);
                if (!CaseCatalog.save()) throw new CommandException("Каталог не сохранён.");
                LegacyServer.players()
                    .forEach(CaseService::send);
                say(sender, "Кейс создан: " + id);
            }
            default -> throw new IllegalArgumentException();
        }
    }

    private static void cosmetics(ICommandSender sender, String[] a) {
        switch (arg(a, 1)) {
            case "", "open" -> open(player(sender), "cosmetics");
            case "list", "available" -> {
                if (a.length > 2) op(sender, 2);
                open(a.length > 2 ? getPlayer(sender, a[2]) : player(sender), "cosmetics");
            }
            case "give", "take" -> {
                op(sender, 2);
                String id = arg(a, 3);
                if (CosmeticOwnership.get(id) == null) throw new CommandException("Неизвестная косметика.");
                for (EntityPlayerMP target : targets(sender, arg(a, 2))) {
                    if (a[1].equals("give")) CosmeticOwnership.grant(target, id, "Выдача администратора");
                    else CosmeticOwnership.revoke(target, id);
                }
                say(sender, "Доступ к косметике обновлён.");
            }
            default -> throw new IllegalArgumentException();
        }
    }

    private static void trade(ICommandSender sender, String[] a) {
        EntityPlayerMP player = player(sender);
        switch (arg(a, 0)) {
            case "" -> open(player, "trade");
            case "accept", "decline" -> TradeRequests.answer(player, arg(a, 1), a[0].equals("accept"));
            default -> TradeRequests.request(player, a[0]);
        }
    }

    private static void economy(ICommandSender sender, String[] a) throws IOException {
        String verb = arg(a, 1);
        switch (verb) {
            case "", "balance" -> {
                EntityPlayerMP target = a.length > 2 ? getPlayer(sender, a[2]) : player(sender);
                if (target != sender) op(sender, 2);
                say(sender, GluonMath.format(GluonStore.balanceOf(target.getUniqueID())) + " G");
            }
            case "market" -> open(player(sender), "market");
            case "dashboard" -> {
                op(sender, 2);
                open(player(sender), "economy");
            }
            case "grant", "take" -> {
                op(sender, 2);
                long units = money(arg(a, 2), false);
                for (EntityPlayerMP target : targets(sender, arg(a, 3))) {
                    UUID id = target.getUniqueID();
                    boolean done = verb.equals("grant") ? GluonApi.credit(id, units, "admin")
                        : GluonApi.debit(id, units, "admin");
                    if (done) {
                        Wallet.sendState(target);
                        DiscordLog.economy(
                            "Коррекция баланса",
                            sender.getCommandSenderName() + " "
                                + verb
                                + " "
                                + target.getCommandSenderName()
                                + " "
                                + GluonMath.format(units));
                    }
                    say(sender, target.getCommandSenderName() + (done ? ": баланс обновлён" : ": проверьте лимиты"));
                }
            }
            case "price" -> {
                op(sender, 2);
                editPrice(sender, a, "manual", 2);
            }
            case "top" -> {
                op(sender, 2);
                int limit = a.length > 2 ? amount(a[2], 1, 100) : 10;
                var server = MinecraftServer.getServer();
                var names = new java.util.HashMap<UUID, String>();
                GluonStore.allBalances()
                    .entrySet()
                    .stream()
                    .sorted(
                        java.util.Map.Entry.<UUID, Long>comparingByValue()
                            .reversed())
                    .limit(limit)
                    .forEach(
                        entry -> say(
                            sender,
                            com.coint.economy.economy.EconomyManager.nameOf(server, entry.getKey(), names) + " · "
                                + GluonMath.format(entry.getValue())
                                + " G"));
            }
            case "terminal" -> {
                op(sender, 2);
                EntityPlayerMP target = getPlayer(sender, arg(a, 3));
                if (arg(a, 2).equals("remove")) GtnhMarket.removeTerminal(target.getUniqueID());
                else if (arg(a, 2).equals("give")) {
                    if (!LegacyItems.give(target, new ItemStack(GtnhMarket.TERMINAL)))
                        throw new CommandException("Инвентарь заполнен.");
                } else throw new IllegalArgumentException();
                say(sender, "Торгомат обновлён.");
            }
            case "reload" -> {
                op(sender, 2);
                EconomyConfig.load();
                GtnhPrices.load();
                say(sender, "Экономика перезагружена.");
            }
            default -> throw new IllegalArgumentException();
        }
    }

    private static void prices(ICommandSender sender, String[] a) throws IOException {
        switch (arg(a, 1)) {
            case "", "open", "tooltip" -> open(player(sender), "prices");
            case "status" -> say(sender, GtnhPrices.status());
            case "calc", "reload" -> say(
                sender,
                GtnhPrices.calculate() ? "Расчёт поставлен в очередь." : "Расчёт уже запущен.");
            case "base" -> editPrice(sender, a, "base", 2);
            case "public" -> editPrice(sender, a, "public", 2);
            case "blacklist" -> {
                String machine = arg(a, 2);
                if (machine.isEmpty()) throw new IllegalArgumentException();
                GtnhPrices.blacklist(machine, onOff(arg(a, 3)));
                say(sender, "Список машин обновлён.");
            }
            case "system" -> {
                EconomyConfig.setFlatMode(!onOff(arg(a, 2)));
                EconomyConfig.persist();
                GtnhPrices.load();
                say(sender, "Режим цен обновлён.");
            }
            default -> throw new IllegalArgumentException();
        }
    }

    private static void editPrice(ICommandSender sender, String[] a, String layer, int index) throws IOException {
        String id = arg(a, index + 1);
        if (id.equals("hand")) id = LegacyItems.id(player(sender).getHeldItem());
        String verb = arg(a, index);
        long price = switch (verb) {
            case "remove" -> 0;
            case "set" -> money(arg(a, index + 2), false);
            default -> throw new IllegalArgumentException();
        };
        GtnhPrices.set(layer, id, price);
        if (layer.equals("public")) LegacyServer.players()
            .forEach(GtnhPrices::sendPublic);
        say(sender, "Цена обновлена: " + id);
    }

    private static void npc(ICommandSender sender, String[] a) {
        if (a[0].equals("contracts")) {
            ContractStore.reload();
            say(sender, "Контракты загружены из config/coint_ui/contracts.json.");
            return;
        }
        String sub = arg(a, 1);
        if (sub.equals("reset")) {
            for (EntityPlayerMP target : targets(sender, arg(a, 2))) {
                NpcQuests.reset(target, a.length > 3 ? a[3] : null);
            }
            say(sender, "Доски контрактов сброшены.");
            return;
        }
        if (sub.equals("list")) {
            for (WorldServer world : MinecraftServer.getServer().worldServers) {
                if (world == null) continue;
                for (Object e : world.loadedEntityList) if (e instanceof GtnhNpc entity && !entity.isDead) {
                    say(
                        sender,
                        entity.board() + " · "
                            + world.provider.dimensionId
                            + " @ "
                            + (int) entity.posX
                            + " "
                            + (int) entity.posY
                            + " "
                            + (int) entity.posZ);
                }
            }
            return;
        }
        EntityPlayerMP player = player(sender);
        boolean title = a[0].equals("title");
        if (sub.equals("remove") || sub.equals("tp")) {
            String tag = title ? "label" : arg(a, 2);
            GtnhNpc nearest = null;
            double distance = sub.equals("tp") ? Double.POSITIVE_INFINITY : 144D;
            for (Object e : player.worldObj.loadedEntityList) if (e instanceof GtnhNpc entity && !entity.isDead
                && entity.board()
                    .equalsIgnoreCase(tag)) {
                        double candidate = player.getDistanceSqToEntity(entity);
                        if (candidate < distance) {
                            nearest = entity;
                            distance = candidate;
                        }
                    }
            if (nearest == null) throw new CommandException("NPC не найден в загруженной части этого измерения.");
            if (sub.equals("tp")) player.setPositionAndUpdate(nearest.posX, nearest.posY, nearest.posZ);
            else nearest.setDead();
            return;
        }
        String id = title ? "label" : sub.equals("statue") ? "statue" : arg(a, 2);
        if (!List.of("spawn", "statue", "set")
            .contains(sub) || !id.matches("[A-Za-z0-9_-]{1,32}")) {
            throw new IllegalArgumentException();
        }
        String skin = sub.equals("statue") ? arg(a, 2) : "";
        String label = title ? tail(a, 2) : sub.equals("statue") ? (a.length > 3 ? tail(a, 3) : skin) : "";
        if (skin.length() > 16 || label.length() > 80) throw new IllegalArgumentException();
        GtnhNpc entity = new GtnhNpc(player.worldObj);
        entity.configure(id, skin, label.replace('&', '§'), title ? null : player.getHeldItem());
        entity.setPositionAndRotation(player.posX, player.posY, player.posZ, player.rotationYaw + 180f, 0F);
        player.worldObj.spawnEntityInWorld(entity);
        say(sender, "Создано: " + id);
    }

    private static void webhook(ICommandSender sender, String[] a) {
        String id = arg(a, 2);
        switch (arg(a, 1)) {
            case "list" -> {
                for (String key : WebhookStore.configuredIds()) {
                    WebhookStore.Hook hook = WebhookStore.get(key);
                    if (hook != null) say(sender, key + " · " + hook.masked());
                }
            }
            case "set" -> {
                WebhookStore.Hook hook = WebhookStore.set(id, arg(a, 3));
                if (hook == null) throw new CommandException("Некорректный Discord webhook.");
                say(sender, "Сохранён: " + hook.masked());
            }
            case "remove" -> say(sender, WebhookStore.remove(id) ? "Удалён." : "Webhook не найден.");
            case "test" -> {
                if (WebhookStore.get(id) == null) throw new CommandException("Webhook не найден.");
                DiscordLog.send(id, "COINT", "Проверка канала", 0xFFD166);
                say(sender, "Проверка отправлена в очередь.");
            }
            default -> throw new CommandException("/coint webhook list|set|remove|test");
        }
    }

    private static void help(ICommandSender sender, String module) {
        switch (module) {
            case "bp" -> say(
                sender,
                "/coint bp premium on|off [игрок] · set|add|exp|award|unclaim <уровень/XP> [игрок] · pool free|prem · slot free|prem <уровень> <глюоны>");
            case "cases" -> say(
                sender,
                "/coint cases give|take <игрок> <кейс> <число> · list · reload · create <id> [редкость]");
            case "econ" -> say(
                sender,
                "/coint econ balance · market · dashboard · top · grant|take <сумма> [игрок] · terminal give|remove <игрок>");
            case "npc" -> say(
                sender,
                "/coint npc spawn|remove|tp <id> · statue <ник> [подпись] · list · reset [игрок] [id]");
            default -> say(
                sender,
                "/coint открывает меню. Разделы: " + String.join(", ", ROOT) + " · /pay <игрок> <сумма>");
        }
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] a) {
        if (a.length == 1) return getListOfStringsMatchingLastWord(a, ROOT);
        if (a.length == 2) {
            return switch (a[0]) {
                case "bp" -> getListOfStringsMatchingLastWord(
                    a,
                    "premium",
                    "set",
                    "add",
                    "exp",
                    "reset",
                    "award",
                    "unclaim",
                    "slot",
                    "pool");
                case "cases" -> getListOfStringsMatchingLastWord(a, "list", "give", "take", "create", "reload");
                case "trade", "who" -> getListOfStringsMatchingLastWord(
                    a,
                    MinecraftServer.getServer()
                        .getAllUsernames());
                default -> null;
            };
        }
        if (a[0].equals("bp") && a.length == 3 && a[1].equals("premium"))
            return getListOfStringsMatchingLastWord(a, "on", "off");
        return getListOfStringsMatchingLastWord(
            a,
            MinecraftServer.getServer()
                .getAllUsernames());
    }

    private static boolean contains(String[] array, String value, int start) {
        for (int i = start; i < array.length; i++) if (array[i].equals(value)) return true;
        return false;
    }

    private static String arg(String[] a, int i) {
        return i < a.length ? a[i] : "";
    }

    private static String tail(String[] a, int i) {
        return i < a.length ? String.join(" ", Arrays.copyOfRange(a, i, a.length)) : "";
    }

    private static EntityPlayerMP player(ICommandSender sender) {
        return getCommandSenderAsPlayer(sender);
    }

    private static List<EntityPlayerMP> targets(ICommandSender sender, String name) {
        if (name.isBlank()) return List.of(player(sender));
        return name.equals("@a") ? List.copyOf(LegacyServer.players()) : List.of(getPlayer(sender, name));
    }

    private static void op(ICommandSender sender, int level) {
        if (!sender.canCommandSenderUseCommand(level, "coint"))
            throw new CommandException("commands.generic.permission");
    }

    private static boolean onOff(String text) {
        if (text.equals("on")) return true;
        if (text.equals("off")) return false;
        throw new IllegalArgumentException();
    }

    private static int amount(String text, int min, int max) {
        int value = Integer.parseInt(text);
        if (value < min || value > max) throw new IllegalArgumentException();
        return value;
    }

    private static long money(String text, boolean zero) {
        long value = GluonMath.parse(text);
        if (value < (zero ? 0 : 1) || value > GluonStore.MAX_BALANCE) throw new IllegalArgumentException();
        return value;
    }

    private static void say(ICommandSender sender, String line) {
        sender.addChatMessage(new ChatComponentText("§6[COINT] §f" + line));
    }

    private static final class Shortcut extends CommandBase {

        private final String name;

        private Shortcut(String name) {
            this.name = name;
        }

        @Override
        public String getCommandName() {
            return name;
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/" + name + " <игрок>" + (name.equals("pay") ? " <сумма>" : "");
        }

        @Override
        public int getRequiredPermissionLevel() {
            return 0;
        }

        @Override
        public void processCommand(ICommandSender sender, String[] a) {
            if (name.equals("trade")) trade(sender, a);
            else {
                try {
                    Wallet.transfer(player(sender), arg(a, 0), money(arg(a, 1), false));
                } catch (IllegalArgumentException | ArithmeticException e) {
                    throw new CommandException(getCommandUsage(sender));
                }
            }
        }
    }
}
