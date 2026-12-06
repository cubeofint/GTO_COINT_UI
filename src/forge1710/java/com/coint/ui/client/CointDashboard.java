package com.coint.ui.client;

import static com.coint.ui.client.ClientProxy.msg;
import static com.coint.ui.client.ClientProxy.view;

import java.awt.Desktop;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.coint.cosmetics.api.CosmeticOwnership;
import com.coint.economy.economy.GluonMath;
import com.coint.ui.CointUiMod;
import com.coint.ui.client.radio.RadioPlayer;
import com.coint.ui.data.Achievements;
import com.coint.ui.data.Quests;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.network.CointNetwork;

import cpw.mods.fml.common.Loader;

/** Native 1.7.10 dashboard on the GTO panel's 1146 by 660 design coordinates. */
final class CointDashboard extends GuiScreen {

    static final int PANEL_W = 1146;
    static final int PANEL_H = 660;
    static final int WHITE = 0xFFF7FBFF;
    static final int MUTED = 0xFF8FA4C8;
    static final int CYAN = 0xFF62D7FF;
    static final int GOLD = 0xFFFFD166;
    static final int GREEN = 0xFF2FE18A;
    static final int RED = 0xFFFF737C;
    static final int EDGE = 0xFF192F51;
    static final int BLUE = 0xFF175CFF;
    static final int CARD = 0xFF0A192C;
    static final int DARK = 0xFF061022;
    private static final String[] FONTS = { "Tektur", "Inter", "Barlow", "Alumni" };
    private static final String[] LINKS = { "https://cubeofinterest.ru", "https://cubeofinterest.ru/forum",
        "https://wiki.gtnewhorizons.com/wiki/Main_Page", "https://discord.gg/n3DJ9rczfX",
        "https://discord.com/channels/1405246836092043294/1485671418233487541" };
    private static final String[] LINK_KEYS = { "coint_ui.profile.link.site", "coint_ui.profile.link.forum",
        "coint_gtnh.profile.guides", "coint_ui.profile.link.discord", "coint_ui.profile.link.support" };
    private static final LocalDateTime SEASON_START = LocalDateTime.of(2026, 9, 1, 0, 0);
    private static final LocalDateTime SEASON_END = LocalDateTime.of(2026, 12, 31, 23, 59, 59);
    private static final float PASS_FLIGHT_MS = 620F;

    private enum Tab {

        PROFILE("profile", "profile", "design/ic_profile", 0xFF215778),
        PASS("pass", "battlepass", "design/ic_battlepass", 0xFF645124),
        CASES("cases", "cases", "design/ic_archive", 0xFF1E617B),
        QUESTS("quests", "quests", "design/ic_quests", 0xFF1B655D),
        ACHIEVEMENTS("achievements", "achievements", "icons/trophy", 0xFF483A85),
        TRADE("trade", "exchange", "design/ic_exchange", 0xFF156057),
        WALLET("wallet", "wallet", "design/ic_wallet", 0xFF213F82),
        SETTINGS("settings", "settings", "design/ic_settings", 0xFF394669);

        final String pane;
        final String label;
        final String icon;
        final int accent;

        Tab(String pane, String label, String icon, int accent) {
            this.pane = pane;
            this.label = label;
            this.icon = icon;
            this.accent = accent;
        }
    }

    private record Hit(float x, float y, float w, float h, Runnable action) {

