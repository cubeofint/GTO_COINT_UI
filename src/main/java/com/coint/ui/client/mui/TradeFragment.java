package com.coint.ui.client.mui;

import com.coint.ui.client.ClientTradeChat;
import com.coint.ui.client.ClientTradeScreen;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.KeyEvent;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Trade window: my inventory, both offers, gluons, confirm with a delay. */
public final class TradeFragment extends Fragment {
    private static final float DW = 1920F;
    private static final float DH = 1080F;

    private static final float PANEL_W = 918F;
    private static final float PANEL_H = 600F;
    private static final float PANEL_X = (DW - PANEL_W) / 2F;
    private static final float PANEL_Y = (DH - PANEL_H) / 2F;

    private static final float INV_CELL = 40F;
    private static final float INV_GAP = 5F;
    private static final float OFFER_CELL = 40F;
    private static final float OFFER_GAP = 5F;
    private static final int OFFER_COLUMNS = 9;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GOLD = 0xFFFFD166;
    private static final int GREEN = 0xFF2FE18A;

    private static final int INV_EDGE = 0xFF13264E;
    private static final int INV_RESERVED_EDGE = 0xFF8A7134;
    private static final int OFFER_EDGE = 0xFF1B3466;
    private static final int OFFER_ACTIVE_EDGE = 0xFF4C8DFF;

    private Context ctx;
    private float s = 1F;
    private TooltipSurface tooltip;
    private FrameLayout root;
    private AbsoluteLayout panel;
    private TextView status;
    private TextView confirmLabel;
    private TextView theirCoinsLabel;
    private TextView myStats;
    private TextView theirStats;
    private TextView offerWarning;
    private LinearLayout chatLines;
    private EditText chatInput;
    private View confirmButton;
    private EditText coinsInput;
    private boolean updatingCoins;

    private int hoverInv = -1;
    private int hoverOffer = -1;
    private int hoverTheirs = -1;
    private long lastWheelAt;
    private final icyllis.modernui.mc.MuiModApi.OnScrollListener wheel = (dx, dy) -> {
        // with Shift held ModernUI may report the wheel as horizontal scrolling
        double amount = Math.abs(dy) >= Math.abs(dx) ? dy : dx;
        if (amount == 0D) return;
        long now = System.currentTimeMillis();
        if (now - lastWheelAt < 50L) return;   // one packet per notch burst
        lastWheelAt = now;
        boolean horizontal = Math.abs(dx) > Math.abs(dy);
        int step = Screen.hasShiftDown() || horizontal ? 10 : 1;
        int delta = amount < 0D ? -step : step;   // wheel up grows the amount, wheel down shrinks it
        icyllis.modernui.mc.MuiModApi.postToUiThread(() -> {
            if (hoverOffer >= 0) {
                ClientTradeScreen.adjustOfferCount(hoverOffer, delta);
            } else if (hoverInv >= 0) {
                ClientTradeScreen.adjustInventoryCount(hoverInv, delta);
            }
        });
    };

    private final List<AbsoluteLayout> invCells = new ArrayList<>();
    private final List<AbsoluteLayout> myOfferCells = new ArrayList<>();
    private final List<AbsoluteLayout> theirOfferCells = new ArrayList<>();
    /** one live surface per cell, reused so fast updates cannot leave ghost icons behind */
    private final java.util.Map<AbsoluteLayout, ItemSurface> cellSurfaces =
            new java.util.IdentityHashMap<>();
    private final java.util.Map<AbsoluteLayout, TextView> cellCounts =
            new java.util.IdentityHashMap<>();
    /** border state per cell; rebuilt drawables would allocate on every 500 ms refresh */
    private final java.util.Map<AbsoluteLayout, GradientDrawable> cellBackgrounds =
            new java.util.IdentityHashMap<>();
    private final java.util.Map<AbsoluteLayout, Integer> cellBorders =
            new java.util.IdentityHashMap<>();

    private final Runnable refresh = () -> { if (root != null) root.post(this::apply); };
    private final Runnable chatRefresh = () -> { if (root != null) root.post(this::applyChat); };

