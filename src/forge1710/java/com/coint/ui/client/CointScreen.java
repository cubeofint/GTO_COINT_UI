package com.coint.ui.client;

import static com.coint.ui.client.ClientProxy.msg;
import static com.coint.ui.client.ClientProxy.view;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.coint.economy.economy.GluonMath;
import com.coint.ui.client.radio.RadioPlayer;
import com.coint.ui.client.radio.RadioStation;
import com.coint.ui.client.radio.RadioStations;
import com.coint.ui.data.Achievements;
import com.coint.ui.data.BpReward;
import com.coint.ui.data.Quests;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.network.CointNetwork;
import com.coint.ui.npc.NpcKind;

/** Native Forge 1.7.10 screen, drawn at half scale on the 1920×1080 design artboard. */
public final class CointScreen extends GuiScreen {

    private static final int WIDTH = 960;
    private static final int HEIGHT = 540;
    private static final int X = 222;
    private static final int WHITE = 0xFFE9F3FF;
    private static final int MUTED = 0xFF91A9C6;
    private static final int CYAN = 0xFF72DDED;
    private static final int GOLD = 0xFFFFD166;
    private static final int GREEN = 0xFF71E1AB;
    private static final int DARK = 0xFF122137;
    private static final int CARD = 0xFF1B304B;
    private static final String[] TABS = { "profile", "pass", "cases", "quests", "achievements", "trade", "wallet",
        "market", "cosmetics", "radio", "settings" };

    private record Hit(int x, int y, int width, int height, Runnable action) {