        boolean at(float mx, float my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record PassFlight(ItemStack stack, float x, float y, long startsAt) {}

    private record Achievement(Achievements.Def def, int value, int tier) {

        int goal() {
            if (def.oneShot()) return def.bronze();
            return switch (tier) {
                case 0 -> def.bronze();
                case 1 -> def.silver();
                case 2 -> def.gold();
                case 3 -> def.platinum();
                default -> def.legend();
            };
        }

        boolean completed() {
            return tier >= (def.oneShot() ? 1 : 5);
        }

        float progress() {
            return completed() ? 1F : Math.min(1F, Math.max(0F, value / (float) Math.max(1, goal())));
        }

        String name() {
            String key = "coint_ui.ach." + def.id() + ".title";
            String name = msg(key);
            return name.equals(key) ? metricName(
                def.metric()
                    .name())
                : name;
        }

        int reward() {
            return def.oneShot() ? def.oneShotXp() : Achievements.XP[Math.min(4, Math.max(0, tier))];
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final List<GuiTextField> visibleFields = new ArrayList<>();
    private final List<PassFlight> passFlights = new ArrayList<>();
    private final RenderItem items = new RenderItem();
    private final CointCaseDisplay cases = new CointCaseDisplay();
    private final CointWardrobe wardrobe = new CointWardrobe();
    private final long opened = System.nanoTime();
    private Tab tab = Tab.PROFILE;
    private int previousAccent = tab.accent;
    private long changed = opened;
    private long pageChanged;
    private int passPage = -1;
    private int previousPassPage = -1;
    private int achievementPage;
    private boolean trials;
    private boolean sortName;
    private int walletFilter;
    private int walletScroll;
    private int settingsScroll;
    private String binding;
    private int draggingSlider;
    private float dragScale;
    private float dragOriginX;
    private GuiTextField playerName, payName, payAmount, historySearch, achievementSearch;
    private boolean inWardrobe;
    private ItemStack hoveredStack;
    private List<String> hint;
    private float scale, originX, originY, mx, my;
    private float opacity = 1F;
    private float shiftX;
    private CointUiDraw.FontSheet body;
    private CointUiDraw.FontSheet bold;

    CointDashboard(String pane) {
        inWardrobe = pane.equals("cosmetics");
        for (Tab next : Tab.values()) if (next.pane.equals(pane)) tab = next;
    }

    static boolean supports(String pane) {
        if (pane.equals("cosmetics")) return true;
        for (Tab tab : Tab.values()) if (tab.pane.equals(pane)) return true;
        return false;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        if (playerName == null) {
            playerName = input(32);
            payName = input(32);
            payAmount = input(24);
            historySearch = input(80);
            achievementSearch = input(80);
            request();
        }
        Keyboard.enableRepeatEvents(true);
    }

    private GuiTextField input(int limit) {
        GuiTextField result = new GuiTextField(fontRendererObj, 0, 0, 1, 20);
        result.setMaxStringLength(limit);
        result.setEnableBackgroundDrawing(false);
        result.setTextColor(WHITE);
        return result;
    }

    private void request() {
        ClientProxy.viewRequest(inWardrobe ? "cosmetics" : tab.pane);
    }

    private void select(Tab next) {
        if (tab == next && !inWardrobe) return;
        inWardrobe = false;
        previousAccent = tab.accent;
        tab = next;
        changed = System.nanoTime();
        visibleFields.forEach(field -> field.setFocused(false));
        request();
    }

    private void customize() {
        inWardrobe = true;
        changed = System.nanoTime();
        request();
    }

    @Override
    public void updateScreen() {
        visibleFields.forEach(GuiTextField::updateCursorCounter);
        if (!inWardrobe && tab == Tab.TRADE && view("trade").hasKey("other")) {
            mc.displayGuiScreen(new CointScreen("trade"));
        }
        cases.tick();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        hits.clear();
        visibleFields.clear();
        hoveredStack = null;
        hint = null;
        boolean rolling = !inWardrobe && tab == Tab.CASES && cases.active();
        int panelWidth = rolling ? CointCaseDisplay.WIDTH : PANEL_W;
        int panelHeight = rolling ? CointCaseDisplay.HEIGHT : PANEL_H;
        float age = ease(millis(opened) / 250F);
        if (!ClientPrefs.option("effects")) age = 1F;
        scale = Math.min(width / 1920F, height / 1080F) * ClientPrefs.menuScale() / 100F;
        originX = (width - panelWidth * scale) / 2F;
        originY = (height - panelHeight * scale) / 2F + (1F - age) * 16F * scale;
        mx = (mouseX - originX) / scale;
        my = (mouseY - originY) / scale;
        body = CointUiDraw.font(switch (ClientPrefs.menuFont()) {
            case "Inter" -> "fonts/Inter-Regular.ttf";
            case "Barlow" -> "fonts/BarlowCondensed-Regular.ttf";
            case "Alumni" -> "fonts/AlumniSans-Medium.ttf";
            default -> "fonts/Tektur-Regular.ttf";
        });
        bold = CointUiDraw.font(switch (ClientPrefs.menuFont()) {
            case "Inter" -> "fonts/Inter-SemiBold.ttf";
            case "Barlow" -> "fonts/BarlowCondensed-Regular.ttf";
            case "Alumni" -> "fonts/AlumniSans-SemiBold.ttf";
            default -> "fonts/Tektur-SemiBold.ttf";
        });
        drawRect(0, 0, width, height, CointUiDraw.alpha(0x94020A13, age));
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(originX, originY, 0);
            GL11.glScalef(scale, scale, 1F);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            opacity = age * ClientPrefs.menuOpacity() / 100F;
            float a = ease(millis(changed) / 340F);
            int accent = inWardrobe ? wardrobe.accent() : CointUiDraw.mix(previousAccent, tab.accent, a);
            backdrop(panelWidth, panelHeight, accent, rolling);
            if (inWardrobe) {
                header(
                    msg("coint_cosmetics.menu.title").toUpperCase(Locale.ROOT),
                    msg("coint_cosmetics.menu.subtitle"));
                closeButton(PANEL_W - 64, 15, () -> mc.displayGuiScreen(null));
                wardrobe.draw(this);
            } else if (rolling) {
                cases.drawOpening(this);
            } else {
                header("COINT GTNH", "CUBE OF INTEREST");
                navigation();
                float old = opacity;
                if (ClientPrefs.option("effects")) opacity *= 0.4F + 0.6F * ease(millis(changed) / 210F);
                switch (tab) {
                    case PROFILE -> profile();
                    case PASS -> battlePass();
                    case CASES -> cases.drawCatalog(this);
                    case QUESTS -> quests();
                    case ACHIEVEMENTS -> achievements();
                    case TRADE -> exchange();
                    case WALLET -> wallet();
                    case SETTINGS -> settings();
                }
                opacity = old;
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
        if (hoveredStack != null) renderToolTip(hoveredStack, mouseX, mouseY);
        else if (hint != null) drawHoveringText(hint, mouseX, mouseY, fontRendererObj);
    }

    private void backdrop(int w, int h, int accent, boolean rolling) {
        int top = rolling ? 0xFF041020 : CointUiDraw.mix(0xFF091728, accent, 0.28F);
        int bottom = rolling ? 0xFF05111C : CointUiDraw.mix(0xFF030D1D, accent, 0.17F);
        outline(0, 0, w, h, rolling ? 26 : 31.5F, top, bottom, 0xFF213B68);
        if (!rolling && ClientPrefs.option("ambient") && ClientPrefs.option("effects")) {
            float t = (System.nanoTime() % 24_000_000_000L) / 24_000_000_000F * 6.2831855F;
            glow(
                w * (0.32F + 0.10F * (float) Math.sin(t)),
                h * 0.36F,
                w * 0.25F,
                h * 0.30F,
                accent & 0xFFFFFF | 0x58000000);
            glow(
                w * 0.72F,
                h * (0.61F + 0.08F * (float) Math.cos(t)),
                w * 0.24F,
                h * 0.3F,
                accent & 0xFFFFFF | 0x42000000);
            if (hover(0, 0, w, h))
                glow(clamp(mx, 58F, w - 58), clamp(my, 42F, h - 42), 66, 42, accent & 0xFFFFFF | 0x35000000);
        }
    }

    private void header(String title, String subtitle) {
        icon("design/logo", 22, 3, 91);
        CointUiDraw.font("font/PaluiSPDemo-Bold.ttf")
            .draw(title, 126, 26, 23.6F, color(WHITE));
        CointUiDraw.font("fonts/BarlowCondensed-Regular.ttf")
            .draw(subtitle, 127, 48, 20, color(MUTED));
    }

    private void navigation() {
        float w = (1086F - 7 * 12F) / 8F;
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            Tab target = tabs[i];
            float x = 30F + i * (w + 12F);
            boolean active = tab == target;
            boolean over = hover(x, 91, w, 50);
            outline(
                x,
                91,
                w,
                50,
                11,
                active ? BLUE : 0xFF05132B,
                active ? 0xFF1751E7 : 0xFF041128,
                active ? BLUE : over ? 0xFF3977DA : 0xFF0B1E3D);
            int iconSize = target == Tab.ACHIEVEMENTS ? 19 : 23;
            icon(target.icon, x + 8, 116 - iconSize / 2F, iconSize);
            float size = target == Tab.ACHIEVEMENTS ? 13F : 16F;
            text(msg("coint_ui.tab." + target.label), x + 16 + iconSize, 105, size, WHITE);
            if (target == Tab.PASS && rewardsPending()) fill(x + w - 16, 99, 8, 8, 4, GOLD, GOLD);
            hit(x, 91, w, 50, () -> select(target));
        }
    }

    private boolean rewardsPending() {
        NBTTagCompound bp = view("bp");
        NBTTagList rewards = view("rewards").getTagList("entries", 10);
        int end = Math.min(bp.getInteger("level"), rewards.tagCount());
        int[] free = bp.getIntArray("free");
        int[] premium = bp.getIntArray("premiumClaimed");
        for (int i = 0; i < end; i++) {
            NBTTagCompound row = rewards.getCompoundTagAt(i);
            if (hasReward(row.getCompoundTag("free")) && !contains(free, i + 1)
                || bp.getBoolean("premium") && hasReward(row.getCompoundTag("premium")) && !contains(premium, i + 1)) {
                return true;
            }
        }
        return false;
    }

    private void profile() {
        NBTTagCompound profile = view("profile");
        NBTTagCompound bp = view("bp");
        String name = profile.getString("name");
        if (name.isBlank() && mc.thePlayer != null) name = mc.thePlayer.getCommandSenderName();
        outline(30, 165, 210, 300, 18, 0xFF091326, 0xFF080F1D, EDGE);
        clip(32, 167, 206, 295, () -> CosmeticRenderer.preview("", 0, 135, 449, 105F, -12F, 0F));
        boolean premium = bp.getBoolean("premium");
        fill(30, 482, 210, 42, 21, premium ? 0xFFFFAF09 : EDGE, premium ? 0xFFFFDF84 : CARD);
        centered(
            msg(premium ? "coint_ui.profile.premium" : "coint_ui.profile.regular"),
            135,
            493,
            18,
            premium ? 0xFF231600 : WHITE);
        text(shorten(name, 29, 390), 262, 164, 29, WHITE);
        fill(262, 216, 10, 10, 5, GREEN, GREEN);
        text(msg("coint_ui.profile.online"), 280, 207, 20, GREEN);
        outline(656, 165, 146, 40, 10, 0xFF0B1D36, 0xFF071328, 0xFF305BC5);
        icon("design/gluon", 671, 177, 16);
        right(GluonMath.format(view("balance").getLong("balance")) + " G", 790, 175, 17, GOLD);
        hit(656, 165, 146, 40, () -> select(Tab.WALLET));

        card(262, 246, 540, 150);
        text(msg("coint_ui.profile.level").toUpperCase(Locale.ROOT), 280, 261, 16, MUTED);
        text(Integer.toString(bp.getInteger("level")), 280, 284, 41, WHITE);
        int xp = bp.getInteger("xp");
        int needed = Math.max(1, bp.getInteger("needed"));
        progress(430, 292, 354, 13, xp / (float) needed, CYAN);
        text(xpText(xp, needed), 430, 313, 15, MUTED);
        fill(263, 352, 538, 1, 0, EDGE, EDGE);
        long joined = profile.getLong("joined");
        if (joined != 0L) {
            icon("icons/clock", 280, 366, 16);
            text(
                msg(
                    "coint_ui.profile.member_since",
                    new java.text.SimpleDateFormat("dd.MM.yyyy").format(new Date(joined))),
                305,
                362,
                16,
                MUTED);
        }
        stat(262, "icons/kills", "coint_ui.profile.stats.kills", format(profile.getInteger("kills")));
        stat(446, "icons/stats", "coint_ui.profile.stats.deaths", format(profile.getInteger("deaths")));
        stat(
            630,
            "icons/clock",
            "coint_ui.profile.stats.online",
            msg("coint_ui.profile.stats.hours", format(profile.getInteger("playTicks") / 72000L)));

        card(822, 165, 294, 231);
        icon("icons/trophy", 839, 182, 16);
        text(msg("coint_ui.profile.achievements"), 869, 177, 19, WHITE);
        text(msg("coint_ui.profile.achievements.earned"), 838, 210, 14, MUTED);
        List<Achievement> achievements = achievementEntries();
        long earned = achievements.stream()
            .filter(a -> a.tier > 0)
            .count();
        text(earned + " / " + achievements.size(), 838, 233, 25, WHITE);
        progress(838, 266, 261, 5, earned / (float) Math.max(1, achievements.size()), CYAN);
        fill(838, 281, 261, 1, 0, EDGE, EDGE);
        text(msg("coint_ui.profile.achievements.next"), 838, 286, 12, MUTED);
        List<Achievement> nearest = achievements.stream()
            .filter(a -> !a.completed())
            .sorted(
                Comparator.comparingDouble(Achievement::progress)
                    .reversed())
            .limit(3)
            .toList();
        for (int i = 0; i < nearest.size(); i++) {
            Achievement a = nearest.get(i);
            int y = 306 + i * 30;
            text(shorten(a.name(), 14, 167), 838, y, 14, MUTED);
            right(format(a.value) + " / " + format(a.goal()), 1099, y + 2, 11, MUTED);
            progress(838, y + 18, 261, 3, a.progress(), CYAN);
        }
        hit(822, 165, 294, 231, () -> select(Tab.ACHIEVEMENTS));
        action(msg("coint_ui.profile.customization"), 822, 412, 294, 120, true, true, this::customize);
        for (int i = 0; i < LINKS.length; i++) {
            int link = i;
            action(msg(LINK_KEYS[i]), 30 + i * 219.6F, 596, 207.6F, 48, false, true, () -> openLink(LINKS[link]));
        }
    }

    private void stat(int x, String icon, String label, String value) {
        card(x, 412, 172, 120);
        icon(icon, x + 75, 430, 22);
        centered(msg(label), x + 86, 463, 17, MUTED);
        centered(value, x + 86, 487, 27, WHITE);
    }

    private void battlePass() {
        NBTTagCompound bp = view("bp");
        NBTTagList rewards = view("rewards").getTagList("entries", 10);
        int max = Math.max(1, bp.getInteger("max"));
        int level = Math.max(1, bp.getInteger("level"));
        int total = (max + 4) / 5;
        if (passPage < 0 && bp.hasKey("level")) passPage = (level - 1) / 5;
        int activePage = clamp(passPage, 0, total - 1);
        text(msg("coint_ui.bp.title"), 30, 171, 23, WHITE);
        text(msg("coint_ui.bp.rewards_subtitle"), 30, 205, 12, MUTED);
        text(msg("coint_ui.bp.level"), 270, 165, 12, MUTED);
        text(Integer.toString(level), 270, 179, 29, WHITE);
        int need = Math.max(1, bp.getInteger("needed"));
        int xp = bp.getInteger("xp");
        progress(357, 176, 502, 15, level == max ? 1F : xp / (float) need, CYAN);
        text(level == max ? msg("coint_ui.bp.xp_max") : xpText(xp, need), 357, 193, 15, MUTED);
        long left = Math.max(
            0,
            Duration.between(LocalDateTime.now(), SEASON_END)
                .getSeconds());
        right(msg("coint_ui.bp.season_left"), 1116, 168, 13, MUTED);
        right(countdown(left), 1116, 190, 20, left < 604800 ? GOLD : WHITE);
        progress(
            967,
            214,
            149,
            4,
            1F - left / (float) Duration.between(SEASON_START, SEASON_END)
                .getSeconds(),
            CYAN);
        passLabel(false, true, 243);
        passLabel(true, bp.getBoolean("premium"), 429);

        float transition = ease(millis(pageChanged) / 310F);
        boolean slide = ClientPrefs.option("pageAnimation") && previousPassPage >= 0
            && previousPassPage != activePage
            && transition < 1;
        clip(226, 242, 890, 367, () -> {
            if (slide) {
                int direction = activePage > previousPassPage ? 1 : -1;
                withShift(
                    -direction * 900F * transition,
                    () -> passCards(previousPassPage, max, level, bp, rewards, false));
                withShift(
                    direction * 900F * (1F - transition),
                    () -> passCards(activePage, max, level, bp, rewards, false));
            } else {
                passCards(activePage, max, level, bp, rewards, true);
            }
        });

        pager(activePage, total, 636, this::passStep);
        if (rewardsPending()) {
            outline(845, 612, 271, 40, 10, 0xFF0A2031, 0xFF091A2B, GOLD);
            centered(msg("coint_gtnh.claim_all"), 980, 622, 15, GOLD);
            hit(845, 612, 271, 40, () -> send("claimAll", "", 0L));
        }
        drawPassFlights();
    }

    private void passLabel(boolean premium, boolean enabled, int y) {
        int edge = premium ? GOLD : EDGE;
        outline(30, y, 186, 180, 15, premium ? 0xFF392D0C : 0xFF0B2433, premium ? 0xFF201B0F : 0xFF081C28, edge);
        if (premium) icon("icons/crown", 115, y + 12, 17);
        String[] parts = msg(premium ? "coint_ui.bp.pass_premium" : "coint_ui.bp.pass_free").split("\\s+", 2);
        centered(parts[0], 123, y + 35, premium ? 25 : 21, premium ? GOLD : WHITE);
        if (parts.length > 1) centered(parts[1], 123, y + 62, 27, premium ? GOLD : WHITE);
        if (premium) {
            fill(49, y + 128, 148, 36, 18, 0xFFFFDD76, 0xFFECAE16);
            centered(msg(enabled ? "coint_ui.bp.active" : "coint_ui.bp.upgrade"), 123, y + 137, 16, 0xFF2A1B03);
            if (!enabled) hit(49, y + 128, 148, 36, () -> openLink("https://cubeofinterest.ru/shop"));
        } else {
            centered(msg("coint_ui.bp.active"), 123, y + 134, 16, GREEN);
        }
    }

    private void passCards(int page, int max, int level, NBTTagCompound bp, NBTTagList rewards, boolean clickable) {
        for (int i = 0; i < 5; i++) {
            int tier = page * 5 + i + 1;
            if (tier > max) break;
            NBTTagCompound row = rewards.getCompoundTagAt(tier - 1);
            passReward(tier, level, 226 + i * 180, 243, false, row.getCompoundTag("free"), bp, clickable);
            passReward(tier, level, 226 + i * 180, 429, true, row.getCompoundTag("premium"), bp, clickable);
        }
    }

    private void passReward(int tier, int level, int x, int y, boolean premium, NBTTagCompound reward,
        NBTTagCompound bp, boolean clickable) {
        ItemStack stack = LegacyItems.read(reward);
        long gluons = reward.getLong("gluons");
        boolean occupied = stack != null || gluons != 0;
        boolean unlocked = !premium || bp.getBoolean("premium");
        boolean taken = contains(bp.getIntArray(premium ? "premiumClaimed" : "free"), tier);
        boolean ready = level >= tier && unlocked && occupied && !taken;
        boolean highlight = tier == level && unlocked;
        boolean milestone = tier % 5 == 0;
        boolean gold = premium || milestone;
        int edge = gold ? GOLD : highlight || ready ? CYAN : 0xFF24446B;
        if (taken) edge = 0xFF246453;
        outline(x, y, 170, 180, 15, gold ? 0xFF28250D : 0xFF0C2236, gold ? 0xFF171B10 : 0xFF081827, edge);
        if (highlight || clickable && hover(x, y, 170, 180)) {
            int light = 0x46;
            if (highlight && ClientPrefs.option("effects"))
                light += (int) (18D * Math.sin((System.nanoTime() % 2_400_000_000L) * 2D * Math.PI / 2_400_000_000D));
            glow(x + 85, y + 84, 80, 78, edge & 0xFFFFFF | light << 24);
        }
        fill(x + 10, y + 8, 35, 22, 11, 0xFF0D2738, CARD);
        centered(Integer.toString(tier), x + 27, y + 11, 14, MUTED);
        if (highlight) {
            outline(x + 51, y + 8, 72, 20, 10, CARD, CARD, CYAN);
            centered(msg("coint_ui.bp.current"), x + 87, y + 10, 11, CYAN);
        }
        if (milestone) icon("icons/star", x + 142, y + 10, 16);
        if (stack != null) item(stack, x + 61, y + 40, 3F, true, clickable);
        if (gluons > 0) {
            icon("design/gluon", x + 62, y + 42, 43);
            centered(GluonMath.format(gluons) + " G", x + 85, y + 96, 17, GOLD);
        } else if (stack != null) {
            centered(shorten(stack.getDisplayName(), 16, 157), x + 85, y + 98, 16, WHITE);
        }
        if (!unlocked) icon("icons/lock", x + 77, y + 149, 16);
        else if (taken || ready) centered(
            msg(taken ? "coint_ui.bp.claimed" : "coint_ui.bp.claim"),
            x + 85,
            y + 154,
            15,
            taken ? GREEN : CYAN);
        if (ready && clickable) hit(x, y, 170, 180, () -> send("claim", "", 0L, tier, premium ? 1 : 0));
    }

    void passUpdated(NBTTagCompound previous, NBTTagCompound current) {
        if (inWardrobe || tab != Tab.PASS
            || passPage < 0
            || !previous.hasKey("level")
            || !ClientPrefs.option("effects")) return;
        NBTTagList rewards = view("rewards").getTagList("entries", 10);
        int first = passPage * 5 + 1;
        long start = System.nanoTime();
        for (boolean premium : new boolean[] { false, true }) {
            String key = premium ? "premiumClaimed" : "free";
            int[] before = previous.getIntArray(key);
            int[] after = current.getIntArray(key);
            for (int tier = first; tier < first + 5 && tier <= rewards.tagCount(); tier++) {
                if (!contains(after, tier) || contains(before, tier)) continue;
                ItemStack stack = LegacyItems.read(
                    rewards.getCompoundTagAt(tier - 1)
                        .getCompoundTag(premium ? "premium" : "free"));
                if (stack == null || CosmeticOwnership.idOf(stack) != null) continue;
                passFlights.add(new PassFlight(stack, 311 + (tier - first) * 180, premium ? 519 : 333, start));
                start += 35_000_000L;
            }
        }
    }

    private void drawPassFlights() {
        if (passFlights.isEmpty()) return;
        passFlights.removeIf(flight -> millis(flight.startsAt()) >= PASS_FLIGHT_MS);
        if (!ClientPrefs.option("effects")) return;
        for (PassFlight flight : passFlights) {
            float time = millis(flight.startsAt()) / PASS_FLIGHT_MS;
            if (time < 0F) continue;
            float p = ease(time);
            float x = flight.x() + (PANEL_W / 2F - flight.x()) * p;
            float y = flight.y() + (PANEL_H - 4F - flight.y()) * p - 46F * (float) Math.sin(p * Math.PI);
            float zoom = (2.2F - 0.9F * p) * Math.min(1F, (1F - time) / 0.18F);
            item(flight.stack(), x - 8F * zoom, y - 8F * zoom, zoom, false, false);
        }
    }

    private void passStep(int offset) {
        int total = Math.max(1, (view("bp").getInteger("max") + 4) / 5);
        int current = clamp(passPage, 0, total - 1);
        int next = clamp(current + offset * (isShiftKeyDown() ? 5 : 1), 0, total - 1);
        if (next == current) return;
        previousPassPage = current;
        passPage = next;
        pageChanged = System.nanoTime();
    }

    private void quests() {
        NBTTagCompound quests = view("quests");
        section("coint_ui.quests.title", "coint_ui.quests.subtitle");
        int elapsed = quests.hasKey("received") ? (int) (millis(quests.getLong("received")) / 1000F) : 0;
        questRow(quests.getTagList("daily", 10), Math.max(0, quests.getInteger("dailySeconds") - elapsed), 253, false);
        questRow(quests.getTagList("weekly", 10), Math.max(0, quests.getInteger("weeklySeconds") - elapsed), 464, true);
    }

    private void questRow(NBTTagList list, int seconds, int y, boolean weekly) {
        int reward = weekly ? Quests.WEEKLY_XP : Quests.DAILY_XP;
        text(msg(weekly ? "coint_ui.quests.weekly" : "coint_ui.quests.daily"), 30, y - 24, 14, weekly ? CYAN : GOLD);
        right(msg("coint_ui.quests.reset", countdown(seconds)), 1116, y - 24, 12, MUTED);
        for (int i = 0; i < Math.min(5, list.tagCount()); i++) {
            NBTTagCompound quest = list.getCompoundTagAt(i);
            int x = 34 + i * 212;
            int value = quest.getInteger("progress");
            int target = Math.max(1, quest.getInteger("target"));
            String metric = quest.getString("metric");
            boolean done = quest.getBoolean("done");
            outline(x, y, 200, 176, 11, 0xFF0C2033, DARK, done ? 0xFF27594A : EDGE);
            text(shorten(metricName(metric), 17, 146), x + 12, y + 12, 17, WHITE);
            item(questIcon(metric), x + 150, y + 15, 2.2F, false, false);
            right(format(value) + " / " + format(target), x + 186, y + 91, 13, MUTED);
            progress(x + 12, y + 119, 176, 6, value / (float) target, done ? GREEN : CYAN);
            centered(
                done ? msg("coint_ui.quests.done") : msg("coint_ui.quests.reward", format(reward)),
                x + 100,
                y + 144,
                14,
                done ? GREEN : GOLD);
            if (hover(x, y, 200, 176)) {
                String description = msg("coint_ui.quest.d." + metric.toLowerCase(Locale.ROOT));
                hint = List.of(
                    metricName(metric),
                    description.startsWith("coint_ui.") ? metricName(metric) : description,
                    msg("coint_ui.quests.tip.reward", format(reward)));
            }
        }
    }

    private static ItemStack questIcon(String metric) {
        return switch (metric.toLowerCase(Locale.ROOT)) {
            case "tools", "repair" -> new ItemStack(Items.iron_axe);
            case "kills", "hostile", "boss", "animals" -> new ItemStack(Items.diamond_sword);
            case "ores", "gt_ores", "diamond" -> new ItemStack(Blocks.iron_ore);
            case "ingots", "plates", "smelt" -> new ItemStack(Items.iron_ingot);
            case "food", "eaten", "harvest" -> new ItemStack(Items.apple);
            case "tame" -> new ItemStack(Items.bone);
            case "biomes", "plant" -> new ItemStack(Blocks.grass);
            case "craft", "machines" -> new ItemStack(Blocks.crafting_table);
            case "run", "mounted" -> new ItemStack(Items.leather_boots);
            case "potions", "drunk" -> new ItemStack(Items.potionitem);
            case "chests" -> new ItemStack(Blocks.chest);
            case "fish" -> new ItemStack(Items.fish);
            case "wood", "placed" -> new ItemStack(Blocks.log);
            default -> new ItemStack(Blocks.stone);
        };
    }

    private NBTTagCompound lastAchievementView;
    private List<Achievement> cachedAchievements = List.of();
    private NBTTagCompound lastWalletView;
    private long[] walletGraph = {};

    private List<Achievement> achievementEntries() {
        NBTTagCompound data = view("achievements");
        if (lastAchievementView != data) {
            lastAchievementView = data;
            NBTTagList entries = data.getTagList("entries", 10);
            List<Achievement> parsed = new ArrayList<>(entries.tagCount());
            for (int i = 0; i < entries.tagCount(); i++) {
                NBTTagCompound row = entries.getCompoundTagAt(i);
                Achievements.Def def = Achievements.byId(row.getString("id"));
                if (def != null) parsed.add(new Achievement(def, row.getInteger("value"), row.getInteger("tier")));
            }
            cachedAchievements = parsed;
        }
        return cachedAchievements;
    }

    private void achievements() {
        section("coint_ui.ach.title", "coint_ui.ach.subtitle");
        action(msg("coint_ui.ach.cat.path"), 30, 226, 130, 32, !trials, true, () -> {
            trials = false;
            achievementPage = 0;
        });
        action(msg("coint_ui.ach.cat.trials"), 169, 226, 130, 32, trials, true, () -> {
            trials = true;
            achievementPage = 0;
        });
        field(achievementSearch, msg("coint_ui.ach.search"), 704, 226, 246, 32);
        action(
            msg(sortName ? "coint_ui.ach.sort.name" : "coint_ui.ach.sort.progress"),
            958,
            226,
            158,
            32,
            false,
            true,
            () -> {
                sortName = !sortName;
                achievementPage = 0;
            });
        String query = achievementSearch.getText()
            .strip()
            .toLowerCase(Locale.ROOT);
        List<Achievement> list = achievementEntries().stream()
            .filter(
                a -> trials ? a.def.category() != Achievements.Category.PATH
                    : a.def.category() == Achievements.Category.PATH)
            .filter(
                a -> query.isEmpty() || a.name()
                    .toLowerCase(Locale.ROOT)
                    .contains(query))
            .sorted(
                sortName ? Comparator.comparing(Achievement::name, String.CASE_INSENSITIVE_ORDER)
                    : Comparator.comparingDouble(Achievement::progress)
                        .reversed())
            .toList();
        int pages = Math.max(1, (list.size() + 11) / 12);
        achievementPage = clamp(achievementPage, 0, pages - 1);
        for (int i = 0; i < 12 && achievementPage * 12 + i < list.size(); i++) {
            Achievement a = list.get(achievementPage * 12 + i);
            int x = 48 + i % 3 * 354;
            int y = 266 + i / 3 * 80;
            card(x, y, 342, 70);
            text(shorten(a.name(), 15, 230), x + 12, y + 9, 15, WHITE);
            right("+" + format(a.reward()) + " XP", x + 330, y + 10, 12, GOLD);
            text(format(a.value) + " / " + format(a.goal()), x + 12, y + 32, 12, MUTED);
            progress(x + 12, y + 55, 318, 4, a.progress(), a.completed() ? GREEN : CYAN);
            for (int dot = 0; dot < (a.def.oneShot() ? 1 : 5); dot++) {
                int tint = dot < a.tier ? GOLD : EDGE;
                fill(x + 322 - dot * 14, y + 34, 8, 8, 4, tint, tint);
            }
            if (hover(x, y, 342, 70)) {
                String description = msg("coint_ui.ach." + a.def.id() + ".desc");
                hint = List.of(
                    a.name(),
                    description.startsWith("coint_ui.") ? metricName(
                        a.def.metric()
                            .name())
                        : description,
                    msg("coint_ui.ach.reward", format(a.reward())));
            }
        }
        if (list.isEmpty()) centered(msg("coint_ui.ach.empty"), PANEL_W / 2F, 374, 16, MUTED);
        pager(achievementPage, pages, 631, offset -> achievementPage += offset);
    }

    private void exchange() {
        section("coint_ui.exchange.title", "coint_ui.exchange.subtitle");
        text(msg("coint_ui.exchange.pick"), 30, 231, 14, GOLD);
        field(playerName, msg("coint_ui.exchange.hint"), 30, 257, 420, 42);
        action(
            msg("coint_ui.exchange.send"),
            460,
            257,
            190,
            42,
            true,
            !playerName.getText()
                .isBlank(),
            () -> send(
                "tradeRequest",
                playerName.getText()
                    .strip(),
                0L));
        NBTTagList online = view("online").getTagList("entries", 8);
        text(msg("coint_ui.exchange.online", online.tagCount()), 30, 323, 13, MUTED);
        if (online.tagCount() == 0) text(msg("coint_ui.exchange.online_empty"), 30, 378, 14, MUTED);
        for (int i = 0; i < Math.min(20, online.tagCount()); i++) {
            String name = online.getStringTagAt(i);
            action(name, 30 + i % 4 * 154, 349 + i / 4 * 39, 144, 30, false, true, () -> playerName.setText(name));
        }
        card(694, 254, 422, 176);
        text(msg("coint_ui.exchange.status.title"), 710, 267, 13, GOLD);
        NBTTagCompound invite = view("tradeIncoming");
        String incoming = millis(invite.getLong("received")) < 15_000F ? invite.getString("from") : "";
        NBTTagCompound sent = view("tradeSent");
        long seconds = Math
            .max(0, sent.getInteger("seconds") - (System.nanoTime() - sent.getLong("received")) / 1_000_000_000L);
        if (!incoming.isBlank()) {
            text(shorten(msg("coint_gtnh.trade_incoming", incoming), 16, 382), 710, 311, 16, WHITE);
            action(msg("coint_gtnh.accept"), 710, 357, 162, 37, true, true, () -> send("tradeAccept", incoming, 0L));
            action(msg("coint_gtnh.decline"), 886, 357, 162, 37, false, true, () -> send("tradeDecline", incoming, 0L));
        } else if (seconds > 0) {
            text(sent.getString("to"), 710, 309, 22, WHITE);
            right(seconds + " " + msg("coint_ui.exchange.sec"), 1098, 310, 18, CYAN);
            progress(710, 354, 388, 6, seconds / (float) Math.max(1, sent.getInteger("seconds")), CYAN);
            text(msg("coint_ui.exchange.status.hint"), 710, 376, 12, MUTED);
        } else {
            centered(shorten(msg("coint_ui.exchange.idle"), 14, 391), 905, 348, 14, MUTED);
        }
    }

    private void wallet() {
        section("coint_ui.wallet.title", "coint_ui.wallet.subtitle");
        NBTTagCompound wallet = view("wallet");
        NBTTagList entries = wallet.getTagList("entries", 10);
        long balance = wallet.getLong("balance");

        card(30, 225, 356, 150);
        text(msg("coint_ui.wallet.balance"), 45, 237, 13, GOLD);
        action(msg("coint_ui.wallet.refresh"), 278, 235, 92, 24, false, true, this::request);
        icon("design/gluon", 47, 270, 31);
        text(GluonMath.format(balance), 87, 262, 31, WHITE);
        text(msg("coint_ui.wallet.subtitle"), 48, 315, 11, MUTED);

        card(402, 225, 714, 150);
        text(msg("coint_ui.wallet.transfer"), 420, 239, 13, CYAN);
        field(payName, msg("coint_ui.wallet.target_hint"), 420, 268, 300, 38);
        field(payAmount, "0.00", 730, 268, 170, 38);
        action(msg("coint_ui.wallet.send"), 913, 268, 185, 38, true, true, this::pay);
        text(msg("coint_ui.wallet.hint"), 420, 318, 12, MUTED);

        card(30, 400, 356, 232);
        text(msg("coint_ui.wallet.chart"), 45, 415, 13, GOLD);
        chart(wallet, entries, balance);

        card(402, 400, 714, 232);
        text(msg("coint_ui.wallet.history"), 420, 418, 13, GOLD);
        field(historySearch, msg("coint_ui.wallet.search"), 590, 411, 221, 28);
        String[] filters = { "all", "in", "out" };
        for (int i = 0; i < filters.length; i++) {
            int filter = i;
            action(
                msg("coint_ui.wallet.filter." + filters[i]),
                822 + i * 92,
                411,
                83,
                28,
                walletFilter == i,
                true,
                () -> {
                    walletFilter = filter;
                    walletScroll = 0;
                });
        }
        text(msg("coint_ui.wallet.col.time"), 420, 453, 11, MUTED);
        text(msg("coint_ui.wallet.col.player"), 510, 453, 11, MUTED);
        text(msg("coint_ui.wallet.col.reason"), 724, 453, 11, MUTED);
        right(msg("coint_ui.wallet.col.amount"), 1098, 453, 11, MUTED);
        int row = 0;
        int matched = 0;
        String query = historySearch.getText()
            .strip()
            .toLowerCase(Locale.ROOT);
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            boolean out = "OUT".equals(entry.getString("direction"));
            if ((walletFilter == 1 && out) || (walletFilter == 2 && !out)) continue;
            String name = entry.getString("counterparty");
            String reason = entry.getString("reason");
            if (!query.isEmpty()
                && !(name + " " + reason + " " + GluonMath.format(entry.getLong("amount"))).toLowerCase(Locale.ROOT)
                    .contains(query))
                continue;
            if (matched++ < walletScroll || row >= 6) continue;
            int y = 472 + row++ * 24;
            if (hover(414, y, 688, 23)) fill(414, y, 688, 23, 5, 0xFF142947, CARD);
            String time = new java.text.SimpleDateFormat("HH:mm").format(new Date(entry.getLong("time")));
            text(time, 420, y + 3, 12, MUTED);
            text(shorten(name, 13, 195), 510, y + 3, 13, WHITE);
            text(shorten(reason, 12, 260), 724, y + 3, 12, MUTED);
            right((out ? "−" : "+") + GluonMath.format(entry.getLong("amount")), 1098, y + 3, 13, out ? RED : GREEN);
            if (!name.isBlank() && out) hit(414, y, 688, 23, () -> payName.setText(name));
        }
        if (matched == 0) centered(msg("coint_ui.wallet.history_empty"), 759, 522, 15, MUTED);
        walletScroll = clamp(walletScroll, 0, Math.max(0, matched - 6));
    }

    private void pay() {
        try {
            long amount = GluonMath.parse(payAmount.getText());
            if (amount <= 0L || payName.getText()
                .isBlank()) throw new IllegalArgumentException();
            send(
                "pay",
                payName.getText()
                    .strip(),
                amount);
        } catch (IllegalArgumentException | ArithmeticException e) {
            ClientProxy.toast(msg("coint_ui.wallet.bad_amount"));
        }
    }

    private void chart(NBTTagCompound wallet, NBTTagList entries, long current) {
        if (lastWalletView != wallet) {
            lastWalletView = wallet;
            int n = Math.min(entries.tagCount(), 24);
            walletGraph = new long[n + 1];
            long balance = current;
            walletGraph[n] = balance;
            for (int i = 0; i < n; i++) {
                NBTTagCompound entry = entries.getCompoundTagAt(i);
                long change = entry.getLong("amount");
                balance = Math.max(0L, balance + ("OUT".equals(entry.getString("direction")) ? change : -change));
                walletGraph[n - i - 1] = balance;
            }
        }
        float x = 48, y = 450, w = 271, h = 143;
        for (int i = 0; i <= 4; i++) line(x, y + i * h / 4F, x + w, y + i * h / 4F, 0xFF13243B);
        for (int i = 0; i < 6; i++) line(x + i * w / 5F, y, x + i * w / 5F, y + h, 0xFF13243B);
        long max = 1L;
        for (long value : walletGraph) max = Math.max(max, value);
        right(GluonMath.format(max), 370, y - 6, 10, MUTED);
        float prevX = x, prevY = y + h;
        for (int i = 0; i < walletGraph.length; i++) {
            float px = x + w * i / Math.max(1F, walletGraph.length - 1F);
            float py = y + h * (1F - walletGraph[i] / (float) max);
            if (i > 0) line(prevX, prevY, px, py, CYAN);
            if (i + 1 == walletGraph.length) fill(px - 3, py - 3, 6, 6, 3, CYAN, CYAN);
            prevX = px;
            prevY = py;
        }
    }

    private void settings() {
        section("coint_ui.settings.title", "coint_ui.settings.subtitle");
        text(msg("coint_ui.settings.section.sound"), 60, 230, 15, GOLD);
        text(msg("coint_ui.settings.section.ui"), 586, 230, 15, CYAN);
        String[] soundKeys = { "sound", "levelSound", "rewardSound", "noticeSound", "clickSound", "dnd",
            "hideCosmetics" };
        String[] labels = { "sound.master", "sound.levelup", "sound.quests", "sound.notices", "sound.clicks", "ui.dnd",
            "ui.hide_cosmetics" };
        for (int i = 0; i < soundKeys.length; i++)
            toggleRow("coint_ui.settings." + labels[i], soundKeys[i], 60, 252 + i * 44);
        action(msg("coint_ui.settings.reset"), 60, 560, 250, 40, false, true, () -> {
            ClientPrefs.resetInterface();
            RadioPlayer.setVolume(ClientPrefs.volume());
        });
        int rows = view("profile").getBoolean("admin") ? 16 : 14;
        settingsScroll = clamp(settingsScroll, 0, rows - 6);
        for (int i = settingsScroll; i < Math.min(settingsScroll + 6, rows); i++) {
            int y = 252 + (i - settingsScroll) * 44;
            switch (i) {
                case 0 -> toggleRow("coint_ui.settings.ui.animation", "pageAnimation", 586, y);
                case 1 -> toggleRow("coint_ui.settings.ui.hud", "hud", 586, y);
                case 2 -> slider("coint_ui.settings.menu.scale", 586, y, 1, ClientPrefs.menuScale(), 85, 160);
                case 3 -> slider("coint_ui.settings.menu.opacity", 586, y, 2, ClientPrefs.menuOpacity(), 35, 100);
                case 4 -> choiceRow(
                    "coint_ui.settings.menu.language",
                    msg("coint_ui.settings.lang." + ClientPrefs.menuLanguage()),
                    y,
                    () -> ClientPrefs.menuLanguage(switch (ClientPrefs.menuLanguage()) {
                    case "auto" -> "ru";
                    case "ru" -> "en";
                    default -> "auto";
                    }));
                case 5 -> choiceRow("coint_ui.settings.menu.font", ClientPrefs.menuFont(), y, () -> {
                    int current = List.of(FONTS)
                        .indexOf(ClientPrefs.menuFont());
                    ClientPrefs.menuFont(FONTS[(current + 1) % FONTS.length]);
                });
                case 6 -> choiceRow("coint_gtnh.menu_key", bindingLabel("menu"), y, () -> binding = "menu");
                case 7 -> toggleRow("coint_ui.settings.ui.motion", "effects", 586, y);
                case 8 -> toggleRow("coint_ui.settings.ui.ambient", "ambient", 586, y);
                case 9 -> toggleRow("coint_ui.settings.radio.on", RadioPlayer.isOn(), 586, y, RadioPlayer::toggle);
                case 10 -> slider("coint_ui.settings.radio.volume", 586, y, 3, ClientPrefs.volume(), 0, 100);
                case 11 -> choiceRow("coint_ui.settings.radio.key", bindingLabel("radio"), y, () -> binding = "radio");
                case 12 -> choiceRow(
                    "coint_gtnh.market",
                    msg("coint_gtnh.open_case"),
                    y,
                    () -> ClientProxy.openScreen(mc, "market"));
                case 13 -> choiceRow(
                    "coint_gtnh.radio",
                    msg("coint_gtnh.open_case"),
                    y,
                    () -> ClientProxy.openScreen(mc, "radio"));
                case 14 -> choiceRow(
                    "coint_gtnh.economy",
                    msg("coint_gtnh.open_case"),
                    y,
                    () -> ClientProxy.openScreen(mc, "economy"));
                case 15 -> choiceRow(
                    "coint_gtnh.prices",
                    msg("coint_gtnh.open_case"),
                    y,
                    () -> ClientProxy.openScreen(mc, "prices"));
                default -> {}
            }
        }
        fill(1104, 252, 3, 260, 2, EDGE, EDGE);
        float thumb = 260 * 6F / rows;
        fill(1104, 252 + (260 - thumb) * settingsScroll / (rows - 6F), 3, thumb, 2, CYAN, CYAN);
        if (binding != null) right(msg("coint_gtnh.bind_prompt"), 1099, 600, 13, MUTED);
        var mod = Loader.instance()
            .getIndexedModList()
            .get(CointUiMod.MOD_ID);
        if (mod != null) right(msg("coint_ui.settings.version", mod.getVersion()), 1099, 625, 13, MUTED);
    }

    private String bindingLabel(String key) {
        return key.equals(binding) ? msg("coint_gtnh.bind_prompt")
            : Keyboard.getKeyName(
                ClientProxy.binding(key)
                    .getKeyCode());
    }

    private void toggleRow(String label, String key, int x, int y) {
        toggleRow(label, ClientPrefs.option(key), x, y, () -> ClientPrefs.toggle(key));
    }

    private void toggleRow(String label, boolean enabled, int x, int y, Runnable change) {
        card(x, y, 512, 40);
        text(msg(label), x + 16, y + 10, 17, WHITE);
        int track = enabled ? GREEN : 0xFF243448;
        fill(x + 444, y + 7, 52, 26, 13, track, track);
        int knob = enabled ? 0xFF032F27 : MUTED;
        fill(x + (enabled ? 473 : 448), y + 10, 20, 20, 10, knob, knob);
        hit(x, y, 512, 40, change);
    }

    private void choiceRow(String label, String value, int y, Runnable change) {
        card(586, y, 512, 40);
        text(msg(label), 602, y + 10, 17, WHITE);
        action(value == null ? "" : value, 903, y + 6, 179, 28, false, true, change);
    }

    private void slider(String label, int x, int y, int id, int value, int min, int max) {
        card(x, y, 512, 40);
        text(msg(label), x + 16, y + 10, 17, WHITE);
        float fraction = (value - min) / (float) (max - min);
        progress(x + 269, y + 18, 132, 4, fraction, CYAN);
        fill(x + 269 + 132 * fraction - 7, y + 13, 14, 14, 7, WHITE, WHITE);
        right(value + "%", x + 476, y + 10, 14, CYAN);
        hit(x + 257, y, 158, 40, () -> {
            draggingSlider = id;
            dragScale = scale;
            dragOriginX = originX;
            applySlider(mx);
        });
    }

    private void applySlider(float mouse) {
        float fraction = clamp((mouse - 855F) / 132F, 0F, 1F);
        switch (draggingSlider) {
            case 1 -> ClientPrefs.menuScale(Math.round(85 + 75 * fraction));
            case 2 -> ClientPrefs.menuOpacity(Math.round(35 + 65 * fraction));
            case 3 -> {
                ClientPrefs.previewVolume(Math.round(fraction * 100F));
                RadioPlayer.setVolume(ClientPrefs.volume());
            }
            default -> {}
        }
    }

    static void send(String verb, String value, long number, int... args) {
        CointNetwork.action(verb, value, number, 0L, args);
    }

    static void sound(String option, String id, float volume, float pitch) {
        var player = net.minecraft.client.Minecraft.getMinecraft().thePlayer;
        if (player != null && ClientPrefs.option("sound") && ClientPrefs.option(option) && !ClientPrefs.option("dnd")) {
            player.playSound(id, volume, pitch);
        }
    }

    static void openLink(String link) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop()
                .browse(URI.create(link));
        } catch (Exception e) {
            ClientProxy.toast(msg("coint_gtnh.link_error"));
        }
    }

