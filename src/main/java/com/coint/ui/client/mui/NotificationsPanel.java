package com.coint.ui.client.mui;

import com.coint.ui.client.ClientNotifications;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Bell inbox: a modal over the artboard with the local notification history.
 *
 * <p>Rows are grouped by kind (notice, achievement, trade, premium, poll, reward) via a coloured
 * dot. Unread rows are highlighted; the header can mark everything read.</p>
 */
public final class NotificationsPanel extends AbsoluteLayout {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int RED = 0xFFFF6B6B;

    private static final float CARD_W = 820F;
    private static final float CARD_H = 580F;
    private static final float ROW_H = 64F;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM HH:mm");

    private final float s;
    private final Runnable onClose;
    private final Runnable onChanged;
    private View dim;
    private AbsoluteLayout card;

    public NotificationsPanel(Context ctx, float scale, Runnable onClose, Runnable onChanged) {
        super(ctx);
        this.s = scale;
        this.onClose = onClose;
        this.onChanged = onChanged;
        build();
    }

    /** The panel fills the whole window; the dim and the centred card follow the real size. */
    private void fitOverlay(int vw, int vh) {
        if (vw <= 0 || vh <= 0) return;
        if (dim != null) {
            dim.setLayoutParams(new AbsoluteLayout.LayoutParams(vw, vh, 0, 0));
        }
        if (card != null) {
            int cw = d(CARD_W);
            int ch = d(CARD_H);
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
        var dm = getContext().getResources().getDisplayMetrics();
        dim = new View(getContext());
        dim.setBackground(MuiUi.solid(0xB803070C, 0F));
        dim.setClickable(true);
        dim.setOnClickListener(v -> {
            UiSounds.click();
            if (onClose != null) onClose.run();
        });
        addView(dim, new AbsoluteLayout.LayoutParams(dm.widthPixels, dm.heightPixels, 0, 0));

        card = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.gradient(0xFF0C1830, 0xFF060C17, d(18));
        bg.setStroke(Math.max(1, d(2)), 0xFF21428F);
        card.setBackground(bg);
        card.setClickable(true);
        card.setOnClickListener(v -> { });
        addView(card, at(CARD_W, CARD_H, (1920F - CARD_W) / 2F, (1080F - CARD_H) / 2F));
        fitOverlay(dm.widthPixels, dm.heightPixels);

        card.addView(new VectorIcon(getContext(), VectorIcon.BELL, GOLD, d(26F)),
                at(26F, 26F, 24F, 18F));
        addText(card, L10n.tr("coint_ui.notify.inbox_title"), 24F, MuiUi.alumniBold(), WHITE,
                60F, 14F, 360F, 34F);

        List<ClientNotifications.Entry> entries = ClientNotifications.entries();
        int unread = 0;
        for (ClientNotifications.Entry entry : entries) if (!entry.read) unread++;
        addText(card, unread > 0
                        ? L10n.tr("coint_ui.notify.unread", unread)
                        : L10n.tr("coint_ui.notify.empty_unread"),
                13F, MuiUi.alumni(), unread > 0 ? GOLD : MUTED,
                60F, 42F, 360F, 18F);

        if (unread > 0) {
            AbsoluteLayout readAll = button(L10n.tr("coint_ui.notify.read_all"), 118F, 30F, false);
            readAll.setOnClickListener(v -> {
                UiSounds.click();
                ClientNotifications.markAllRead();
                if (onChanged != null) onChanged.run();
            });
            card.addView(readAll, at(118F, 30F, CARD_W - 118F - 58F, 18F));
        }

        AbsoluteLayout close = button("X", 34F, 30F, true);
        close.setOnClickListener(v -> {
            UiSounds.click();
            if (onClose != null) onClose.run();
        });
        card.addView(close, at(34F, 30F, CARD_W - 46F, 18F));

        View divider = new View(getContext());
        divider.setBackground(MuiUi.solid(0xFF1A315A, 0F));
        card.addView(divider, at(CARD_W - 48F, 1F, 24F, 68F));

        if (entries.isEmpty()) {
            AbsoluteLayout empty = new AbsoluteLayout(getContext());
            empty.setBackground(MuiUi.solid(0x2204101F, d(12)));
            card.addView(empty, at(CARD_W - 48F, CARD_H - 148F, 24F, 84F));
            addText(empty, L10n.tr("coint_ui.notify.empty"), 16F, MuiUi.alumni(), MUTED,
                    18F, (CARD_H - 148F) / 2F - 12F, CARD_W - 84F, 24F);
            return;
        }

        ScrollView scroll = new ScrollView(getContext());
        scroll.setVerticalScrollBarEnabled(false);
        AbsoluteLayout list = new AbsoluteLayout(getContext());
        float listH = Math.max(CARD_H - 148F, entries.size() * ROW_H + 4F);
        scroll.addView(list, new icyllis.modernui.widget.FrameLayout.LayoutParams(
                d(CARD_W - 48F), d(listH)));

        for (int i = 0; i < entries.size(); i++) {
            ClientNotifications.Entry entry = entries.get(i);
            AbsoluteLayout row = new AbsoluteLayout(getContext());
            int rowBg = entry.read ? 0x14071222 : 0x2E2168FF;
            row.setBackground(MuiUi.solid(rowBg, d(10)));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                UiSounds.click();
                ClientNotifications.markRead(entry.time);
                if (onChanged != null) onChanged.run();
            });
            row.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                v.setBackground(MuiUi.solid(in ? 0x442168FF : (entry.read ? 0x1C0E2038 : 0x3A2168FF),
                        d(10)));
                return false;
            });

            // Left accent: saturated for unread, muted for history.
            View accent = new View(getContext());
            accent.setBackground(MuiUi.solid(entry.read ? 0xFF243B63 : color(entry.kind), d(2)));
            row.addView(accent, at(3F, ROW_H - 10F, 0F, 2F));

            View dot = new View(getContext());
            dot.setBackground(MuiUi.solid(entry.read ? 0xFF3A557F : color(entry.kind), d(4)));
            row.addView(dot, at(8F, 8F, 16F, (ROW_H - 8F) / 2F));

            // Hairline separator so neighbouring history rows never blend together.
            View sep = new View(getContext());
            sep.setBackground(MuiUi.solid(0xFF16284A, 0F));
            row.addView(sep, at(CARD_W - 48F - 26F, 1F, 14F, ROW_H - 7F));

            TextView text = MuiUi.text(getContext(), McText.format(entry.text), 14F * s,
                    entry.read ? MUTED : WHITE, entry.read ? MuiUi.alumni() : MuiUi.alumniBold());
            text.setSingleLine(false);
            text.setMaxLines(2);
            text.setGravity(Gravity.START | Gravity.TOP);
            row.addView(text, at(630F, 42F, 30F, 7F));

            addText(row, time(entry.time), 12F, MuiUi.alumniBold(),
                    entry.read ? MUTED : 0xFFBFD4F5, 672F, 6F, 76F, 18F, Gravity.END);
            addText(row, kindLabel(entry.kind), 10F, MuiUi.alumniBold(), color(entry.kind),
                    672F, 26F, 76F, 16F, Gravity.END);

            list.addView(row, at(CARD_W - 48F, ROW_H - 6F, 0F, i * ROW_H));
        }
        card.addView(scroll, at(CARD_W - 48F, CARD_H - 148F, 24F, 84F));

        addText(card, L10n.tr("coint_ui.notify.hint"), 11F, MuiUi.alumni(), 0xFF6F83A8,
                24F, CARD_H - 48F, CARD_W - 48F, 18F);
    }

    private AbsoluteLayout button(String label, float w, float h, boolean ghost) {
        AbsoluteLayout button = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.solid(ghost ? 0x22000000 : 0xFF175CFF, d(9));
        if (ghost) bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        button.setBackground(bg);
        TextView text = MuiUi.text(getContext(), label, 11F * s, ghost ? MUTED : WHITE,
                MuiUi.alumniBold());
        text.setGravity(Gravity.CENTER);
        MuiUi.fitToWidth(text, d(w - 12F));
        button.addView(text, at(w, h, 0F, 0F));
        button.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            v.setBackground(MuiUi.solid(ghost ? 0x332F6BD8 : (in ? 0xFF1F6BFF : 0xFF175CFF), d(9)));
            return false;
        });
        return button;
    }

    private void addText(AbsoluteLayout parent, String value, float fontPx, Typeface face,
                         int color, float x, float y, float w, float h) {
        addText(parent, value, fontPx, face, color, x, y, w, h, Gravity.START);
    }

    private void addText(AbsoluteLayout parent, String value, float fontPx, Typeface face,
                         int color, float x, float y, float w, float h, int gravity) {
        TextView tv = MuiUi.text(getContext(), value, fontPx * s, color, face);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        parent.addView(tv, at(w, h, x, y));
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }

    private static int color(int kind) {
        return switch (kind) {
            case ClientNotifications.KIND_ACHIEVEMENT -> 0xFFFFD166;
            case ClientNotifications.KIND_TRADE -> 0xFF2FE18A;
            case ClientNotifications.KIND_PREMIUM -> 0xFFFFB347;
            case ClientNotifications.KIND_POLL -> 0xFF62D7FF;
            case ClientNotifications.KIND_REWARD -> 0xFFBB63FF;
            default -> 0xFF8FA4C8;
        };
    }

    private static String kindLabel(int kind) {
        return switch (kind) {
            case ClientNotifications.KIND_ACHIEVEMENT -> L10n.tr("coint_ui.notify.kind.achievement");
            case ClientNotifications.KIND_TRADE -> L10n.tr("coint_ui.notify.kind.trade");
            case ClientNotifications.KIND_PREMIUM -> L10n.tr("coint_ui.notify.kind.premium");
            case ClientNotifications.KIND_POLL -> L10n.tr("coint_ui.notify.kind.poll");
            case ClientNotifications.KIND_REWARD -> L10n.tr("coint_ui.notify.kind.reward");
            default -> L10n.tr("coint_ui.notify.kind.notice");
        };
    }

    private static String time(long stamp) {
        try {
            Instant instant = Instant.ofEpochMilli(stamp);
            boolean today = instant.atZone(ZoneId.systemDefault()).toLocalDate()
                    .equals(LocalDate.now());
            return (today ? TIME : DAY).format(instant.atZone(ZoneId.systemDefault()));
        } catch (Throwable ignored) {
            return "";
        }
    }
}