        boolean at(int mx, int my) {
            return x <= mx && mx < x + width && y <= my && my < y + height;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final Map<Integer, Integer> tradeOffer = new LinkedHashMap<>();
    private final RenderItem items = new RenderItem();
    private String tab;
    private int page;
    private int choice;
    private int variant;
    private int mx, my, originX, originY;
    private float scale;
    private boolean ownMarket;
    private long revision;
    private NBTTagCompound seenOffer;
    private ItemStack hoveredStack;
    private GuiTextField first, second, third;

    public CointScreen(String tab) {
        this.tab = tab.isBlank() ? "profile" : tab;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        first = new GuiTextField(fontRendererObj, 0, 0, 168, 22);
        second = new GuiTextField(fontRendererObj, 0, 0, 144, 22);
        third = new GuiTextField(fontRendererObj, 0, 0, 110, 22);
        first.setMaxStringLength(64);
        second.setMaxStringLength(240);
        third.setMaxStringLength(32);
        Keyboard.enableRepeatEvents(true);
        refresh();
    }

    private void refresh() {
        if (tab.equals("npc") && view("npc").hasKey("entity")) {
            send("npc", "", 0L, view("npc").getInteger("entity"));
        } else if (tab.equals("prices")) {
            send("prices", first.getText(), 0L, 0);
        } else if (!tab.equals("radio") && !tab.equals("settings") && !tab.equals("me")) {
            ClientProxy.viewRequest(tab);
        }
    }

    private void open(String next) {
        if (tab.equals(next)) return;
        tab = next;
        page = choice = variant = 0;
        ownMarket = false;
        first.setText("");
        second.setText("");
        third.setText("");
        first.setFocused(false);
        second.setFocused(false);
        third.setFocused(false);
        refresh();
    }

    @Override
    public void updateScreen() {
        for (GuiTextField field : fields()) field.updateCursorCounter();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        scale = Math.min(width / (float) WIDTH, height / (float) HEIGHT);
        originX = (int) (width - WIDTH * scale) / 2;
        originY = (int) (height - HEIGHT * scale) / 2;
        mx = (int) Math.floor((mouseX - originX) / scale);
        my = (int) Math.floor((mouseY - originY) / scale);
        hits.clear();
        hoveredStack = null;
        for (GuiTextField field : fields()) field.setVisible(false);

        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(originX, originY, 0);
            GL11.glScalef(scale, scale, 1);
            rect(22, 23, 938, 517, 0xED0B1426);
            rect(22, 23, 938, 26, CYAN);
            rect(24, 26, 199, 516, DARK);
            title("COINT", 42, 42, GOLD);
            text("GREGTECH NEW HORIZONS", 42, 66, MUTED);
            int y = 92;
            for (String id : TABS) {
                navigation(id, y);
                y += 30;
            }
            if (view("profile").getBoolean("admin")) {
                navigation("economy", y);
                navigation("prices", y + 30);
            }
            if (tab.equals("npc") || tab.equals("me")) navigation(tab, 482);
            button("×", 894, 38, 28, () -> mc.displayGuiScreen(null));
            title(tabName(tab), X, 39, WHITE);
            money(view("balance").getLong("balance"), 703, 45, GOLD);
            rect(X, 70, 915, 71, 0xFF3B5979);

            switch (tab) {
                case "profile" -> profile();
                case "pass" -> pass();
                case "cases" -> cases();
                case "quests" -> quests();
                case "achievements" -> achievements();
                case "trade" -> trade();
                case "wallet" -> wallet();
                case "market" -> market();
                case "me" -> me();
                case "cosmetics" -> cosmetics();
                case "radio" -> radio();
                case "settings" -> settings();
                case "npc" -> npc();
                case "prices" -> prices();
                case "economy" -> economy();
                default -> profile();
            }
            if (hoveredStack != null) renderToolTip(hoveredStack, Math.min(780, mx + 8), Math.min(482, my));
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void navigation(String id, int y) {
        boolean active = id.equals(tab);
        Hit hit = new Hit(36, y, 150, 25, () -> open(id));
        hits.add(hit);
        rect(36, y, 186, y + 25, active ? 0xFF254665 : hit.at(mx, my) ? CARD : DARK);
        if (active) rect(36, y, 39, y + 25, CYAN);
        text(tabName(id), 47, y + 8, active ? WHITE : MUTED);
    }

    private String tabName(String id) {
        return switch (id) {
            case "pass" -> msg("coint_ui.tab.battlepass");
            case "trade" -> msg("coint_ui.tab.exchange");
            case "market", "cosmetics", "radio", "npc", "economy", "prices", "me" -> msg("coint_gtnh." + id);
            default -> msg("coint_ui.tab." + id);
        };
    }

    private void profile() {
        NBTTagCompound data = view("profile");
        rect(X, 85, 909, 210, CARD);
        String player = data.getString("name");
        if (player.isEmpty() && mc.thePlayer != null) player = mc.thePlayer.getCommandSenderName();
        title(player, X + 15, 103, CYAN);
        text(msg("coint_gtnh.era", data.getString("tier")), X + 15, 134, WHITE);
        text(msg("coint_gtnh.level", view("bp").getInteger("level")), X + 15, 152, GOLD);
        long joined = data.getLong("joined");
        if (joined != 0) text(
            msg("coint_gtnh.joined", new SimpleDateFormat("yyyy-MM-dd").format(new Date(joined))),
            X + 15,
            178,
            MUTED);
        button(tabName("pass"), X, 230, 126, () -> open("pass"));
        button(tabName("quests"), X + 137, 230, 126, () -> open("quests"));
        button(tabName("wallet"), X + 274, 230, 126, () -> open("wallet"));
    }

    private void pass() {
        NBTTagCompound bp = view("bp");
        NBTTagList rewards = view("rewards").getTagList("entries", 10);
        int max = Math.max(1, bp.getInteger("max"));
        int level = Math.max(1, bp.getInteger("level"));
        int pages = Math.max(1, (max + 4) / 5);
        page = Math.max(0, Math.min(page, pages - 1));
        int xp = bp.getInteger("xp");
        int needed = Math.max(1, bp.getInteger("needed"));
        text(
            msg("coint_gtnh.level", level) + " / " + max + (bp.getBoolean("premium") ? "  ·  PREMIUM" : ""),
            X,
            86,
            GOLD);
        bar(X, 105, 360, 8, level == max ? 1f : xp / (float) needed, GOLD);
        text(level == max ? msg("coint_gtnh.complete") : xp + " / " + needed + " XP", X + 375, 103, MUTED);
        button(msg("coint_gtnh.claim_all"), 776, 89, 130, () -> send("claimAll", "", 0L));
        text("FREE", X, 129, CYAN);
        text("PREMIUM", X, 276, GOLD);
        for (int i = 0; i < 5; i++) {
            int tier = page * 5 + i + 1;
            if (tier > max || tier > rewards.tagCount()) break;
            NBTTagCompound row = rewards.getCompoundTagAt(tier - 1);
            reward(tier, false, row.getCompoundTag("free"), bp, X + i * 139, 145);
            reward(tier, true, row.getCompoundTag("premium"), bp, X + i * 139, 292);
        }
        pager(465, page, pages, d -> page += d);
    }

    private void reward(int tier, boolean premium, NBTTagCompound prize, NBTTagCompound bp, int x, int y) {
        long gluons = prize.getLong("gluons");
        ItemStack stack = LegacyItems.read(prize);
        boolean claimed = has(bp.getIntArray(premium ? "premiumClaimed" : "free"), tier);
        boolean ready = bp.getInteger("level") >= tier && (!premium || bp.getBoolean("premium"));
        int accent = premium ? GOLD : CYAN;
        rect(x, y, x + 129, y + 118, ready ? CARD : DARK);
        rect(x, y, x + 129, y + 2, ready ? accent : 0xFF44617E);
        text("#" + tier, x + 8, y + 9, accent);
        if (stack != null) item(stack, x + 50, y + 29, 2f, true);
        if (gluons > 0) money(gluons, x + 9, y + 49, GOLD);
        if (stack == null && gluons == 0) return;
        if (claimed) text(msg("coint_gtnh.claimed"), x + 10, y + 94, GREEN);
        else if (ready)
            button(msg("coint_gtnh.claim"), x + 8, y + 86, 113, () -> send("claim", "", 0L, tier, premium ? 1 : 0));
        else text(msg("coint_gtnh.locked"), x + 10, y + 94, MUTED);
    }

    private void cases() {
        NBTTagCompound data = view("cases");
        NBTTagCompound pending = data.getCompoundTag("pending");
        NBTTagCompound roll = view("caseRoll");
        long elapsed = System.currentTimeMillis() - roll.getLong("received");
        NBTTagList list = data.getTagList("entries", 10);
        for (int i = 0; i < list.tagCount() && i < 12; i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            int x = X + (i % 5) * 137;
            int y = 90 + (i / 5) * 100;
            rect(x, y, x + 128, y + 94, CARD);
            String art = row.getString("art");
            if (!art.isBlank())
                texture("textures/gui/cases/" + art + (art.endsWith(".png") ? "" : ".png"), x + 48, y + 6, 32, 32);
            text(shorten(row.getString("name"), 110), x + 9, y + 44, WHITE);
            text("×" + row.getInteger("count"), x + 9, y + 60, CYAN);
            if (!pending.hasKey("id") && row.getInteger("count") > 0) {
                button(
                    msg("coint_gtnh.open_case"),
                    x + 41,
                    y + 65,
                    77,
                    () -> send("caseOpen", row.getString("id"), 0L));
            }
        }
        if (!pending.hasKey("id")) return;
        NBTTagList reel = roll.getTagList("reel", 10);
        if (reel.tagCount() > 0 && elapsed >= 0L && elapsed < 3_000L) {
            double progress = elapsed / 3_000D;
            int center = (int) ((1D - Math.pow(1D - progress, 3D)) * roll.getInteger("resultIndex"));
            for (int i = -4; i <= 4; i++) {
                int idx = Math.max(0, Math.min(reel.tagCount() - 1, center + i));
                int x = X + (i + 4) * 70;
                rect(x, 399, x + 62, 457, i == 0 ? 0xFF2D5A78 : DARK);
                item(LegacyItems.read(reel.getCompoundTagAt(idx)), x + 17, 413, 1.75F, true);
            }
        } else {
            ItemStack reward = LegacyItems.read(pending);
            item(reward, X + 4, 420, 2f, true);
            if (reward != null) text(
                BpReward.item(reward)
                    .display(),
                X + 45,
                431,
                GOLD);
            button(msg("coint_gtnh.claim"), X + 425, 423, 160, () -> send("caseClaim", "", 0L));
        }
    }

    private void quests() {
        NBTTagCompound quests = view("quests");
        questGroup(quests.getTagList("daily", 10), msg("coint_gtnh.daily"), X);
        questGroup(quests.getTagList("weekly", 10), msg("coint_gtnh.weekly"), X + 350);
        button(msg("coint_gtnh.refresh"), X, 459, 103, this::refresh);
    }

    private void questGroup(NBTTagList list, String title, int x) {
        text(title, x, 87, CYAN);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            int y = 110 + i * 66;
            rect(x, y, x + 334, y + 58, CARD);
            text(questName(row.getString("metric")), x + 10, y + 11, WHITE);
            int progress = row.getInteger("progress");
            int target = Math.max(1, row.getInteger("target"));
            text(progress + " / " + target, x + 11, y + 28, row.getBoolean("done") ? GREEN : MUTED);
            bar(x + 10, y + 43, 309, 5, progress / (float) target, row.getBoolean("done") ? GREEN : CYAN);
        }
    }

    private static String questName(String metric) {
        String key = "coint_ui.quest.metric." + metric.toLowerCase(Locale.ROOT);
        String translated = msg(key);
        return translated.equals(key) ? Quests.metricName(metric) : translated;
    }

    private void achievements() {
        NBTTagList list = view("achievements").getTagList("entries", 10);
        table(list.tagCount(), 93, 26, 13, i -> {
            NBTTagCompound row = list.getCompoundTagAt(i);
            Achievements.Def def = Achievements.byId(row.getString("id"));
            if (def == null) return;
            int y = 93 + (i % 13) * 26;
            text(
                questName(
                    def.metric()
                        .name()),
                X + 10,
                y + 9,
                WHITE);
            text(msg("coint_gtnh.level", row.getInteger("tier")), X + 355, y + 9, GOLD);
            text(Integer.toString(row.getInteger("value")), X + 547, y + 9, MUTED);
        });
    }

    private void wallet() {
        NBTTagCompound wallet = view("wallet");
        field(first, X, 106, msg("coint_gtnh.player"));
        field(second, X + 186, 106, msg("coint_gtnh.amount"));
        button(msg("coint_gtnh.pay"), X + 345, 105, 112, () -> withMoney(second, n -> send("pay", first.getText(), n)));
        NBTTagList list = wallet.getTagList("entries", 10);
        table(list.tagCount(), 154, 25, 12, i -> {
            NBTTagCompound row = list.getCompoundTagAt(i);
            int y = 154 + (i % 12) * 25;
            text(row.getString("type"), X + 10, y + 9, MUTED);
            text(shorten(row.getString("counterparty"), 142), X + 115, y + 9, WHITE);
            text(shorten(row.getString("reason"), 230), X + 279, y + 9, MUTED);
            money(
                row.getLong("amount"),
                X + 557,
                y + 9,
                row.getString("direction")
                    .equals("OUT") ? GOLD : GREEN);
        });
    }

    private void trade() {
        NBTTagCompound trade = view("trade");
        if (!trade.hasKey("other")) {
            field(first, X, 111, msg("coint_gtnh.player"));
            button(msg("coint_gtnh.trade_request"), X + 182, 109, 170, () -> send("tradeRequest", first.getText(), 0L));
            String from = view("tradeIncoming").getString("from");
            if (!from.isBlank()) {
                text(msg("coint_gtnh.trade_incoming", from), X, 155, GOLD);
                button(msg("coint_gtnh.accept"), X, 174, 100, () -> send("tradeAccept", from, 0L));
                button(msg("coint_gtnh.decline"), X + 110, 174, 100, () -> send("tradeDecline", from, 0L));
            }
            NBTTagList online = view("online").getTagList("entries", 8);
            for (int i = 0; i < online.tagCount() && i < 24; i++) {
                String name = online.getStringTagAt(i);
                button(shorten(name, 141), X + (i % 4) * 172, 221 + (i / 4) * 32, 160, () -> first.setText(name));
            }
            return;
        }
        if (seenOffer != trade && trade.getLong("revision") >= revision) {
            int[] slots = trade.getIntArray("slots");
            int[] counts = trade.getIntArray("counts");
            tradeOffer.clear();
            for (int i = 0; i < Math.min(slots.length, counts.length); i++)
                if (slots[i] >= 0) tradeOffer.put(slots[i], counts[i]);
            if (seenOffer == null) first.setText(GluonMath.formatPlain(trade.getLong("ownCoins")));
        }
        seenOffer = trade;
        text(
            trade.getString("self") + " · " + GluonMath.format(trade.getLong("ownCoins")) + " G",
            X,
            92,
            trade.getBoolean("ownReady") ? GREEN : WHITE);
        text(
            trade.getString("other") + " · " + GluonMath.format(trade.getLong("theirCoins")) + " G",
            X + 350,
            92,
            trade.getBoolean("theirReady") ? GREEN : WHITE);
        offer(trade.getTagList("own", 10), X, 111);
        offer(trade.getTagList("their", 10), X + 350, 111);
        text(msg("coint_gtnh.inventory_offer"), X, 240, MUTED);
        for (int i = 0; i < 36; i++) {
            int slot = i;
            int x = X + (i % 9) * 38;
            int y = 259 + (i / 9) * 38;
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            rect(x, y, x + 35, y + 35, tradeOffer.containsKey(i) ? 0xFF28664E : DARK);
            item(stack, x + 4, y + 4, 1.5F, true);
            if (!LegacyItems.empty(stack)) hits.add(new Hit(x, y, 35, 35, () -> {
                if (tradeOffer.remove(slot) == null && tradeOffer.size() < 27) {
                    tradeOffer.put(slot, isShiftKeyDown() ? 1 : stack.stackSize);
                }
                pushTrade();
            }));
        }
        field(first, X + 365, 259, msg("coint_gtnh.amount"));
        button(msg("coint_gtnh.apply"), X + 545, 258, 115, this::pushTrade);
        field(second, X + 365, 323, msg("coint_gtnh.chat"));
        button(msg("coint_gtnh.send"), X + 526, 323, 134, () -> {
            send("tradeChat", second.getText(), 0L);
            second.setText("");
        });
        text(shorten(view("tradeChat").getString("text"), 315), X + 365, 360, MUTED);
        button(msg("coint_gtnh.confirm"), X + 365, 391, 140, () -> send("tradeConfirm", "", 0L));
        button(msg("coint_gtnh.cancel"), X + 520, 391, 140, () -> send("tradeCancel", "", 0L));
        int time = trade.getInteger("remaining");
        if (time > 0) text(msg("coint_gtnh.countdown", time), X + 365, 429, GOLD);
    }

    private void offer(NBTTagList list, int x, int y) {
        for (int i = 0; i < Math.min(27, list.tagCount()); i++) {
            int xx = x + (i % 9) * 36;
            int yy = y + (i / 9) * 36;
            rect(xx, yy, xx + 33, yy + 33, CARD);
            item(LegacyItems.read(list.getCompoundTagAt(i)), xx + 5, yy + 5, 1.35F, true);
        }
    }

    private void pushTrade() {
        int[] args = new int[tradeOffer.size() * 2];
        int i = 0;
        for (Map.Entry<Integer, Integer> entry : tradeOffer.entrySet()) {
            args[i++] = entry.getKey();
            args[i++] = entry.getValue();
        }
        if (first.getText()
            .isBlank()) CointNetwork.action("tradeOffer", "", 0L, ++revision, args);
        else withMoney(first, n -> CointNetwork.action("tradeOffer", "", n, ++revision, args));
    }

    private void market() {
        NBTTagCompound market = view("market");
        NBTTagList list = market.getTagList("entries", 10);
        field(first, X, 103, msg("coint_gtnh.search"));
        button(msg("coint_gtnh.search"), X + 180, 102, 89, () -> loadMarket(0));
        button(msg(ownMarket ? "coint_gtnh.all_lots" : "coint_gtnh.own_lots"), X + 279, 102, 122, () -> {
            ownMarket = !ownMarket;
            loadMarket(0);
        });
        if (market.getInteger("deliveries") > 0)
            button(msg("coint_gtnh.collect"), X + 422, 102, 114, () -> send("marketCollect", "", 0L));
        if (market.getBoolean("me")) button("ME", X + 547, 102, 110, () -> {
            open("me");
            send("me", "", 0L, 0);
        });
        for (int i = 0; i < list.tagCount(); i++) {
            int index = i;
            NBTTagCompound row = list.getCompoundTagAt(i);
            ItemStack stack = LegacyItems.read(row.getCompoundTag("stack"));
            int y = 136 + i * 24;
            rect(X, y, 903, y + 22, i == choice ? 0xFF2C506B : CARD);
            hits.add(new Hit(X, y, 681, 22, () -> choice = index));
            item(stack, X + 8, y + 3, 1f, false);
            if (stack != null)
                text(shorten(stack.stackSize + " × " + stack.getDisplayName(), 245), X + 34, y + 7, WHITE);
            text(row.getString("seller"), X + 280, y + 7, MUTED);
            text(row.getBoolean("order") ? msg("coint_gtnh.order") : msg("coint_gtnh.lot"), X + 397, y + 7, CYAN);
            if (row.getLong("quote") > 0L) money(row.getLong("quote"), X + 523, y + 7, GOLD);
            else text(msg("coint_gtnh.locked"), X + 523, y + 7, MUTED);
        }
        if (list.tagCount() > 0 && choice >= 0 && choice < list.tagCount()) {
            NBTTagCompound row = list.getCompoundTagAt(choice);
            boolean own = row.getBoolean("own");
            String label = own ? "withdraw" : row.getBoolean("order") ? "fill_order" : "buy";
            button(
                msg("coint_gtnh." + label) + " #" + row.getLong("id"),
                X + 389,
                432,
                166,
                () -> send(own ? "marketWithdraw" : "marketDeal", "", row.getLong("id")));
        }
        pager(
            431,
            market.getInteger("page"),
            Math.max(1, market.getInteger("pages")),
            d -> loadMarket(market.getInteger("page") + d));
        if (market.getBoolean("owner")) {
            field(second, X, 477, msg("coint_gtnh.price"));
            field(third, X + 156, 477, msg("coint_gtnh.quantity"));
            button(msg("coint_gtnh.sell_hand"), X + 281, 477, 163, () -> createListing(false));
            button(msg("coint_gtnh.new_order"), X + 459, 477, 163, () -> createListing(true));
        }
    }

    private void loadMarket(int page) {
        choice = 0;
        send("market", first.getText(), 0L, page, ownMarket ? 1 : 0);
    }

    private void createListing(boolean order) {
        int count = quantity(third, 1);
        if (count > 0)
            withMoney(second, n -> send("marketList", "", n, mc.thePlayer.inventory.currentItem, count, order ? 1 : 0));
    }

    private void me() {
        NBTTagCompound data = view("me");
        NBTTagList list = data.getTagList("entries", 10);
        field(first, X, 103, msg("coint_gtnh.search"));
        button(msg("coint_gtnh.search"), X + 180, 102, 95, () -> send("me", first.getText(), 0L, 0));
        button(tabName("market"), X + 298, 102, 112, () -> open("market"));
        for (int i = 0; i < list.tagCount(); i++) {
            int index = i;
            NBTTagCompound row = list.getCompoundTagAt(i);
            ItemStack stack = LegacyItems.read(row);
            int y = 137 + i * 24;
            rect(X, y, 903, y + 22, choice == i ? 0xFF2C506B : CARD);
            hits.add(new Hit(X, y, 681, 22, () -> choice = index));
            item(stack, X + 8, y + 3, 1f, false);
            if (stack != null) text(shorten(stack.getDisplayName(), 440), X + 34, y + 7, WHITE);
            text("×" + row.getLong("quantity"), X + 547, y + 7, CYAN);
        }
        int currentPage = data.getInteger("page");
        pager(430, currentPage, currentPage + (data.getBoolean("more") ? 2 : 1), d -> {
            choice = 0;
            send("me", first.getText(), 0L, currentPage + d);
        });
        field(second, X, 474, msg("coint_gtnh.price"));
        field(third, X + 157, 474, msg("coint_gtnh.quantity"));
        if (choice >= 0 && choice < list.tagCount()) button(msg("coint_gtnh.sell_me"), X + 283, 474, 152, () -> {
            int count = quantity(third, 1);
            if (count > 0)
                withMoney(second, n -> CointNetwork.action("meList", "", n, data.getLong("revision"), choice, count));
        });
    }

    private void cosmetics() {
        NBTTagList list = view("cosmetics").getTagList("entries", 10);
        int pages = Math.max(1, (list.tagCount() + 8) / 9);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * 9; i < list.tagCount() && i < page * 9 + 9; i++) {
            int index = i;
            NBTTagCompound row = list.getCompoundTagAt(i);
            int y = 92 + (i % 9) * 38;
            rect(X, y, X + 412, y + 34, choice == i ? 0xFF2C506B : CARD);
            hits.add(new Hit(X, y, 412, 34, () -> {
                choice = index;
                variant = row.getInteger("variant");
            }));
            text(shorten(msg("item.coint_cosmetics." + row.getString("id")), 251), X + 10, y + 12, WHITE);
            text(
                row.getBoolean("equipped") ? msg("coint_gtnh.equipped") : row.getString("access"),
                X + 293,
                y + 12,
                row.getBoolean("available") ? GOLD : MUTED);
        }
        if (choice < list.tagCount()) {
            NBTTagCompound data = list.getCompoundTagAt(choice);
            String id = data.getString("id");
            rect(X + 431, 95, 903, 377, DARK);
            CosmeticRenderer.preview(id, variant, X + 557, 237);
            text(shorten(msg("item.coint_cosmetics." + id), 220), X + 445, 111, WHITE);
            int variants = data.getInteger("variants");
            if (variants > 1) button(
                msg("coint_gtnh.palette") + " " + (variant + 1),
                X + 449,
                339,
                188,
                () -> variant = (variant + 1) % variants);
            if (data.getBoolean("available")) {
                button(msg("coint_gtnh.equip"), X + 437, 387, 116, () -> send("cosmetic", id, 0L, variant, 1));
                if (data.getBoolean("equipped"))
                    button(msg("coint_gtnh.unequip"), X + 567, 387, 116, () -> send("cosmetic", id, 0L, variant, 0));
            }
        }
        pager(456, page, pages, d -> {
            page += d;
            choice = page * 9;
            variant = 0;
        });
    }