    void section(String title, String subtitle) {
        text(msg(title), 30, 169, 27, WHITE);
        text(msg(subtitle), 30, 201, 15, MUTED);
    }

    void closeButton(float x, float y, Runnable close) {
        action("×", x, y, 42, 38, false, true, close);
    }

    void action(String label, float x, float y, float w, float h, boolean primary, boolean enabled, Runnable callback) {
        boolean over = enabled && hover(x, y, w, h);
        int top = primary ? over ? 0xFF2C72FF : BLUE : over ? 0xFF10284B : 0xFF07172F;
        int bottom = primary ? 0xFF0A4BF0 : DARK;
        outline(x, y, w, h, h >= 90 ? 15 : 10, top, bottom, over ? CYAN : primary ? 0xFF386BCF : EDGE);
        if (primary && ClientPrefs.option("effects")) {
            float t = (System.nanoTime() % 3_000_000_000L) / 3_000_000_000F;
            glow(x + w * (0.25F + 0.5F * t), y + h * 0.5F, w * 0.24F, h * 0.46F, over ? 0x507BD8FF : 0x277BD8FF);
        }
        float size = h >= 90 ? 23F : h <= 32 ? 13F : 16F;
        centered(shorten(label, size, w - 13), x + w / 2F, y + (h - size * 1.16F) / 2F, size, enabled ? WHITE : MUTED);
        if (enabled) hit(x, y, w, h, callback);
    }

