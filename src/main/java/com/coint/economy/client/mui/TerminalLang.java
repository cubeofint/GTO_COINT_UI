package com.coint.economy.client.mui;

import net.minecraft.client.Minecraft;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Tiny RU/EN dictionary for the terminal.
 *
 * <p>The language follows the shared COINT UI setting ({@code language} in
 * {@code config/coint_ui-client.json}): {@code auto} uses the Minecraft locale, {@code ru} and
 * {@code en} force one. Widget helpers pass every literal through this class, so the whole screen
 * switches language without touching layout code.</p>
 */
public final class TerminalLang {
    private static final Map<String, String> EN = new HashMap<>();
    private static Boolean russian;

    static {
        put("ТОРГОВЫЙ ТЕРМИНАЛ", "TRADING TERMINAL");
        put("МЭ В СЕТИ", "ME LINKED");
        put("МЭ ОФЛАЙН", "ME OFFLINE");
        put("ВИТРИНА", "MARKET");
        put("СКУПКА", "BUY ORDERS");
        put("МОИ ЛОТЫ", "MY LOTS");
        put("Поиск по витрине", "Search market");
        put("Цена от", "Price from");
        put("Цена до", "Price to");
        put("Кол-во от", "Stock from");
        put("СБРОС", "RESET");
        put("Показывать офлайн", "Show offline");
        put("Все подходящие лоты офлайн.\nВключи «Показывать офлайн».",
                "All matching lots are offline.\nEnable \"Show offline\".");
        put("ТЕРМИНАЛ", "TERMINAL");
        put("Приватная консоль", "Private console");
        put("ВИТРИНА СЕТИ", "NETWORK MARKET");
        put("ОБНОВИТЬ", "REFRESH");
        put("На витрине пока нет лотов.\nВыстави товар во вкладке «Мои лоты».",
                "No lots on the market yet.\nList an item in the My Lots tab.");
        put("за шт", "per item");
        put("в МЭ", "in ME");
        put("МОЙ", "MINE");
        put("ВЫБРАТЬ", "SELECT");
        put("Это чужой терминал.", "This is someone else's console.");
        put("Лоты настраиваются только на своей консоли. Поставь терминал у себя и подключи его к МЭ.",
                "Lots are configured only on your own console. Place one and cable it to your ME.");
        put("НОВЫЙ ЛОТ", "NEW LOT");
        put("Поиск предмета", "Search item");
        put("ИЗ МЭ", "FROM ME");
        put("ИЗ ИНВ", "FROM INV");
        put("Предмет не выбран", "No item selected");
        put("Клик по предмету из МЭ", "Click an item from the ME");
        put("Клик по предмету из инвентаря", "Click an item from the inventory");
        put("ЦЕНА ЗА 1 ШТ, ГЛЮОНЫ", "PRICE PER ITEM, GLUONS");
        put("МАКС ЗА СДЕЛКУ", "MAX PER TRADE");
        put("БЕЗ ТИРА", "NO TIER");
        put("ОПУБЛИКОВАТЬ ЛОТ", "PUBLISH LOT");
        put("Тир подставляется по предмету автоматически. ЛКМ — эпоха вперёд, ПКМ — назад, если нужно поправить.",
                "Tier is detected from the item. LMB — next era, RMB — previous, if you need to adjust.");
        put("Лотов нет. Выбери предмет выше и задай цену.",
                "No lots yet. Pick an item above and set a price.");
        put("СНЯТЬ ЛОТ", "REMOVE LOT");
        put("Заявки на закупку", "Buy orders");
        put("Покупатели смогут оставлять встречные заявки: «нужно 64 × предмет, плачу N». "
                        + "Модуль появится в следующем обновлении — сейчас витрина "
                        + "работает в одну сторону, продавец → покупатель.",
                "Buyers will be able to post counter-offers: “need 64 × item, paying N”. "
                        + "Coming in the next update — the market is seller → buyer for now.");
        put("ВЫБРАННЫЙ ЛОТ", "SELECTED LOT");
        put("ЦЕНА ЗА 1 ШТ", "PRICE PER ITEM");
        put("КОЛИЧЕСТВО", "QUANTITY");
        put("КУПИТЬ", "BUY");
        put("Глюоны уходят продавцу, товар — в твою МЭ.",
                "Gluons go to the seller, goods into your ME.");
        put("СЕТЬ", "NETWORK");
        put("ТЕРМИНАЛ ПОДКЛЮЧЁН", "TERMINAL LINKED");
        put("ТЕРМИНАЛ ОФЛАЙН", "TERMINAL OFFLINE");
        put("МЭ-сеть консоли активна.", "The console's ME link is active.");
        put("Подключи консоль кабелем к МЭ.", "Cable the console to your ME network.");
        put("Кошелёк", "Wallet");
        put("КАК ЭТО РАБОТАЕТ", "HOW IT WORKS");
        put("1. Выбери предмет из МЭ или инвентаря.\n"
                        + "2. Задай цену, тир и лимит.\n"
                        + "3. Лот уходит в общую сеть.\n"
                        + "4. Покупатель платит глюонами.\n"
                        + "5. Товар едет из МЭ в МЭ.",
                "1. Pick an item from the ME or inventory.\n"
                        + "2. Set price, tier and limit.\n"
                        + "3. The lot goes to the shared network.\n"
                        + "4. The buyer pays gluons.\n"
                        + "5. Goods travel ME → ME.");
        put("Блок ничего не хранит: он только консоль доступа.\n"
                        + "Лоты принадлежат продавцу и переживают поломку блока.",
                "The block stores nothing: it is just an access console.\n"
                        + "Lots belong to the seller and survive breaking the block.");
        put("ТОВАР ИДЁТ ИЗ МЭ В МЭ", "GOODS TRAVEL ME → ME");
        put("Ничего не найдено", "Nothing found");
        put("МЭ не подключена — подведи кабель", "ME is not linked — connect a cable");
        put("МОЙ ЛОТ", "MY LOT");
        put("ОФЛАЙН", "OFFLINE");
        put("НЕТ В МЭ", "OUT OF STOCK");
        put("НЕТ МЕСТА", "NO SPACE");
        put("В НАЛИЧИИ", "IN STOCK");
        put("НУЖЕН ТЕРМИНАЛ", "NEED A CONSOLE");
        put("СВОЯ МЭ ОФЛАЙН", "YOUR ME OFFLINE");
        put("ЭТО ТВОЙ ЛОТ", "THIS IS YOUR LOT");
        put("ПРОДАВЕЦ ОФЛАЙН", "SELLER OFFLINE");
        put("НУЖЕН СВОЙ ТЕРМИНАЛ", "NEED YOUR CONSOLE");
        put("МЭ ЗАБИТА", "ME IS FULL");
        put("НЕ ХВАТАЕТ ГЛЮОНОВ", "NOT ENOUGH GLUONS");
        put("цена", "price");
        put("КОНСОЛЬ · ", "CONSOLE · ");
        put("КОНСОЛЬ · ПРИВАТ · ", "CONSOLE · PRIVATE · ");
        put("КОШЕЛЁК ", "WALLET ");
        put("КОШЕЛЁК", "WALLET");
        put("Лотов: ", "Lots: ");
        put("В МЭ: ", "In ME: ");
        put(" типов", " types");
        put("Глюоны: ", "Gluons: ");
        put("Эпоха: ", "Era: ");
        put("ТИР: ", "TIER: ");
        put("макс ", "max ");
        put("ИТОГО: ", "TOTAL: ");
        put("Продавец: ", "Seller: ");
        put("Тир: ", "Tier: ");
        put("В МЭ продавца: ", "Seller's ME: ");
        put(" шт", " pcs");
        put("Цена: ", "Price: ");
        put("В инвентаре: ", "In inventory: ");
        put("Своя консоль: ", "Own console: ");
        put("онлайн", "online");
        put("офлайн", "offline");
        put("нет", "none");
        put("СТР ", "PAGE ");
        put("Поиск заявки...", "Search orders...");
        put("ЖДЁТ ТОВАР", "WAITING");
        put("МОЯ ЗАЯВКА", "MY ORDER");
        put("ЗАКРЫТА", "CLOSED");
        put("МЭ СКУПЩИКА ЗАБИТА", "BUYER'S ME IS FULL");
        put("НЕТ ДЕНЕГ", "NO FUNDS");
        put("Скупщик: ", "Buyer: ");
        put("ТВОЯ ЗАЯВКА", "YOUR ORDER");
        put("Это твоя заявка. Управлять ей можно только со своей консоли.",
                "This is your order. Manage it from your own console.");
        put("СКУПЩИК В СЕТИ", "BUYER ONLINE");
        put("СКУПЩИК ОФЛАЙН", "BUYER OFFLINE");
        put("ЗАЯВКИ НА СКУПКУ", "BUY REQUESTS");
        put("ЗАЯВКИ СЕТИ", "NETWORK ORDERS");
        put("НОВАЯ ЗАЯВКА", "NEW ORDER");
        put("ИЗ РУК", "FROM INV");
        put("СКОЛЬКО КУПИТЬ", "WANTED QTY");
        put("СОЗДАТЬ ЗАЯВКУ", "CREATE ORDER");
        put("СНЯТЬ ЗАЯВКУ", "CANCEL ORDER");
        put("ТОЧНО?", "SURE?");
        put("ТЫ", "YOU");
        put("осталось ", "left ");
        put("G/шт", "G/pc");
        put("ПРОДАТЬ", "SELL");
        put("Ты получишь:", "You receive:");
        put("ОСТАЛОСЬ КУПИТЬ", "LEFT TO BUY");
        put("ЦЕНА ЗА 1 ШТ", "PRICE PER ITEM");
        put("Товар придёт в твою МЭ, глюоны спишутся при продаже. Эпоха подставляется по предмету; ЛКМ — вперёд, ПКМ — назад.",
                "Goods arrive in your ME, gluons are charged on sale. The era comes from the item; LMB — next, RMB — previous.");
        put("Товар придёт в твою МЭ. Глюоны спишутся с баланса, когда продавец заполнит заявку. Если денег не хватит — сделка не пройдёт, продавец получит отказ.",
                "Goods arrive in your ME. Gluons are charged when a seller fills the order. If funds are short the deal is rejected and the seller is told.");
        put("Заявок пока нет. Создай свою в форме выше.",
                "No orders yet. Create one in the form above.");
        put("Все заявки офлайн.\nВключи «Показывать офлайн».",
                "All orders are offline.\nEnable \"Show offline\".");
        put("Ничего не найдено.\nПопробуй изменить запрос.",
                "Nothing found.\nTry another query.");
        put("Терминал скупщика офлайн.", "The buyer's console is offline.");
        put("В МЭ скупщика нет места под этот предмет.", "The buyer's ME has no room for this item.");
        put("Твоя консоль не может отдать товар: проверь свою МЭ.",
                "Your console cannot hand over goods: check your ME.");
        put("У скупщика может не хватить глюонов на весь остаток.",
                "The buyer may not have enough gluons for the whole remainder.");
        put("Товар уйдёт в МЭ скупщика, глюоны — тебе.",
                "Goods go to the buyer's ME, gluons to you.");
        put("Выбери заявку в списке — увидишь цену, остаток и кнопку «ПРОДАТЬ».\n\n"
                        + "Свои заявки создаются формой сверху: предмет, цена за 1 шт, эпоха и "
                        + "сколько всего готов купить.\n\n"
                        + "Товар уходит из твоей МЭ в МЭ скупщика, глюоны — тебе на баланс.",
                "Pick an order in the list to see the price, the remainder and the SELL button.\n\n"
                        + "Your own orders are created in the form above: item, unit price, era "
                        + "and how many you want to buy in total.\n\n"
                        + "Goods travel from your ME to the buyer's ME, gluons to your balance.");
    }

