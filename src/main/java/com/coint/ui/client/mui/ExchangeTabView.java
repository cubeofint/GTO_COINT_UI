package com.coint.ui.client.mui;

import com.coint.ui.client.ClientTrade;
import com.coint.ui.client.ClientReputation;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.network.BpNetwork;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.text.Editable;
import icyllis.modernui.text.TextWatcher;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Exchange tab: pick an online player, send a trade request, watch the 15 s countdown. */
public final class ExchangeTabView extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int RED = 0xFFFF6B6B;
    private static final int GOLD = 0xFFFFD166;
    private static final int CARD_EDGE = 0xFF13264E;

    private static final float INPUT_W = 420F;
    private static final float INPUT_H = 44F;
    private static final float INPUT_X = 19F;
    private static final float INPUT_Y = 92F;
    private static final float ROW_H = 34F;
    private static final int MAX_ROWS = 6;

    private final float s;
    private EditText input;
    private AbsoluteLayout dropdown;
    private AbsoluteLayout statusCard;
    private TextView statusTitle;
    private TextView countdown;
    private TextView countdownHint;
    private TextView statusText;
    private TextView onlineTitle;
    private AbsoluteLayout onlineLayer;
    private AbsoluteLayout recentLayer;
    private TextView recentTitle;
    private TextView repScore;
    private TextView repBreakdown;
    private final Runnable repRefresh = () -> post(this::applyReputation);
    private String onlineSig = "\u0000";
    private boolean dropdownOpen;
    private boolean suppressed;          // hidden right after picking a name
    private boolean picking;             // set while a pill/dropdown row writes the input
    private boolean userTyped;           // the dropdown must not pop up just from opening the tab
    private int scrollOffset;
    private List<String> lastMatches = new ArrayList<>();
    private final icyllis.modernui.mc.MuiModApi.OnScrollListener wheel = (dx, dy) -> {
        if (dy == 0 || lastMatches.size() <= MAX_ROWS) return;
        int next = scrollOffset + (dy < 0 ? 1 : -1);
        next = Math.max(0, Math.min(lastMatches.size() - MAX_ROWS, next));
        if (next == scrollOffset) return;
        scrollOffset = next;
        icyllis.modernui.mc.MuiModApi.postToUiThread(this::rebuildFromInput);
    };

    private final Runnable refresh = () -> post(this::apply);

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            applyStatus();
            if (isAttachedToWindow()) postDelayed(this, 1000L);
        }
    };

    public ExchangeTabView(Context ctx, float scale) {
        super(ctx);
        this.s = scale;
        build();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ClientTrade.addListener(refresh);
        ClientReputation.addListener(repRefresh);
        icyllis.modernui.mc.MuiModApi.addOnScrollListener(wheel);
        post(tick);
        apply();
    }

    @Override
    protected void onDetachedFromWindow() {
        ClientTrade.removeListener(refresh);
        ClientReputation.removeListener(repRefresh);
        icyllis.modernui.mc.MuiModApi.removeOnScrollListener(wheel);
        removeCallbacks(tick);
        super.onDetachedFromWindow();
    }

    /* ---------------------------------------------------------------- build */

    private void build() {
        addText(this, L10n.tr("coint_ui.exchange.title"), 33F, MuiUi.alumniBold(), WHITE,
                d(0), d(-8), d(600), d(42), Gravity.START);
        addText(this, L10n.tr("coint_ui.exchange.subtitle"), 17F, MuiUi.alumni(), MUTED,
                d(0), d(38), d(600), d(22), Gravity.START);

        addText(this, L10n.tr("coint_ui.exchange.pick"), 14F, MuiUi.alumniBold(), GOLD,
                d(INPUT_X), d(66), d(420), d(20), Gravity.START);

        // input
        AbsoluteLayout box = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF0A1A33, d(12));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        box.setBackground(bg);

        input = new EditText(getContext());
        input.setHint(L10n.tr("coint_ui.exchange.hint"));
        input.setHintTextColor(MUTED);
        input.setTextColor(WHITE);
        MuiUi.textSizePx(input, 18F * s);
        input.setTypeface(MuiUi.alumni());
        input.setSingleLine(true);
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (picking) return;
                userTyped = true;
                suppressed = false;
                scrollOffset = 0;
                rebuildDropdown(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });
        box.addView(input, new AbsoluteLayout.LayoutParams(d(INPUT_W - 24F), d(INPUT_H), d(12), 0));
        addView(box, at(INPUT_W, INPUT_H, INPUT_X, INPUT_Y));

        // send button
        AbsoluteLayout button = new AbsoluteLayout(getContext());
        GradientDrawable bbg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF175CFF, 0xFF0847A1});
        bbg.setCornerRadius(d(12));
        button.setBackground(bbg);
        addText(button, L10n.tr("coint_ui.exchange.send"), 18F, MuiUi.alumniBold(), WHITE,
                d(0), d(0), d(190), d(44), Gravity.CENTER);
        button.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            v.setBackground(in ? MuiUi.solid(0xFF1F6BFF, d(12)) : bbg);
            return false;
        });
        button.setOnClickListener(v -> send());
        addView(button, at(190F, 44F, INPUT_X + INPUT_W + 14F, INPUT_Y));

        // "Онлайн: N" sits on the right side of the picker row, not as a lone line in the middle.
        // Section directly under the picker: recent partners (offline) and online players.
        recentTitle = MuiUi.text(getContext(), L10n.tr("coint_ui.exchange.recent"),
                12F * s, MUTED, MuiUi.alumniBold());
        recentTitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        addView(recentTitle, new AbsoluteLayout.LayoutParams(d(300), d(16), d(INPUT_X), d(156F)));
        recentLayer = new AbsoluteLayout(getContext());
        addView(recentLayer, at(620F, 96F, INPUT_X, 174F));

        onlineTitle = MuiUi.text(getContext(), "", 12F * s, MUTED, MuiUi.alumniBold());
        onlineTitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        addView(onlineTitle, new AbsoluteLayout.LayoutParams(d(400), d(16), d(INPUT_X), d(384F)));

        onlineLayer = new AbsoluteLayout(getContext());
        addView(onlineLayer, at(620F, 76F, INPUT_X, 402F));

        // status: compact card next to the picker, not a half-empty panel
        statusCard = new AbsoluteLayout(getContext());
        statusCard.setBackground(cardBg());
        addView(statusCard, at(410F, 176F, 657F, 92F));

        statusTitle = MuiUi.text(getContext(), L10n.tr("coint_ui.exchange.status.title"),
                13F * s, GOLD, MuiUi.alumni());
        statusTitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        statusCard.addView(statusTitle, at(374F, 20F, 18F, 10F));

        countdown = MuiUi.text(getContext(), "", 46F * s, CYAN, MuiUi.alumniBold());
        countdown.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        statusCard.addView(countdown, at(150F, 46F, 18F, 30F));

        countdownHint = MuiUi.text(getContext(), L10n.tr("coint_ui.exchange.status.hint"),
                13F * s, MUTED, MuiUi.alumni());
        countdownHint.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        statusCard.addView(countdownHint, at(228F, 34F, 166F, 30F));

        statusText = MuiUi.text(getContext(), "", 16F * s, WHITE, MuiUi.alumni());
        statusText.setGravity(Gravity.START | Gravity.TOP);
        statusCard.addView(statusText, at(374F, 62F, 18F, 100F));

        buildReputation();

        // dropdown last: it must paint over the online pills when it opens
        dropdown = new AbsoluteLayout(getContext());
        GradientDrawable dbg = MuiUi.solid(0xFF081428, d(12));
        dbg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        dropdown.setBackground(dbg);
        dropdown.setVisibility(View.INVISIBLE);
        addView(dropdown, at(INPUT_W, ROW_H * MAX_ROWS, INPUT_X, INPUT_Y + INPUT_H + 6F));

        apply();
    }

    /* --------------------------------------------------------------- logic */

    private void send() {
        String name = input.getText() == null ? "" : input.getText().toString().trim();
        if (name.isEmpty()) {
            ClientTrade.result(L10n.tr("coint_ui.exchange.empty"), false);
            return;
        }
        UiSounds.click();
        setDropdown(false);
        BpNetwork.CHANNEL.sendToServer(new BpNetwork.TradeRequestPacket(name));
    }

    private void rebuildFromInput() {
        rebuildDropdown(input.getText() == null ? "" : input.getText().toString());
    }

    private void rebuildDropdown(String query) {
        dropdown.removeAllViews();
        String q = query.trim().toLowerCase(Locale.ROOT);
        String self = net.minecraft.client.Minecraft.getInstance().player != null
                ? net.minecraft.client.Minecraft.getInstance().player.getScoreboardName() : "";

        List<String> matches = new ArrayList<>();
        for (String name : ClientTrade.online()) {
            if (name.equalsIgnoreCase(self)) continue;
            if (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q)) matches.add(name);
        }
        lastMatches = matches;
        scrollOffset = Math.max(0, Math.min(Math.max(0, matches.size() - MAX_ROWS), scrollOffset));

        int from = scrollOffset;
        int to = Math.min(matches.size(), from + MAX_ROWS);
        int rows = Math.max(0, to - from);
        AbsoluteLayout.LayoutParams dlp = (AbsoluteLayout.LayoutParams) dropdown.getLayoutParams();
        dlp.height = d(Math.max(1, rows) * ROW_H);
        dropdown.setLayoutParams(dlp);
        for (int i = from; i < to; i++) {
            String name = matches.get(i);
            TextView row = MuiUi.text(getContext(), name, 17F * s, DIM, MuiUi.alumni());
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                v.setBackground(in ? MuiUi.solid(0xFF12294A, d(6)) : null);
                return false;
            });
            row.setOnClickListener(v -> {
                suppressed = true;
                picking = true;
                input.setText(name);
                input.setSelection(name.length());
                picking = false;
                setDropdown(false);
            });
            dropdown.addView(row, at(INPUT_W - 8F, ROW_H, 4F, (i - from) * ROW_H));
        }
        setDropdown(!suppressed && !matches.isEmpty());
    }

    private void setDropdown(boolean open) {
        dropdownOpen = open;
        dropdown.setVisibility(open ? View.VISIBLE : View.INVISIBLE);
        if (recentLayer != null) {
            recentLayer.setVisibility(open ? View.GONE : View.VISIBLE);
            if (recentTitle != null) recentTitle.setVisibility(open ? View.GONE : View.VISIBLE);
        }
    }

    private void apply() {
        if (!isAttachedToWindow()) return;
        applyStatus();
        applyReputation();
        rebuildOnline();
        rebuildRecent();
        if (!suppressed && userTyped) rebuildFromInput();
    }

    /** Latest trade partners as pills: click sends the request right away. */
    private void rebuildRecent() {
        if (recentLayer == null) return;
        recentLayer.removeAllViews();
        java.util.List<String> recent = new java.util.ArrayList<>(
                com.coint.ui.client.ClientPrefs.tradeRecent());
        String self = net.minecraft.client.Minecraft.getInstance().player != null
                ? net.minecraft.client.Minecraft.getInstance().player.getScoreboardName() : "";
        // Online or offline, a partner stays in the recent list: it is a shortcut, not a status.
        recent.removeIf(name -> name.equalsIgnoreCase(self));
        boolean hide = dropdownOpen;
        recentLayer.setVisibility(hide ? View.GONE : View.VISIBLE);
        if (recentTitle != null) {
            recentTitle.setVisibility(hide ? View.GONE : View.VISIBLE);
        }
        if (recent.isEmpty()) {
            addText(recentLayer, L10n.tr("coint_ui.exchange.recent.empty"), 13F,
                    MuiUi.alumni(), 0xFF6F83A8, 0, 0, 620, 24, Gravity.START);
            return;
        }
        float x = 0F;
        for (String name : recent) {
            AbsoluteLayout chip = new AbsoluteLayout(getContext());
            GradientDrawable bg = MuiUi.solid(0xFF0A1A33, d(12));
            bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
            chip.setBackground(bg);
            addText(chip, trimName(name), 13F, MuiUi.alumniBold(), DIM,
                    0, 0, 112, 24, Gravity.CENTER);
            chip.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                v.setBackground(in ? MuiUi.solid(0xFF12294A, d(12)) : bg);
                return false;
            });
            chip.setOnClickListener(v -> {
                picking = true;
                input.setText(name);
                input.setSelection(name.length());
                picking = false;
                setDropdown(false);
                send();
            });
            recentLayer.addView(chip, at(112F, 24F, x, 0F));
            x += 118F;
        }
    }

    private static String trimName(String name) {
        if (name == null) return "";
        return name.length() <= 14 ? name : name.substring(0, 13) + "…";
    }

    /**
     * Online players as clickable pills under the picker. Fills the space that used to be empty
     * and saves typing: one click inserts the nickname into the input.
     */
    private void rebuildOnline() {
        if (onlineLayer == null || onlineTitle == null) return;
        List<String> names = new ArrayList<>(ClientTrade.online());
        String self = net.minecraft.client.Minecraft.getInstance().player != null
                ? net.minecraft.client.Minecraft.getInstance().player.getScoreboardName() : "";
        names.removeIf(name -> name.equalsIgnoreCase(self));
        int onlineCount = names.size();
        String sig = String.join("\u0001", names);
        if (sig.equals(onlineSig)) return;
        onlineSig = sig;

        onlineLayer.removeAllViews();
        onlineTitle.setText(L10n.tr("coint_ui.exchange.online", onlineCount));
        if (names.isEmpty()) {
            if (onlineCount == 0) {
                TextView empty = MuiUi.text(getContext(), L10n.tr("coint_ui.exchange.online_empty"),
                        15F * s, MUTED, MuiUi.alumni());
                empty.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                onlineLayer.addView(empty, at(600F, 30F, 0F, 0F));
            }
            return;
        }

        float x = 0F;
        float y = 0F;
        final float pillH = 30F;
        final float gap = 8F;
        final float maxW = 620F;
        for (String name : names) {
            TextView probe = MuiUi.text(getContext(), name, 15F * s, WHITE, MuiUi.alumni());
            float textW = MuiUi.textWidth(probe) / Math.max(0.0001F, s);
            float pillW = Math.min(maxW, textW / Math.max(0.0001F, s) + 30F);
            if (x > 0F && x + pillW > maxW) {
                x = 0F;
                y += pillH + gap;
            }
            if (y > 1F * (pillH + gap)) break;   // two rows fit the bottom-left corner

            final String target = name;
            AbsoluteLayout pill = new AbsoluteLayout(getContext());
            GradientDrawable bg = MuiUi.solid(0xFF0A1A33, d(pillH / 2F));
            bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
            pill.setBackground(bg);
            TextView label = MuiUi.text(getContext(), name, 15F * s, WHITE, MuiUi.alumni());
            label.setGravity(Gravity.CENTER);
            MuiUi.fitToWidth(label, d(pillW - 20F));
            pill.addView(label, at(pillW - 20F, pillH, 10F, 0F));
            pill.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                v.setBackground(in ? MuiUi.solid(0xFF12294A, d(pillH / 2F)) : bg);
                return false;
            });
            pill.setOnClickListener(v -> {
                UiSounds.click();
                suppressed = true;
                picking = true;
                input.setText(target);
                input.setSelection(target.length());
                picking = false;
                setDropdown(false);
            });
            onlineLayer.addView(pill, at(pillW, pillH, x, y));
            x += pillW + gap;
        }
    }

    /** Player trade reputation card under the status block. */
    private void buildReputation() {
        AbsoluteLayout card = new AbsoluteLayout(getContext());
        card.setBackground(cardBg());
        addView(card, at(410F, 160F, 657F, 284F));

        card.addView(new VectorIcon(getContext(), VectorIcon.STAR, GOLD, d(20F)),
                at(20F, 20F, 18F, 14F));
        addText(card, L10n.tr("coint_ui.exchange.reputation"), 12F, MuiUi.alumniBold(), GOLD,
                d(46), d(10), d(330), d(28), Gravity.START);

        repScore = MuiUi.text(getContext(), "—", 36F * s, WHITE, MuiUi.alumniBold());
        repScore.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        card.addView(repScore, at(180F, 44F, 18F, 40F));

        repBreakdown = MuiUi.text(getContext(), "", 13F * s, MUTED, MuiUi.alumni());
        repBreakdown.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        card.addView(repBreakdown, at(374F, 20F, 18F, 90F));

        addText(card, L10n.tr("coint_ui.exchange.reputation.hint"), 11F, MuiUi.alumni(),
                0xFF6F83A8, d(18), d(116), d(374), d(28), Gravity.START);
        applyReputation();
    }

    private void applyReputation() {
        if (repScore == null) return;
        if (!ClientReputation.loaded()) {
            repScore.setText("—");
            repScore.setTextColor(MUTED);
            if (repBreakdown != null) repBreakdown.setText("");
            return;
        }
        int up = ClientReputation.up();
        int down = ClientReputation.down();
        int score = up - down;
        repScore.setText((score > 0 ? "+" : "") + score);
        repScore.setTextColor(score >= 0 ? GREEN : RED);
        if (repBreakdown != null) {
            repBreakdown.setText(L10n.tr("coint_ui.exchange.reputation.breakdown", up, down));
        }
    }

    private void applyStatus() {
        if (statusText == null) return;
        int left = ClientTrade.secondsLeft();
        if (left > 0) {
            countdown.setText(left + " " + L10n.tr("coint_ui.exchange.sec"));
            countdown.setVisibility(View.VISIBLE);
            countdownHint.setVisibility(View.VISIBLE);
            statusText.setText(L10n.tr("coint_ui.exchange.waiting", ClientTrade.pendingTarget()));
            statusText.setTextColor(WHITE);
            return;
        }
        countdown.setVisibility(View.INVISIBLE);
        countdownHint.setVisibility(View.INVISIBLE);
        String msg = ClientTrade.messageAlive() ? ClientTrade.message() : null;
        statusText.setText(msg == null ? L10n.tr("coint_ui.exchange.idle") : msg);
        statusText.setTextColor(msg == null ? MUTED
                : ClientTrade.messageOk() ? GREEN : RED);
    }

    /* -------------------------------------------------------------- helpers */

    private GradientDrawable cardBg() {
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0A1A33, 0xFF061020});
        bg.setCornerRadius(d(14));
        bg.setStroke(Math.max(1, d(1)), CARD_EDGE);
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
}