    private void radio() {
        List<RadioStation> stations = RadioStations.all();
        if (stations.isEmpty()) return;
        int pages = Math.max(1, (stations.size() + 9) / 10);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * 10; i < stations.size() && i < page * 10 + 10; i++) {
            RadioStation station = stations.get(i);
            int y = 92 + (i % 10) * 31;
            button(shorten(station.name(), 250), X, y, 270, () -> {
                ClientPrefs.radio(station.id());
                RadioPlayer.play(station);
            });
        }
        RadioStation station = RadioPlayer.station();
        text(station == null ? "" : station.name(), X + 300, 103, CYAN);
        text(shorten(RadioPlayer.nowPlaying(), 370), X + 300, 125, MUTED);
        text(shorten(RadioPlayer.error(), 370), X + 300, 144, GOLD);
        button(RadioPlayer.isOn() ? msg("coint_gtnh.stop") : msg("coint_gtnh.play"), X + 300, 174, 118, () -> {
            if (RadioPlayer.isOn()) RadioPlayer.stop();
            else {
                RadioStation saved = RadioStations.byId(ClientPrefs.radio());
                RadioPlayer.play(saved == null ? RadioStations.first() : saved);
            }
        });
        button("−", X + 300, 217, 39, () -> volume(-5));
        text(ClientPrefs.volume() + "%", X + 354, 225, WHITE);
        button("+", X + 406, 217, 39, () -> volume(5));
        bar(X + 300, 257, 230, 6, RadioPlayer.level(), CYAN);
        field(first, X + 297, 303, msg("coint_gtnh.station"));
        field(second, X + 482, 303, "URL");
        button(msg("coint_gtnh.add_station"), X + 297, 339, 199, () -> {
            if (!ClientPrefs.addStation(first.getText(), second.getText()))
                ClientProxy.toast(msg("coint_gtnh.bad_station"));
            else {
                first.setText("");
                second.setText("");
            }
        });
        pager(450, page, pages, d -> page += d);
    }

