package com.coint.ui.client.mui;

import com.coint.ui.client.ClientQuests;
import com.coint.ui.client.L10n;
import com.coint.ui.data.Quests;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.TextView;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Quests tab: five daily and five weekly cards with progress bars and a reset countdown.
 * The card set comes from the server snapshot; only numbers are updated in place.
 */
public final class QuestsTabView extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int GOLD = 0xFFFFD166;
    private static final int CARD_EDGE = 0xFF13264E;

    private static final float CARD_W = 200F;
    private static final float CARD_H = 176F;
    private static final float CARD_GAP = 12F;
    private static final float ROW_X = (1086F - (5F * CARD_W + 4F * CARD_GAP)) / 2F;
    /** Right edge of a card row: timeline labels sit flush with it, not with the panel edge. */
    private static final float ROW_RIGHT = ROW_X + 5F * CARD_W + 4F * CARD_GAP;
    private static final float DAILY_Y = 88F;
    private static final float WEEKLY_Y = 294F;

    /** Metric -> item shown on the right of the card. */
    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    private final float s;
    private final TooltipSurface tooltip;
    private final List<Card> cards = new ArrayList<>();
    private String signature = "";
    private boolean attached;

    private TextView dailyTimer;
    private TextView weeklyTimer;
    private TextView loading;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            updateTimers();
            if (attached) postDelayed(this, 1000L);
        }
    };

    private final Runnable refresh = () -> post(this::apply);

    public QuestsTabView(Context ctx, float scale, TooltipSurface tooltip) {
        super(ctx);
        this.s = scale;
        this.tooltip = tooltip;
        build();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        ClientQuests.addListener(refresh);
        post(tick);
        apply();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        ClientQuests.removeListener(refresh);
        removeCallbacks(tick);
        if (tooltip != null) tooltip.setText(null);
        super.onDetachedFromWindow();
    }

    /* ---------------------------------------------------------------- build */

    private void build() {
        addText(this, L10n.tr("coint_ui.quests.title"), 33F, MuiUi.alumniBold(), WHITE,
                d(0), d(-8), d(600), d(42), Gravity.START);
        addText(this, L10n.tr("coint_ui.quests.subtitle"), 17F, MuiUi.alumni(), MUTED,
                d(0), d(38), d(500), d(22), Gravity.START);

        addText(this, L10n.tr("coint_ui.quests.daily"), 14F, MuiUi.alumniBold(), GOLD,
                d(ROW_X), d(62), d(320), d(20), Gravity.START);
        dailyTimer = MuiUi.text(getContext(), "", 13F * s, MUTED, MuiUi.alumni());
        dailyTimer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        addView(dailyTimer, new AbsoluteLayout.LayoutParams(d(300), d(20),
                d(ROW_RIGHT - 300F), d(62)));

        addText(this, L10n.tr("coint_ui.quests.weekly"), 14F, MuiUi.alumniBold(), CYAN,
                d(ROW_X), d(268), d(320), d(20), Gravity.START);
        weeklyTimer = MuiUi.text(getContext(), "", 13F * s, MUTED, MuiUi.alumni());
        weeklyTimer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        addView(weeklyTimer, new AbsoluteLayout.LayoutParams(d(300), d(20),
                d(ROW_RIGHT - 300F), d(268)));

        loading = MuiUi.text(getContext(), L10n.tr("coint_ui.quests.loading"), 18F * s, MUTED,
                MuiUi.alumni());
        loading.setGravity(Gravity.CENTER);
        addView(loading, new AbsoluteLayout.LayoutParams(d(1086F), d(30), 0, d(190)));
    }

    /* ------------------------------------------------------------- snapshot */

    private void apply() {
        if (!isAttachedToWindow()) return;
        List<Quests.Entry> daily = ClientQuests.daily();
        List<Quests.Entry> weekly = ClientQuests.weekly();

        String sig = signatureOf(daily) + "|" + signatureOf(weekly);
        if (!sig.equals(signature)) {
            signature = sig;
            rebuild(daily, weekly);
        } else {
            for (Card card : cards) {
                Quests.Entry entry = find(daily, weekly, card.id);
                if (entry != null) update(card, entry);
            }
        }
        if (loading != null) {
            loading.setVisibility(daily.isEmpty() && weekly.isEmpty() ? View.VISIBLE : View.GONE);
        }
        updateTimers();
    }

    private static String signatureOf(List<Quests.Entry> list) {
        StringBuilder sb = new StringBuilder();
        for (Quests.Entry e : list) sb.append(e.id()).append(',');
        return sb.toString();
    }

    private static Quests.Entry find(List<Quests.Entry> daily, List<Quests.Entry> weekly, String id) {
        for (Quests.Entry e : daily) if (e.id().equals(id)) return e;
        for (Quests.Entry e : weekly) if (e.id().equals(id)) return e;
        return null;
    }

    private void rebuild(List<Quests.Entry> daily, List<Quests.Entry> weekly) {
        if (tooltip != null) tooltip.setText(null);
        for (Card card : cards) removeView(card.root);
        cards.clear();

        List<Quests.Entry> dailyShown = daily;
        List<Quests.Entry> weeklyShown = weekly;
        for (int i = 0; i < dailyShown.size(); i++) {
            addCard(dailyShown.get(i), i, DAILY_Y, false);
        }
        for (int i = 0; i < weeklyShown.size(); i++) {
            addCard(weeklyShown.get(i), i, WEEKLY_Y, true);
        }
        com.coint.ui.client.UiOpacity.apply(this,
                com.coint.ui.client.ClientPrefs.menuOpacity());
    }

    private void addCard(Quests.Entry entry, int index, float rowY, boolean weekly) {
        AbsoluteLayout card = new AbsoluteLayout(getContext());
        card.setBackground(cardBg(false));

        // Two explicit lines instead of one wrapping TextView: ModernUI spaces wrapped lines far
        // too generously here, so the second word used to land halfway down the card.
        String[] words = splitTitle(label(entry.metric()));
        addTitleLine(card, words[0], 8F);
        if (words.length > 1) addTitleLine(card, words[1], 34F);

        TextView progress = MuiUi.text(getContext(), "", 17F * s, DIM, MuiUi.alumni());
        progress.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(progress, at(CARD_W - 24F, 20F, 12F, 74F));

        // Progress bar and the XP reward are anchored to the card bottom: the card height never
        // changes, so the bar can no longer drift away from the reward line.
        Bar bar = new Bar(getContext(), 0F);
        card.addView(bar, at(CARD_W - 24F, 8F, 12F, CARD_H - 56F));

        TextView reward = MuiUi.text(getContext(),
                L10n.tr("coint_ui.quests.reward",
                        group(weekly ? Quests.WEEKLY_XP : Quests.DAILY_XP)),
                15F * s, GOLD, MuiUi.alumni());
        reward.setGravity(Gravity.CENTER);
        card.addView(reward, at(CARD_W - 24F, 24F, 12F, CARD_H - 40F));

        TextView status = MuiUi.text(getContext(), "", 14F * s, GREEN, MuiUi.alumniBold());
        status.setGravity(Gravity.CENTER);
        card.addView(status, at(CARD_W - 24F, 18F, 12F, 96F));
        View iconView = null;

        // item artwork: baked 3D model, same pipeline as the battle pass cards
        ItemStack icon = icon(entry.metric());
        if (!icon.isEmpty()) {
            ImageView art = new ImageView(getContext());
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ItemIcons.apply(art, icon);
            art.setAlpha(0F);   // fades in after the card intro
            card.addView(art, at(58F, 58F, 128F, 12F));
            card.postDelayed(() -> art.setAlpha(entry.done() ? 0.45F : 0.9F), 280L);
            iconView = art;
        }

        float x = ROW_X + index * (CARD_W + CARD_GAP);
        addView(card, at(CARD_W, CARD_H, x, rowY));

        final ItemSurface iconSurface = iconView instanceof ItemSurface s ? s : null;
        card.setOnHoverListener((v, event) -> {
            if (tooltip == null) return false;
            if (event.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT) {
                tooltip.setText(null);
            } else {
                tooltip.setText(tooltipLines(entry, weekly));
            }
            if (iconSurface != null) {
                iconSurface.setYielding(event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT);
            }
            return false;
        });

        Card c = new Card(entry.id(), entry.metric(), entry.target(), card, progress, bar, status);
        c.icon = iconView;
        cards.add(c);
        update(c, entry);

        card.setAlpha(0F);
        card.setTranslationY(d(10));
        icyllis.modernui.animation.ValueAnimator anim =
                icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
        anim.setDuration(220L);
        anim.setStartDelay(index * 26L);
        anim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            card.setAlpha(t);
            card.setTranslationY(d(10) * (1F - t));
        });
        anim.start();
    }

    private void update(Card card, Quests.Entry entry) {
        card.progress.setText(progressText(entry));
        float target = entry.target() <= 0 ? 1F
                : Math.min(1F, entry.progress() / (float) entry.target());
        card.bar.setGlowHead(!entry.done());
        card.status.setText(entry.done() ? L10n.tr("coint_ui.quests.done") : "");
        card.root.setBackground(cardBg(entry.done()));
        if (card.icon != null) card.icon.setAlpha(entry.done() ? 0.45F : 0.9F);
        animateBar(card, target);
    }

    /** Glides the bar from its current value to the new one instead of jumping. */
    private void animateBar(Card card, float target) {
        float from = card.fraction;
        if (Math.abs(target - from) < 0.0015F) {
            card.fraction = target;
            card.bar.setFraction(target);
            return;
        }
        card.fraction = target;
        if (card.animator != null) card.animator.cancel();
        icyllis.modernui.animation.ValueAnimator anim =
                icyllis.modernui.animation.ValueAnimator.ofFloat(from, target);
        anim.setDuration(280L);
        anim.addUpdateListener(a -> card.bar.setFraction((float) a.getAnimatedValue()));
        anim.start();
        card.animator = anim;
    }

    /** Full explanation of the quest: what to do, progress, reward and reset time. */
    private java.util.List<Component> tooltipLines(Quests.Entry entry, boolean weekly) {
        java.util.List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.literal(label(entry.metric())).withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal(L10n.tr("coint_ui.quest.d."
                + entry.metric().toLowerCase(Locale.ROOT))).withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal(""));
        lines.add(Component.literal(progressText(entry)).withStyle(ChatFormatting.WHITE));
        lines.add(Component.literal(L10n.tr("coint_ui.quests.tip.reward",
                        group(weekly ? Quests.WEEKLY_XP : Quests.DAILY_XP)))
                .withStyle(ChatFormatting.YELLOW));
        lines.add(Component.literal(L10n.tr(weekly
                        ? "coint_ui.quests.tip.reset_weekly"
                        : "coint_ui.quests.tip.reset_daily"))
                .withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    private String progressText(Quests.Entry entry) {
        if ("DEPTH".equals(entry.metric()) || "NETHER_TIME".equals(entry.metric())) {
            return durationFor(entry.progress(), entry.target()) + " / "
                    + durationFor(entry.target(), entry.target());
        }
        return group(entry.progress()) + " / " + group(entry.target());
    }

    private void updateTimers() {
        if (dailyTimer != null) {
            dailyTimer.setText(L10n.tr("coint_ui.quests.reset", clock(ClientQuests.secondsLeft(false))));
        }
        if (weeklyTimer != null) {
            weeklyTimer.setText(L10n.tr("coint_ui.quests.reset", clock(ClientQuests.secondsLeft(true))));
        }
    }

    /* -------------------------------------------------------------- helpers */

    /** Item used as the card artwork; a missing id silently falls back to the next one. */
    private static ItemStack icon(String metric) {
        ItemStack cached = ICONS.get(metric);
        if (cached != null) return cached;

        ItemStack stack;
        switch (metric) {
            case "KILLS" -> stack = first("minecraft:diamond_sword");
            case "HOSTILE" -> stack = first("minecraft:iron_sword", "minecraft:diamond_sword");
            case "BOSS" -> stack = first("minecraft:netherite_sword", "minecraft:diamond_sword");
            case "ORES" -> stack = first("minecraft:diamond_ore", "minecraft:iron_ore");
            case "GT_ORES" -> stack = first("minecraft:deepslate_diamond_ore", "minecraft:diamond_ore");
            case "BLOCKS" -> stack = first("minecraft:diamond_pickaxe", "minecraft:iron_pickaxe");
            case "RUN" -> stack = first("minecraft:leather_boots", "minecraft:feather");
            case "CRAFT" -> stack = first("minecraft:crafting_table");
            case "SMELT" -> stack = first("minecraft:furnace");
            case "INGOTS" -> stack = first("minecraft:iron_ingot");
            case "FOOD" -> stack = first("minecraft:cooked_beef", "minecraft:bread");
            case "DEPTH" -> stack = first("minecraft:torch");
            case "BIOMES" -> stack = first("minecraft:grass_block", "minecraft:oak_sapling");
            case "CHESTS" -> stack = first("minecraft:chest");
            case "FISH" -> stack = first("minecraft:fishing_rod");
            case "MACHINES" -> stack = first("gtceu:lv_machine_casing",
                    "gtceu:bronze_machine_casing", "minecraft:piston");
            case "PLATES" -> stack = first("gtceu:steel_plate", "minecraft:iron_block");
            case "DAILY_DONE" -> stack = first("minecraft:book");
            case "PLACED" -> stack = first("minecraft:oak_planks");
            case "HARVEST" -> stack = first("minecraft:wheat");
            case "PLANT" -> stack = first("minecraft:wheat_seeds");
            case "WOOD" -> stack = first("minecraft:oak_log");
            case "DIAMOND" -> stack = first("minecraft:diamond");
            case "TOOLS" -> stack = first("minecraft:iron_axe");
            case "ARMOR" -> stack = first("minecraft:iron_chestplate");
            case "POTIONS" -> stack = first("minecraft:potion");
            case "EATEN" -> stack = first("minecraft:apple");
            case "DRUNK" -> stack = first("minecraft:honey_bottle");
            case "TAME" -> stack = first("minecraft:bone");
            case "ANIMALS" -> stack = first("minecraft:leather");
            case "ZOMBIE" -> stack = first("minecraft:rotten_flesh");
            case "SKELETON" -> stack = first("minecraft:bone");
            case "CREEPER" -> stack = first("minecraft:gunpowder");
            case "REPAIR" -> stack = first("minecraft:anvil");
            case "TRADE" -> stack = first("minecraft:emerald");
            case "MOUNTED" -> stack = first("minecraft:saddle");
            case "NETHER_TIME" -> stack = first("minecraft:netherrack");
            default -> stack = ItemStack.EMPTY;
        }
        ICONS.put(metric, stack);
        return stack;
    }

    private static ItemStack first(String... ids) {
        for (String id : ids) {
            var item = BuiltInRegistries.ITEM.get(new ResourceLocation(id));
            if (item != null && item != Items.AIR) return new ItemStack(item);
        }
        return ItemStack.EMPTY;
    }

    private static String label(String metric) {
        return L10n.tr("coint_ui.quest.m." + metric.toLowerCase(Locale.ROOT));
    }

    private static String group(int value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    /** Time in the unit that makes sense for the target: hours, minutes or seconds. */
    private static String durationFor(int seconds, int target) {
        int value = Math.max(0, seconds);
        if (target >= 3600) {
            int h = value / 3600;
            int m = (value % 3600) / 60;
            return m == 0 ? h + " ч" : h + " ч " + m + " мин";
        }
        if (target >= 60) {
            int m = value / 60;
            int s = value % 60;
            return s == 0 ? m + " мин" : m + " мин " + s + " с";
        }
        return value + " с";
    }

    private static String clock(int seconds) {
        int h = Math.max(0, seconds) / 3600;
        int m = (Math.max(0, seconds) % 3600) / 60;
        int sec = Math.max(0, seconds) % 60;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, sec);
    }

    private GradientDrawable cardBg(boolean done) {
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                done ? new int[]{0xFF0D2A20, 0xFF07160F} : new int[]{0xFF0A1A33, 0xFF061020});
        bg.setCornerRadius(d(14));
        bg.setStroke(Math.max(1, d(1)), done ? 0xFF1E7A52 : CARD_EDGE);
        return bg;
    }

    /** One line of the card title, single-line and shrunk to the title column. */
    private void addTitleLine(AbsoluteLayout card, String text, float y) {
        TextView line = MuiUi.text(getContext(), text, 19F * s, WHITE, MuiUi.alumniBold());
        line.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        line.setSingleLine(true);
        MuiUi.fitToWidth(line, d(112F));
        card.addView(line, at(112F, 26F, 12F, y));
    }

    /** Splits {@code "Добыть руды"} at the space nearest the middle; no space -> one line. */
    private static String[] splitTitle(String text) {
        String value = text == null ? "" : text.trim();
        int mid = value.length() / 2;
        int best = -1;
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) == ' ' && (best < 0 || Math.abs(i - mid) < Math.abs(best - mid))) {
                best = i;
            }
        }
        if (best <= 0 || best >= value.length() - 1) return new String[]{value};
        return new String[]{value.substring(0, best), value.substring(best + 1)};
    }

    private void addText(AbsoluteLayout parent, String value, float fontPx,
                         icyllis.modernui.text.Typeface face, int color,
                         int x, int y, int w, int h, int gravity) {
        TextView tv = MuiUi.text(getContext(), value, Math.max(1F, fontPx * s), color, face);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(tv, w);
        parent.addView(tv, new AbsoluteLayout.LayoutParams(w, h, x, y));
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }

    private static final class Card {
        final String id;
        final View root;
        final TextView progress;
        final Bar bar;
        final TextView status;
        final String metric;
        final int target;
        float fraction;
        icyllis.modernui.animation.ValueAnimator animator;
        View icon;

        Card(String id, String metric, int target, View root, TextView progress, Bar bar,
             TextView status) {
            this.id = id;
            this.metric = metric;
            this.target = target;
            this.root = root;
            this.progress = progress;
            this.bar = bar;
            this.status = status;
        }
    }
}