    private void field(GuiTextField input, String placeholder, int x, int y, int w, int h) {
        outline(x, y, w, h, 9, 0xFF091D35, DARK, input.isFocused() ? 0xFF397AC9 : 0xFF1F426A);
        input.xPosition = x + 10;
        input.yPosition = y + (h - 9) / 2;
        input.width = w - 20;
        input.height = 15;
        if (input.getText()
            .isEmpty() && !input.isFocused()) text(placeholder, x + 10, y + (h - 17) / 2F, 15, MUTED);
        input.drawTextBox();
        visibleFields.add(input);
    }

    void pager(int page, int count, int centerY, java.util.function.IntConsumer change) {
        action("‹", 458, centerY - 18, 60, 30, false, page > 0, () -> change.accept(-1));
        centered((page + 1) + " / " + count, 573, centerY - 17, 21, WHITE);
        action("›", 628, centerY - 18, 60, 30, false, page + 1 < count, () -> change.accept(1));
    }

    void item(ItemStack stack, float x, float y, float zoom, boolean count, boolean tooltip) {
        if (LegacyItems.empty(stack)) return;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(x, y, 0F);
            GL11.glScalef(zoom, zoom, 1F);
            RenderHelper.enableGUIStandardItemLighting();
            items.renderItemAndEffectIntoGUI(fontRendererObj, mc.getTextureManager(), stack, 0, 0);
            if (count) items.renderItemOverlayIntoGUI(fontRendererObj, mc.getTextureManager(), stack, 0, 0);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glPopMatrix();
        }
        if (tooltip && hover(x, y, zoom * 16F, zoom * 16F)) hoveredStack = stack;
    }

