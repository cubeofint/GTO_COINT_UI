package com.coint.ui.client.mui;

import com.coint.ui.client.ClientAchievements;
import com.coint.ui.client.L10n;
import com.coint.ui.data.Achievements;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.TextView;
import icyllis.modernui.text.Editable;
import icyllis.modernui.text.TextWatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Achievements tab: category chips, paginated card lists, wheel paging and a carousel
 * transition. Hovering a card sends a full description to the menu's tooltip overlay.
 */
public final class AchievementsTabView extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int BRONZE = 0xFFCD7F32;
    private static final int SILVER = 0xFFC0C0C0;
    private static final int PLATINUM = 0xFFB06CFF;
    private static final int LEGEND = 0xFFFF9D00;
    private static final int OFF = 0xFF22304A;
    private static final int CARD_EDGE = 0xFF13264E;
    private static final int CYAN = 0xFF62D7FF;

    private static final int PER_PAGE = 12;
    private static final int COLUMNS = 3;
    private static final float CARD_W = 342F;
    private static final float CARD_H = 70F;
    private static final float GAP_X = 12F;
    private static final float GAP_Y = 10F;
    private static final float LEFT_X = 18F;
    private static final float TOP_Y = 100F;
    /** Medal dots: size, centre step and margin from the card's right edge. */
    private static final float DOT_SIZE = 12F;
    private static final float DOT_STEP = 14F;
    private static final float DOT_RIGHT = 14F;
    private static final float DOT_Y = 30F;

    private final float s;
    private final Consumer<List<Component>> tooltipSink;
    private final List<Card> cards = new ArrayList<>();

    private Achievements.Category category = Achievements.Category.PATH;
    private int page;
    private AbsoluteLayout cardsLayer;
    private AbsoluteLayout pathChip;
    private AbsoluteLayout trialsChip;
    private TextView pageLabel;
    private View prevButton;
    private View nextButton;

    private long lastWheelAt;
    private String builtPageSig = "";
    private EditText search;
    private AbsoluteLayout sortChip;
    private String query = "";
    private int sortMode;

    private final Runnable refresh = () -> post(this::apply);

    private final MuiModApi.OnScrollListener wheel = (dx, dy) -> {
        double amount = Math.abs(dy) >= Math.abs(dx) ? dy : dx;
        if (amount == 0D) return;
        long now = System.currentTimeMillis();
        if (now - lastWheelAt < 180L) return;
        lastWheelAt = now;
        final boolean next = amount < 0D;
        MuiModApi.postToUiThread(() -> turn(next ? 1 : -1));
    };

    public AchievementsTabView(Context ctx, float scale, Consumer<List<Component>> tooltipSink) {
        super(ctx);
        this.s = scale;
        this.tooltipSink = tooltipSink;
        build();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ClientAchievements.addListener(refresh);
        MuiModApi.addOnScrollListener(wheel);
        if (!pageSig(defs()).equals(builtPageSig)) renderPage(1);
        else apply();
    }

    @Override
    protected void onDetachedFromWindow() {
        ClientAchievements.removeListener(refresh);
        MuiModApi.removeOnScrollListener(wheel);
        clearTooltip();
        super.onDetachedFromWindow();
    }

    private void build() {
        addText(this, L10n.tr("coint_ui.ach.title"), 33F, MuiUi.alumniBold(), WHITE,
                d(0), d(-8), d(700), d(42), Gravity.START);
        addText(this, L10n.tr("coint_ui.ach.subtitle"), 16F, MuiUi.alumni(), MUTED,
                d(0), d(38), d(800), d(22), Gravity.START);

        pathChip = chip(L10n.tr("coint_ui.ach.cat.path"), 0F, 64F, () -> select(Achievements.Category.PATH));
        trialsChip = chip(L10n.tr("coint_ui.ach.cat.trials"), 154F, 64F,
                () -> select(Achievements.Category.TRIALS));

        buildSearchAndSort();

        cardsLayer = new AbsoluteLayout(getContext());
        addView(cardsLayer, at(1086F, 340F, 0F, TOP_Y));

        AbsoluteLayout pager = new AbsoluteLayout(getContext());
        prevButton = pagerButton("\u2039", () -> turn(-1));
        pageLabel = MuiUi.text(getContext(), "1 / 1", 15F * s, MUTED, MuiUi.alumniBold());
        pageLabel.setGravity(Gravity.CENTER);
        pager.addView(pageLabel, at(120F, 32F, 48F, 0F));
        nextButton = pagerButton("\u203a", () -> turn(1));
        pager.addView(prevButton, at(40F, 32F, 0F, 0F));
        pager.addView(nextButton, at(40F, 32F, 176F, 0F));
        addView(pager, at(264F, 32F, 411F, 450F));

        select(Achievements.Category.PATH);
    }

    /** Search box + sort toggle in the free space right of the category chips. */
    private void buildSearchAndSort() {
        AbsoluteLayout box = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF0A1A33, d(10));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        box.setBackground(bg);

        search = new EditText(getContext());
        search.setHint(L10n.tr("coint_ui.ach.search"));
        search.setHintTextColor(MUTED);
        search.setTextColor(WHITE);
        MuiUi.textSizePx(search, 15F * s);
        search.setTypeface(MuiUi.alumni());
        search.setSingleLine(true);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                page = 0;
                renderPage(1);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        box.addView(search, new AbsoluteLayout.LayoutParams(d(242), d(30), d(9), 0));
        addView(box, at(260F, 30F, 674F, 64F));

        sortChip = chip("", 946F, 64F, this::toggleSort);
        updateSortChip();
    }

    private void toggleSort() {
        sortMode = 1 - sortMode;
        page = 0;
        updateSortChip();
        renderPage(1);
    }

    private void updateSortChip() {
        if (sortChip == null) return;
        if (sortChip.getChildCount() > 0 && sortChip.getChildAt(0) instanceof TextView label) {
            label.setText(L10n.tr(sortMode == 0
                    ? "coint_ui.ach.sort.progress" : "coint_ui.ach.sort.name"));
            label.setTextColor(0xFF62D7FF);
        }
    }

    /** Fraction towards the next tier: used for the "closest to completion" sort. */
    private float progressFraction(Achievements.Def def) {
        Achievements.Entry entry = ClientAchievements.find(def.id());
        int value = entry == null ? 0 : entry.value();
        int tier = entry == null ? 0 : entry.tier();
        int target;
        if (def.oneShot()) {
            target = Math.max(1, def.bronze());
        } else if (tier <= 0) {
            target = Math.max(1, def.bronze());
        } else if (tier == 1) {
            target = Math.max(1, def.silver());
        } else if (tier == 2) {
            target = Math.max(1, def.gold());
        } else if (tier == 3) {
            target = Math.max(1, def.platinum());
        } else {
            target = Math.max(1, def.legend());
        }
        return Math.min(1F, value / (float) target);
    }

    private void select(Achievements.Category next) {        if (next == category && !cards.isEmpty()) {
            updateChips();
            return;
        }
        category = next;
        page = 0;
        updateChips();
        renderPage(1);
    }

    private void updateChips() {
        styleChip(pathChip, category == Achievements.Category.PATH);
        styleChip(trialsChip, category == Achievements.Category.TRIALS);
    }

    private void styleChip(AbsoluteLayout chip, boolean active) {
        if (chip == null) return;
        chip.setBackground(chipBg(active));
        if (chip.getChildCount() > 0 && chip.getChildAt(0) instanceof TextView label) {
            label.setTextColor(active ? WHITE : MUTED);
        }
    }

    private List<Achievements.Def> defs() {
        List<Achievements.Def> out = new ArrayList<>();
        for (Achievements.Def def : Achievements.ALL) {
            if (def.category() != category) continue;
            // hidden achievements stay invisible until at least the first tier is earned
            if (def.hidden()) {
                Achievements.Entry entry = ClientAchievements.find(def.id());
                if (entry == null || entry.tier() <= 0) continue;
            }
            if (!query.isEmpty()
                    && !L10n.tr("coint_ui.ach." + def.id()).toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            out.add(def);
        }
        if (sortMode == 1) {
            out.sort((a, b) -> L10n.tr("coint_ui.ach." + a.id())
                    .compareToIgnoreCase(L10n.tr("coint_ui.ach." + b.id())));
        } else {
            // closest to the next tier first — what the player can actually finish soon
            out.sort((a, b) -> Float.compare(progressFraction(b), progressFraction(a)));
        }
        return out;
    }

    private int pages() {
        return Math.max(1, (defs().size() + PER_PAGE - 1) / PER_PAGE);
    }

    private void turn(int direction) {
        int pages = pages();
        if (pages <= 1) return;
        page = Math.floorMod(page + direction, pages);
        renderPage(direction);
    }

    private static String pageSig(List<Achievements.Def> defs) {
        StringBuilder sb = new StringBuilder();
        for (Achievements.Def def : defs) sb.append(def.id()).append(',');
        return sb.toString();
    }

    private void renderPage(int direction) {
        clearTooltip();
        if (cardsLayer == null) return;
        cardsLayer.removeAllViews();
        cards.clear();
        List<Achievements.Def> defs = defs();
        builtPageSig = pageSig(defs);
        int pages = Math.max(1, (defs.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.floorMod(page, pages);
        pageLabel.setText((page + 1) + " / " + pages);
        prevButton.setVisibility(pages > 1 ? View.VISIBLE : View.INVISIBLE);
        nextButton.setVisibility(pages > 1 ? View.VISIBLE : View.INVISIBLE);
        if (defs.isEmpty()) {
            addText(cardsLayer, L10n.tr("coint_ui.ach.empty"), 16F, MuiUi.alumni(), MUTED,
                    d(16), d(16), d(600), d(24), Gravity.START);
            return;
        }
        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && start + i < defs.size(); i++) {
            Achievements.Def def = defs.get(start + i);
            int col = i % COLUMNS;
            int row = i / COLUMNS;
            Card card = buildCard(def, LEFT_X + col * (CARD_W + GAP_X),
                    row * (CARD_H + GAP_Y));
            cards.add(card);
            animate(card.root, i, direction);
        }
        apply();
    }

    private Card buildCard(Achievements.Def def, float x, float y) {
        AbsoluteLayout card = new AbsoluteLayout(getContext());
        card.setBackground(cardBg(false));

        TextView name = MuiUi.text(getContext(), L10n.tr("coint_ui.ach." + def.id()),
                16F * s, WHITE, MuiUi.alumniBold());
        name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        MuiUi.fitToWidth(name, d(206F));
        card.addView(name, at(206F, 22F, 14F, 5F));

        TextView reward = MuiUi.text(getContext(), "", 12F * s, GOLD, MuiUi.alumniBold());
        reward.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(reward, at(100F, 22F, CARD_W - 114F, 5F));

        TextView value = MuiUi.text(getContext(), "", 12F * s, MUTED, MuiUi.alumni());
        value.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        card.addView(value, at(200F, 17F, 14F, 26F));

        // the progress bar now spans the whole card width
        Bar bar = new Bar(getContext(), 0F);
        card.addView(bar, at(CARD_W - 28F, 8F, 14F, 49F));

        int dots = def.oneShot() ? 1 : 5;
        View[] dotViews = new View[dots];
        for (int i = 0; i < dots; i++) {
            View dot = new View(getContext());
            dot.setBackground(MuiUi.solid(OFF, d(6)));
            card.addView(dot, at(DOT_SIZE, DOT_SIZE, dotX(i, dots), DOT_Y));
            dotViews[i] = dot;
        }

        // one transparent overlay owns all hover events, so the card and medal tooltips
        // can never fight each other and flicker
        View hoverTarget = new View(getContext());
        hoverTarget.setOnHoverListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_HOVER_EXIT) {
                clearTooltip();
                return false;
            }
            int medal = medalAt(event.getX(), event.getY(), dots);
            if (medal > 0) {
                showMedalTooltip(def, medal);
            } else {
                showTooltip(def);
            }
            return false;
        });
        card.addView(hoverTarget, at(CARD_W, CARD_H, 0F, 0F));

        cardsLayer.addView(card, at(CARD_W, CARD_H, x, y));
        return new Card(def, card, value, bar, reward, dotViews);
    }

    private void animate(View card, int index, int direction) {
        if (!com.coint.ui.client.ClientPrefs.pageAnimation()) {
            card.setAlpha(1F);
            card.setTranslationX(0F);
            return;
        }
        card.setAlpha(0F);
        card.setTranslationX(d(direction * 26F));
        ValueAnimator anim = ValueAnimator.ofFloat(0F, 1F);
        anim.setDuration(220L);
        anim.setStartDelay(index * 24L);
        anim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            card.setAlpha(t);
            card.setTranslationX(d(direction * 26F) * (1F - t));
        });
        anim.start();
    }

    private void apply() {
        for (Card card : cards) {
            update(card, ClientAchievements.find(card.def.id()));
        }
        // cards are built after the menu-wide pass on attach/page flip
        com.coint.ui.client.UiOpacity.apply(this,
                com.coint.ui.client.ClientPrefs.menuOpacity());
    }

    private void update(Card card, Achievements.Entry entry) {
        Achievements.Def def = card.def;
        int value = entry == null ? 0 : entry.value();
        int tier = entry == null ? 0 : entry.tier();

        int target;
        int rewardXp;
        boolean max;
        if (def.oneShot()) {
            target = Math.max(1, def.bronze());
            rewardXp = def.oneShotXp();
            max = tier >= 1;
        } else {
            if (tier <= 0) {
                target = def.bronze();
                rewardXp = Achievements.XP[0];
            } else if (tier == 1) {
                target = def.silver();
                rewardXp = Achievements.XP[1];
            } else if (tier == 2) {
                target = def.gold();
                rewardXp = Achievements.XP[2];
            } else if (tier == 3) {
                target = def.platinum();
                rewardXp = Achievements.XP[3];
            } else {
                target = def.legend();
                rewardXp = tier >= 5 ? 0 : Achievements.XP[4];
            }
            max = tier >= 5;
        }

        float fraction = target <= 0 ? 1F : Math.min(1F, value / (float) target);
        card.valueText.setText(max
                ? L10n.tr("coint_ui.ach.done")
                : display(def, value) + " / " + display(def, target));
        card.bar.setFraction(fraction);
        card.bar.setGlowHead(!max);
        card.reward.setText(!max && rewardXp > 0 ? "+" + group(rewardXp) + " XP" : "");

        int[] colors = {BRONZE, SILVER, GOLD, PLATINUM, LEGEND};
        for (int i = 0; i < card.dots.length; i++) {
            boolean filled = def.oneShot() ? tier >= 1 : i < tier;
            int color = def.oneShot() ? GOLD : colors[i];
            card.dots[i].setBackground(MuiUi.solid(filled ? color : OFF, d(6)));
        }
        card.root.setBackground(cardBg(max));
    }

    private void showTooltip(Achievements.Def def) {
        if (tooltipSink == null) return;
        Achievements.Entry entry = ClientAchievements.find(def.id());
        int value = entry == null ? 0 : entry.value();
        int tier = entry == null ? 0 : entry.tier();
        boolean done = def.oneShot() ? tier >= 1 : tier >= 5;

        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(L10n.tr("coint_ui.ach." + def.id()))
                .withStyle(ChatFormatting.BOLD));
        lines.add(Component.literal(L10n.tr("coint_ui.ach." + def.id() + ".desc"))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal(L10n.tr(def.category() == Achievements.Category.TRIALS
                        ? "coint_ui.ach.cat.trials" : "coint_ui.ach.cat.path"))
                .withStyle(ChatFormatting.DARK_AQUA));

        if (def.oneShot()) {
            lines.add(Component.literal(display(def, value) + " / " + display(def, def.bronze()))
                    .withStyle(ChatFormatting.WHITE));
            if (!done) {
                lines.add(Component.literal(L10n.tr("coint_ui.ach.reward",
                                group(def.oneShotXp())))
                        .withStyle(ChatFormatting.GOLD));
            }
        } else {
            int target = tier <= 0 ? def.bronze()
                    : tier == 1 ? def.silver()
                    : tier == 2 ? def.gold()
                    : tier == 3 ? def.platinum()
                    : def.legend();
            int tierColor = tier > 0 ? medalColor(def, tier) : MUTED;
            lines.add(Component.literal(L10n.tr("coint_ui.ach.tier_current",
                            L10n.tr("coint_ui.ach.tier." + tier)))
                    .withStyle(style -> style.withColor(
                            net.minecraft.network.chat.TextColor.fromRgb(tierColor))));
            lines.add(Component.literal(display(def, value) + " / " + display(def, target))
                    .withStyle(ChatFormatting.WHITE));
            if (!done) {
                int xp = Achievements.XP[Math.min(Achievements.XP.length - 1, tier)];
                lines.add(Component.literal(L10n.tr("coint_ui.ach.reward", group(xp)))
                        .withStyle(ChatFormatting.GOLD));
            }
        }
        if (done) {
            lines.add(Component.literal(L10n.tr("coint_ui.ach.completed"))
                    .withStyle(ChatFormatting.GREEN));
        }
        tooltipSink.accept(lines);
    }

    /** Which medal dot (1..count) is under the cursor, or 0 for the card body. */
    private int medalAt(float x, float y, int count) {
        float top = d(DOT_Y) - d(4F);
        float bottom = d(DOT_Y + DOT_SIZE) + d(4F);
        if (y < top || y > bottom) return 0;
        for (int i = 0; i < count; i++) {
            float left = d(dotX(i, count)) - d(4F);
            float right = d(dotX(i, count) + DOT_SIZE) + d(4F);
            if (x >= left && x <= right) return i + 1;
        }
        return 0;
    }

    /** Screen-space X of medal dot {@code index}; a single medal hugs the right edge. */
    private static float dotX(int index, int count) {
        float right = CARD_W - DOT_RIGHT - DOT_SIZE;
        if (count <= 1) return right;
        return right - (count - 1 - index) * DOT_STEP;
    }

    /** Per-medal tooltip: condition and reward for this particular tier. */
    private void showMedalTooltip(Achievements.Def def, int medalTier) {
        if (tooltipSink == null) return;
        Achievements.Entry entry = ClientAchievements.find(def.id());
        int owned = entry == null ? 0 : entry.tier();

        int threshold;
        int xp;
        String tierKey;
        if (def.oneShot()) {
            threshold = def.bronze();
            xp = def.oneShotXp();
            tierKey = "coint_ui.ach.trial_badge";
        } else {
            int tier = Math.max(1, Math.min(5, medalTier));
            threshold = tier == 1 ? def.bronze()
                    : tier == 2 ? def.silver()
                    : tier == 3 ? def.gold()
                    : tier == 4 ? def.platinum()
                    : def.legend();
            xp = Achievements.XP[tier - 1];
            tierKey = "coint_ui.ach.tier." + tier;
        }

        boolean earned = owned >= (def.oneShot() ? 1 : medalTier);
        int tierColor = medalColor(def, medalTier);
        List<Component> lines = new ArrayList<>();
        net.minecraft.network.chat.MutableComponent header =
                Component.literal(L10n.tr("coint_ui.ach." + def.id()))
                        .withStyle(ChatFormatting.BOLD, ChatFormatting.WHITE);
        header.append(Component.literal(" · " + L10n.tr(tierKey))
                .withStyle(style -> style.withBold(true)
                        .withColor(net.minecraft.network.chat.TextColor.fromRgb(tierColor))));
        lines.add(header);
        lines.add(Component.literal(L10n.tr("coint_ui.ach.condition", display(def, threshold)))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal(L10n.tr("coint_ui.ach.reward", group(xp)))
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal(L10n.tr(earned
                        ? "coint_ui.ach.earned" : "coint_ui.ach.locked"))
                .withStyle(earned ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        tooltipSink.accept(lines);
    }

    private int medalColor(Achievements.Def def, int tier) {
        if (def.oneShot()) return GOLD;
        return switch (tier) {
            case 1 -> BRONZE;
            case 2 -> SILVER;
            case 3 -> GOLD;
            case 4 -> PLATINUM;
            case 5 -> LEGEND;
            default -> WHITE;
        };
    }

    private void clearTooltip() {
        if (tooltipSink != null) tooltipSink.accept(List.of());
    }

    private AbsoluteLayout chip(String text, float x, float y, Runnable onClick) {
        AbsoluteLayout chip = new AbsoluteLayout(getContext());
        chip.setBackground(chipBg(false));
        TextView label = MuiUi.text(getContext(), text, 14F * s, MUTED, MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        chip.addView(label, at(140F, 30F, 0F, 0F));
        chip.setOnClickListener(v -> {
            com.coint.ui.client.UiSounds.click();
            onClick.run();
        });
        addView(chip, at(140F, 30F, x, y));
        return chip;
    }

    private View pagerButton(String text, Runnable onClick) {
        AbsoluteLayout button = new AbsoluteLayout(getContext());
        button.setBackground(chipBg(false));
        TextView label = MuiUi.text(getContext(), text, 18F * s, MUTED, MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        button.addView(label, at(40F, 32F, 0F, 0F));
        button.setOnClickListener(v -> {
            com.coint.ui.client.UiSounds.click();
            onClick.run();
        });
        return button;
    }

    private GradientDrawable chipBg(boolean active) {
        GradientDrawable bg = active
                ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xFF175CFF, 0xFF0847A1})
                : MuiUi.solid(0xFF0A1A33, d(9));
        bg.setCornerRadius(d(9));
        if (!active) bg.setStroke(Math.max(1, d(1)), CARD_EDGE);
        return bg;
    }

    private GradientDrawable cardBg(boolean gold) {
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                gold ? new int[]{0xFF221B07, 0xFF100C04} : new int[]{0xFF0A1A33, 0xFF061020});
        bg.setCornerRadius(d(14));
        bg.setStroke(Math.max(1, d(gold ? 2F : 1F)), gold ? GOLD : CARD_EDGE);
        return bg;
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

    private static String group(int value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    private static String display(Achievements.Def def, int value) {
        if (def.metric() == com.coint.ui.data.Quests.Metric.DEPTH
                || def.metric() == com.coint.ui.data.Quests.Metric.PLAY_TIME
                || def.metric() == com.coint.ui.data.Quests.Metric.NO_DEATH_TIME
                || def.metric() == com.coint.ui.data.Quests.Metric.NETHER_TIME) {
            return L10n.tr("coint_ui.ach.hours", group(value / 3600));
        }
        return group(value);
    }

    private static final class Card {
        final Achievements.Def def;
        final View root;
        final TextView valueText;
        final Bar bar;
        final TextView reward;
        final View[] dots;

        Card(Achievements.Def def, View root, TextView valueText, Bar bar, TextView reward,
             View[] dots) {
            this.def = def;
            this.root = root;
            this.valueText = valueText;
            this.bar = bar;
            this.reward = reward;
            this.dots = dots;
        }
    }
}