    private void volume(int offset) {
        ClientPrefs.volume(ClientPrefs.volume() + offset);
        RadioPlayer.setVolume(ClientPrefs.volume());
    }

    private void settings() {
        setting("hud", ClientPrefs.hud(), 100);
        setting("toasts", ClientPrefs.toasts(), 141);
        setting("prices", ClientPrefs.prices(), 182);
        setting("radio", ClientPrefs.radioOverlay(), 223);
    }

    private void setting(String key, boolean active, int y) {
        text(msg("coint_gtnh.settings_" + key), X, y + 8, WHITE);
        button(msg(active ? "coint_gtnh.on" : "coint_gtnh.off"), X + 265, y, 130, () -> ClientPrefs.toggle(key));
    }

    private void npc() {
        NBTTagCompound npc = view("npc");
        text(
            msg(
                NpcKind.of(npc.getString("npc"))
                    .nameKey())
                + " · "
                + msg("coint_gtnh.era", npc.getString("tier")),
            X,
            94,
            CYAN);
        text(msg("coint_gtnh.npc_left", npc.getInteger("left")), X, 115, MUTED);
        button(msg("coint_gtnh.refresh"), 776, 103, 120, this::refresh);
        NBTTagList list = npc.getTagList("entries", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            int index = i;
            NBTTagCompound row = list.getCompoundTagAt(i);
            int y = 149 + i * 49;
            rect(X, y, X + 333, y + 44, choice == i ? 0xFF2C506B : CARD);
            hits.add(new Hit(X, y, 333, 44, () -> choice = index));
            text(
                shorten(row.getBoolean("revealed") ? row.getString("title") : msg("coint_gtnh.contract", i + 1), 300),
                X + 10,
                y + 14,
                row.getBoolean("done") ? GREEN : WHITE);
        }
        if (choice >= list.tagCount()) return;
        NBTTagCompound selected = list.getCompoundTagAt(choice);
        if (selected.getBoolean("done")) text(msg("coint_gtnh.complete"), X + 356, 163, GREEN);
        else if (!selected.getBoolean("revealed")) {
            button(
                msg("coint_gtnh.reveal"),
                X + 357,
                151,
                146,
                () -> send("npcReveal", "", 0L, npc.getInteger("entity"), selected.getInteger("slot")));
        } else {
            NBTTagList requirements = selected.getTagList("requirements", 10);
            for (int i = 0; i < requirements.tagCount(); i++) {
                NBTTagCompound line = requirements.getCompoundTagAt(i);
                int have = line.getInteger("have");
                int need = line.getInteger("need");
                text(shorten(line.getString("title"), 235), X + 354, 150 + 19 * i, WHITE);
                text(have + " / " + need, X + 599, 150 + 19 * i, have >= need ? GREEN : MUTED);
            }
            text(selected.getInteger("xp") + " XP · " + selected.getInteger("gluons") + " G", X + 354, 393, GOLD);
            button(
                msg("coint_gtnh.hand_in"),
                X + 354,
                414,
                150,
                () -> send("npcClaim", "", 0L, npc.getInteger("entity"), selected.getInteger("slot")));
        }
    }