    /** The scale is derived from the window size, so a resize has to rebuild every view. */
    private final icyllis.modernui.mc.MuiModApi.OnWindowResizeListener resizeListener =
            (width, height, oldWidth, oldHeight) -> {
                var view = getView();
                if (view != null) view.post(this::rebuild);
                else icyllis.modernui.mc.MuiModApi.postToUiThread(this::rebuild);
            };

    private int idleTicks;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            apply();
            // both confirmed, countdown finished, but the server stayed silent -> give up
            if (ClientTradeScreen.myConfirm() && ClientTradeScreen.theirConfirm()
                    && ClientTradeScreen.countdown() == 0) {
                if (++idleTicks > 4) {
                    idleTicks = 0;
                    ClientTradeScreen.forceClose();
                }
            } else {
                idleTicks = 0;
            }
            if (root != null) root.postDelayed(this, 500L);
        }
    };

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet state) {
        ctx = requireContext();
        root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        ClientTradeScreen.addListener(refresh);
        ClientTradeChat.addListener(chatRefresh);
        icyllis.modernui.mc.MuiModApi.addOnScrollListener(wheel);
        icyllis.modernui.mc.MuiModApi.addOnWindowResizeListener(resizeListener);
        if (root != null) root.post(tick);
    }

    @Override
    public void onStop() {
        ClientTradeScreen.removeListener(refresh);
        ClientTradeChat.removeListener(chatRefresh);
        icyllis.modernui.mc.MuiModApi.removeOnScrollListener(wheel);
        icyllis.modernui.mc.MuiModApi.removeOnWindowResizeListener(resizeListener);
        if (root != null) root.removeCallbacks(tick);
        // Esc / E / another screen closed the window: the other player must not be left hanging
        ClientTradeScreen.closeFromUi();
        super.onStop();
    }

    /* ---------------------------------------------------------------- build */

    private void rebuild() {
        root.removeAllViews();
        cellSurfaces.clear();
        cellCounts.clear();
        cellBackgrounds.clear();
        cellBorders.clear();
        hoverInv = -1;
        hoverOffer = -1;
        hoverTheirs = -1;
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels > 0 ? dm.widthPixels : Minecraft.getInstance().getWindow().getWidth();
        int vh = dm.heightPixels > 0 ? dm.heightPixels : Minecraft.getInstance().getWindow().getHeight();
        s = Math.min(vw / DW, vh / DH)
                * com.coint.ui.client.ClientPrefs.uiScale();
        if (s <= 0F) s = 1F;

        root.setBackground(MuiUi.solid(0x8C03070C, 0F));

        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(d(DW), d(DH), Gravity.CENTER));

        panel = new AbsoluteLayout(ctx);
        GradientDrawable edge = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF21428F, 0xFF13264E});
        edge.setCornerRadius(d(24));
        panel.setBackground(edge);
        View fill = new View(ctx);
        fill.setBackground(MuiUi.solid(0xFF030D1D, d(23)));
        panel.addView(fill, new AbsoluteLayout.LayoutParams(d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));
        canvas.addView(panel, new AbsoluteLayout.LayoutParams(d(PANEL_W), d(PANEL_H),
                d(PANEL_X), d(PANEL_Y)));

        addText(panel, L10n.tr("coint_ui.trade.title_with", ClientTradeScreen.opponent()),
                30F, MuiUi.alumniBold(), WHITE, d(22), d(10), d(850), d(40), Gravity.START);

        // section backdrops
        backdrop(20F, 58F, 424F, 230F);       // inventory
        backdrop(20F, 298F, 424F, 238F);      // chat
        backdrop(462F, 58F, 436F, 230F);      // my offer
        backdrop(462F, 296F, 436F, 30F);      // status strip
        backdrop(462F, 334F, 436F, 202F);     // their offer

        // my inventory 9x4
        addText(panel, L10n.tr("coint_ui.trade.inventory"), 14F, MuiUi.alumniBold(), GOLD,
                d(38), d(68), d(400), d(18), Gravity.START);
        invCells.clear();
        for (int i = 0; i < 36; i++) {
            AbsoluteLayout cell = cell(INV_CELL, 0xFF0A1A33, INV_EDGE);
            int slot = invSlotForCell(i);
            cell.setOnClickListener(v -> {
                UiSounds.click();
                ClientTradeScreen.clickInventorySlot(slot);
            });
            cell.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                hoverInv = in ? slot : (hoverInv == slot ? -1 : hoverInv);
                refreshTooltip();      // the only writer: cell state + chosen amount in one place
                return false;
            });
            int row = i / 9;
            float extraGap = row >= 3 ? 10F : 0F;
            panel.addView(cell, at(INV_CELL, INV_CELL, 38F + (i % 9) * (INV_CELL + INV_GAP),
                    94F + row * (INV_CELL + INV_GAP) + extraGap));
            invCells.add(cell);
        }

        // my offer 4x3
        addText(panel, L10n.tr("coint_ui.trade.my_offer"), 15F, MuiUi.alumniBold(), CYAN,
                d(480), d(68), d(300), d(18), Gravity.START);
        myOfferCells.clear();
        for (int i = 0; i < ClientTradeScreen.SLOTS; i++) {
            AbsoluteLayout cell = cell(OFFER_CELL, 0xFF071021, OFFER_EDGE);
            int index = i;
            cell.setOnClickListener(v -> {
                UiSounds.click();
                ClientTradeScreen.clearSlot(index);
            });
            cell.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                hoverOffer = in ? index : (hoverOffer == index ? -1 : hoverOffer);
                refreshTooltip();
                return false;
            });
            panel.addView(cell, at(OFFER_CELL, OFFER_CELL,
                    480F + (i % OFFER_COLUMNS) * (OFFER_CELL + OFFER_GAP),
                    94F + (i / OFFER_COLUMNS) * (OFFER_CELL + OFFER_GAP)));
            myOfferCells.add(cell);
        }

        myStats = MuiUi.text(ctx, "", 11F * s, MUTED, MuiUi.alumni());
        myStats.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        panel.addView(myStats, new AbsoluteLayout.LayoutParams(d(220), d(18),
                d(660), d(68)));

        // gluons of my offer
        addText(panel, L10n.tr("coint_ui.trade.coins_short"), 12F, MuiUi.alumniBold(), GOLD,
                d(480), d(230), d(220), d(14), Gravity.START);
        AbsoluteLayout coinBox = new AbsoluteLayout(ctx);
        GradientDrawable coinBg = MuiUi.solid(0xFF0A1A33, d(9));
        coinBg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        coinBox.setBackground(coinBg);
        coinsInput = new EditText(ctx);
        coinsInput.setTextColor(WHITE);
        coinsInput.setHintTextColor(MUTED);
        coinsInput.setHint("0.25");
        MuiUi.textSizePx(coinsInput, 15F * s);
        coinsInput.setTypeface(MuiUi.alumniBold());
        coinsInput.setSingleLine(true);
        coinsInput.setText(com.coint.ui.client.WalletFormat.format(ClientTradeScreen.coins()));
        coinsInput.addTextChangedListener(new icyllis.modernui.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                if (updatingCoins) return;
                long value = com.coint.ui.client.WalletFormat.parse(text == null ? "" : text.toString());
                ClientTradeScreen.setCoins(Math.max(0L, value));
            }

            @Override
            public void afterTextChanged(icyllis.modernui.text.Editable text) { }
        });
        coinBox.addView(coinsInput, new AbsoluteLayout.LayoutParams(d(210), d(26), d(5), d(1)));
        panel.addView(coinBox, at(220F, 28F, 480F, 246F));

        // deal status between the two offers
        status = MuiUi.text(ctx, "", 15F * s, MUTED, MuiUi.alumniBold());
        status.setGravity(Gravity.CENTER);
        panel.addView(status, new AbsoluteLayout.LayoutParams(d(400), d(30),
                d(480), d(296)));

        offerWarning = MuiUi.text(ctx, "", 13F * s, 0xFFFFB347, MuiUi.alumniBold());
        offerWarning.setGravity(Gravity.CENTER);
        offerWarning.setVisibility(View.GONE);
        panel.addView(offerWarning, new AbsoluteLayout.LayoutParams(d(400), d(18),
                d(480), d(324)));

        // their offer 4x3
        addText(panel, L10n.tr("coint_ui.trade.their_offer", ClientTradeScreen.opponent()),
                15F, MuiUi.alumniBold(), DIM, d(480), d(344), d(400), d(18), Gravity.START);
        theirOfferCells.clear();
        for (int i = 0; i < ClientTradeScreen.SLOTS; i++) {
            AbsoluteLayout cell = cell(OFFER_CELL, 0xFF071021, OFFER_EDGE);
            int index = i;
            cell.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                hoverTheirs = in ? index : (hoverTheirs == index ? -1 : hoverTheirs);
                refreshTooltip();
                return false;
            });
            panel.addView(cell, at(OFFER_CELL, OFFER_CELL,
                    480F + (i % OFFER_COLUMNS) * (OFFER_CELL + OFFER_GAP),
                    368F + (i / OFFER_COLUMNS) * (OFFER_CELL + OFFER_GAP)));
            theirOfferCells.add(cell);
        }

        theirCoinsLabel = MuiUi.text(ctx, "", 13F * s, DIM, MuiUi.alumni());
        theirCoinsLabel.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        panel.addView(theirCoinsLabel, new AbsoluteLayout.LayoutParams(d(400), d(16),
                d(480), d(502)));

        theirStats = MuiUi.text(ctx, "", 11F * s, MUTED, MuiUi.alumni());
        theirStats.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        panel.addView(theirStats, new AbsoluteLayout.LayoutParams(d(220), d(18),
                d(660), d(344)));

        // trade chat
        addText(panel, L10n.tr("coint_ui.trade.chat"), 14F, MuiUi.alumniBold(), GOLD,
                d(38), d(308), d(200), d(16), Gravity.START);
        chatLines = new LinearLayout(ctx);
        chatLines.setOrientation(LinearLayout.VERTICAL);
        panel.addView(chatLines, new AbsoluteLayout.LayoutParams(d(400), d(132), d(38), d(330)));

        AbsoluteLayout chatBox = new AbsoluteLayout(ctx);
        GradientDrawable chatBg = MuiUi.solid(0xFF0A1A33, d(9));
        chatBg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        chatBox.setBackground(chatBg);
        chatInput = new EditText(ctx);
        chatInput.setTextColor(WHITE);
        chatInput.setHintTextColor(MUTED);
        chatInput.setHint(L10n.tr("coint_ui.trade.chat_hint"));
        MuiUi.textSizePx(chatInput, 17F * s);
        chatInput.setTypeface(MuiUi.alumni());
        chatInput.setSingleLine(true);
        chatInput.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && (keyCode == KeyEvent.KEY_ENTER || keyCode == KeyEvent.KEY_KP_ENTER)) {
                sendChat();
                return true;
            }
            return false;
        });
        chatBox.addView(chatInput, new AbsoluteLayout.LayoutParams(d(328), d(24), d(6), d(2)));
        panel.addView(chatBox, at(340F, 28F, 38F, 470F));

        AbsoluteLayout send = new AbsoluteLayout(ctx);
        GradientDrawable sendBg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF175CFF, 0xFF0847A1});
        sendBg.setCornerRadius(d(9));
        send.setBackground(sendBg);
        addText(send, "\u2192", 18F, MuiUi.alumniBold(), WHITE, d(0), d(0), d(44), d(28),
                Gravity.CENTER);
        send.setOnClickListener(v -> {
            UiSounds.click();
            sendChat();
        });
        panel.addView(send, at(44F, 28F, 388F, 470F));

        addText(panel, L10n.tr("coint_ui.trade.chat_enter"), 14F, MuiUi.alumni(), MUTED,
                d(38), d(504), d(400), d(18), Gravity.START);

        // buttons
        confirmButton = new AbsoluteLayout(ctx);
        GradientDrawable cbg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF175CFF, 0xFF0847A1});
        cbg.setCornerRadius(d(12));
        confirmButton.setBackground(cbg);
        confirmLabel = MuiUi.text(ctx, L10n.tr("coint_ui.trade.confirm"), 18F * s, WHITE,
                MuiUi.alumniBold());
        confirmLabel.setGravity(Gravity.CENTER);
        ((AbsoluteLayout) confirmButton).addView(confirmLabel,
                new AbsoluteLayout.LayoutParams(d(200), d(48), 0, 0));
        confirmButton.setOnClickListener(v -> {
            UiSounds.click();
            ClientTradeScreen.confirm();
        });
        panel.addView(confirmButton, at(200F, 48F, 251F, 544F));

        AbsoluteLayout cancel = new AbsoluteLayout(ctx);
        GradientDrawable xbg = MuiUi.solid(0xFF0A1A33, d(12));
        xbg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        cancel.setBackground(xbg);
        addText(cancel, L10n.tr("coint_ui.trade.cancel"), 17F, MuiUi.alumniBold(), DIM,
                d(0), d(0), d(200), d(48), Gravity.CENTER);
        cancel.setOnClickListener(v -> {
            UiSounds.click();
            ClientTradeScreen.cancel();
        });
        panel.addView(cancel, at(200F, 48F, 467F, 544F));

        applyChat();

        tooltip = new TooltipSurface(ctx);
        canvas.addView(tooltip, new AbsoluteLayout.LayoutParams(d(DW), d(DH), 0, 0));

        apply();
    }

    /* ---------------------------------------------------------------- state */

    private void apply() {
        if (panel == null) return;

        Minecraft mc = Minecraft.getInstance();
        ItemStack[] theirs = ClientTradeScreen.theirs();
        int[] slots = ClientTradeScreen.slots();

        if (mc.player != null) {
            var inv = mc.player.getInventory();
            for (int i = 0; i < 36; i++) {
                int slot = invSlotForCell(i);
                ItemStack stack = inv.getItem(slot);
                int total = stack.getCount();
                int offered = ClientTradeScreen.offeredCount(slot);
                boolean partial = offered > 0 && offered < total;
                if (!stack.isEmpty() && offered > 0) {
                    int left = stack.getCount() - offered;
                    if (left <= 0) {
                        stack = ItemStack.EMPTY;
                    } else if (left != stack.getCount()) {
                        stack = stack.copy();
                        stack.setCount(left);
                    }
                }
                fillCell(invCells.get(i), stack, INV_CELL);
                // only a partially reserved stack is marked; a fully sent stack leaves no frame
                setCellBorder(invCells.get(i), partial ? INV_RESERVED_EDGE : INV_EDGE);
            }
        }
        int myStacks = 0;
        for (int i = 0; i < ClientTradeScreen.SLOTS; i++) {
            // render only the local offer: a stale server echo used to resurrect cleared
            // stacks, which showed up as duplicated icons under fast clicking
            ItemStack stack = ItemStack.EMPTY;
            if (slots[i] >= 0) {
                myStacks++;
                stack = inventoryStack(slots[i]).copy();
                if (!stack.isEmpty()) stack.setCount(ClientTradeScreen.countAt(i));
            }
            fillCell(myOfferCells.get(i), stack, OFFER_CELL);
            // a soft accent marks the cells that actually carry an offer
            setCellBorder(myOfferCells.get(i), slots[i] >= 0 ? OFFER_ACTIVE_EDGE : OFFER_EDGE);
        }

        int theirStacks = 0;
        for (int i = 0; i < ClientTradeScreen.SLOTS; i++) {
            ItemStack stack = i < theirs.length ? theirs[i] : ItemStack.EMPTY;
            if (!stack.isEmpty()) theirStacks++;
            fillCell(theirOfferCells.get(i), stack, OFFER_CELL);
            // Removed stacks must not leave an orange ghost cell behind: only occupied slots
            // are highlighted, and the border is reset on every rebuild.
            boolean changed = !stack.isEmpty() && ClientTradeScreen.changedSlot(i);
            setCellBorder(theirOfferCells.get(i), changed
                    ? 0xFFFFB347
                    : (!stack.isEmpty() ? OFFER_ACTIVE_EDGE : OFFER_EDGE));
        }

        refreshTooltip();

        if (coinsInput != null && !coinsInput.isFocused()) {
            updatingCoins = true;
            coinsInput.setText(com.coint.ui.client.WalletFormat.format(ClientTradeScreen.coins()));
            updatingCoins = false;
        }

        boolean myConfirm = ClientTradeScreen.myConfirm();
        boolean theirConfirm = ClientTradeScreen.theirConfirm();

        myStats.setText(L10n.tr("coint_ui.trade.stats", myStacks, ClientTradeScreen.SLOTS,
                com.coint.ui.client.WalletFormat.format(ClientTradeScreen.coins()),
                L10n.tr(myConfirm ? "coint_ui.trade.yes" : "coint_ui.trade.no")));
        myStats.setTextColor(myConfirm ? GREEN : MUTED);

        theirStats.setText(L10n.tr("coint_ui.trade.stats", theirStacks, ClientTradeScreen.SLOTS,
                com.coint.ui.client.WalletFormat.format(ClientTradeScreen.theirCoins()),
                L10n.tr(theirConfirm ? "coint_ui.trade.yes" : "coint_ui.trade.no")));
        theirStats.setTextColor(theirConfirm ? GREEN : MUTED);

        if (theirCoinsLabel != null) {
            theirCoinsLabel.setText(L10n.tr("coint_ui.trade.their_coins",
                    com.coint.ui.client.WalletFormat.format(ClientTradeScreen.theirCoins())));
        }

        int countdown = ClientTradeScreen.countdown();
        if (countdown > 0) {
            status.setText(L10n.tr("coint_ui.trade.countdown", countdown));
            status.setTextColor(CYAN);
        } else if (myConfirm && theirConfirm) {
            status.setText("");
            status.setTextColor(MUTED);
        } else if (myConfirm) {
            status.setText(L10n.tr("coint_ui.trade.wait_other"));
            status.setTextColor(MUTED);
        } else if (theirConfirm) {
            status.setText(L10n.tr("coint_ui.trade.they_ready"));
            status.setTextColor(GREEN);
        } else {
            status.setText(L10n.tr("coint_ui.trade.hint"));
            status.setTextColor(MUTED);
        }

        // the button only reflects *my* state: they can be ready without me being ready
        confirmLabel.setText(L10n.tr(myConfirm
                ? "coint_ui.trade.confirmed" : "coint_ui.trade.confirm"));
        confirmButton.setAlpha(myConfirm ? 0.6F : 1F);

        String warning = ClientTradeScreen.offerWarning();
        offerWarning.setVisibility(warning == null ? View.GONE : View.VISIBLE);
        if (warning != null) offerWarning.setText(warning);
    }

    /** Renders the last few private chat messages above the input. */
    private void applyChat() {
        if (chatLines == null) return;
        chatLines.removeAllViews();
        List<ClientTradeChat.Message> messages = ClientTradeChat.messages();
        if (messages.isEmpty()) {
            addChatLine(L10n.tr("coint_ui.trade.chat_empty"), MUTED);
            return;
        }
        for (ClientTradeChat.Message message : messages) {
            String line = message.system()
                    ? message.text()
                    : message.name() + ": " + message.text();
            addChatLine(line, message.system() ? GOLD : WHITE);
        }
    }

    private void addChatLine(String text, int color) {
        TextView line = MuiUi.text(ctx, text, 18F * s, color, MuiUi.alumni());
        line.setSingleLine(true);
        line.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        chatLines.addView(line, new LinearLayout.LayoutParams(d(400), d(22)));
    }

    private void sendChat() {
        if (chatInput == null) return;
        String text = String.valueOf(chatInput.getText()).trim();
        if (text.isEmpty()) return;
        ClientTradeChat.send(text);
        chatInput.setText("");
    }

    /**
     * Keeps the hovered tooltip in sync with the offer. Without this a wheel step changed the
     * stack in the cell while the tooltip kept showing the count from the moment of hover.
     */
    private void refreshTooltip() {
        if (tooltip == null) return;
        ItemStack stack = ItemStack.EMPTY;

        if (hoverTheirs >= 0) {
            ItemStack[] theirs = ClientTradeScreen.theirs();
            if (hoverTheirs < theirs.length) stack = theirs[hoverTheirs];
        } else if (hoverOffer >= 0) {
            int slot = ClientTradeScreen.slots()[hoverOffer];
            if (slot >= 0) {
                stack = inventoryStack(slot).copy();
                if (!stack.isEmpty()) {
                    stack.setCount(ClientTradeScreen.countAt(hoverOffer));
                }
            }
        } else if (hoverInv >= 0) {
            stack = inventoryStack(hoverInv).copy();
            if (!stack.isEmpty()) {
                int left = stack.getCount() - ClientTradeScreen.offeredCount(hoverInv);
                if (left <= 0) {
                    stack = ItemStack.EMPTY;
                } else if (left != stack.getCount()) {
                    stack.setCount(left);
                }
            }
        }
        tooltip.setStack(stack);
    }

    /** Puts a real item model (and its count) inside a cell. */
    private void fillCell(AbsoluteLayout cell, ItemStack stack, float cellSize) {
        ItemStack value = stack == null ? ItemStack.EMPTY : stack;

        ItemSurface surface = cellSurfaces.get(cell);
        if (surface == null) {
            surface = new ItemSurface(ctx, value);
            int inner = d(cellSize) - d(8F);
            cell.addView(surface, new AbsoluteLayout.LayoutParams(inner, inner, d(4F), d(4F)));
            cellSurfaces.put(cell, surface);
        } else {
            surface.setStack(value);
        }

        TextView count = cellCounts.get(cell);
        if (value.getCount() > 1) {
            if (count == null) {
                count = MuiUi.text(ctx, "", 12F * s, WHITE, MuiUi.alumniBold());
                count.setGravity(Gravity.END | Gravity.BOTTOM);
                cell.addView(count, new AbsoluteLayout.LayoutParams(d(cellSize) - d(6F), d(16F),
                        d(2F), d(cellSize) - d(16F)));
                cellCounts.put(cell, count);
            }
            count.setText(String.valueOf(value.getCount()));
            count.setVisibility(View.VISIBLE);
        } else if (count != null) {
            count.setVisibility(View.GONE);
        }
    }

    /** Thin border update that does not allocate a new drawable on every refresh. */
    private void setCellBorder(AbsoluteLayout cell, int color) {
        Integer previous = cellBorders.get(cell);
        if (previous != null && previous == color) return;
        GradientDrawable bg = cellBackgrounds.get(cell);
        if (bg == null) {
            if (!(cell.getBackground() instanceof GradientDrawable existing)) return;
            bg = existing;
            cellBackgrounds.put(cell, bg);
        }
        bg.setStroke(Math.max(1, d(1)), color);
        cellBorders.put(cell, color);
        cell.invalidate();
    }

    /** Rows 0..2 are the main inventory (slots 9..35), the last row is the hotbar (0..8). */
    private static int invSlotForCell(int cell) {
        return cell < 27 ? cell + 9 : cell - 27;
    }

    private ItemStack inventoryStack(int slot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || slot < 0 || slot > 35) return ItemStack.EMPTY;
        return mc.player.getInventory().getItem(slot);
    }

    /* -------------------------------------------------------------- helpers */

    /** Decorative section card drawn behind the content. */
    private void backdrop(float x, float y, float w, float h) {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(0xFF071426, d(14));
        bg.setStroke(Math.max(1, d(1)), 0xFF13264E);
        card.setBackground(bg);
        panel.addView(card, at(w, h, x, y));
    }

    private AbsoluteLayout cell(float size, int fill, int border) {
        AbsoluteLayout cell = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.solid(fill, d(10));
        bg.setStroke(Math.max(1, d(1)), border);
        cell.setBackground(bg);
        cellBackgrounds.put(cell, bg);
        cellBorders.put(cell, border);
        return cell;
    }

    private void addText(AbsoluteLayout parent, String value, float fontPx,
                         icyllis.modernui.text.Typeface face, int color,
                         int x, int y, int w, int h, int gravity) {
        TextView tv = MuiUi.text(ctx, value, Math.max(1F, fontPx * s), color, face);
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
