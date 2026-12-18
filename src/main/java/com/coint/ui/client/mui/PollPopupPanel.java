package com.coint.ui.client.mui;

import com.coint.ui.client.ClientBpCache;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.network.PollNetwork;
import com.coint.ui.polls.PollView;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.TextView;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * One-time poll popup over the menu.
 *
 * <p>Polls are not a tab: an unanswered poll is shown once, the player votes or closes it, and the
 * id is remembered in {@code ClientPollSeen}. The visuals follow the dashboards: gradient card,
 * cyan accent, radio indicators and animated progress bars.</p>
 */
public final class PollPopupPanel extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int GREEN = 0xFF2FE18A;
    private static final int CYAN = 0xFF62D7FF;
    private static final int LINE = 0xFF1C3768;
    private static final int CARD_TOP = 0xFF0E1F3C;
    private static final int CARD_BOTTOM = 0xFF060B16;

    private static final float CARD_W = 820F;
    private static final float OPT_H = 46F;
    private static final float OPTIONS_Y = 208F;

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault());

    private final float s;
    private final PollView poll;
    private final int more;
    private final Runnable onClose;
    private final Runnable onVoted;
    private final Set<Integer> picked = new HashSet<>();
    private boolean first = true;
    private View dim;
    private AbsoluteLayout card;
    private float cardHDesign;

    public PollPopupPanel(Context ctx, float scale, PollView poll, int more,
                          Runnable onClose, Runnable onVoted) {
        super(ctx);
        this.s = scale;
        this.poll = poll;
        this.more = more;
        this.onClose = onClose;
        this.onVoted = onVoted;
        if (poll != null) {
            for (int i = 0; i < poll.options.size(); i++) {
                if ((poll.voted & (1 << i)) != 0) picked.add(i);
            }
        }
        build();
    }

    private void fitOverlay(int vw, int vh) {
        if (vw <= 0 || vh <= 0) return;
        if (dim != null) {
            dim.setLayoutParams(new AbsoluteLayout.LayoutParams(vw, vh, 0, 0));
        }
        if (card != null) {
            int cw = d(CARD_W);
            int ch = d(cardHDesign);
            card.setLayoutParams(new AbsoluteLayout.LayoutParams(cw, ch,
                    Math.round((vw - cw) / 2F), Math.round((vh - ch) / 2F)));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fitOverlay(w, h);
    }

    private void build() {
        removeAllViews();
        if (poll == null) return;

        int optionCount = Math.min(poll.options.size(), 8);
        float statusY = OPTIONS_Y + optionCount * OPT_H + 12F;
        float buttonsY = statusY + 54F;
        float cardH = Math.max(430F, buttonsY + 66F);
        cardHDesign = cardH;

        var dm = getContext().getResources().getDisplayMetrics();
        dim = new View(getContext());
        dim.setBackground(MuiUi.solid(0xC803070C, 0F));
        dim.setClickable(true);
        dim.setOnClickListener(v -> close());
        addView(dim, new AbsoluteLayout.LayoutParams(dm.widthPixels, dm.heightPixels, 0, 0));

        card = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.gradient(CARD_TOP, CARD_BOTTOM, d(20));
        bg.setStroke(Math.max(1, d(2)), 0xFF2F6BD8);
        card.setBackground(bg);
        card.setClickable(true);
        card.setOnClickListener(v -> { });
        addView(card, at(CARD_W, cardH, (1920F - CARD_W) / 2F, (1080F - cardH) / 2F));
        fitOverlay(getWidth() > 0 ? getWidth() : dm.widthPixels,
                getHeight() > 0 ? getHeight() : dm.heightPixels);

        // header: icon tile + eyebrow + title
        AbsoluteLayout tile = new AbsoluteLayout(getContext());
        GradientDrawable tileBg = MuiUi.gradient(0xFF102A4A, 0xFF081527, d(11));
        tileBg.setStroke(Math.max(1, d(1)), 0x5531A8E8);
        tile.setBackground(tileBg);
        tile.addView(new VectorIcon(getContext(), VectorIcon.CHART, CYAN, d(24F)),
                at(24F, 24F, 9F, 9F));
        card.addView(tile, at(42F, 42F, 26F, 22F));

        addText(card, L10n.tr("coint_ui.polls.popup.eyebrow"), 10F, MuiUi.alumniBold(), 0xFF5F7FA8,
                80F, 20F, 300F, 14F);
        addText(card, L10n.tr("coint_ui.polls.popup.title"), 17F, MuiUi.alumniBold(), CYAN,
                80F, 34F, 300F, 22F);

        AbsoluteLayout close = button("X", 34F, 30F, false);
        close.setOnClickListener(v -> close());
        card.addView(close, at(34F, 30F, CARD_W - 60F, 24F));

        View divider = new View(getContext());
        divider.setBackground(MuiUi.solid(0x331C3768, 0F));
        card.addView(divider, at(CARD_W - 52F, 1F, 26F, 72F));

        TextView question = MuiUi.text(getContext(), McText.format(poll.title), 21F * s, WHITE,
                MuiUi.alumniBold());
        question.setSingleLine(false);
        question.setMaxLines(2);
        question.setGravity(Gravity.START | Gravity.TOP);
        card.addView(question, at(CARD_W - 52F, 54F, 26F, 86F));

        if (poll.description != null && !poll.description.isBlank()) {
            addText(card, McText.format(poll.description), 13F, MuiUi.alumni(), DIM,
                    26F, 144F, CARD_W - 52F, 20F);
        }

        boolean results = !poll.open || poll.live;
        chip(card, 26F, 170F, 270F, deadline(), MUTED, VectorIcon.CLOCK);
        chip(card, 306F, 170F, 190F,
                results ? L10n.tr("coint_ui.polls.votes", poll.total)
                        : L10n.tr("coint_ui.polls.votes_hidden"),
                results ? DIM : MUTED, VectorIcon.LIST);

        boolean premium = ClientBpCache.isPremium();
        boolean allowed = !"premium".equalsIgnoreCase(poll.audience) || premium;
        boolean canVote = poll.open && allowed && (poll.voted == 0 || poll.changeable);
        int total = Math.max(1, poll.total);

        float y = OPTIONS_Y;
        for (int i = 0; i < poll.options.size() && i < 8; i++) {
            final int index = i;
            boolean selected = picked.contains(i);
            AbsoluteLayout row = new AbsoluteLayout(getContext());
            GradientDrawable rowBg = MuiUi.gradient(selected ? 0xFF0C2A28 : 0xFF0A172B,
                    selected ? 0xFF071B1A : 0xFF071120, d(11));
            rowBg.setStroke(Math.max(1, d(selected ? 2 : 1)),
                    selected ? GREEN : LINE);
            row.setBackground(rowBg);
            if (canVote) {
                row.setClickable(true);
                row.setOnClickListener(v -> toggle(index));
                row.setOnHoverListener((v, event) -> {
                    boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                    if (in && !picked.contains(index)) {
                        GradientDrawable hover = MuiUi.gradient(0xFF10233F, 0xFF0A172B, d(11));
                        hover.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
                        v.setBackground(hover);
                    } else if (!in && !picked.contains(index)) {
                        GradientDrawable idle = MuiUi.gradient(0xFF0A172B, 0xFF071120, d(11));
                        idle.setStroke(Math.max(1, d(1)), LINE);
                        v.setBackground(idle);
                    }
                    return false;
                });
            }

            if (results && poll.counts != null && i < poll.counts.length) {
                double pct = 100D * poll.counts[i] / total;
                float fillW = (CARD_W - 52F) * (float) Math.min(1D, pct / 100D);
                View fill = new View(getContext());
                fill.setBackground(MuiUi.solid(selected ? 0x442FE18A : 0x332F6BD8, d(10)));
                row.addView(fill, at(Math.max(8F, fillW), 38F, 2F, 2F));
            }

            row.addView(new VectorIcon(getContext(),
                            selected ? VectorIcon.CHECK : VectorIcon.RADIO,
                            selected ? GREEN : 0xFF4A6490, d(18F)),
                    at(18F, 18F, 14F, 12F));

            addText(row, McText.format(poll.options.get(i)), 14F,
                    selected ? MuiUi.alumniBold() : MuiUi.alumni(),
                    selected ? GREEN : WHITE,
                    42F, 0F, CARD_W - 250F, 42F, Gravity.START);

            if (results && poll.counts != null && i < poll.counts.length) {
                double pct = 100D * poll.counts[i] / total;
                addText(row, String.format(Locale.ROOT, "%.0f%% · %d", pct, poll.counts[i]),
                        13F, MuiUi.alumniBold(), DIM,
                        CARD_W - 200F, 0F, 132F, 42F, Gravity.END);
            }

            card.addView(row, at(CARD_W - 52F, 42F, 26F, y));
            if (first) MuiAnim.staggerIn(row, i + 1, d(6F));
            y += OPT_H;
        }

        String status;
        int statusColor = MUTED;
        if (!poll.open) {
            status = L10n.tr("coint_ui.polls.finished");
        } else if (!allowed) {
            status = L10n.tr("coint_ui.polls.premium_only");
        } else if (poll.voted != 0) {
            status = L10n.tr("coint_ui.polls.popup.thanks");
            statusColor = GREEN;
        } else if (!picked.isEmpty()) {
            status = L10n.tr("coint_ui.polls.popup.picked");
            statusColor = CYAN;
        } else {
            status = L10n.tr("coint_ui.polls.not_voted");
        }
        addText(card, status, 14F, MuiUi.alumni(), statusColor,
                26F, statusY, CARD_W - 330F, 24F);

        if (results && poll.counts != null && poll.counts.length > 0) {
            addText(card, L10n.tr("coint_ui.polls.popup.results_hint"), 12F, MuiUi.alumni(), MUTED,
                    26F, statusY + 24F, CARD_W - 330F, 18F);
        } else if (poll.open) {
            addText(card, L10n.tr("coint_ui.polls.popup.hidden"), 12F, MuiUi.alumni(), MUTED,
                    26F, statusY + 24F, CARD_W - 330F, 18F);
        }

        if (more > 0) {
            AbsoluteLayout moreChip = new AbsoluteLayout(getContext());
            moreChip.setBackground(MuiUi.solid(0x332168FF, d(8)));
            addText(moreChip, L10n.tr("coint_ui.polls.popup.more", more), 11F,
                    MuiUi.alumniBold(), 0xFF9FC3FF, 0F, 0F, 196F, 26F, Gravity.CENTER);
            card.addView(moreChip, at(196F, 26F, CARD_W - 26F - 196F, statusY));
        }

        if (canVote) {
            int mask = mask();
            boolean changed = mask != poll.voted && mask != 0;
            String label = poll.voted == 0
                    ? L10n.tr("coint_ui.polls.vote")
                    : L10n.tr("coint_ui.polls.change");
            AbsoluteLayout vote = button(label, 210F, 42F, changed);
            vote.setOnClickListener(v -> {
                if (mask == 0 || !changed) return;
                UiSounds.click();
                PollNetwork.vote(poll.id, mask);
                if (onVoted != null) onVoted.run();
            });
            card.addView(vote, at(210F, 42F, 26F, buttonsY));
        }

        AbsoluteLayout closeBtn = button(L10n.tr("coint_ui.polls.popup.close"), 140F, 42F, false);
        closeBtn.setOnClickListener(v -> close());
        card.addView(closeBtn, at(140F, 42F, canVote ? 252F : 26F, buttonsY));

        if (first) {
            MuiAnim.staggerIn(card, 0, d(10F));
            first = false;
        }
    }

    private void toggle(int index) {
        if (poll == null) return;
        if (!poll.multi) {
            if (picked.size() == 1 && picked.contains(index)) picked.clear();
            else {
                picked.clear();
                picked.add(index);
            }
        } else if (!picked.remove(index)) {
            picked.add(index);
        }
        UiSounds.click();
        build();
    }

    private int mask() {
        int mask = 0;
        for (int index : picked) {
            if (index >= 0 && index < 31) mask |= 1 << index;
        }
        return mask;
    }

    private String deadline() {
        if (!poll.open) return L10n.tr("coint_ui.polls.closed");
        if (poll.closesAt <= 0L) return L10n.tr("coint_ui.polls.no_deadline");
        try {
            return L10n.tr("coint_ui.polls.until",
                    DATE.format(Instant.ofEpochMilli(poll.closesAt)));
        } catch (Throwable ignored) {
            return "";
        }
    }

    private void close() {
        UiSounds.click();
        if (onClose != null) onClose.run();
    }

    private void chip(AbsoluteLayout card, float x, float y, float w, String text,
                      int color, int iconKind) {
        AbsoluteLayout chip = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(0xFF0A172B, d(9));
        bg.setStroke(Math.max(1, d(1)), LINE);
        chip.setBackground(bg);
        chip.addView(new VectorIcon(getContext(), iconKind, 0xFF5F7FA8, d(14F)),
                at(14F, 14F, 10F, 6F));
        addText(chip, text, 12F, MuiUi.alumni(), color, 30F, 0F, w - 38F, 26F, Gravity.START);
        card.addView(chip, at(w, 26F, x, y));
    }

    private AbsoluteLayout button(String label, float w, float h, boolean enabled) {
        AbsoluteLayout button = new AbsoluteLayout(getContext());
        GradientDrawable bg = enabled
                ? MuiUi.gradient(0xFF175CFF, 0xFF0847A1, d(10))
                : MuiUi.solid(0x3304101F, d(10));
        if (!enabled) bg.setStroke(Math.max(1, d(1)), 0xFF2F4A78);
        button.setBackground(bg);
        TextView text = MuiUi.text(getContext(), label, 12F * s, enabled ? WHITE : MUTED,
                MuiUi.alumniBold());
        text.setGravity(Gravity.CENTER);
        MuiUi.fitToWidth(text, d(w - 16F));
        button.addView(text, at(w, h, 0F, 0F));
        if (enabled) {
            button.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                v.setBackground(in ? MuiUi.gradient(0xFF1F6BFF, 0xFF0B52BC, d(10))
                        : MuiUi.gradient(0xFF175CFF, 0xFF0847A1, d(10)));
                return false;
            });
        }
        return button;
    }

    private void addText(AbsoluteLayout parent, CharSequence value, float fontPx, Typeface face,
                         int color, float x, float y, float w, float h) {
        addText(parent, value, fontPx, face, color, x, y, w, h, Gravity.START);
    }

    private void addText(AbsoluteLayout parent, CharSequence value, float fontPx, Typeface face,
                         int color, float x, float y, float w, float h, int gravity) {
        TextView tv = MuiUi.text(getContext(), value, fontPx * s, color, face);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(tv, d(w));
        parent.addView(tv, at(w, h, x, y));
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }
}