    private void prices() {
        NBTTagCompound data = view("prices");
        NBTTagList list = data.getTagList("entries", 10);
        field(first, X, 106, msg("coint_gtnh.search"));
        button(msg("coint_gtnh.search"), X + 180, 105, 97, () -> send("prices", first.getText(), 0L, 0));
        text(shorten(data.getString("status"), 280), X + 294, 113, CYAN);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            int y = 142 + i * 24;
            rect(X, y, 903, y + 22, CARD);
            text(shorten(row.getString("id"), 326), X + 9, y + 7, WHITE);
            money(row.getLong("price"), X + 343, y + 7, GOLD);
            text(shorten(row.getString("machine"), 242), X + 440, y + 7, MUTED);
        }
        pager(
            450,
            data.getInteger("page"),
            Math.max(1, data.getInteger("pages")),
            d -> send("prices", first.getText(), 0L, data.getInteger("page") + d));
    }

    private void economy() {
        NBTTagCompound data = view("economy");
        text(msg("coint_gtnh.supply", GluonMath.format(data.getLong("supply"))), X, 88, GOLD);
        text(msg("coint_gtnh.volume_day", GluonMath.format(data.getLong("volume"))), X + 260, 88, CYAN);
        text(msg("coint_gtnh.accounts", data.getInteger("accounts")), X + 538, 88, MUTED);
        NBTTagList chart = data.getTagList("chart", 4);
        rect(X, 107, 905, 204, DARK);
        long max = 1L;
        long[] values = new long[chart.tagCount()];
        for (int i = 0; i < values.length; i++) {
            try {
                values[i] = Long.parseLong(
                    chart.getStringTagAt(i)
                        .replaceAll("[lL]$", ""));
            } catch (NumberFormatException ignored) {
                values[i] = 0L;
            }
            max = Math.max(max, values[i]);
        }
        for (int i = 0; i < values.length; i++) {
            int barHeight = (int) (88D * values[i] / max);
            rect(X + 5 + 32 * i, 199 - barHeight, X + 25 + 32 * i, 199, CYAN);
        }
        NBTTagList list = data.getTagList("entries", 10);
        table(list.tagCount(), 215, 23, 10, i -> {
            NBTTagCompound row = list.getCompoundTagAt(i);
            int y = 215 + (i % 10) * 23;
            text(shorten(row.getString("from") + " → " + row.getString("to"), 255), X + 8, y + 8, WHITE);
            text(shorten(row.getString("reason"), 230), X + 275, y + 8, MUTED);
            money(row.getLong("amount"), X + 547, y + 8, GOLD);
        });
    }

    private void table(int total, int y, int rowHeight, int perPage, java.util.function.IntConsumer draw) {
        int pages = Math.max(1, (total + perPage - 1) / perPage);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = page * perPage; i < total && i < (page + 1) * perPage; i++) {
            int top = y + (i % perPage) * rowHeight;
            rect(X, top, 903, top + rowHeight - 2, CARD);
            draw.accept(i);
        }
        pager(458, page, pages, delta -> page += delta);
    }

    private void pager(int y, int current, int pages, java.util.function.IntConsumer turn) {
        if (current > 0) button("‹", X, y, 33, () -> turn.accept(-1));
        text((current + 1) + " / " + pages, X + 49, y + 8, MUTED);
        if (current + 1 < pages) button("›", X + 101, y, 33, () -> turn.accept(1));
    }

    private void field(GuiTextField field, int x, int y, String hint) {
        text(hint, x, y - 12, MUTED);
        field.xPosition = x;
        field.yPosition = y;
        field.setVisible(true);
        field.drawTextBox();
    }

    private GuiTextField[] fields() {
        return new GuiTextField[] { first, second, third };
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        Hit hit = new Hit(x, y, w, 24, action);
        rect(x, y, x + w, y + 24, hit.at(mx, my) ? 0xFF335D80 : 0xFF253E5F);
        text(shorten(label, w - 13), x + 7, y + 8, WHITE);
        hits.add(hit);
    }

    private void item(ItemStack stack, int x, int y, float zoom, boolean count) {
        if (LegacyItems.empty(stack)) return;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(x, y, 0);
            GL11.glScalef(zoom, zoom, 1f);
            RenderHelper.enableGUIStandardItemLighting();
            items.renderItemAndEffectIntoGUI(fontRendererObj, mc.getTextureManager(), stack, 0, 0);
            if (count) items.renderItemOverlayIntoGUI(fontRendererObj, mc.getTextureManager(), stack, 0, 0);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glPopMatrix();
        }
        if (mx >= x && mx < x + zoom * 16 && my >= y && my < y + zoom * 16) hoveredStack = stack;
    }

    private void texture(String path, int x, int y, int w, int h) {
        mc.getTextureManager()
            .bindTexture(new ResourceLocation("coint_ui", path));
        GL11.glColor4f(1, 1, 1, 1);
        Gui.func_146110_a(x, y, 0, 0, w, h, w, h);
    }

    private void bar(int x, int y, int w, int h, float progress, int color) {
        rect(x, y, x + w, y + h, CARD);
        rect(x, y, x + Math.round(w * Math.max(0, Math.min(1, progress))), y + h, color);
    }

    private void title(String value, int x, int y, int color) {
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
        GL11.glScalef(1.7F, 1.7F, 1F);
        text(value, 0, 0, color);
        GL11.glPopMatrix();
    }

    private void text(String content, int x, int y, int color) {
        fontRendererObj.drawStringWithShadow(content, x, y, color);
    }

    private void rect(int left, int top, int right, int bottom, int color) {
        drawRect(left, top, right, bottom, color);
    }

    private void money(long units, int x, int y, int color) {
        text(GluonMath.format(units) + " G", x, y, color);
    }

    private String shorten(String text, int limit) {
        return fontRendererObj.trimStringToWidth(text, limit);
    }

    private static boolean has(int[] values, int n) {
        return Arrays.stream(values)
            .anyMatch(value -> value == n);
    }

    private static void send(String verb, String name, long value, int... args) {
        CointNetwork.action(verb, name, value, 0L, args);
    }

    private void withMoney(GuiTextField input, java.util.function.LongConsumer use) {
        try {
            long value = GluonMath.parse(input.getText());
            if (value < 0L) throw new IllegalArgumentException();
            use.accept(value);
        } catch (IllegalArgumentException | ArithmeticException e) {
            ClientProxy.toast(msg("coint_gtnh.bad_amount"));
        }
    }

    private int quantity(GuiTextField input, int defaultCount) {
        try {
            int count = input.getText()
                .isBlank() ? defaultCount : Integer.parseInt(input.getText());
            if (count < 1 || count > 4096) throw new IllegalArgumentException();
            return count;
        } catch (IllegalArgumentException e) {
            ClientProxy.toast(msg("coint_gtnh.bad_amount"));
            return 0;
        }
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        int logicalX = (int) Math.floor((x - originX) / scale);
        int logicalY = (int) Math.floor((y - originY) / scale);
        for (GuiTextField field : fields()) if (field.getVisible()) field.mouseClicked(logicalX, logicalY, button);
        if (button != 0) return;
        for (Hit hit : hits) if (hit.at(logicalX, logicalY)) {
            hit.action.run();
            return;
        }
    }

    @Override
    protected void keyTyped(char letter, int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        for (GuiTextField field : fields()) if (field.getVisible() && field.textboxKeyTyped(letter, key)) return;
        if (tab.equals("pass") && (key == Keyboard.KEY_LEFT || key == Keyboard.KEY_RIGHT))
            page += key == Keyboard.KEY_LEFT ? -1 : 1;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && List.of("pass", "achievements", "wallet", "radio", "cosmetics", "economy")
            .contains(tab)) {
            page += wheel > 0 ? -1 : 1;
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        if (view("trade").hasKey("other") && mc.getNetHandler() != null) send("tradeCancel", "", 0L);
    }
}
