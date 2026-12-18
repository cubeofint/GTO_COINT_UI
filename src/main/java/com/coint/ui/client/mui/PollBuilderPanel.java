package com.coint.ui.client.mui;

import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.network.PollNetwork;
import com.coint.ui.polls.PollDraft;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * In-game poll constructor (OP 2): question, up to six options, mode flags, audience and a
 * deadline. Submits one {@link PollDraft} to the server and closes.
 */
public final class PollBuilderPanel extends AbsoluteLayout {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int GOLD = 0xFFFFD166;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int RED = 0xFFFF6B6B;

    private static final float CARD_W = 780F;
    private static final float CARD_H = 660F;

    private final float s;
    private final Runnable onClose;
    private final Runnable onChanged;
    private View dim;
    private AbsoluteLayout card;

    private EditText titleField;
    private EditText descField;
    private final List<EditText> optionFields = new ArrayList<>();
    private EditText minutesField;
    private TextView errorLabel;

    private boolean multi;
    private boolean anonymous;
    private boolean live;
    private boolean premiumOnly;

    public PollBuilderPanel(Context ctx, float scale, Runnable onClose, Runnable onChanged) {
        super(ctx);
        this.s = scale;
        this.onClose = onClose;
        this.onChanged = onChanged;
        build();
    }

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
        dim.setOnClickListener(v -> close());
        addView(dim, new AbsoluteLayout.LayoutParams(dm.widthPixels, dm.heightPixels, 0, 0));

        card = new AbsoluteLayout(getContext());
        GradientDrawable bg = MuiUi.gradient(0xFF0C1830, 0xFF060C17, d(18));
        bg.setStroke(Math.max(1, d(2)), 0xFF21428F);
        card.setBackground(bg);
        card.setClickable(true);
        card.setOnClickListener(v -> { });
        addView(card, at(CARD_W, CARD_H, (1920F - CARD_W) / 2F, (1080F - CARD_H) / 2F));
        fitOverlay(dm.widthPixels, dm.heightPixels);

        card.addView(new VectorIcon(getContext(), VectorIcon.CHART, GOLD, d(26F)),
                at(26F, 26F, 24F, 20F));
        addText(card, L10n.tr("coint_ui.polls.builder.title"), 22F, MuiUi.alumniBold(), WHITE,
                60F, 16F, 440F, 32F);
        AbsoluteLayout close = button("X", 34F, 30F, false, false);
        close.setOnClickListener(v -> close());
        card.addView(close, at(34F, 30F, CARD_W - 46F, 18F));

        label(card, L10n.tr("coint_ui.polls.builder.question"), 11F, MUTED, 24F, 62F, 300F);
        titleField = field(card, L10n.tr("coint_ui.polls.builder.question_hint"),
                24F, 80F, CARD_W - 48F, 34F);

        label(card, L10n.tr("coint_ui.polls.builder.desc"), 11F, MUTED, 24F, 122F, 300F);
        descField = field(card, L10n.tr("coint_ui.polls.builder.desc_hint"),
                24F, 140F, CARD_W - 48F, 32F);

        label(card, L10n.tr("coint_ui.polls.builder.options"), 11F, MUTED, 24F, 182F, 420F);
        optionFields.clear();
        for (int i = 0; i < 6; i++) {
            EditText option = field(card, L10n.tr("coint_ui.polls.builder.option_hint", i + 1),
                    24F, 200F + i * 38F, CARD_W - 48F, 32F);
            optionFields.add(option);
        }

        float flagsY = 200F + 6 * 38F + 4F;
        chip(card, L10n.tr("coint_ui.polls.builder.multi"), L10n.tr("coint_ui.polls.builder.multi"),
                24F, flagsY, 190F, () -> multi, value -> multi = value);
        chip(card, L10n.tr("coint_ui.polls.builder.anonymous"), L10n.tr("coint_ui.polls.builder.anonymous"),
                222F, flagsY, 190F, () -> anonymous, value -> anonymous = value);
        chip(card, L10n.tr("coint_ui.polls.builder.live"), L10n.tr("coint_ui.polls.builder.live"),
                420F, flagsY, 190F, () -> live, value -> live = value);
        chip(card, L10n.tr("coint_ui.polls.builder.audience_premium"),
                L10n.tr("coint_ui.polls.builder.audience_all"),
                24F, flagsY + 38F, 190F, () -> premiumOnly, value -> premiumOnly = value);

        label(card, L10n.tr("coint_ui.polls.builder.minutes"), 11F, MUTED,
                222F, flagsY + 44F, 320F);
        minutesField = field(card, "1440", 222F, flagsY + 60F, 120F, 32F);
        minutesField.setText("1440");

        errorLabel = MuiUi.text(getContext(), "", 12F * s, RED, MuiUi.alumni());
        card.addView(errorLabel, at(CARD_W - 48F, 18F, 24F, flagsY + 96F));

        AbsoluteLayout create = button(L10n.tr("coint_ui.polls.builder.create"),
                210F, 40F, true, false);
        create.setOnClickListener(v -> submit());
        card.addView(create, at(210F, 40F, 24F, CARD_H - 58F));