    private TerminalLang() {
    }

    /** Re-reads the shared UI language; call once per screen rebuild. */
    public static void reload() {
        russian = null;
    }

    public static boolean isRussian() {
        if (russian == null) {
            russian = detectRussian();
        }
        return russian;
    }

    public static String t(String value) {
        if (value == null || value.isEmpty() || isRussian()) {
            return value;
        }
        String translated = EN.get(value);
        return translated != null ? translated : value;
    }

    private static boolean detectRussian() {
        String code = readLanguage();
        if (code.startsWith("ru")) {
            return true;
        }
        if (code.startsWith("en")) {
            return false;
        }
        String selected = "en_us";
        try {
            selected = Minecraft.getInstance().getLanguageManager().getSelected();
        } catch (Throwable ignored) {
        }
        return selected != null && selected.toLowerCase(Locale.ROOT).startsWith("ru");
    }

    private static String readLanguage() {
        try {
            Path path = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get()
                    .resolve("coint_ui-client.json");
            if (!Files.isRegularFile(path)) {
                return "auto";
            }
            String json = Files.readString(path, StandardCharsets.UTF_8);
            com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(json)
                    .getAsJsonObject();
            if (root.has("language") && root.get("language").isJsonPrimitive()) {
                return root.get("language").getAsString().toLowerCase(Locale.ROOT);
            }
        } catch (Throwable ignored) {
        }
        return "auto";
    }

    private static void put(String ru, String en) {
        EN.put(ru, en);
    }
}
