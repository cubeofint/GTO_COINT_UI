package com.coint.ui.client.mui;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.ClientTrade;
import com.coint.ui.client.ClientWallet;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.client.WalletFormat;
import com.coint.integration.EconomyBridge;
import com.coint.ui.network.BpNetwork;
import icyllis.modernui.core.Context;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.text.Editable;
import icyllis.modernui.text.TextWatcher;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.KeyEvent;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Wallet tab: gluon balance, transfer with an online-player dropdown, and recent history.
 *
 * <p>All data is server-authoritative: the view only sends requests and renders the snapshot
 * pushed by the economy through {@link ClientWallet}.</p>
 */
public final class WalletTabView extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int RED = 0xFFFF6B6B;
    private static final int GOLD = 0xFFFFD166;
    private static final int CARD_EDGE = 0xFF13264E;

    private static final float BAL_W = 356F;
    private static final float BAL_H = 150F;
    private static final float PAY_X = 372F;
    private static final float PAY_W = 714F;
    private static final float PAY_H = 150F;
    private static final float HIST_X = 372F;
    private static final float HIST_W = 714F;
    private static final float HIST_Y = 234F;
    private static final float HIST_H = 256F;

    private static final float INPUT_W = 300F;
    private static final float INPUT_H = 38F;
    private static final float AMOUNT_W = 170F;
    private static final float SEND_W = 180F;

    private static final float ROW_H = 34F;
    private static final int VISIBLE_ROWS = 5;
    private static final int DROPDOWN_ROWS = 6;

    /** History table: 18px padding, the scrollbar gutter lives on the right edge. */
    private static final float LIST_X = 18F;
    private static final float LIST_Y = 66F;
    private static final float LIST_W = 660F;
    private static final float SB_RIGHT = 18F;
    private static final float SB_W = 4F;
    private static final float SB_HIT = 16F;
    private static final float SB_MIN_THUMB = 26F;
    private static final float SB_X = HIST_W - SB_RIGHT - SB_W;

    private static final int FILTER_ALL = 0;
    private static final int FILTER_IN = 1;
    private static final int FILTER_OUT = 2;

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");
    private static final java.util.Map<String, ImageDrawable> IMAGE_CACHE = new java.util.HashMap<>();

    private final float s;

    private EditText targetInput;
    private EditText amountInput;
    private AbsoluteLayout dropdown;
    private AbsoluteLayout historyCard;
    private LinearLayout historyRows;
    private View historyTrack;
    private View historyThumb;
    private View historyTouch;
    private ValueAnimator rowsAnim;
    private TextView statusText;
    private TextView balanceValue;
    private EditText historySearch;
    private String historyQuery = "";
    private TextView balanceUnit;
    private TextView updatedLabel;
    private TextView sendLabel;
    private BalanceChartView chart;
    private TextView chartHigh;
    private TextView chartLow;
    private TextView chartFrom;
    private TextView chartTo;
    private TooltipSurface tooltip;
    private float[] chartValues = new float[0];
    private long[] chartTimes = new long[0];
    private long shownBalance = -1L;
    private icyllis.modernui.animation.ValueAnimator balanceAnim;
    private final List<TextView> filterChips = new ArrayList<>();

    private boolean suppressed;
    private boolean updatingAmounts;
    private int filter = FILTER_ALL;
    private int scrollOffset;
    private List<ClientWallet.Entry> filtered = new ArrayList<>();
    private String localText;
    private boolean localOk;
    private long localAt;

    private final Runnable refresh = () -> post(this::apply);

    private final icyllis.modernui.mc.MuiModApi.OnScrollListener wheel = (dx, dy) -> {
        if (dy == 0D || filtered.size() <= VISIBLE_ROWS) return;
        icyllis.modernui.mc.MuiModApi.postToUiThread(() -> scrollRows(dy < 0D ? 1 : -1));
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!isAttachedToWindow()) return;
            // the economy owns the money: poll its snapshot while the tab is visible
            BpNetwork.sendToServer(new BpNetwork.WalletRequestPacket());
            apply();
            postDelayed(this, 3000L);
        }
    };

    public WalletTabView(Context ctx, float scale) {
        this(ctx, scale, null);
    }

    public WalletTabView(Context ctx, float scale, TooltipSurface tooltip) {
        super(ctx);
        this.s = scale;
        this.tooltip = tooltip;
        build();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ClientWallet.addListener(refresh);
        icyllis.modernui.mc.MuiModApi.addOnScrollListener(wheel);
        BpNetwork.sendToServer(new BpNetwork.WalletRequestPacket());
        post(tick);
        apply();
    }

    @Override
    protected void onDetachedFromWindow() {
        ClientWallet.removeListener(refresh);
        icyllis.modernui.mc.MuiModApi.removeOnScrollListener(wheel);
        removeCallbacks(tick);
        stopSlide();
        super.onDetachedFromWindow();
    }

    /* ---------------------------------------------------------------- build */

    private void build() {
        addText(this, L10n.tr("coint_ui.wallet.title"), 33F, MuiUi.alumniBold(), WHITE,
                d(0), d(-8), d(600), d(42), Gravity.START);
        addText(this, L10n.tr("coint_ui.wallet.subtitle"), 17F, MuiUi.alumni(), MUTED,
                d(0), d(38), d(700), d(22), Gravity.START);

        buildBalanceCard();
        buildTransferCard();
        buildChartCard();
        buildHistoryCard();
        buildDropdown();

        apply();
    }

    private void buildChartCard() {
        AbsoluteLayout card = card(BAL_W, HIST_H, 0F, HIST_Y);
        addText(card, L10n.tr("coint_ui.wallet.chart"), 13F, MuiUi.alumniBold(), GOLD,
                d(18), d(10), d(240), d(18), Gravity.START);

        chart = new BalanceChartView(getContext());
        // full card width; the view pads itself (16 left, 8 right) so the line reaches the frame
        card.addView(chart, at(BAL_W, 150F, 0F, 38F));
        chart.setOnHoverListener((v, event) -> {
            if (tooltip == null) return false;
            if (event.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT) {
                chart.setHoverIndex(-1);
                tooltip.setText(null);
                return false;
            }
            int index = chart.indexAt(event.getX());
            chart.setHoverIndex(index);
            long units = Math.round(chart.valueAt(index) * 1000F);
            String when = chart.timeAt(index) > 0L
                    ? java.time.Instant.ofEpochMilli(chart.timeAt(index))
                            .atZone(java.time.ZoneId.systemDefault())
                            .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm"))
                    : "";
            java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
            lines.add(net.minecraft.network.chat.Component
                    .literal(WalletFormat.format(units) + " G")
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
            if (!when.isEmpty()) {
                lines.add(net.minecraft.network.chat.Component
                        .literal(when)
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            tooltip.setText(lines);
            return false;
        });

        chartHigh = MuiUi.text(getContext(), "", 13F * s, MUTED, MuiUi.alumni());
        chartHigh.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(chartHigh, new AbsoluteLayout.LayoutParams(d(52), d(18), d(286), d(26)));

        chartLow = MuiUi.text(getContext(), "", 13F * s, MUTED, MuiUi.alumni());
        chartLow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(chartLow, new AbsoluteLayout.LayoutParams(d(52), d(18), d(286), d(176)));

        View hairline = new View(getContext());
        hairline.setBackground(MuiUi.solid(0x228FA4C8, 0F));
        card.addView(hairline, new AbsoluteLayout.LayoutParams(d(320), Math.max(1, d(1)), d(18), d(204)));

        chartFrom = MuiUi.text(getContext(), "", 13F * s, MUTED, MuiUi.alumni());
        chartFrom.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        card.addView(chartFrom, new AbsoluteLayout.LayoutParams(d(120), d(18), d(16), d(216)));

        chartTo = MuiUi.text(getContext(), "", 13F * s, MUTED, MuiUi.alumni());
        chartTo.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(chartTo, new AbsoluteLayout.LayoutParams(d(160), d(18), d(136), d(216)));
    }

    private void buildBalanceCard() {        AbsoluteLayout card = card(BAL_W, BAL_H, 0F, 72F);

        addText(card, L10n.tr("coint_ui.wallet.balance"), 13F, MuiUi.alumniBold(), GOLD,
                d(18), d(12), d(240), d(18), Gravity.START);

        ImageView icon = gluonIcon(d(40), d(45));
        if (icon != null) card.addView(icon, at(56F, 46F, 16F, 46F));

        balanceValue = MuiUi.text(getContext(), "—", 40F * s, WHITE, MuiUi.alumniBold());
        balanceValue.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        MuiUi.fitToWidth(balanceValue, d(240));
        card.addView(balanceValue, new AbsoluteLayout.LayoutParams(d(250), d(46), d(66), d(48)));

        balanceUnit = MuiUi.text(getContext(), "GLUONS", 12F * s, MUTED, MuiUi.alumniBold());
        balanceUnit.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        card.addView(balanceUnit, new AbsoluteLayout.LayoutParams(d(220), d(18), d(68), d(92)));

        updatedLabel = MuiUi.text(getContext(), "", 11F * s, MUTED, MuiUi.alumni());
        updatedLabel.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        card.addView(updatedLabel, new AbsoluteLayout.LayoutParams(d(240), d(16), d(18), d(120)));

        AbsoluteLayout refreshButton = button(L10n.tr("coint_ui.wallet.refresh"), 96F, 26F,
                CYAN, 0xFF0A1A33);
        refreshButton.setOnClickListener(v -> {
            UiSounds.click();
            BpNetwork.sendToServer(new BpNetwork.WalletRequestPacket());
        });
        card.addView(refreshButton, at(96F, 26F, 242F, 14F));
    }

    private void buildTransferCard() {
        AbsoluteLayout card = card(PAY_W, PAY_H, PAY_X, 72F);

        addText(card, L10n.tr("coint_ui.wallet.transfer"), 13F, MuiUi.alumniBold(), CYAN,
                d(18), d(12), d(300), d(18), Gravity.START);

        // target
        AbsoluteLayout targetBox = inputBox(INPUT_W, INPUT_H);
        targetInput = new EditText(getContext());
        targetInput.setHint(L10n.tr("coint_ui.wallet.target_hint"));
        targetInput.setHintTextColor(MUTED);
        targetInput.setTextColor(WHITE);
        MuiUi.textSizePx(targetInput, 17F * s);
        targetInput.setTypeface(MuiUi.alumni());
        targetInput.setSingleLine(true);
        targetInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                suppressed = false;
                scrollOffset = 0;
                rebuildDropdown(text == null ? "" : text.toString());
            }

            @Override
            public void afterTextChanged(Editable text) { }
        });
        targetInput.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && (keyCode == KeyEvent.KEY_ENTER || keyCode == KeyEvent.KEY_KP_ENTER)) {
                submit();
                return true;
            }
            return false;
        });
        targetBox.addView(targetInput, new AbsoluteLayout.LayoutParams(d(INPUT_W - 24F), d(INPUT_H), d(12), 0));
        card.addView(targetBox, at(INPUT_W, INPUT_H, 18F, 38F));

        // amount
        AbsoluteLayout amountBox = inputBox(AMOUNT_W, INPUT_H);
        amountInput = new EditText(getContext());
        amountInput.setHint("0.25");
        amountInput.setHintTextColor(MUTED);
        amountInput.setTextColor(WHITE);
        MuiUi.textSizePx(amountInput, 17F * s);
        amountInput.setTypeface(MuiUi.alumni());
        amountInput.setSingleLine(true);
        // live grouping: 315000 -> "315 000 G", so the amount is readable while typing
        amountInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                if (updatingAmounts) return;
                String current = text == null ? "" : text.toString();
                String pretty = prettyAmount(current);
                if (pretty.contentEquals(current)) return;
                updatingAmounts = true;
                amountInput.setText(pretty);
                amountInput.setSelection(pretty.length());
                updatingAmounts = false;
            }

            @Override
            public void afterTextChanged(Editable text) { }
        });
        amountInput.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && (keyCode == KeyEvent.KEY_ENTER || keyCode == KeyEvent.KEY_KP_ENTER)) {
                submit();
                return true;
            }
            return false;
        });
        amountBox.addView(amountInput, new AbsoluteLayout.LayoutParams(d(AMOUNT_W - 24F), d(INPUT_H), d(12), 0));
        card.addView(amountBox, at(AMOUNT_W, INPUT_H, 330F, 38F));

        ImageView coin = gluonIcon(d(20), d(22));
        if (coin != null) card.addView(coin, at(22F, 24F, 512F, 45F));

        AbsoluteLayout send = button(L10n.tr("coint_ui.wallet.send"), SEND_W, INPUT_H, WHITE, 0xFF0847A1);
        sendLabel = (TextView) send.getChildAt(0);
        send.setOnClickListener(v -> {
            UiSounds.click();
            submit();
        });
        card.addView(send, at(SEND_W, INPUT_H, 512F, 38F));

        addText(card, L10n.tr("coint_ui.wallet.hint"), 12F, MuiUi.alumni(), MUTED,
                d(18), d(80), d(300), d(16), Gravity.START);

        statusText = MuiUi.text(getContext(), "", 13F * s, MUTED, MuiUi.alumni());
        statusText.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        statusText.setSingleLine(true);
        statusText.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(statusText, new AbsoluteLayout.LayoutParams(d(340), d(18), d(330), d(80)));
    }

    private void buildHistoryCard() {
        historyCard = card(HIST_W, HIST_H, HIST_X, HIST_Y);

        addText(historyCard, L10n.tr("coint_ui.wallet.history"), 16F, MuiUi.alumniBold(), GOLD,
                d(LIST_X), d(6), d(200), d(22), Gravity.START);

        AbsoluteLayout searchBox = inputBox(230F, 28F);
        historySearch = new EditText(getContext());
        historySearch.setHint(L10n.tr("coint_ui.wallet.search"));
        historySearch.setHintTextColor(MUTED);
        historySearch.setTextColor(WHITE);
        MuiUi.textSizePx(historySearch, 14F * s);
        historySearch.setTypeface(MuiUi.alumni());
        historySearch.setSingleLine(true);
        historySearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                historyQuery = text == null ? "" : text.toString().trim().toLowerCase(Locale.ROOT);
                scrollOffset = 0;
                applyHistory();
            }

            @Override
            public void afterTextChanged(Editable text) { }
        });
        searchBox.addView(historySearch, new AbsoluteLayout.LayoutParams(
                d(206F), d(24F), d(12F), d(2F)));
        historyCard.addView(searchBox, at(230F, 28F, 200F, 4F));

        String[] keys = {"coint_ui.wallet.filter.all", "coint_ui.wallet.filter.in",
                "coint_ui.wallet.filter.out"};
        float chipsX = HIST_W - SB_RIGHT - (3F * 78F + 2F * 4F);   // flush with the right edge
        for (int i = 0; i < keys.length; i++) {
            TextView chip = chip(L10n.tr(keys[i]));
            int index = i;
            chip.setOnClickListener(v -> {
                UiSounds.click();
                filter = index;
                scrollOffset = 0;
                applyHistory();
                applyFilters();
            });
            chip.setTag(index);
            filterChips.add(chip);
            historyCard.addView(chip, at(78F, 26F, chipsX + i * 82F, 4F));
        }

        // header (matches the row slots exactly)
        addText(historyCard, L10n.tr("coint_ui.wallet.col.time"), 12F, MuiUi.alumniBold(), MUTED,
                d(LIST_X), d(42), d(62), d(18), Gravity.START);
        addText(historyCard, L10n.tr("coint_ui.wallet.col.player"), 12F, MuiUi.alumniBold(), MUTED,
                d(LIST_X + 86F), d(42), d(190), d(18), Gravity.START);
        addText(historyCard, L10n.tr("coint_ui.wallet.col.reason"), 12F, MuiUi.alumniBold(), MUTED,
                d(LIST_X + 276F), d(42), d(200), d(18), Gravity.START);
        addText(historyCard, L10n.tr("coint_ui.wallet.col.amount"), 12F, MuiUi.alumniBold(), MUTED,
                d(LIST_X + LIST_W - 150F), d(42), d(150), d(18), Gravity.END);

        historyRows = new LinearLayout(getContext());
        historyRows.setOrientation(LinearLayout.VERTICAL);
        historyCard.addView(historyRows, new AbsoluteLayout.LayoutParams(d(LIST_W),
                d(VISIBLE_ROWS * ROW_H), d(LIST_X), d(LIST_Y)));

        buildScrollbar();
        updateScrollbar();
    }

    /** Slim right-side scrollbar: the thumb shows where the five visible rows sit in the log. */
    private void buildScrollbar() {
        historyTrack = new View(getContext());
        historyTrack.setBackground(MuiUi.solid(0x22A9BEE2, d(2)));
        historyCard.addView(historyTrack, at(SB_W, VISIBLE_ROWS * ROW_H, SB_X, LIST_Y));

        historyThumb = new View(getContext());
        historyThumb.setBackground(MuiUi.solid(0xBB62D7FF, d(2)));
        historyCard.addView(historyThumb, at(SB_W, VISIBLE_ROWS * ROW_H, SB_X, LIST_Y));

        historyTouch = new View(getContext());
        historyTouch.setClickable(true);
        historyTouch.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) return true;
            if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return false;
            if (action == MotionEvent.ACTION_DOWN) stopSlide();
            int maxOffset = Math.max(1, filtered.size() - VISIBLE_ROWS);
            float listH = d(VISIBLE_ROWS * ROW_H);
            float thumbH = Math.max(d(SB_MIN_THUMB),
                    listH * VISIBLE_ROWS / (float) Math.max(VISIBLE_ROWS, filtered.size()));
            float span = Math.max(1F, listH - thumbH);
            float frac = (event.getY() - thumbH / 2F) / span;
            int next = Math.round(Math.max(0F, Math.min(1F, frac)) * maxOffset);
            if (next != scrollOffset) {
                scrollOffset = next;
                renderRows();
            }
            return true;
        });
        historyCard.addView(historyTouch, at(SB_HIT, VISIBLE_ROWS * ROW_H, SB_X - 6F, LIST_Y));
    }

    private void updateScrollbar() {
        if (historyTrack == null || historyThumb == null) return;
        int total = filtered.size();
        boolean needed = total > VISIBLE_ROWS;
        historyTrack.setVisibility(needed ? View.VISIBLE : View.INVISIBLE);
        historyThumb.setVisibility(needed ? View.VISIBLE : View.INVISIBLE);
        if (!needed) return;
        float listH = d(VISIBLE_ROWS * ROW_H);
        float thumbH = Math.max(d(SB_MIN_THUMB), listH * VISIBLE_ROWS / (float) total);
        int maxOffset = Math.max(1, total - VISIBLE_ROWS);
        float y = (listH - thumbH) * (scrollOffset / (float) maxOffset);
        historyThumb.setLayoutParams(new AbsoluteLayout.LayoutParams(
                d(SB_W), Math.round(thumbH), d(SB_X),
                Math.round(d(LIST_Y) + y)));
    }

    private void buildDropdown() {
        dropdown = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF081428, d(10));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        dropdown.setBackground(bg);
        dropdown.setVisibility(View.INVISIBLE);
        // above the history card: added after it
        addView(dropdown, at(INPUT_W, DROPDOWN_ROWS * ROW_H, PAY_X + 18F, 72F + 38F + INPUT_H + 4F));
    }

    /* ---------------------------------------------------------------- actions */

    private void submit() {
        if (!ClientWallet.available() && !EconomyBridge.available()) {
            local(L10n.tr("coint_ui.wallet.unavailable"), false);
            return;
        }
        String name = targetInput == null || targetInput.getText() == null
                ? "" : targetInput.getText().toString().trim();
        String raw = amountInput == null || amountInput.getText() == null
                ? "" : amountInput.getText().toString();
        // the field carries a " G" suffix and thin-space grouping: keep digits and separators only
        long units = WalletFormat.parse(raw.replaceAll("[^0-9.,]", ""));

        if (name.isEmpty()) {
            local(L10n.tr("coint_ui.wallet.need_player"), false);
            return;
        }
        if (units <= 0L) {
            local(L10n.tr("coint_ui.wallet.bad_amount"), false);
            return;
        }

        setDropdown(false);
        BpNetwork.sendToServer(new BpNetwork.WalletTransferPacket(name, units));
        apply();
    }

    private void local(String text, boolean ok) {
        localText = text;
        localOk = ok;
        localAt = System.currentTimeMillis();
        applyStatus();
    }

    /* --------------------------------------------------------------- dropdown */

    private void rebuildDropdown(String query) {
        if (dropdown == null) return;
        dropdown.removeAllViews();
        String q = query.trim().toLowerCase(Locale.ROOT);
        String self = Minecraft.getInstance().player != null
                ? Minecraft.getInstance().player.getScoreboardName() : "";

        List<String> matches = new ArrayList<>();
        for (String name : ClientTrade.online()) {
            if (name.equalsIgnoreCase(self)) continue;
            if (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q)) matches.add(name);
        }
        int max = Math.min(matches.size(), DROPDOWN_ROWS);
        for (int i = 0; i < max; i++) {
            String name = matches.get(i);
            TextView row = MuiUi.text(getContext(), name, 16F * s, DIM, MuiUi.alumni());
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                v.setBackground(in ? MuiUi.solid(0xFF12294A, d(6)) : null);
                return false;
            });
            row.setOnClickListener(v -> {
                suppressed = true;
                targetInput.setText(name);
                targetInput.setSelection(name.length());
                setDropdown(false);
            });
            dropdown.addView(row, at(INPUT_W - 8F, ROW_H, 4F, i * ROW_H));
        }
        setDropdown(!suppressed && !matches.isEmpty());
    }

    private void setDropdown(boolean open) {
        if (dropdown != null) dropdown.setVisibility(open ? View.VISIBLE : View.INVISIBLE);
    }

    /* ------------------------------------------------------------------ state */

    private void apply() {
        if (!isAttachedToWindow()) return;
        applyBalance();
        applyHistory();
        applyChart();
        applyStatus();
        applyFilters();
    }

    /** Balance sparkline: rebuilds the series from the history rows we already have. */
    private void applyChart() {
        if (chart == null) return;
        java.util.List<ClientWallet.Entry> rows = ClientWallet.entries();
        if (rows.isEmpty()) {
            chart.setSeries(new float[0], new long[0]);
            chartHigh.setText("");
            chartLow.setText("");
            chartFrom.setText("");
            chartTo.setText("");
            return;
        }

        int n = rows.size();
        // Balance right after each operation, newest first: walk back from the current balance.
        // Amounts arrive unsigned, direction carries the sign.
        float[] series = new float[n];
        long[] stamps = new long[n];
        long running = ClientWallet.balance();
        for (int i = 0; i < n; i++) {
            series[n - 1 - i] = running / 1000F;   // oldest -> newest for the chart
            stamps[n - 1 - i] = rows.get(i).time();
            ClientWallet.Entry entry = rows.get(i);
            long signed = "OUT".equals(entry.direction()) ? -entry.amount() : entry.amount();
            running -= signed;
        }
        chartValues = series;
        chartTimes = stamps;
        chart.setSeries(series, stamps);

        float max = series[0];
        float min = series[0];
        for (float v : series) {
            max = Math.max(max, v);
            min = Math.min(min, v);
        }
        chartHigh.setText(shortAmount(max));
        chartLow.setText(shortAmount(min));
        chartFrom.setText(day(rows.get(n - 1).time()));
        chartTo.setText(day(rows.get(0).time()));
    }

    private static String shortAmount(float gluons) {
        float abs = Math.abs(gluons);
        if (abs >= 1_000_000F) return trim(gluons / 1_000_000F) + "M";
        if (abs >= 1_000F) return trim(gluons / 1_000F) + "K";
        return trim(gluons);
    }

    private static String trim(float value) {
        if (Math.abs(value - Math.round(value)) < 0.05F) {
            return String.valueOf(Math.round(value));
        }
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    private static String day(long millis) {
        return java.time.Instant.ofEpochMilli(millis)
                .atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM"));
    }

    private void applyBalance() {
        if (balanceValue == null) return;
        if (!ClientWallet.loaded()) {
            balanceValue.setText("…");
            if (balanceUnit != null) balanceUnit.setText(L10n.tr("coint_ui.wallet.loading"));
            if (updatedLabel != null) updatedLabel.setText("");
            return;
        }
        if (!ClientWallet.available()) {
            balanceValue.setText("—");
            if (balanceUnit != null) balanceUnit.setText(L10n.tr("coint_ui.wallet.unavailable_short"));
            if (updatedLabel != null) updatedLabel.setText("");
            if (sendLabel != null) sendLabel.setText(L10n.tr("coint_ui.wallet.unavailable_short"));
            return;
        }
        setBalanceAnimated(ClientWallet.balance());        if (balanceUnit != null) balanceUnit.setText("GLUONS");
        if (sendLabel != null) sendLabel.setText(L10n.tr("coint_ui.wallet.send"));
        if (updatedLabel != null) {
            updatedLabel.setText(ClientWallet.loaded()
                    ? L10n.tr("coint_ui.wallet.updated", time(ClientWallet.updatedAt()))
                    : L10n.tr("coint_ui.wallet.loading"));
        }
    }

    /** Rolls the big number to the new balance instead of swapping it instantly. */
    private void setBalanceAnimated(long target) {
        if (balanceValue == null) return;
        if (shownBalance < 0L || !com.coint.ui.client.ClientPrefs.motionFx()
                || target == shownBalance) {
            shownBalance = target;
            balanceValue.setText(WalletFormat.format(target));
            balanceValue.setTranslationY(0F);
            balanceValue.setAlpha(1F);
            return;
        }
        if (balanceAnim != null) balanceAnim.cancel();
        long from = shownBalance;
        shownBalance = target;
        balanceValue.setTranslationY(0F);
        balanceValue.setAlpha(1F);
        balanceAnim = icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
        balanceAnim.setDuration(320L);
        balanceAnim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            long value = from + Math.round((target - from) * t);
            balanceValue.setText(WalletFormat.format(value));
        });
        balanceAnim.start();
    }

    private void applyHistory() {        if (historyRows == null) return;
        List<ClientWallet.Entry> rows = new ArrayList<>();
        for (ClientWallet.Entry entry : ClientWallet.entries()) {
            if (filter == FILTER_IN && !"IN".equals(entry.direction())) continue;
            if (filter == FILTER_OUT && !"OUT".equals(entry.direction())) continue;
            if (!historyQuery.isEmpty() && !matchesQuery(entry)) continue;
            rows.add(entry);
        }
        filtered = rows;
        scrollOffset = Math.max(0, Math.min(Math.max(0, rows.size() - VISIBLE_ROWS), scrollOffset));
        renderRows();
    }

    private boolean matchesQuery(ClientWallet.Entry entry) {
        String haystack = (safe(entry.counterparty()) + " " + reasonText(entry) + " "
                + entry.direction() + " " + WalletFormat.format(entry.amount()))
                .toLowerCase(Locale.ROOT);
        return haystack.contains(historyQuery);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    /** Rebuilds the visible page of history rows plus the scrollbar thumb. */
    private void renderRows() {
        if (historyRows == null) return;
        List<ClientWallet.Entry> rows = filtered;
        scrollOffset = Math.max(0, Math.min(Math.max(0, rows.size() - VISIBLE_ROWS), scrollOffset));

        historyRows.removeAllViews();
        if (rows.isEmpty()) {
            LinearLayout box = new LinearLayout(getContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            TextView empty = MuiUi.text(getContext(), L10n.tr("coint_ui.wallet.history_empty"),
                    15F * s, MUTED, MuiUi.alumni());
            empty.setGravity(Gravity.CENTER);
            box.addView(empty);
            TextView hint = MuiUi.text(getContext(), L10n.tr("coint_ui.wallet.history_hint"),
                    13F * s, 0xFF6F86AD, MuiUi.alumni());
            hint.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            hintLp.topMargin = d(6F);
            box.addView(hint, hintLp);
            historyRows.addView(box, new LinearLayout.LayoutParams(d(LIST_W), d(ROW_H * 2)));
            updateScrollbar();
            return;
        }
        int to = Math.min(rows.size(), scrollOffset + VISIBLE_ROWS);
        for (int i = scrollOffset; i < to; i++) {
            historyRows.addView(historyRow(rows.get(i)),
                    new LinearLayout.LayoutParams(d(LIST_W), d(ROW_H)));
        }
        updateScrollbar();
    }

    /** One wheel notch: move the window by a row and slide the page in from the scroll direction. */
    private void scrollRows(int delta) {
        if (historyRows == null) return;
        int max = Math.max(0, filtered.size() - VISIBLE_ROWS);
        if (max <= 0) return;
        int next = Math.max(0, Math.min(max, scrollOffset + delta));
        if (next == scrollOffset) return;
        boolean down = next > scrollOffset;
        scrollOffset = next;
        renderRows();
        slideRows(down ? 1F : -1F);
    }

    /** New rows drift in from below (scrolling down) or from above (scrolling up) and fade in. */
    private void slideRows(float direction) {
        if (historyRows == null) return;
        float shift = d(ROW_H) * 0.55F;
        if (!com.coint.ui.client.ClientPrefs.motionFx()) {
            stopSlide();
            return;
        }
        if (rowsAnim != null) rowsAnim.cancel();
        historyRows.setTranslationY(direction * shift);
        historyRows.setAlpha(0.45F);
        rowsAnim = ValueAnimator.ofFloat(0F, 1F);
        rowsAnim.setDuration(170L);
        rowsAnim.addUpdateListener(a -> {
            float p = (float) a.getAnimatedValue();
            historyRows.setTranslationY(direction * shift * (1F - p));
            historyRows.setAlpha(0.45F + 0.55F * p);
        });
        rowsAnim.start();
    }

    private void stopSlide() {
        if (rowsAnim != null) rowsAnim.cancel();
        if (historyRows != null) {
            historyRows.setTranslationY(0F);
            historyRows.setAlpha(1F);
        }
    }

    private View historyRow(ClientWallet.Entry entry) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView time = MuiUi.text(getContext(), time(entry.time()), 15F * s, MUTED, MuiUi.alumni());
        row.addView(time, new LinearLayout.LayoutParams(d(62), d(ROW_H)));

        ImageView coin = gluonIcon(d(16), d(18));
        if (coin != null) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(d(20), d(ROW_H));
            lp.setMargins(0, 0, d(4), 0);
            row.addView(coin, lp);
        }

        TextView name = MuiUi.text(getContext(), entry.counterparty(), 17F * s, DIM, MuiUi.alumni());
        name.setSingleLine(true);
        name.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        row.addView(name, new LinearLayout.LayoutParams(d(190), d(ROW_H)));

        TextView reason = MuiUi.text(getContext(), reasonText(entry), 15F * s, MUTED, MuiUi.alumni());
        reason.setSingleLine(true);
        reason.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        row.addView(reason, new LinearLayout.LayoutParams(d(200), d(ROW_H)));

        View flex = new View(getContext());
        row.addView(flex, new LinearLayout.LayoutParams(0, 1, 1F));

        boolean incoming = "IN".equals(entry.direction());
        boolean outgoing = "OUT".equals(entry.direction());
        String amount = (incoming ? "+" : outgoing ? "−" : "") + WalletFormat.format(entry.amount());
        TextView value = MuiUi.text(getContext(), amount, 16F * s,
                incoming ? GREEN : outgoing ? RED : DIM, MuiUi.alumniBold());
        value.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        row.addView(value, new LinearLayout.LayoutParams(d(150), d(ROW_H)));

        // hairline at the bottom of the slot: rows stop blending together while scrolling
        AbsoluteLayout holder = new AbsoluteLayout(getContext());
        holder.addView(row, new AbsoluteLayout.LayoutParams(d(LIST_W), d(ROW_H), 0, 0));
        View separator = new View(getContext());
        separator.setBackground(MuiUi.solid(0x228FA4C8, 0F));
        int lineH = Math.max(1, d(1));
        holder.addView(separator, new AbsoluteLayout.LayoutParams(
                d(LIST_W), lineH, 0, d(ROW_H) - lineH));
        if (outgoing && "pay".equals(entry.reason()) && entry.counterparty() != null
                && !entry.counterparty().isBlank()) {
            holder.setOnClickListener(v -> repeatPayment(entry));
        }
        return holder;
    }

    /** Fills the transfer card from an outgoing payment row. */
    private void repeatPayment(ClientWallet.Entry entry) {
        if (targetInput == null || amountInput == null) return;
        UiSounds.click();
        targetInput.setText(entry.counterparty());
        targetInput.setSelection(entry.counterparty().length());
        String amount = WalletFormat.format(entry.amount());
        amountInput.setText(amount);
        amountInput.setSelection(amount.length());
        if (statusText != null) {
            localText = L10n.tr("coint_ui.wallet.repeat_hint", entry.counterparty());
            localOk = true;
            localAt = System.currentTimeMillis();
        }
    }

    private void applyStatus() {
        if (statusText == null) return;
        if (ClientWallet.loaded() && !ClientWallet.available()) {
            statusText.setText(L10n.tr("coint_ui.wallet.unavailable"));
            statusText.setTextColor(RED);
            return;
        }
        if (ClientWallet.messageAlive()) {
            int code = ClientWallet.lastCode();
            statusText.setText(statusFor(code));
            statusText.setTextColor(code == 0 ? GREEN : RED);
            return;
        }
        if (localText != null && System.currentTimeMillis() - localAt < 6000L) {
            statusText.setText(localText);
            statusText.setTextColor(localOk ? GREEN : RED);
            return;
        }
        statusText.setText("");
    }

    private String statusFor(int code) {
        return switch (code) {
            case 0 -> L10n.tr("coint_ui.wallet.ok");
            case 1 -> L10n.tr("coint_ui.wallet.self");
            case 2 -> L10n.tr("coint_ui.wallet.offline");
            case 3 -> L10n.tr("coint_ui.wallet.no_funds");
            case 4 -> L10n.tr("coint_ui.wallet.bad_amount");
            default -> L10n.tr("coint_ui.wallet.unavailable");
        };
    }

    private void applyFilters() {
        for (TextView chip : filterChips) {
            Object tag = chip.getTag();
            int index = tag instanceof Integer integer ? integer : FILTER_ALL;
            boolean active = index == filter;
            GradientDrawable bg = MuiUi.solid(active ? 0xFF175CFF : 0xFF0A1A33, d(8));
            bg.setStroke(Math.max(1, d(1)), active ? 0xFF8FC5FF : CARD_EDGE);
            chip.setBackground(bg);
            chip.setTextColor(active ? WHITE : MUTED);
        }
    }

    private String reasonText(ClientWallet.Entry entry) {
        String reason = entry.reason() == null ? "" : entry.reason();
        if (reason.startsWith("NPC-контракт")) {
            // Entries written before 1.7.4 carry the long audit reason; show the friendly label.
            return L10n.tr("coint_ui.wallet.reason.contract");
        }
        switch (reason) {
            case "pay": return L10n.tr("coint_ui.wallet.reason.pay");
            case "trade": return L10n.tr("coint_ui.wallet.reason.trade");
            case "admin grant": return L10n.tr("coint_ui.wallet.reason.grant");
            case "purchase": return L10n.tr("coint_ui.wallet.reason.purchase");
            case "console": return L10n.tr("IN".equals(entry.direction())
                    ? "coint_ui.wallet.reason.console_sale"
                    : "coint_ui.wallet.reason.console");
            case "console-refund": return L10n.tr("coint_ui.wallet.reason.console_refund");
            case "contract": return L10n.tr("coint_ui.wallet.reason.contract");
            case "token_purchase": return L10n.tr("coint_ui.wallet.reason.token_purchase");
            case "achievement": return L10n.tr("coint_ui.wallet.reason.achievement");
            default: break;
        }
        if ("MINT".equals(entry.type())) return L10n.tr("coint_ui.wallet.reason.mint");
        if ("BURN".equals(entry.type())) return L10n.tr("coint_ui.wallet.reason.burn");
        if ("ADMIN".equals(entry.type())) return L10n.tr("coint_ui.wallet.reason.admin");
        return reason;
    }

    private String time(long epochMillis) {
        if (epochMillis <= 0L) return "—";
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(HHMM);
    }

    /**
     * Formats a raw amount as {@code 315 000 G}: groups the whole part by three, keeps up to three
     * decimals and appends the currency suffix. Non-digit noise (the old suffix, commas) is dropped.
     */
    private static String prettyAmount(String raw) {
        StringBuilder whole = new StringBuilder();
        StringBuilder frac = new StringBuilder();
        boolean dot = false;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= '0' && c <= '9') {
                if (dot) {
                    if (frac.length() < 3) frac.append(c);
                } else if (whole.length() < 15) {
                    whole.append(c);
                }
            } else if ((c == '.' || c == ',') && !dot) {
                dot = true;
            }
        }
        String w = whole.toString().replaceFirst("^0+(?=\\d)", "");
        if (w.isEmpty() && frac.length() == 0 && !dot) return "";
        String grouped = group3(w.isEmpty() ? "0" : w);
        if (frac.length() > 0) return grouped + "." + frac + " G";
        return dot && w.isEmpty() ? "" : grouped + " G";
    }

    private static String group3(String value) {
        StringBuilder out = new StringBuilder(value.length() + value.length() / 3);
        for (int i = 0; i < value.length(); i++) {
            int left = value.length() - i;
            out.append(value.charAt(i));
            if (left > 1 && (left - 1) % 3 == 0) out.append(' ');
        }
        return out.toString();
    }

    /* ---------------------------------------------------------------- widgets */

    private AbsoluteLayout card(float w, float h, float x, float y) {
        AbsoluteLayout card = new AbsoluteLayout(getContext());
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0A1A33, 0xFF061020});
        bg.setCornerRadius(d(14));
        bg.setStroke(Math.max(1, d(1)), CARD_EDGE);
        card.setBackground(bg);
        addView(card, at(w, h, x, y));
        return card;
    }

    private AbsoluteLayout inputBox(float w, float h) {
        AbsoluteLayout box = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF0A1A33, d(10));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        box.setBackground(bg);
        return box;
    }

    private AbsoluteLayout button(String text, float w, float h, int fg, int fill) {
        AbsoluteLayout button = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(fill, d(8));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        button.setBackground(bg);
        TextView label = MuiUi.text(getContext(), text, 13F * s, fg, MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        button.addView(label, new AbsoluteLayout.LayoutParams(d(w), d(h), 0, 0));
        button.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            GradientDrawable hover = MuiUi.solid(in ? 0xFF12294A : fill, d(8));
            hover.setStroke(Math.max(1, d(1)), in ? 0xFF4C8DFF : 0xFF2F6BD8);
            button.setBackground(hover);
            return false;
        });
        return button;
    }

    private TextView chip(String text) {
        TextView chip = MuiUi.text(getContext(), text, 12F * s, MUTED, MuiUi.alumniBold());
        chip.setGravity(Gravity.CENTER);
        chip.setSingleLine(true);
        chip.setBackground(MuiUi.solid(0xFF0A1A33, d(8)));
        return chip;
    }

    private ImageView gluonIcon(int width, int height) {
        try {
            ImageDrawable drawable = IMAGE_CACHE.get("gluon");
            if (drawable == null) {
                String path = "/assets/coint_ui/textures/gui/design/gluon.png";
                try (InputStream in = WalletTabView.class.getResourceAsStream(path)) {
                    if (in == null) return null;
                    drawable = new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
                    IMAGE_CACHE.put("gluon", drawable);
                }
            }
            ImageView view = new ImageView(getContext());
            view.setImageDrawable(drawable);
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            return view;
        } catch (Throwable t) {
            CointUiMod.LOGGER.warn("[WALLET] cannot load gluon icon: {}", t.toString());
            return null;
        }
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
}