    void clip(float x, float y, float w, float h, Runnable draw) {
        int f = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        int left = (int) Math.floor((originX + (x + shiftX) * scale) * f);
        int top = (int) Math.floor((originY + y * scale) * f);
        int right = (int) Math.ceil((originX + (x + shiftX + w) * scale) * f);
        int bottom = (int) Math.ceil((originY + (y + h) * scale) * f);
        GL11.glPushAttrib(GL11.GL_SCISSOR_BIT);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left, mc.displayHeight - bottom, Math.max(0, right - left), Math.max(0, bottom - top));
        try {
            draw.run();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void withShift(float x, Runnable draw) {
        GL11.glPushMatrix();
        shiftX = x;
        try {
            GL11.glTranslatef(x, 0, 0);
            draw.run();
        } finally {
            shiftX = 0;
            GL11.glPopMatrix();
        }
    }

    void text(String value, float x, float y, float size, int tint) {
        font(size).draw(value, x, y, size, color(tint));
    }

    void centered(String value, float x, float y, float size, int tint) {
        text(value, x - font(size).width(value, size) / 2F, y, size, tint);
    }

    void right(String value, float x, float y, float size, int tint) {
        text(value, x - font(size).width(value, size), y, size, tint);
    }

    String shorten(String text, float size, float width) {
        return font(size).trim(text, size, width);
    }

    private CointUiDraw.FontSheet font(float size) {
        return size >= 19F ? bold : body;
    }

    void icon(String path, float x, float y, float size) {
        image("coint_ui", path, x, y, size, size);
    }

    void image(String domain, String path, float x, float y, float w, float h) {
        CointUiDraw
            .texture(domain, "textures/gui/" + path + (path.endsWith(".png") ? "" : ".png"), x, y, w, h, color(WHITE));
    }

    void progress(float x, float y, float w, float h, float value, int tint) {
        fill(x, y, w, h, h / 2F, 0xFF142E56, 0xFF0D203C);
        fill(x, y, w * clamp(value, 0F, 1F), h, h / 2F, tint, CointUiDraw.mix(tint, 0xFF183D76, 0.55F));
    }

    void card(float x, float y, float w, float h) {
        outline(x, y, w, h, 13, CARD, DARK, EDGE);
    }

    void outline(float x, float y, float w, float h, float radius, int top, int bottom, int edge) {
        fill(x, y, w, h, radius, edge, CointUiDraw.mix(edge, bottom, 0.36F));
        fill(x + 1, y + 1, w - 2, h - 2, Math.max(0, radius - 1), top, bottom);
    }

    void fill(float x, float y, float w, float h, float radius, int top, int bottom) {
        CointUiDraw.rounded(x, y, w, h, radius, color(top), color(bottom));
    }

    void glow(float x, float y, float rx, float ry, int tint) {
        CointUiDraw.glow(x, y, rx, ry, color(tint));
    }

    void line(float x, float y, float x2, float y2, int tint) {
        CointUiDraw.line(x, y, x2, y2, color(tint));
    }

    int color(int color) {
        return CointUiDraw.alpha(color, opacity);
    }

    boolean hover(float x, float y, float w, float h) {
        return mx - shiftX >= x && mx - shiftX < x + w && my >= y && my < y + h;
    }

    float mouseX() {
        return mx;
    }

    float mouseY() {
        return my;
    }

    void hint(String value) {
        hint = List.of(value);
    }

    void hit(float x, float y, float w, float h, Runnable action) {
        hits.add(new Hit(x + shiftX, y, w, h, action));
    }

    static float millis(long since) {
        return (System.nanoTime() - since) / 1_000_000F;
    }

    static float ease(float fraction) {
        float left = 1F - clamp(fraction, 0F, 1F);
        return 1F - left * left * left;
    }

    static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String metricName(String id) {
        String key = "coint_ui.quest.m." + id.toLowerCase(Locale.ROOT);
        String translated = msg(key);
        return translated.equals(key) ? Quests.metricName(id) : translated;
    }

    private static String countdown(long seconds) {
        return String.format(
            Locale.ROOT,
            "%d%s %02d:%02d:%02d",
            seconds / 86400,
            msg("coint_gtnh.day_short"),
            seconds % 86400 / 3600,
            seconds % 3600 / 60,
            seconds % 60);
    }

    private static String format(long value) {
        return String.format(Locale.ROOT, "%,d", value)
            .replace(',', ' ');
    }

    private static String xpText(int xp, int target) {
        return format(xp) + " / " + format(target) + " XP";
    }

    private static boolean contains(int[] array, int value) {
        for (int item : array) if (item == value) return true;
        return false;
    }

    private static boolean hasReward(NBTTagCompound reward) {
        return reward.hasKey("id") || reward.getLong("gluons") != 0L;
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button != 0 || scale <= 0F) return;
        float px = (x - originX) / scale;
        float py = (y - originY) / scale;
        for (GuiTextField field : visibleFields) field.mouseClicked((int) px, (int) py, button);
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!hit.at(px, py)) continue;
            sound("clickSound", "random.click", 0.25F, 1F);
            hit.action.run();
            return;
        }
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long elapsed) {
        if (draggingSlider != 0 && dragScale > 0F) applySlider((x - dragOriginX) / dragScale);
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int button) {
        if (button == 0 && draggingSlider != 0) {
            draggingSlider = 0;
            ClientPrefs.saveInterface();
        }
    }

    @Override
    protected void keyTyped(char letter, int key) {
        if (binding != null) {
            if (key != Keyboard.KEY_ESCAPE) ClientProxy.rebind(binding, key);
            binding = null;
            return;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            if (cases.active() && !inWardrobe && tab == Tab.CASES) cases.close();
            else mc.displayGuiScreen(null);
            return;
        }
        for (GuiTextField field : visibleFields) {
            if (!field.textboxKeyTyped(letter, key)) continue;
            if (field == achievementSearch) achievementPage = 0;
            if (field == historySearch) walletScroll = 0;
            return;
        }
        if (!inWardrobe && tab == Tab.PASS && (key == Keyboard.KEY_LEFT || key == Keyboard.KEY_RIGHT)) {
            passStep(key == Keyboard.KEY_LEFT ? -1 : 1);
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;
        int step = wheel > 0 ? -1 : 1;
        if (inWardrobe) wardrobe.scroll(this, step);
        else if (tab == Tab.PASS) passStep(step);
        else if (tab == Tab.ACHIEVEMENTS) achievementPage += step;
        else if (tab == Tab.WALLET && hover(402, 400, 714, 232)) walletScroll += step;
        else if (tab == Tab.SETTINGS && hover(586, 250, 530, 312)) settingsScroll += step;
        else if (tab == Tab.CASES) cases.scroll(this, step);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        if (draggingSlider != 0) ClientPrefs.saveInterface();
    }
}