        AbsoluteLayout cancel = button(L10n.tr("coint_ui.polls.builder.cancel"),
                130F, 40F, false, false);
        cancel.setOnClickListener(v -> close());
        card.addView(cancel, at(130F, 40F, 248F, CARD_H - 58F));
    }

    private void submit() {
        String title = text(titleField).trim();
        if (title.isEmpty()) {
            error(L10n.tr("coint_ui.polls.builder.err_title"));
            return;
        }
        List<String> options = new ArrayList<>();
        for (EditText field : optionFields) {
            String value = text(field).trim();
            if (!value.isEmpty()) options.add(value);
        }
        if (options.size() < 2) {
            error(L10n.tr("coint_ui.polls.builder.err_options"));
            return;
        }
        PollDraft draft = new PollDraft();
        draft.title = title;
        draft.description = text(descField).trim();
        draft.options = options.size() > 8 ? new ArrayList<>(options.subList(0, 8)) : options;
        draft.multi = multi;
        draft.anonymous = anonymous;
        draft.live = live;
        draft.audience = premiumOnly ? "premium" : "all";
        draft.minutes = parseMinutes(text(minutesField));
        UiSounds.click();
        PollNetwork.create(GSON.toJson(draft));
        close();
    }

    private static int parseMinutes(String value) {
        try {
            int minutes = Integer.parseInt(value.trim());
            return Math.max(0, Math.min(60 * 24 * 30, minutes));
        } catch (Throwable ignored) {
            return 1440;
        }
    }

    private void close() {
        UiSounds.click();
        if (onClose != null) onClose.run();
    }

    private void error(String text) {
        if (errorLabel != null) errorLabel.setText(text);
        UiSounds.notice();
    }

    /* --------------------------------------------------------------- widgets */

    private void chip(AbsoluteLayout card, String labelOn, String labelOff, float x, float y,
                      float w, BooleanGetter getter, BooleanSetter setter) {
        AbsoluteLayout chip = new AbsoluteLayout(getContext());
        TextView text = MuiUi.text(getContext(), "", 12F * s, WHITE, MuiUi.alumniBold());
        text.setGravity(Gravity.CENTER);
        chip.addView(text, at(w, 30F, 0F, 0F));
        Runnable paint = () -> {
            boolean on = getter.get();
            GradientDrawable bg = MuiUi.solid(on ? 0x332FE18A : 0x2204101F, d(8));
            bg.setStroke(Math.max(1, d(1)), on ? GREEN : 0xFF2F4A78);
            chip.setBackground(bg);
            text.setTextColor(on ? GREEN : MUTED);
            text.setText(on ? labelOn : labelOff);
        };
        paint.run();
        chip.setOnClickListener(v -> {
            UiSounds.click();
            setter.set(!getter.get());
            paint.run();
        });
        card.addView(chip, at(w, 30F, x, y));
    }

    private interface BooleanGetter {
        boolean get();
    }

    private interface BooleanSetter {
        void set(boolean value);
    }

    private EditText field(AbsoluteLayout parent, String hint, float x, float y, float w, float h) {
        EditText field = new EditText(getContext());
        field.setHint(hint);
        field.setHintTextColor(0xFF5B6E90);
        field.setTextColor(WHITE);
        MuiUi.textSizePx(field, 13F * s);
        field.setSingleLine(true);
        field.setBackground(MuiUi.solid(0x3304101F, d(7)));
        parent.addView(field, at(w, h, x, y));
        return field;
    }

    private AbsoluteLayout button(String label, float w, float h, boolean primary, boolean ghost) {
        AbsoluteLayout button = new AbsoluteLayout(getContext());
        GradientDrawable bg = primary
                ? MuiUi.gradient(0xFF175CFF, 0xFF0847A1, d(9))
                : MuiUi.solid(0x3304101F, d(9));
        if (!primary) bg.setStroke(Math.max(1, d(1)), 0xFF2F4A78);
        button.setBackground(bg);
        TextView text = MuiUi.text(getContext(), label, 12F * s, primary ? WHITE : MUTED,
                MuiUi.alumniBold());
        text.setGravity(Gravity.CENTER);
        button.addView(text, at(w, h, 0F, 0F));
        button.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (!primary) {
                v.setBackground(MuiUi.solid(in ? 0x332F6BD8 : 0x3304101F, d(9)));
            } else if (in) {
                v.setBackground(MuiUi.gradient(0xFF1F6BFF, 0xFF0B52BC, d(9)));
            }
            return false;
        });
        return button;
    }

    private void label(AbsoluteLayout parent, String value, float size, int color,
                       float x, float y, float w) {
        TextView tv = MuiUi.text(getContext(), value, size * s, color, MuiUi.alumniBold());
        tv.setSingleLine(true);
        parent.addView(tv, at(w, 16F, x, y));
    }

    private void addText(AbsoluteLayout parent, String value, float size, Typeface face,
                         int color, float x, float y, float w, float h) {
        TextView tv = MuiUi.text(getContext(), value, size * s, color, face);
        tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        parent.addView(tv, at(w, h, x, y));
    }

    private static String text(EditText field) {
        if (field == null || field.getText() == null) return "";
        return field.getText().toString();
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }
}
