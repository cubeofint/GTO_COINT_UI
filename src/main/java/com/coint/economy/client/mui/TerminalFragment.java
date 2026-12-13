package com.coint.economy.client.mui;

import com.coint.economy.pricecalc.PriceCalcStorage;
import com.coint.economy.trade.ItemNames;
import com.coint.economy.economy.EconomyConfig;
import com.coint.economy.economy.GluonMath;
import com.coint.economy.trade.CatalogEntry;
import com.coint.economy.trade.BuyOrder;
import com.coint.economy.trade.BuyOrderEntry;
import com.coint.economy.trade.MEContent;
import com.coint.economy.trade.S2COpenTerminalPacket;
import com.coint.economy.trade.S2CPickerPacket;
import com.coint.economy.trade.TerminalAdminRemovePacket;
import com.coint.economy.trade.TerminalBuyOrderPacket;
import com.coint.economy.trade.TerminalBuyPacket;
import com.coint.economy.trade.TerminalOfferPacket;
import com.coint.economy.trade.TerminalPickPacket;
import com.coint.economy.trade.TerminalSellPacket;
import com.coint.economy.trade.TradeTiers;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.Drawable;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.Editable;
import icyllis.modernui.text.TextWatcher;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.CheckBox;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * ModernUI trading terminal — the server-wide market console.
 *
 * <p>Layout is a strict 1728×972 artboard: 24 px padding, columns 272 / 1040 / 336 with 16 px
 * gutters, 88 px header, 28 px footer. The ME picker is paged and searched <b>on the server</b>
 * (36 items per page), so a network with thousands of item types never reaches the client in one
 * packet. Strings go through {@link TerminalLang}, which follows the shared COINT UI language.</p>
 */
public final class TerminalFragment extends Fragment {
    private static final float DW = 1920F;
    private static final float DH = 1080F;
    private static final float PW = 1728F;
    private static final float PH = 972F;
    private static final float PX = (DW - PW) / 2F;
    private static final float PY = (DH - PH) / 2F;

    private static final float PAD = 24F;
    private static final float HEADER_H = 88F;
    private static final float TOP = PAD + HEADER_H;
    private static final float BOTTOM = PH - 28F;
    private static final float LEFT_X = PAD;
    private static final float LEFT_W = 272F;
    private static final float CENTER_X = 312F;
    private static final float CENTER_W = 1040F;
    private static final float RIGHT_X = 1368F;
    private static final float RIGHT_W = 336F;

    private static final int TEXT = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int NUMBERS = 0xFFA9BEE2;
    private static final int GOLD = 0xFFFFD166;
    private static final int SUCCESS = 0xFF2FE18A;
    private static final int WARN = 0xFFFFB347;
    private static final int DANGER = 0xFFFF6B6B;
    private static final int ACCENT = 0xFF175CFF;
    private static final int CARD_TOP = 0xFF0A1A33;
    private static final int CARD_BOTTOM = 0xFF061020;
    private static final int CARD_EDGE = 0xFF13264E;
    private static final int INNER = 0xFF04101F;

    /** Every font size is a design unit; this keeps the terminal readable at 1080p. */
    private static final float TEXT_SCALE = 1.45F;

    private static final int PICKER_COLUMNS = 9;
    private static final int PICKER_ROWS = 4;
    private static final float PICKER_CELL = 54F;
    private static final float PICKER_GAP = 4F;
    private static final int SHOP_PAGE_SIZE = 8;
    private static final int OWN_PAGE_SIZE = 5;
    private static final int MOD_PAGE_SIZE = 8;

    /** GregTech era colours, in the same order as {@link EconomyConfig#tradeTiers()}. */
    private static final int[] TIER_COLORS = {
            0xFF9E9E9E, 0xFFB0BEC5, 0xFFCFD8DC, 0xFF7CD992,
            0xFF4FD1C5, 0xFF4A90E2, 0xFF9B6BFF, 0xFFD96BFF,
            0xFFFF7AD9, 0xFFFF8A65, 0xFFFFC107, 0xFFFFD54F,
            0xFFB2FF59, 0xFF64FFDA, 0xFF80D8FF, 0xFFB388FF,
            0xFFFFFFFF
    };

    private final MuiModApi.OnWindowResizeListener resize =
            (w, h, ow, oh) -> {
            var view = getView();
            if (view != null) view.post(this::rebuild);
            else MuiModApi.postToUiThread(this::rebuild);
        };
    private final Runnable refresh = () -> {
        if (this.root != null) {
            this.buyPending = false;
            this.sellPending = false;
            this.root.post(this::rebuild);
        }
    };
    private final Runnable noticeRefresh = () -> {
        if (this.root != null) {
            this.root.post(() -> showNotice(ClientNoticeData.get()));
        }
    };
    private final Runnable purchaseRefresh = () -> {
        if (this.root != null) {
            this.root.post(() -> showPurchase(ClientPurchasePopup.get()));
        }
    };
    private final Runnable pickerRefresh = () -> {
        if (this.root != null) {
            this.root.post(() -> {
                if (this.mode == 2 || this.mode == 1) {
                    refreshPicker();
                }
            });
        }
    };
    private final MuiModApi.OnScrollListener wheel = (dx, dy) -> {
        double amount = Math.abs(dy) >= Math.abs(dx) ? dy : dx;
        if (amount == 0D) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastWheelAt < 80L) {
            return;
        }
        this.lastWheelAt = now;

        // Wheel over the quantity: up increases, down decreases (Shift = ×10).
        if (this.mode == 0 && this.qtyHovered) {
            int step = Screen.hasShiftDown() ? 10 : 1;
            int delta = amount < 0D ? -step : step;
            MuiModApi.postToUiThread(() -> setQty(this.qty + delta));
            return;
        }
        // Wheel over the market list: flip shop pages.
        if (this.mode == 0 && this.shopHovered) {
            int delta = amount < 0D ? -1 : 1;
            MuiModApi.postToUiThread(() -> {
                this.shopPage = Math.max(0, this.shopPage + delta);
                refreshShopRows();
            });
            return;
        }
        // Wheel over the buy-order list: flip its pages.
        if (this.mode == 1 && this.buyHovered) {
            int delta = amount < 0D ? -1 : 1;
            MuiModApi.postToUiThread(() -> {
                this.buyPage = Math.max(0, this.buyPage + delta);
                refreshBuyRows();
            });
            return;
        }
        // Wheel over the picker grid: page up/down.
        if ((this.mode == 2 || this.mode == 1) && this.pickerHovered) {
            int delta = amount < 0D ? -1 : 1;
            MuiModApi.postToUiThread(() -> requestPicker(this.pickerPage + delta));
        }
    };

    private Context ctx;
    private FrameLayout root;
    private FrameLayout canvas;
    private TooltipSurface tooltip;
    private float s = 1F;
    private float fontScale = 1F;

    private int mode;                 // 0 = market, 1 = buy requests, 2 = my lots
    private int qty = 1;
    private int selectedRow = -1;
    private int shopPage;
    private int sortField;            // 0 = server order, 1 = price per unit, 2 = ME stock
    private boolean sortDesc = true;
    private int fadeMode = -1;
    private String shopAnimKey = "";
    private final java.util.Map<Integer, AbsoluteLayout> shopCards =
            new java.util.HashMap<>();
    private final java.util.Map<Integer, GradientDrawable> shopCardBgs =
            new java.util.HashMap<>();
    private String adminPendingKey;
    private long adminPendingAt;
    private String removePendingKey;
    private long removePendingAt;
    private String pickerAnimKey = "";
    private int pickerPage;
    private int pickerSource;         // 0 = ME network, 1 = player inventory
    private int autoTierIndex;        // 0 = none, detected era index + 1
    private long lastWheelAt;
    private boolean pickerHovered;
    private boolean qtyHovered;
    private boolean shopHovered;
    private Runnable pendingSearch;
    private String shopQuery = "";
    private long filterMinPrice;
    private long filterMaxPrice;
    private long filterMinStock;
    private long filterMaxStock;
    private boolean showOffline;
    private EditText filterMinField;
    private EditText filterMaxField;
    private EditText filterStockMinField;
    private EditText filterStockMaxField;
    private EditText shopSearchField;
    private String pickerQuery = "";
    private ItemStack pickerItem = ItemStack.EMPTY;
    private int newTierIndex;

    private AbsoluteLayout rightHost;
    private LinearLayout shopList;
    private LinearLayout ownList;
    private TextView ownPageView;
    private int ownPage;
    private LinearLayout pickerGrid;
    private EditText qtyField;
    private boolean qtyUpdating;
    private boolean buyPending;
    private TextView totalView;
    private TextView balanceView;
    private TextView statusView;
    private TextView shopPageView;
    private TextView pickerPageView;
    private TextView pickerNameView;
    private ItemSurface pickerIconSurface;
    private TextView pickerStockView;
    private AbsoluteLayout noticeBar;
    private TextView noticeText;
    private long noticeShownAt;
    private AbsoluteLayout panelRoot;
    private AbsoluteLayout purchasePopup;
    private EditText priceField;
    private AbsoluteLayout editorTierButton;
    private TextView editorTierLabelView;

    /* buy orders (скупка) */
    private String buyQuery = "";
    private int buyPage;
    private long selectedBuyId = -1L;
    private int sellQty = 1;
    private boolean sellPending;
    private boolean buyHovered;
    private boolean sellQtyUpdating;
    private EditText buySearchField;
    private EditText buyPriceField;
    private EditText buyQtyField;
    private EditText buyEditPriceField;
    private EditText buyEditQtyField;
    private EditText sellQtyField;
    private AbsoluteLayout buyTierButton;
    private TextView buyTierLabelView;
    private int buyTierIndex;
    private int buyAutoTierIndex;
    private LinearLayout buyList;
    private TextView buyPageView;
    private TextView sellTotalView;
    private TextView sellStatusView;
    private String buyRemoveKey;
    private long buyRemoveAt;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             icyllis.modernui.util.DataSet saved) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        ClientTerminalData.addListener(refresh);
        ClientPickerData.addListener(pickerRefresh);
        ClientNoticeData.addListener(noticeRefresh);
        ClientPurchasePopup.addListener(purchaseRefresh);
        MuiModApi.addOnWindowResizeListener(resize);
        MuiModApi.addOnScrollListener(wheel);
    }

    @Override
    public void onStop() {
        ClientTerminalData.removeListener(refresh);
        ClientPickerData.removeListener(pickerRefresh);
        ClientNoticeData.removeListener(noticeRefresh);
        ClientPurchasePopup.removeListener(purchaseRefresh);
        MuiModApi.removeOnWindowResizeListener(resize);
        MuiModApi.removeOnScrollListener(wheel);
        super.onStop();
    }

    private S2COpenTerminalPacket data() {
        return ClientTerminalData.get();
    }

    /* ---------------------------------------------------------------- frame */

    private void rebuild() {
        if (root == null || ctx == null) {
            return;
        }
        TerminalLang.reload();
        root.removeAllViews();

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels > 0 ? dm.widthPixels : Minecraft.getInstance().getWindow().getWidth();
        int vh = dm.heightPixels > 0 ? dm.heightPixels : Minecraft.getInstance().getWindow().getHeight();
        this.s = Math.min(vw / DW, vh / DH) * TerminalPrefs.uiScale();
        // Keep a 16 px safety margin on every side so a resized window never clips the panel.
        this.s = Math.min(this.s, Math.min(vw / (PW + 32F), vh / (PH + 32F)));
        if (s <= 0F) {
            s = 1F;
        }
        this.fontScale = TerminalPrefs.fontScale();

        root.setBackground(EcoUi.solid(0x9903070C, 0F));
        root.setOnClickListener(v -> close());

        // The canvas fills the real window; the panel is centred by layout, not by a fixed
        // 1920×1080 artboard offset — that was what ran off-screen on smaller windows.
        canvas = new FrameLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        AbsoluteLayout panel = panelView();
        panelRoot = panel;
        canvas.addView(panel, new FrameLayout.LayoutParams(d(PW), d(PH), Gravity.CENTER));

        tooltip = new TooltipSurface(ctx);
        tooltip.setVisibility(View.GONE);
        canvas.addView(tooltip, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildHeader(panel);
        buildLeft(panel);
        buildCenter(panel);
        buildFooter(panel);
        buildNotice(panel);
        applyOpacity(panel, TerminalPrefs.opacity());
        if (fadeMode < 0) {
            fadeMode = mode;
            EcoAnim.fadeIn(panel, 160L);
        }
        // the catalog refresh after a purchase rebuilds the panel: restore the popup on top
        ClientPurchasePopup.Purchase purchase = ClientPurchasePopup.get();
        if (purchase != null) showPurchase(purchase);
    }

    private AbsoluteLayout panelView() {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        view.setBackground(EcoUi.gradient(0xFF21428F, 0xFF13264E, d(31.5F)));
        view.setOnClickListener(v -> { });
        AbsoluteLayout fill = new AbsoluteLayout(ctx);
        fill.setBackground(EcoUi.solid(0xFF030D1D, d(30.5F)));
        view.addView(fill, new AbsoluteLayout.LayoutParams(d(PW) - d(2F), d(PH) - d(2F), d(1F), d(1F)));
        return view;
    }

    private void buildHeader(AbsoluteLayout panel) {
        S2COpenTerminalPacket data = data();
        label(panel, "ТОРГОВЫЙ ТЕРМИНАЛ", 30F, TEXT, TerminalFonts.bold(), PAD, 4F, 800F, 52F);
        String owner = data == null || data.owner().isBlank() ? "—" : data.owner();
        label(panel, tr("КОНСОЛЬ · ") + owner.toUpperCase(Locale.ROOT), 13F, MUTED,
                TerminalFonts.condensed(), PAD, 56F, 800F, 24F);

        boolean online = data != null && data.meOnline();
        statusPill(panel, online, 1216F, 150F);
        walletCard(panel, data == null ? 0L : data().balance(), 1384F, 16F, 264F, 54F);

        AbsoluteLayout close = button("×", 40F, 40F, false);
        close.setOnClickListener(v -> close());
        panel.addView(close, at(40F, 40F, PW - PAD - 40F, 22F));
    }

    private void buildLeft(AbsoluteLayout panel) {
        String[] labels = {"Витрина", "Скупка", "Мои лоты"};
        String[] icons = {"ph_storefront", "ph_cart", "ph_star"};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            AbsoluteLayout tab = tab(tr(labels[i]), icons[i], i == mode);
            tab.setOnClickListener(v -> {
                EcoSounds.click();
                mode = index;
                selectedRow = -1;
                rebuild();
            });
            panel.addView(tab, at(LEFT_W, 64F, LEFT_X, TOP + i * 70F));
        }

        float y = TOP + 3 * 70F + 12F;
        View rule = new View(ctx);
        rule.setBackground(EcoUi.solid(CARD_EDGE, 0F));
        panel.addView(rule, at(LEFT_W - 32F, 1F, LEFT_X + 16F, y));

        y += 18F;

        if (mode == 0) {
            EditText search = field(shopQuery, LEFT_W, 44F, "Поиск предмета...");
            shopSearchField = search;
            search.setPadding(d(40F), 0, d(12F), 0);
            search.addTextChangedListener(simpleWatcher(value -> {
                shopQuery = value;
                shopPage = 0;
                refreshShopRows();
            }));
            panel.addView(search, at(LEFT_W, 44F, LEFT_X, y));
            panel.addView(icon("ph_search_m", 18F), at(18F, 18F, LEFT_X + 13F, y + 13F));
            attachSearchHelp(search);

            label(panel, tr("Цена"), 10F, MUTED, TerminalFonts.condensed(),
                    LEFT_X, y + 56F, 160F, 18F);

            filterMinField = field(filterMinPrice > 0L ? GluonMath.formatPlain(filterMinPrice) : "",
                    128F, 40F, "От");
            filterMinField.addTextChangedListener(simpleWatcher(value -> {
                filterMinPrice = parse(value);
                shopPage = 0;
                refreshShopRows();
            }));
            panel.addView(filterMinField, at(128F, 40F, LEFT_X, y + 78F));

            filterMaxField = field(filterMaxPrice > 0L ? GluonMath.formatPlain(filterMaxPrice) : "",
                    128F, 40F, "До");
            filterMaxField.addTextChangedListener(simpleWatcher(value -> {
                filterMaxPrice = parse(value);
                shopPage = 0;
                refreshShopRows();
            }));
            panel.addView(filterMaxField, at(128F, 40F, LEFT_X + 144F, y + 78F));

            label(panel, tr("Количество"), 10F, MUTED, TerminalFonts.condensed(),
                    LEFT_X, y + 132F, 200F, 18F);

            filterStockMinField = field(filterMinStock > 0L ? Long.toString(filterMinStock) : "",
                    128F, 40F, "От");
            filterStockMinField.addTextChangedListener(simpleWatcher(value -> {
                filterMinStock = parseStock(value);
                shopPage = 0;
                refreshShopRows();
            }));
            panel.addView(filterStockMinField, at(128F, 40F, LEFT_X, y + 154F));

            filterStockMaxField = field(filterMaxStock > 0L ? Long.toString(filterMaxStock) : "",
                    128F, 40F, "До");
            filterStockMaxField.addTextChangedListener(simpleWatcher(value -> {
                filterMaxStock = parseStock(value);
                shopPage = 0;
                refreshShopRows();
            }));
            panel.addView(filterStockMaxField, at(128F, 40F, LEFT_X + 144F, y + 154F));

            CheckBox offline = new CheckBox(ctx);
            offline.setChecked(showOffline);
            offline.setText(tr("Показывать офлайн"));
            offline.setTextColor(MUTED);
            offline.setTextSize(Math.max(1F,
                    12F * s * fontScale * TEXT_SCALE * TerminalFonts.sizeScale()));
            offline.setTypeface(TerminalFonts.body());
            offline.setOnCheckedChangeListener((button, checked) -> {
                showOffline = checked;
                shopPage = 0;
                refreshShopRows();
            });
            panel.addView(offline, at(LEFT_W, 34F, LEFT_X, y + 208F));

            AbsoluteLayout reset = iconButton("ph_reset_m", tr("Сбросить"), LEFT_W, 44F);
            reset.setOnClickListener(v -> {
                EcoSounds.click();
                filterMinPrice = 0L;
                filterMaxPrice = 0L;
                filterMinStock = 0L;
                filterMaxStock = 0L;
                shopQuery = "";
                if (shopSearchField != null) shopSearchField.setText("");
                if (filterMinField != null) filterMinField.setText("");
                if (filterMaxField != null) filterMaxField.setText("");
                if (filterStockMinField != null) filterStockMinField.setText("");
                if (filterStockMaxField != null) filterStockMaxField.setText("");
                shopPage = 0;
                refreshShopRows();
            });
            panel.addView(reset, at(LEFT_W, 44F, LEFT_X, y + 252F));
        } else if (mode == 1) {
            EditText search = field(buyQuery, LEFT_W, 44F, "Поиск заявки...");
            buySearchField = search;
            search.setPadding(d(40F), 0, d(12F), 0);
            search.addTextChangedListener(simpleWatcher(value -> {
                buyQuery = value;
                buyPage = 0;
                refreshBuyRows();
            }));
            panel.addView(search, at(LEFT_W, 44F, LEFT_X, y));
            panel.addView(icon("ph_search_m", 18F), at(18F, 18F, LEFT_X + 13F, y + 13F));

            CheckBox offline = new CheckBox(ctx);
            offline.setChecked(showOffline);
            offline.setText(tr("Показывать офлайн"));
            offline.setTextColor(MUTED);
            offline.setTextSize(Math.max(1F,
                    12F * s * fontScale * TEXT_SCALE * TerminalFonts.sizeScale()));
            offline.setTypeface(TerminalFonts.body());
            offline.setOnCheckedChangeListener((button, checked) -> {
                showOffline = checked;
                buyPage = 0;
                refreshBuyRows();
            });
            panel.addView(offline, at(LEFT_W, 34F, LEFT_X, y + 56F));

            AbsoluteLayout reset = iconButton("ph_reset_m", tr("Сбросить"), LEFT_W, 44F);
            reset.setOnClickListener(v -> {
                EcoSounds.click();
                buyQuery = "";
                if (buySearchField != null) buySearchField.setText("");
                buyPage = 0;
                refreshBuyRows();
            });
            panel.addView(reset, at(LEFT_W, 44F, LEFT_X, y + 100F));
        }

        boolean mine = data() != null && data().canEdit();
        int lots = data() == null ? 0 : (mine ? ownLots().size() : consoleLots().size());
        boolean online = data() != null && data().meOnline();
        int types = data() == null ? 0 : data().meTypes();
        int myTier = data() == null ? -1 : data().playerTier();

        // Compact "my tier" card, bottom aligned with the market list.
        float cardY = BOTTOM - 10F - 240F;
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(16F), d(1F), 0xFF1B3466));

        card.addView(text(tr("МОЙ ТИР"), 10F, MUTED, TerminalFonts.condensed()),
                at(LEFT_W - 32F, 16F, 16F, 18F));
        View statusDot = new View(ctx);
        statusDot.setBackground(EcoUi.solid(online ? SUCCESS : DANGER, d(4F)));
        card.addView(statusDot, at(8F, 8F, LEFT_W - 92F, 20F));
        card.addView(text(online ? tr("В СЕТИ") : tr("ОФЛАЙН"), 9F,
                online ? SUCCESS : DANGER, TerminalFonts.condensed()),
                at(98F, 18F, LEFT_W - 80F, 17F));

        card.addView(text(myTier < 0 ? "—" : TradeTiers.name(myTier), 30F,
                tierColorIndex(myTier), TerminalFonts.bold()), at(LEFT_W - 32F, 42F, 16F, 40F));
        card.addView(text(tr("Открывает больше товаров"), 10F, MUTED, TerminalFonts.body()),
                at(LEFT_W - 32F, 18F, 16F, 90F));

        View d2 = new View(ctx);
        d2.setBackground(EcoUi.solid(CARD_EDGE, 0F));
        card.addView(d2, at(LEFT_W - 32F, 1F, 16F, 118F));

        card.addView(text(tr("ЛОТОВ"), 9F, MUTED, TerminalFonts.condensed()),
                at(120F, 16F, 16F, 132F));
        card.addView(text(lots + (mine ? " / " + data().maxLots() : ""), 16F, TEXT,
                TerminalFonts.condensed()), at(120F, 22F, 16F, 148F));

        card.addView(text(tr("В МЭ"), 9F, MUTED, TerminalFonts.condensed()),
                at(120F, 16F, 16F, 180F));
        card.addView(text(mine ? formatCount(types) + tr(" типов") : "—", 16F, NUMBERS,
                TerminalFonts.condensed()), at(120F, 22F, 16F, 196F));

        panel.addView(card, at(LEFT_W, 240F, LEFT_X, cardY));
    }

    /** A left-column tab: icon + label, filled when active. */
    private AbsoluteLayout tab(String label, String icon, boolean active) {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        GradientDrawable bg = EcoUi.solid(active ? ACCENT : 0xFF071228, d(12F));
        bg.setStroke(Math.max(1, d(1F)), active ? ACCENT : CARD_EDGE);
        view.setBackground(bg);
        view.addView(icon(icon + (active ? "_w" : "_m"), 22F), at(22F, 22F, 18F, 21F));
        TextView tv = text(label, 15F, active ? TEXT : NUMBERS, TerminalFonts.bold());
        tv.setGravity(Gravity.CENTER_VERTICAL);
        view.addView(tv, at(LEFT_W - 52F, 26F, 50F, 19F));
        return view;
    }

    /** Outlined button with a leading icon, both visually centred. */
    private AbsoluteLayout iconButton(String iconName, String label, float w, float h) {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        GradientDrawable bg = EcoUi.solid(0xFF041332, d(11F));
        bg.setStroke(Math.max(1, d(1F)), 0xFF06183B);
        view.setBackground(bg);
        float iconSize = 18F;
        float textW = 106F;
        float x = Math.max(10F, (w - iconSize - 10F - textW) / 2F);
        view.addView(icon(iconName, iconSize), at(iconSize, iconSize, x, (h - iconSize) / 2F));
        TextView tv = text(label, 14F, NUMBERS, TerminalFonts.bold());
        tv.setGravity(Gravity.CENTER_VERTICAL);
        view.addView(tv, at(textW, h, x + iconSize + 10F, 0F));
        return view;
    }

    /** PNG icon from the mod's own assets, loaded once and shared. */
    /** EMI-style search hint, shown while the cursor is over a search field. */
    private void attachSearchHelp(View field) {
        field.setOnHoverListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_HOVER_ENTER) {
                tooltip.setText(java.util.List.of(
                        Component.literal(tr("Поиск по названию"))
                                .withStyle(net.minecraft.ChatFormatting.BOLD),
                        Component.literal(tr("@ — мод (@ae2)")),
                        Component.literal(tr("# — теги и тултипы (#ores, #looting)")),
                        Component.literal(tr("* — идентификатор (*ячейка)"))));
            } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
                tooltip.setStack(ItemStack.EMPTY);
            }
            return false;
        });
    }

    private View icon(String name, float size) {
        View view = new View(ctx);
        view.setBackground(iconDrawable(name));
        return view;
    }

    private static final java.util.Map<String, Drawable> ICONS = new java.util.HashMap<>();

    private Drawable iconDrawable(String name) {
        return ICONS.computeIfAbsent(name, key -> {
            try (InputStream in = TerminalFragment.class.getResourceAsStream(
                    "/assets/coint_economy/textures/gui/icons/" + key + ".png")) {
                if (in != null) {
                    return new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
                }
            } catch (Throwable ignored) {
            }
            return EcoUi.solid(MUTED, d(6F));
        });
    }

    private void buildCenter(AbsoluteLayout panel) {
        switch (mode) {
            case 1 -> buildBuyRequests(panel);
            case 2 -> buildMyLots(panel);
            default -> buildMarket(panel);
        }
        buildRight(panel);
    }

    /* --------------------------------------------------------------- market */

    private void buildMarket(AbsoluteLayout panel) {
        label(panel, "ВИТРИНА СЕТИ", 14F, MUTED, TerminalFonts.condensed(),
                CENTER_X, TOP, 300F, 30F);

        shopPageView = pager(panel, CENTER_X + (CENTER_W - 200F) / 2F, BOTTOM - 48F, 200F, 38F,
                () -> {
                    shopPage = Math.max(0, shopPage - 1);
                    refreshShopRows();
                },
                () -> {
                    shopPage++;
                    refreshShopRows();
                });

        AbsoluteLayout refreshButton = button("ОБНОВИТЬ", 140F, 34F, false);
        refreshButton.setOnClickListener(v -> {
            S2COpenTerminalPacket data = data();
            if (data != null) {
                TerminalOfferPacket.refresh(data.selfPos());
            }
        });
        panel.addView(refreshButton, at(140F, 34F, CENTER_X + 900F, TOP - 2F));

        // Column headers, so the row grid reads as a table instead of loose cards.
        label(panel, tr("ТОВАР"), 10F, MUTED, TerminalFonts.condensed(),
                CENTER_X + 14F, TOP + 34F, 400F, 18F);
        sortableHeader(panel, tr("ЦЕНА ЗА ШТ"), 1, 430F, 150F);
        sortableHeader(panel, tr("В МЭ"), 2, 596F, 120F);
        label(panel, tr("ПРОДАВЕЦ"), 10F, MUTED, TerminalFonts.condensed(),
                CENTER_X + 742F, TOP + 34F, 150F, 18F);
        columnHeader(panel, tr("СТАТУС"), 896F, 130F);

        shopList = EcoUi.vbox(ctx);
        shopList.setOnHoverListener((v, event) -> {
            shopHovered = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            return false;
        });
        panel.addView(shopList, at(CENTER_W, BOTTOM - 52F - (TOP + 58F), CENTER_X, TOP + 58F));
        refreshShopRows();
    }

    private void refreshShopRows() {
        if (shopList == null) {
            return;
        }
        shopList.removeAllViews();
        shopCards.clear();
        shopCardBgs.clear();
        shopHovered = false;
        if (tooltip != null) {
            tooltip.setStack(ItemStack.EMPTY);
        }
        List<CatalogEntry> entries = entries();
        List<CatalogEntry> matches = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        int hiddenOffline = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (!showOffline && entries.get(i).offline()) {
                hiddenOffline++;
                continue;
            }
            if (matches(entries.get(i), shopQuery)) {
                matches.add(entries.get(i));
                indices.add(i);
            }
        }
        boolean filtered = !shopQuery.isBlank() || filterMinPrice > 0L
                || filterMaxPrice > 0L || filterMinStock > 0L || filterMaxStock > 0L;
        if (sortField != 0 && matches.size() > 1) {
            List<CatalogEntry> base = matches;
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < base.size(); i++) {
                order.add(i);
            }
            Comparator<Integer> cmp = sortField == 1
                    ? Comparator.comparingLong((Integer i) -> base.get(i).price())
                    : Comparator.comparingLong((Integer i) -> base.get(i).stock());
            if (sortDesc) {
                cmp = cmp.reversed();
            }
            order.sort(cmp);
            List<CatalogEntry> sortedMatches = new ArrayList<>(order.size());
            List<Integer> sortedIndices = new ArrayList<>(order.size());
            for (int position : order) {
                sortedMatches.add(base.get(position));
                sortedIndices.add(indices.get(position));
            }
            matches = sortedMatches;
            indices = sortedIndices;
        }
        int pages = Math.max(1, (matches.size() + SHOP_PAGE_SIZE - 1) / SHOP_PAGE_SIZE);
        shopPage = Math.max(0, Math.min(shopPage, pages - 1));
        int from = shopPage * SHOP_PAGE_SIZE;
        int to = Math.min(matches.size(), from + SHOP_PAGE_SIZE);
        // Keep the purchase panel in sync with what is actually on screen: if the selection
        // is not on this page, move it to the first visible (preferably someone else's) lot.
        boolean visibleSelection = false;
        for (int i = from; i < to; i++) {
            if (indices.get(i) == selectedRow) {
                visibleSelection = true;
                break;
            }
        }
        boolean selectionChanged = false;
        if (!visibleSelection && to > from) {
            int pick = from;
            for (int i = from; i < to; i++) {
                if (!matches.get(i).own()) {
                    pick = i;
                    break;
                }
            }
            selectedRow = indices.get(pick);
            qty = 1;
            selectionChanged = true;
        } else if (matches.isEmpty() && selectedRow >= 0) {
            selectedRow = -1;
            selectionChanged = true;
        }
        for (int i = from; i < to; i++) {
            shopList.addView(shopRow(matches.get(i), indices.get(i)), new LinearLayout.LayoutParams(
                    d(CENTER_W), d(90F)));
        }
        if (matches.isEmpty()) {
            String message;
            if (hiddenOffline > 0 && shopQuery.isBlank()) {
                message = tr("Все подходящие лоты офлайн.\nВключи «Показывать офлайн».");
            } else if (filtered) {
                message = tr("Ничего не найдено.\nПопробуй изменить фильтры или запрос.");
            } else {
                message = tr("На витрине пока нет лотов.\n"
                        + "Выстави товар во вкладке «Мои лоты».");
            }
            shopList.addView(emptyState(message), new LinearLayout.LayoutParams(
                    d(CENTER_W), d(200F)));
        }
        if (shopPageView != null) {
            shopPageView.setText((shopPage + 1) + " / " + pages);
        }
        // The right card must never describe a different lot than the one outlined in the list.
        if (selectionChanged && rightHost != null) {
            fillRight();
        }
        animateShop(to - from);
    }

    private View shopRow(CatalogEntry entry, int index) {
        AbsoluteLayout row = new AbsoluteLayout(ctx);
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        boolean active = index == selectedRow;
        card.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(14F), d(active ? 2F : 1F),
                active ? frameColor(entry) : CARD_EDGE));
        card.setOnClickListener(v -> selectLot(index));
        card.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            shopHovered = in;
            if (in) {
                tooltip.setStack(entry.item(), Component.literal(tr("Цена: ")
                        + money(entry.price()) + " G"));
            } else {
                tooltip.setStack(ItemStack.EMPTY);
            }
            return false;
        });

        card.addView(iconBox(entry.item(), 56F), at(56F, 56F, 14F, 16F));
        TextView rowName = text(ItemNames.display(entry.item()), 19F, TEXT,
                TerminalFonts.bold());
        rowName.setSingleLine(true);
        rowName.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(rowName, at(330F, 26F, 84F, 12F));
        card.addView(tierChip(entry.tier(), 80F), at(80F, 22F, 84F, 44F));

        TextView price = text(money(entry.price()) + " G", 22F, GOLD, TerminalFonts.condensed());
        price.setGravity(Gravity.CENTER);
        card.addView(price, at(150F, 38F, 430F, 24F));

        TextView stockView = text(formatCount(entry.stock()), 20F, NUMBERS,
                TerminalFonts.condensed());
        stockView.setGravity(Gravity.CENTER);
        card.addView(stockView, at(120F, 38F, 596F, 24F));

        View sellerDot = new View(ctx);
        sellerDot.setBackground(EcoUi.solid(entry.offline() ? DANGER : SUCCESS, d(4F)));
        card.addView(sellerDot, at(8F, 8F, 730F, 40F));
        TextView sellerView = text(entry.seller().isBlank() ? "—" : entry.seller(), 13F, MUTED,
                TerminalFonts.body());
        sellerView.setSingleLine(true);
        sellerView.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(sellerView, at(146F, 22F, 742F, 33F));

        card.addView(badge(rowStatus(entry), statusColor(entry), 130F), at(130F, 28F, 896F, 30F));

        shopCards.put(index, card);
        if (card.getBackground() instanceof GradientDrawable background) {
            shopCardBgs.put(index, background);
        }

        row.addView(card, at(CENTER_W, 88F, 0F, 0F));
        return row;
    }

    /** Only the border and the right card change — rows are not rebuilt, icons do not flash. */
    private void selectLot(int index) {
        EcoSounds.click();
        selectedRow = index;
        qty = 1;
        for (var entry : shopCards.entrySet()) {
            GradientDrawable background = shopCardBgs.get(entry.getKey());
            if (background == null) {
                continue;
            }
            boolean active = entry.getKey() == selectedRow;
            background.setStroke(Math.max(1, d(active ? 2F : 1F)),
                    active ? frameColor(entry.getKey()) : CARD_EDGE);
            entry.getValue().invalidate();
        }
        fillRight();
    }

    /* ------------------------------------------------------------- my lots */

    private void buildMyLots(AbsoluteLayout panel) {
        S2COpenTerminalPacket data = data();
        if (data != null && !data.canEdit() && data.admin()) {
            buildModeration(panel, data);
            return;
        }
        if (data == null || !data.canEdit()) {
            label(panel, "МОИ ЛОТЫ", 14F, MUTED, TerminalFonts.condensed(),
                    CENTER_X, TOP, 400F, 30F);
            AbsoluteLayout notice = new AbsoluteLayout(ctx);
            notice.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(16F), d(1F), CARD_EDGE));
            notice.addView(text("Это чужой терминал.", 24F, TEXT, TerminalFonts.bold()),
                    at(CENTER_W - 48F, 44F, 24F, 30F));
            notice.addView(text("Лоты настраиваются только на своей консоли. "
                            + "Поставь терминал у себя и подключи его к МЭ.",
                    16F, MUTED, TerminalFonts.body()), at(CENTER_W - 48F, 120F, 24F, 60F));
            panel.addView(notice, at(CENTER_W, 250F, CENTER_X, TOP + 34F));
            return;
        }

        label(panel, "НОВЫЙ ЛОТ", 14F, MUTED, TerminalFonts.condensed(),
                CENTER_X, TOP, 400F, 30F);

        AbsoluteLayout editor = new AbsoluteLayout(ctx);
        editor.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(16F), d(1F), CARD_EDGE));
        panel.addView(editor, at(CENTER_W, 404F, CENTER_X, TOP + 34F));

        EditText pickerSearch = field(pickerQuery, 300F, 40F, "Поиск предмета");
        attachSearchHelp(pickerSearch);
        pickerSearch.addTextChangedListener(simpleWatcher(value -> {
            pickerQuery = value;
            pickerPage = 0;
            if (pendingSearch != null) {
                root.removeCallbacks(pendingSearch);
            }
            pendingSearch = () -> requestPicker(0);
            root.postDelayed(pendingSearch, 180L);
        }));
        editor.addView(pickerSearch, at(300F, 40F, 16F, 12F));

        AbsoluteLayout fromMe = button("ИЗ МЭ", 104F, 40F, pickerSource == 0);
        fromMe.setOnClickListener(v -> {
            pickerSource = 0;
            pickerItem = ItemStack.EMPTY;
            autoTierIndex = 0;
            pickerPage = 0;
            rebuild();
        });
        editor.addView(fromMe, at(104F, 40F, 324F, 12F));

        AbsoluteLayout fromInv = button("ИЗ ИНВ", 112F, 40F, pickerSource == 1);
        fromInv.setOnClickListener(v -> {
            pickerSource = 1;
            pickerItem = ItemStack.EMPTY;
            autoTierIndex = 0;
            pickerPage = 0;
            rebuild();
        });
        editor.addView(fromInv, at(112F, 40F, 436F, 12F));

        pickerGrid = new LinearLayout(ctx);
        pickerGrid.setOrientation(LinearLayout.VERTICAL);
        editor.addView(pickerGrid, at(520F, 280F, 16F, 62F));
        requestPicker(pickerPage);
        refreshPicker();

        pickerPageView = pager(editor, 16F, 348F, 200F,
                () -> requestPicker(pickerPage - 1),
                () -> requestPicker(pickerPage + 1));
        pickerPageView.setText(tr("СТР ") + (pickerPage + 1) + " / 1");

        // selected item: one live surface, retargeted on every pick
        AbsoluteLayout selectedIcon = new AbsoluteLayout(ctx);
        selectedIcon.setBackground(EcoUi.solid(INNER, d(10F)));
        pickerIconSurface = new ItemSurface(ctx, pickerItem);
        selectedIcon.addView(pickerIconSurface, at(54F, 54F, 5F, 5F));
        editor.addView(selectedIcon, at(64F, 64F, 560F, 62F));
        pickerNameView = text("Предмет не выбран", 20F, MUTED, TerminalFonts.bold());
        pickerNameView.setSingleLine(true);
        pickerNameView.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        editor.addView(pickerNameView, at(380F, 36F, 636F, 54F));
        pickerStockView = text(pickerStockLine(), 13F, NUMBERS, TerminalFonts.body());
        editor.addView(pickerStockView, at(380F, 24F, 636F, 92F));

        editor.addView(text("ЦЕНА ЗА 1 ШТ, ГЛЮОНЫ", 11F, MUTED, TerminalFonts.condensed()),
                at(224F, 18F, 560F, 122F));
        priceField = field("", 224F, 46F, "0.05");
        editor.addView(priceField, at(224F, 46F, 560F, 142F));

        editor.addView(text("МАКС ЗА СДЕЛКУ", 11F, MUTED, TerminalFonts.condensed()),
                at(224F, 18F, 800F, 122F));
        EditText limit = field("64", 224F, 46F, "64");
        editor.addView(limit, at(224F, 46F, 800F, 142F));

        AbsoluteLayout tier = button(tr("ТИР: ") + tierLabel(currentTier()), 224F, 46F, false);
        editorTierButton = tier;
        editorTierLabelView = (TextView) tier.getChildAt(0);
        styleTierButton(tier, currentTier());
        tierClick(tier,
                () -> {
                    newTierIndex = nextTierIndex(1);
                    applyEditorTier();
                },
                () -> {
                    newTierIndex = nextTierIndex(-1);
                    applyEditorTier();
                });
        editor.addView(tier, at(224F, 46F, 560F, 200F));

        AbsoluteLayout publish = button("ОПУБЛИКОВАТЬ ЛОТ", 464F, 50F, true);
        publish.setOnClickListener(v -> {
            if (pickerItem.isEmpty()) {
                return;
            }
            long unitPrice = parse(priceField.getText().toString());
            long min = publicMinPriceOf(pickerItem);
            if (min > 0L && unitPrice < min) {
                minPriceNotice(min);
                return;
            }
            int cap = (int) Math.max(1L, Math.min(65_536L, parseLimit(limit.getText().toString())));
            TerminalOfferPacket.add(data.selfPos(), pickerItem, unitPrice, currentTier(), cap,
                    pickerSource);
        });
        editor.addView(publish, at(464F, 50F, 560F, 258F));

        editor.addView(text("Тир подставляется по предмету автоматически. "
                        + "ЛКМ — эпоха вперёд, ПКМ — назад, если нужно поправить.",
                12F, MUTED, TerminalFonts.body()), at(464F, 44F, 560F, 314F));

        label(panel, "МОИ ЛОТЫ", 14F, MUTED, TerminalFonts.condensed(),
                CENTER_X, 558F, 260F, 30F);
        long soldOut = ownLots().stream().filter(entry -> entry.stock() <= 0L).count();
        if (soldOut > 0L) {
            panel.addView(text(soldOut + " без товара", 11F, DANGER, TerminalFonts.condensed()),
                    at(160F, 22F, CENTER_X + 290F, 558F));
        }

        ownPageView = pager(panel, CENTER_X + CENTER_W - 200F, 558F, 200F,
                () -> {
                    ownPage = Math.max(0, ownPage - 1);
                    refreshOwnRows();
                },
                () -> {
                    ownPage++;
                    refreshOwnRows();
                });

        ownList = EcoUi.vbox(ctx);
        panel.addView(ownList, at(CENTER_W, BOTTOM - 10F - 592F, CENTER_X, 592F));
        refreshOwnRows();
    }

    private void refreshOwnRows() {
        if (ownList == null) {
            return;
        }
        ownList.removeAllViews();
        List<CatalogEntry> own = ownLots();
        int pages = Math.max(1, (own.size() + OWN_PAGE_SIZE - 1) / OWN_PAGE_SIZE);
        ownPage = Math.max(0, Math.min(ownPage, pages - 1));
        int from = ownPage * OWN_PAGE_SIZE;
        int to = Math.min(own.size(), from + OWN_PAGE_SIZE);
        for (int i = from; i < to; i++) {
            ownList.addView(ownRow(own.get(i)),
                    new LinearLayout.LayoutParams(d(CENTER_W), d(66F)));
        }
        if (own.isEmpty()) {
            ownList.addView(emptyState("Лотов нет. Выбери предмет выше и задай цену."),
                    new LinearLayout.LayoutParams(d(CENTER_W), d(120F)));
        }
        if (ownPageView != null) {
            ownPageView.setText((ownPage + 1) + " / " + pages);
        }

    }

    /** OP moderation: the console is foreign, so only lot removal is offered. */
    private void buildModeration(AbsoluteLayout panel, S2COpenTerminalPacket data) {
        label(panel, "МОДЕРАЦИЯ ЛОТОВ", 14F, WARN, TerminalFonts.condensed(),
                CENTER_X, TOP, 500F, 30F);
        String owner = data.owner().isBlank() ? "—" : data.owner();
        panel.addView(text("Консоль " + owner + " · можно только снимать лоты.", 12F, MUTED,
                TerminalFonts.body()), at(CENTER_W - 420F, 22F, CENTER_X, TOP + 34F));

        ownPageView = pager(panel, CENTER_X + CENTER_W - 200F, TOP - 2F, 200F,
                () -> {
                    ownPage = Math.max(0, ownPage - 1);
                    refreshModerationRows();
                },
                () -> {
                    ownPage++;
                    refreshModerationRows();
                });

        ownList = EcoUi.vbox(ctx);
        panel.addView(ownList, at(CENTER_W, BOTTOM - 10F - (TOP + 66F), CENTER_X, TOP + 66F));
        refreshModerationRows();
    }

    private List<CatalogEntry> consoleLots() {
        S2COpenTerminalPacket data = data();
        if (data == null) {
            return List.of();
        }
        List<CatalogEntry> lots = new ArrayList<>();
        for (CatalogEntry entry : entries()) {
            if (entry.here()) {
                lots.add(entry);
            }
        }
        return lots;
    }

    private void refreshModerationRows() {
        if (ownList == null) {
            return;
        }
        ownList.removeAllViews();
        List<CatalogEntry> lots = consoleLots();
        int pages = Math.max(1, (lots.size() + MOD_PAGE_SIZE - 1) / MOD_PAGE_SIZE);
        ownPage = Math.max(0, Math.min(ownPage, pages - 1));
        int from = ownPage * MOD_PAGE_SIZE;
        int to = Math.min(lots.size(), from + MOD_PAGE_SIZE);
        for (int i = from; i < to; i++) {
            ownList.addView(moderationRow(lots.get(i)),
                    new LinearLayout.LayoutParams(d(CENTER_W), d(88F)));
        }
        if (lots.isEmpty()) {
            ownList.addView(emptyState("На этой консоли нет лотов."),
                    new LinearLayout.LayoutParams(d(CENTER_W), d(120F)));
        }
        if (ownPageView != null) {
            ownPageView.setText((ownPage + 1) + " / " + pages);
        }
    }

    private View moderationRow(CatalogEntry entry) {
        AbsoluteLayout row = new AbsoluteLayout(ctx);
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(14F), d(1F), CARD_EDGE));

        card.addView(iconBox(entry.item(), 56F), at(56F, 56F, 14F, 14F));
        TextView name = text(ItemNames.display(entry.item()), 19F, TEXT, TerminalFonts.bold());
        name.setSingleLine(true);
        name.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(name, at(520F, 26F, 82F, 10F));
        card.addView(text(tr("Цена: ") + money(entry.price()) + " G · " + tierLabel(entry.tier())
                        + " · " + tr("В МЭ: ") + formatCount(entry.stock()),
                12F, NUMBERS, TerminalFonts.body()), at(520F, 22F, 82F, 42F));

        AbsoluteLayout remove = button("СНЕСТИ", 170F, 40F, false);
        TextView label = (TextView) remove.getChildAt(0);
        String key = Long.toString(entry.lotId());
        remove.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (key.equals(adminPendingKey) && now - adminPendingAt < 4000L) {
                adminPendingKey = null;
                TerminalAdminRemovePacket.send(entry.lotId());
                return;
            }
            adminPendingKey = key;
            adminPendingAt = now;
            label.setText("ТОЧНО?");
            label.setTextColor(DANGER);
            root.postDelayed(() -> {
                if (key.equals(adminPendingKey)) {
                    adminPendingKey = null;
                    label.setText("СНЕСТИ");
                    label.setTextColor(NUMBERS);
                }
            }, 4000L);
        });
        card.addView(remove, at(170F, 40F, CENTER_W - 186F, 22F));

        row.addView(card, at(CENTER_W, 80F, 0F, 0F));
        return row;
    }

    private View ownRow(CatalogEntry entry) {
        AbsoluteLayout row = new AbsoluteLayout(ctx);
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(14F), d(1F), CARD_EDGE));
        attachTooltip(card, entry.item(), Component.literal(tr("В МЭ: ")
                + formatCount(entry.stock()) + tr(" шт") + " · " + tierLabel(entry.tier())));

        View accent = new View(ctx);
        accent.setBackground(EcoUi.solid(tierColor(entry.tier()), 0F));
        card.addView(accent, at(4F, 58F, 0F, 0F));

        card.addView(iconBox(entry.item(), 42F), at(42F, 42F, 10F, 8F));
        if (entry.stock() <= 0L) {
            AbsoluteLayout warn = new AbsoluteLayout(ctx);
            warn.setBackground(EcoUi.solid(DANGER, d(9F)));
            TextView bang = text("!", 12F, 0xFF2A0B0B, TerminalFonts.bold());
            bang.setGravity(Gravity.CENTER);
            warn.addView(bang, at(18F, 18F, 0F, 0F));
            card.addView(warn, at(18F, 18F, 46F, 4F));
        }

        TextView ownName = text(ItemNames.display(entry.item()), 16F, TEXT, TerminalFonts.bold());
        ownName.setSingleLine(true);
        ownName.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(ownName, at(360F, 22F, 62F, 4F));
        String state = entry.offline() ? tr("ОФЛАЙН")
                : entry.stock() <= 0L ? tr("НЕТ В МЭ") : tr("АКТИВЕН");
        int stateColor = entry.offline() ? MUTED : entry.stock() <= 0L ? DANGER : SUCCESS;
        card.addView(text(state + " · " + formatCount(entry.stock()) + tr(" шт · ")
                        + tierLabel(entry.tier()), 10F, stateColor, TerminalFonts.body()),
                at(360F, 16F, 62F, 28F));

        EditText price = field(GluonMath.formatPlain(entry.price()), 130F, 32F, tr("цена"));
        card.addView(price, at(130F, 32F, 430F, 12F));

        AbsoluteLayout apply = button("✓", 32F, 32F, false);
        apply.setOnClickListener(v -> {
            long unitPrice = parse(price.getText().toString());
            long min = publicMinPriceOf(entry.item());
            if (min > 0L && unitPrice < min) {
                minPriceNotice(min);
                return;
            }
            TerminalOfferPacket.update(openConsole(), entry.offerIndex(),
                    unitPrice, entry.tier(), entry.limit(), entry.item());
        });
        card.addView(apply, at(32F, 32F, 568F, 12F));

        AbsoluteLayout tier = button(tr("ТИР: ") + tierLabel(entry.tier()), 140F, 32F, false);
        styleTierButton(tier, entry.tier());
        tierClick(tier,
                () -> TerminalOfferPacket.cycleTier(openConsole(), entry.offerIndex(), 1,
                        entry.item()),
                () -> TerminalOfferPacket.cycleTier(openConsole(), entry.offerIndex(), -1,
                        entry.item()));
        card.addView(tier, at(140F, 32F, 606F, 12F));

        AbsoluteLayout remove = button("СНЯТЬ ЛОТ", 150F, 32F, false);
        TextView removeLabel = (TextView) remove.getChildAt(0);
        String key = Long.toString(entry.lotId());
        remove.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (key.equals(removePendingKey) && now - removePendingAt < 4000L) {
                removePendingKey = null;
                TerminalOfferPacket.remove(openConsole(), entry.offerIndex(), entry.item());
                return;
            }
            removePendingKey = key;
            removePendingAt = now;
            removeLabel.setText(tr("ТОЧНО?"));
            removeLabel.setTextColor(DANGER);
            root.postDelayed(() -> {
                if (key.equals(removePendingKey)) {
                    removePendingKey = null;
                    removeLabel.setText(tr("СНЯТЬ ЛОТ"));
                    removeLabel.setTextColor(NUMBERS);
                }
            }, 4000L);
        });
        card.addView(remove, at(150F, 32F, CENTER_W - 166F, 12F));

        row.addView(card, at(CENTER_W, 58F, 0F, 0F));
        return row;
    }

    /* --------------------------------------------------------------- picker */

    private void requestPicker(int page) {
        S2COpenTerminalPacket data = data();
        if (data == null) {
            return;
        }
        pickerPage = Math.max(0, page);
        TerminalPickPacket.request(data.selfPos(), pickerSource, pickerPage, pickerQuery);
    }

    private List<MEContent> pickerSourceRows() {
        S2COpenTerminalPacket data = data();
        S2CPickerPacket packet = ClientPickerData.get();
        if (data == null || packet == null || packet.source() != pickerSource
                || !packet.consolePos().equals(data.selfPos())) {
            return List.of();
        }
        return packet.rows();
    }

    private int pickerPages() {
        S2COpenTerminalPacket data = data();
        S2CPickerPacket packet = ClientPickerData.get();
        if (data == null || packet == null || packet.source() != pickerSource
                || !packet.consolePos().equals(data.selfPos())) {
            return 1;
        }
        return Math.max(1, packet.pages());
    }

    private List<MEContent> filteredPickerRows() {
        List<MEContent> rows = pickerSourceRows();
        String query = pickerQuery.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return rows;
        }
        List<MEContent> result = new ArrayList<>();
        for (MEContent content : rows) {
            if (content != null && !content.item().isEmpty()
                    && com.coint.economy.trade.ItemSearch.matches(content.item(), query,
                    net.minecraft.client.Minecraft.getInstance().player)) {
                result.add(content);
            }
        }
        return result;
    }

    private void refreshPicker() {
        if (pickerGrid == null) {
            return;
        }
        pickerGrid.removeAllViews();
        List<MEContent> rows = filteredPickerRows();
        int pages = pickerPages();
        S2CPickerPacket packet = ClientPickerData.get();
        S2COpenTerminalPacket terminal = data();
        int serverPage = packet != null && terminal != null
                && packet.source() == pickerSource
                && packet.consolePos().equals(terminal.selfPos()) ? packet.page() : pickerPage;
        pickerPage = Math.max(0, Math.min(serverPage, pages - 1));

        for (int rowIndex = 0; rowIndex < PICKER_ROWS; rowIndex++) {
            LinearLayout row = EcoUi.hbox(ctx);
            for (int column = 0; column < PICKER_COLUMNS; column++) {
                int index = rowIndex * PICKER_COLUMNS + column;
                AbsoluteLayout cell = pickerCell(index < rows.size() ? rows.get(index) : null);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        d(PICKER_CELL), d(PICKER_CELL));
                lp.setMargins(0, 0, d(PICKER_GAP), d(PICKER_GAP));
                row.addView(cell, lp);
            }
            pickerGrid.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, d(PICKER_CELL + PICKER_GAP + 4F)));
        }

        animatePicker();
        if (pickerPageView != null) {
            pickerPageView.setText(tr("СТР ") + (pickerPage + 1) + " / " + pages);
        }
        if (pickerNameView != null) {
            pickerNameView.setText(pickerItem.isEmpty()
                    ? tr("Предмет не выбран") : ItemNames.display(pickerItem));
            pickerNameView.setTextColor(pickerItem.isEmpty() ? MUTED : TEXT);
        }
        if (pickerStockView != null) {
            pickerStockView.setText(pickerStockLine());
        }
        if (pickerIconSurface != null) {
            pickerIconSurface.setStack(pickerItem);
            attachTooltip(pickerIconSurface, pickerItem, null);
        }
        if (rows.isEmpty() && pickerSource == 0) {
            String hint = data() != null && data().meOnline()
                    ? "Ничего не найдено" : "МЭ не подключена — подведи кабель";
            pickerGrid.addView(text(hint, 13F, MUTED, TerminalFonts.body()),
                    new LinearLayout.LayoutParams(d(520F), d(40F)));
        }
    }

    private AbsoluteLayout pickerCell(MEContent content) {
        AbsoluteLayout cell = new AbsoluteLayout(ctx);
        boolean hasItem = content != null && !content.item().isEmpty();
        boolean selected = hasItem && !pickerItem.isEmpty()
                && ItemStack.isSameItemSameTags(content.item(), pickerItem);
        GradientDrawable bg = EcoUi.solid(selected ? 0xFF102A4E : INNER, d(10F));
        bg.setStroke(Math.max(1, d(selected ? 2F : 1F)), selected ? 0xFF62D7FF : CARD_EDGE);
        cell.setBackground(bg);

        View.OnHoverListener hover = (v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            pickerHovered = in;
            if (hasItem) {
                if (in) {
                    String where = pickerSource == 0 ? tr("В МЭ: ") : tr("В инвентаре: ");
                    tooltip.setStack(content.item(), Component.literal(
                            where + formatCount(content.amount()) + tr(" шт")));
                } else {
                    tooltip.setStack(ItemStack.EMPTY);
                }
            }
            return false;
        };

        cell.setOnHoverListener(hover);
        if (!hasItem) {
            return cell;
        }
        ItemSurface surface = new ItemSurface(ctx, content.item());
        surface.setOnHoverListener(hover);
        if (content.amount() > 1L) {
            // The count must live inside the surface: it is composited above the view tree.
            surface.setCountText(shortCount(content.amount()));
        }
        cell.addView(surface, at(PICKER_CELL - 10F, PICKER_CELL - 10F, 5F, 5F));
        cell.setOnClickListener(v -> {
            EcoSounds.click();
            pickerItem = content.item();
            String detected = TradeTiers.detect(content.item());
            if (mode == 1) {
                buyAutoTierIndex = detected.isEmpty() ? 0 : tierIndex(detected);
                buyTierIndex = buyAutoTierIndex;
                applyBuyTier();
                long base = basePriceOf(content.item());
                if (base <= 0L) {
                    base = content.basePrice();
                }
                if (base > 0L && buyPriceField != null) {
                    buyPriceField.setText(GluonMath.formatPlain(base));
                }
            } else {
                autoTierIndex = detected.isEmpty() ? 0 : tierIndex(detected);
                // The tier belongs to the item: switching HV -> LV item must show LV, not keep
                // the previous higher tier. The seller can still raise it with LMB afterwards.
                newTierIndex = autoTierIndex;
                applyEditorTier();
                long base = basePriceOf(content.item());
                if (base <= 0L) {
                    base = content.basePrice();
                }
                if (base > 0L && priceField != null) {
                    priceField.setText(GluonMath.formatPlain(base));
                }
            }
            refreshPicker();
        });
        return cell;
    }

    private long pickerAmount() {
        for (MEContent content : pickerSourceRows()) {
            if (content != null && !content.item().isEmpty() && !pickerItem.isEmpty()
                    && ItemStack.isSameItemSameTags(content.item(), pickerItem)) {
                return content.amount();
            }
        }
        return 0L;
    }

    private long pickerBasePrice() {
        long base = basePriceOf(pickerItem);
        if (base > 0L) {
            return base;
        }
        for (MEContent content : pickerSourceRows()) {
            if (content != null && !content.item().isEmpty() && !pickerItem.isEmpty()
                    && ItemStack.isSameItemSameTags(content.item(), pickerItem)) {
                return content.basePrice();
            }
        }
        return 0L;
    }

    /** Public minimum price (the green tooltip line), 0 when the item has no minimum. */
    private static long publicMinPriceOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0L;
        var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) return 0L;
        long synced = com.coint.economy.pricecalc.PublicPrices.priceOf(id.toString());
        if (synced > 0L) return synced;
        try {
            Double base = PriceCalcStorage.getItemUnitPrice(id);
            if (base != null && Double.isFinite(base) && base > 0D) {
                return GluonMath.fromDisplay(base);
            }
        } catch (Throwable ignored) {
            // no minimum is better than a broken terminal
        }
        return 0L;
    }

    private static void minPriceNotice(long min) {
        ClientNoticeData.set(new ClientNoticeData.Notice(
                "Минимальная цена: " + GluonMath.formatPlain(min) + " G",
                true, System.currentTimeMillis()));
    }

    /**
     * The same base ("minimum") price the item tooltip prints: the price calculator's unit price,
     * or the computed recipe price when the base one is missing.
     */
    private static long basePriceOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0L;
        }
        try {
            var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (id == null) {
                return 0L;
            }
            PriceCalcStorage.ensureLoaded();
            Double base = PriceCalcStorage.getItemUnitPrice(id);
            if (base != null && Double.isFinite(base) && base > 0D) {
                return GluonMath.fromDisplay(base);
            }
            var computed = PriceCalcStorage.getComputedPrice(id.toString());
            if (computed != null && Double.isFinite(computed.price) && computed.price > 0D) {
                return GluonMath.fromDisplay(computed.price);
            }
        } catch (Throwable ignored) {
        }
        return 0L;
    }

    private String pickerStockLine() {
        if (pickerItem.isEmpty()) {
            return pickerSource == 0 ? tr("Клик по предмету из МЭ")
                    : tr("Клик по предмету из инвентаря");
        }
        String where = pickerSource == 0 ? tr("В МЭ: ") : tr("В инвентаре: ");
        String line = where + formatCount(pickerAmount()) + tr(" шт");
        long base = pickerBasePrice();
        if (base > 0L) {
            line += " · " + tr("база ") + money(base) + " G";
        }
        return line;
    }

    /* --------------------------------------------------------- buy requests */

    private void buildBuyRequests(AbsoluteLayout panel) {
        S2COpenTerminalPacket data = data();
        boolean canEdit = data != null && data.canEdit();
        float listTop;
        if (canEdit) {
            buildBuyEditor(panel);
            label(panel, "ЗАЯВКИ СЕТИ", 14F, MUTED, TerminalFonts.condensed(),
                    CENTER_X, 558F, 400F, 30F);
            buyPageView = pager(panel, CENTER_X + CENTER_W - 200F, 558F, 200F,
                    () -> {
                        buyPage = Math.max(0, buyPage - 1);
                        refreshBuyRows();
                    },
                    () -> {
                        buyPage++;
                        refreshBuyRows();
                    });
            listTop = 592F;
        } else {
            label(panel, "ЗАЯВКИ СЕТИ", 14F, MUTED, TerminalFonts.condensed(),
                    CENTER_X, TOP, 400F, 30F);
            AbsoluteLayout refreshButton = button("ОБНОВИТЬ", 140F, 34F, false);
            refreshButton.setOnClickListener(v -> {
                if (data() != null) {
                    TerminalOfferPacket.refresh(data().selfPos());
                }
            });
            panel.addView(refreshButton, at(140F, 34F, CENTER_X + 900F, TOP - 2F));
            buyPageView = pager(panel, CENTER_X + (CENTER_W - 200F) / 2F, BOTTOM - 48F, 200F, 38F,
                    () -> {
                        buyPage = Math.max(0, buyPage - 1);
                        refreshBuyRows();
                    },
                    () -> {
                        buyPage++;
                        refreshBuyRows();
                    });
            listTop = TOP + 34F;
        }

        buyList = EcoUi.vbox(ctx);
        buyList.setOnHoverListener((v, event) -> {
            buyHovered = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            return false;
        });
        float listH = BOTTOM - 10F - listTop - (canEdit ? 0F : 46F);
        panel.addView(buyList, at(CENTER_W, listH, CENTER_X, listTop));
        refreshBuyRows();
    }

    /** The "create order" form: item picker, unit price, era lock and wanted quantity. */
    private void buildBuyEditor(AbsoluteLayout panel) {
        S2COpenTerminalPacket data = data();
        if (data == null) {
            return;
        }
        label(panel, "НОВАЯ ЗАЯВКА", 14F, MUTED, TerminalFonts.condensed(),
                CENTER_X, TOP, 400F, 30F);

        AbsoluteLayout editor = new AbsoluteLayout(ctx);
        editor.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(16F), d(1F), CARD_EDGE));
        panel.addView(editor, at(CENTER_W, 404F, CENTER_X, TOP + 34F));

        EditText pickerSearch = field(pickerQuery, 300F, 40F, "Поиск предмета");
        attachSearchHelp(pickerSearch);
        pickerSearch.addTextChangedListener(simpleWatcher(value -> {
            pickerQuery = value;
            pickerPage = 0;
            if (pendingSearch != null) {
                root.removeCallbacks(pendingSearch);
            }
            pendingSearch = () -> requestPicker(0);
            root.postDelayed(pendingSearch, 180L);
        }));
        editor.addView(pickerSearch, at(300F, 40F, 16F, 12F));

        AbsoluteLayout fromMe = button("ИЗ МЭ", 104F, 40F, pickerSource == 0);
        fromMe.setOnClickListener(v -> {
            pickerSource = 0;
            pickerItem = ItemStack.EMPTY;
            buyAutoTierIndex = 0;
            pickerPage = 0;
            rebuild();
        });
        editor.addView(fromMe, at(104F, 40F, 324F, 12F));

        AbsoluteLayout fromInv = button("ИЗ РУК", 112F, 40F, pickerSource == 1);
        fromInv.setOnClickListener(v -> {
            pickerSource = 1;
            pickerItem = ItemStack.EMPTY;
            buyAutoTierIndex = 0;
            pickerPage = 0;
            rebuild();
        });
        editor.addView(fromInv, at(112F, 40F, 436F, 12F));

        pickerGrid = new LinearLayout(ctx);
        pickerGrid.setOrientation(LinearLayout.VERTICAL);
        editor.addView(pickerGrid, at(520F, 280F, 16F, 62F));
        requestPicker(pickerPage);
        refreshPicker();

        pickerPageView = pager(editor, 16F, 348F, 200F,
                () -> requestPicker(pickerPage - 1),
                () -> requestPicker(pickerPage + 1));
        pickerPageView.setText(tr("СТР ") + (pickerPage + 1) + " / 1");

        AbsoluteLayout selectedIcon = new AbsoluteLayout(ctx);
        selectedIcon.setBackground(EcoUi.solid(INNER, d(10F)));
        pickerIconSurface = new ItemSurface(ctx, pickerItem);
        selectedIcon.addView(pickerIconSurface, at(54F, 54F, 5F, 5F));
        editor.addView(selectedIcon, at(64F, 64F, 560F, 62F));
        pickerNameView = text("Предмет не выбран", 20F, MUTED, TerminalFonts.bold());
        pickerNameView.setSingleLine(true);
        pickerNameView.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        editor.addView(pickerNameView, at(380F, 36F, 636F, 54F));
        pickerStockView = text(pickerStockLine(), 13F, NUMBERS, TerminalFonts.body());
        editor.addView(pickerStockView, at(380F, 24F, 636F, 92F));

        if (pickerItem.isEmpty()) {
            buyAutoTierIndex = 0;
            buyTierIndex = 0;
        } else if (buyTierIndex == 0) {
            String detected = TradeTiers.detect(pickerItem);
            buyAutoTierIndex = detected.isEmpty() ? 0 : tierIndex(detected);
            buyTierIndex = buyAutoTierIndex;
        }

        editor.addView(text("ЦЕНА ЗА 1 ШТ, ГЛЮОНЫ", 11F, MUTED, TerminalFonts.condensed()),
                at(224F, 18F, 560F, 122F));
        buyPriceField = field("", 224F, 46F, "0.05");
        editor.addView(buyPriceField, at(224F, 46F, 560F, 142F));

        editor.addView(text("СКОЛЬКО КУПИТЬ", 11F, MUTED, TerminalFonts.condensed()),
                at(224F, 18F, 800F, 122F));
        buyQtyField = field("64", 224F, 46F, "64");
        editor.addView(buyQtyField, at(224F, 46F, 800F, 142F));

        AbsoluteLayout tier = button(tr("ТИР: ") + tierLabel(currentBuyTier()), 224F, 46F, false);
        buyTierButton = tier;
        buyTierLabelView = (TextView) tier.getChildAt(0);
        styleTierButton(tier, currentBuyTier());
        tierClick(tier,
                () -> {
                    buyTierIndex = nextBuyTierIndex(1);
                    applyBuyTier();
                },
                () -> {
                    buyTierIndex = nextBuyTierIndex(-1);
                    applyBuyTier();
                });
        editor.addView(tier, at(224F, 46F, 560F, 200F));

        AbsoluteLayout publish = button("СОЗДАТЬ ЗАЯВКУ", 464F, 50F, true);
        publish.setOnClickListener(v -> {
            if (pickerItem.isEmpty()) {
                return;
            }
            long unitPrice = parse(buyPriceField == null ? "" : buyPriceField.getText().toString());
            long min = publicMinPriceOf(pickerItem);
            if (min > 0L && unitPrice < min) {
                minPriceNotice(min);
                return;
            }
            int wanted = (int) parseLimit(buyQtyField == null ? "64"
                    : buyQtyField.getText().toString());
            TerminalBuyOrderPacket.add(data.selfPos(), pickerItem, unitPrice, currentBuyTier(),
                    wanted);
        });
        editor.addView(publish, at(464F, 50F, 560F, 258F));

        editor.addView(text("Товар придёт в твою МЭ, глюоны спишутся при продаже. "
                        + "Эпоха подставляется по предмету; ЛКМ — вперёд, ПКМ — назад.",
                12F, MUTED, TerminalFonts.body()), at(464F, 80F, 560F, 308F));
    }

    private List<BuyOrderEntry> buyOrders() {
        S2COpenTerminalPacket data = data();
        return data == null || data.buyOrders() == null ? List.of() : data.buyOrders();
    }

    private BuyOrderEntry selectedBuyEntry() {
        for (BuyOrderEntry entry : buyOrders()) {
            if (entry.buyId() == selectedBuyId) {
                return entry;
            }
        }
        return null;
    }

    private int buyPageSize() {
        return data() != null && data().canEdit() ? 5 : 8;
    }

    private void refreshBuyRows() {
        if (buyList == null) {
            return;
        }
        buyList.removeAllViews();
        buyHovered = false;
        List<BuyOrderEntry> all = buyOrders();
        List<BuyOrderEntry> matches = new ArrayList<>();
        String query = buyQuery.trim().toLowerCase(Locale.ROOT);
        for (BuyOrderEntry entry : all) {
            if (!showOffline && entry.offline()) {
                continue;
            }
            if (matchesBuy(entry, query)) {
                matches.add(entry);
            }
        }
        int pageSize = buyPageSize();
        int pages = Math.max(1, (matches.size() + pageSize - 1) / pageSize);
        buyPage = Math.max(0, Math.min(buyPage, pages - 1));
        int from = buyPage * pageSize;
        int to = Math.min(matches.size(), from + pageSize);

        boolean visible = false;
        for (int i = from; i < to; i++) {
            if (matches.get(i).buyId() == selectedBuyId) {
                visible = true;
                break;
            }
        }
        boolean selectionChanged = false;
        if (!visible) {
            selectedBuyId = -1L;
            for (int i = from; i < to; i++) {
                if (!matches.get(i).own()) {
                    selectedBuyId = matches.get(i).buyId();
                    break;
                }
            }
            if (selectedBuyId < 0L && to > from) {
                selectedBuyId = matches.get(from).buyId();
            }
            sellQty = 1;
            selectionChanged = true;
        }

        for (int i = from; i < to; i++) {
            buyList.addView(buyRow(matches.get(i)), new LinearLayout.LayoutParams(
                    d(CENTER_W), d(66F)));
        }
        if (matches.isEmpty()) {
            String message;
            if (all.isEmpty()) {
                message = tr("Заявок пока нет. Создай свою в форме выше.");
            } else if (showOffline) {
                message = tr("Ничего не найдено.\nПопробуй изменить запрос.");
            } else {
                message = tr("Все заявки офлайн.\nВключи «Показывать офлайн».");
            }
            buyList.addView(emptyState(message), new LinearLayout.LayoutParams(
                    d(CENTER_W), d(160F)));
        }
        if (buyPageView != null) {
            buyPageView.setText((buyPage + 1) + " / " + pages);
        }
        if (selectionChanged && rightHost != null) {
            fillRight();
        }
    }

    private boolean matchesBuy(BuyOrderEntry entry, String query) {
        if (query.isEmpty()) {
            return true;
        }
        if (entry.item() != null && !entry.item().isEmpty()
                && com.coint.economy.trade.ItemSearch.matches(entry.item(), query,
                net.minecraft.client.Minecraft.getInstance().player)) {
            return true;
        }
        if (entry.buyer() != null && entry.buyer().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        return ItemNames.display(entry.item()).toLowerCase(Locale.ROOT).contains(query);
    }

    private View buyRow(BuyOrderEntry entry) {
        AbsoluteLayout row = new AbsoluteLayout(ctx);
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        boolean active = entry.buyId() == selectedBuyId;
        card.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(14F), d(active ? 2F : 1F),
                active ? buyFrameColor(entry) : CARD_EDGE));
        card.setOnClickListener(v -> selectBuy(entry));

        card.addView(iconBox(entry.item(), 42F), at(42F, 42F, 12F, 9F));

        TextView name = text(ItemNames.display(entry.item()), 17F, TEXT, TerminalFonts.bold());
        name.setSingleLine(true);
        name.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(name, at(430F, 22F, 64F, 5F));

        String line = money(entry.price()) + " " + tr("G/шт") + " · " + tr("осталось ")
                + formatCount(entry.remaining()) + tr(" шт") + " · " + tierLabel(entry.tier());
        card.addView(text(line, 11F, NUMBERS, TerminalFonts.body()), at(520F, 18F, 64F, 30F));

        String who = entry.own() ? tr("ТЫ") : entry.buyer().isBlank() ? "—" : entry.buyer();
        TextView buyer = text(who, 13F, entry.own() ? GOLD : MUTED, TerminalFonts.body());
        buyer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        buyer.setSingleLine(true);
        buyer.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(buyer, at(250F, 22F, CENTER_W - 270F, 5F));

        TextView status = text(buyRowStatus(entry), 10F, buyStatusColor(entry),
                TerminalFonts.condensed());
        status.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(status, at(250F, 18F, CENTER_W - 270F, 30F));

        row.addView(card, at(CENTER_W, 60F, 0F, 0F));
        return row;
    }

    private void selectBuy(BuyOrderEntry entry) {
        EcoSounds.click();
        selectedBuyId = entry.buyId();
        sellQty = 1;
        refreshBuyRows();
        fillRight();
    }

    private String buyRowStatus(BuyOrderEntry entry) {
        if (entry.offline()) {
            return TerminalLang.t(entry.status());
        }
        if (!entry.own() && data() != null && !data().ownOnline()) {
            return tr("СВОЯ МЭ ОФЛАЙН");
        }
        return TerminalLang.t(entry.status());
    }

    private int buyStatusColor(BuyOrderEntry entry) {
        if (entry.own()) return NUMBERS;
        if (entry.offline()) return MUTED;
        if (!entry.fits()) return WARN;
        if (!entry.funded()) return WARN;
        if (data() == null || !data().ownOnline()) return WARN;
        return SUCCESS;
    }

    private int buyFrameColor(BuyOrderEntry entry) {
        int index = entry == null ? -1 : TradeTiers.index(entry.tier());
        return index < 0 ? 0xFF62D7FF : TIER_COLORS[Math.min(index, TIER_COLORS.length - 1)];
    }

    private void buildBuyDetails(AbsoluteLayout card, BuyOrderEntry entry) {
        if (entry == null) {
            buildBuyHelp(card);
        } else if (entry.own()) {
            buildOwnBuyDetails(card, entry);
        } else {
            buildSellDetails(card, entry);
        }
    }

    private void buildBuyHelp(AbsoluteLayout card) {
        card.addView(text(tr("ЗАЯВКИ НА СКУПКУ"), 12F, MUTED, TerminalFonts.condensed()),
                at(RIGHT_W - 40F, 22F, 20F, 20F));
        card.addView(text(tr("Выбери заявку в списке — увидишь цену, остаток и кнопку «ПРОДАТЬ».\n\n"
                        + "Свои заявки создаются формой сверху: предмет, цена за 1 шт, эпоха и "
                        + "сколько всего готов купить.\n\n"
                        + "Товар уходит из твоей МЭ в МЭ скупщика, глюоны — тебе на баланс."),
                14F, MUTED, TerminalFonts.body()), at(RIGHT_W - 40F, 240F, 20F, 60F));
    }

    private void buildOwnBuyDetails(AbsoluteLayout card, BuyOrderEntry entry) {
        S2COpenTerminalPacket data = data();
        if (data == null) {
            return;
        }

        AbsoluteLayout strip = new AbsoluteLayout(ctx);
        GradientDrawable stripBg = EcoUi.solid(INNER, d(10F));
        stripBg.setStroke(Math.max(1, d(1F)), 0xFF6A5520);
        strip.setBackground(stripBg);
        strip.addView(text(tr("ТВОЯ ЗАЯВКА"), 11F, GOLD, TerminalFonts.condensed()),
                at(RIGHT_W - 70F, 16F, 14F, 11F));
        card.addView(strip, at(RIGHT_W - 40F, 38F, 20F, 12F));

        AbsoluteLayout preview = new AbsoluteLayout(ctx);
        preview.setBackground(EcoUi.gradient(0xFF0B1424, 0xFF030D1D, d(16F)));
        ItemSurface iconSurface = new ItemSurface(ctx, entry.item());
        preview.addView(iconSurface, at(110F, 110F, (RIGHT_W - 40F - 110F) / 2F, 32F));
        card.addView(preview, at(RIGHT_W - 40F, 180F, 20F, 62F));

        TextView name = text(ItemNames.display(entry.item()), 19F, TEXT, TerminalFonts.bold());
        name.setMaxLines(2);
        name.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);
        card.addView(name, at(RIGHT_W - 40F, 56F, 20F, 250F));

        boolean here = data.ownConsole() != null && data.ownConsole().equals(data.selfPos());
        if (!here) {
            card.addView(text(tr("Это твоя заявка. Управлять ей можно только со своей консоли."),
                    13F, WARN, TerminalFonts.body()), at(RIGHT_W - 40F, 90F, 20F, 318F));
            return;
        }

        card.addView(text("ЦЕНА ЗА 1 ШТ", 10F, MUTED, TerminalFonts.condensed()),
                at(140F, 16F, 20F, 318F));
        buyEditPriceField = field(GluonMath.formatPlain(entry.price()), 140F, 40F, "цена");
        card.addView(buyEditPriceField, at(140F, 40F, 20F, 338F));

        card.addView(text("ОСТАЛОСЬ КУПИТЬ", 10F, MUTED, TerminalFonts.condensed()),
                at(140F, 16F, 176F, 318F));
        buyEditQtyField = field(Integer.toString(entry.remaining()), 140F, 40F, "кол-во");
        card.addView(buyEditQtyField, at(140F, 40F, 176F, 338F));

        AbsoluteLayout update = button(tr("ОБНОВИТЬ"), 140F, 44F, true);
        update.setOnClickListener(v -> {
            long unitPrice = parse(buyEditPriceField.getText().toString());
            long min = publicMinPriceOf(entry.item());
            if (min > 0L && unitPrice < min) {
                minPriceNotice(min);
                return;
            }
            TerminalBuyOrderPacket.update(data.selfPos(), -1, unitPrice, entry.tier(),
                    (int) parseLimit(buyEditQtyField.getText().toString()), entry.item());
        });
        card.addView(update, at(140F, 44F, 20F, 392F));

        AbsoluteLayout remove = button(tr("СНЯТЬ ЗАЯВКУ"), 140F, 44F, false);
        TextView removeLabel = (TextView) remove.getChildAt(0);
        String key = Long.toString(entry.buyId());
        remove.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (key.equals(buyRemoveKey) && now - buyRemoveAt < 4000L) {
                buyRemoveKey = null;
                TerminalBuyOrderPacket.remove(data.selfPos(), -1, entry.item());
                return;
            }
            buyRemoveKey = key;
            buyRemoveAt = now;
            removeLabel.setText(tr("ТОЧНО?"));
            removeLabel.setTextColor(DANGER);
            root.postDelayed(() -> {
                if (key.equals(buyRemoveKey)) {
                    buyRemoveKey = null;
                    removeLabel.setText(tr("СНЯТЬ ЗАЯВКУ"));
                    removeLabel.setTextColor(NUMBERS);
                }
            }, 4000L);
        });
        card.addView(remove, at(140F, 44F, 176F, 392F));

        card.addView(text(tr("Товар придёт в твою МЭ. Глюоны спишутся с баланса, когда "
                        + "продавец заполнит заявку. Если денег не хватит — сделка не пройдёт, "
                        + "продавец получит отказ."),
                12F, MUTED, TerminalFonts.body()), at(RIGHT_W - 40F, 110F, 20F, 460F));
    }

    private void buildSellDetails(AbsoluteLayout card, BuyOrderEntry entry) {
        S2COpenTerminalPacket data = data();
        boolean buyerOnline = !entry.offline();
        sellQty = Math.max(1, Math.min(sellQty, maxSellQty(entry)));

        AbsoluteLayout strip = new AbsoluteLayout(ctx);
        GradientDrawable stripBg = EcoUi.solid(INNER, d(10F));
        stripBg.setStroke(Math.max(1, d(1F)), buyerOnline ? 0xFF1E5A45 : 0xFF5A1E1E);
        strip.setBackground(stripBg);
        View stripDot = new View(ctx);
        stripDot.setBackground(EcoUi.solid(buyerOnline ? SUCCESS : DANGER, d(4F)));
        strip.addView(stripDot, at(8F, 8F, 14F, 15F));
        strip.addView(text(buyerOnline ? tr("СКУПЩИК В СЕТИ") : tr("СКУПЩИК ОФЛАЙН"),
                11F, buyerOnline ? SUCCESS : DANGER, TerminalFonts.condensed()),
                at(RIGHT_W - 70F, 16F, 28F, 11F));
        card.addView(strip, at(RIGHT_W - 40F, 38F, 20F, 12F));

        AbsoluteLayout preview = new AbsoluteLayout(ctx);
        preview.setBackground(EcoUi.gradient(0xFF0B1424, 0xFF030D1D, d(16F)));
        ItemSurface iconSurface = new ItemSurface(ctx, entry.item());
        preview.addView(iconSurface, at(110F, 110F, (RIGHT_W - 40F - 110F) / 2F, 32F));
        attachTooltip(iconSurface, entry.item(), Component.literal(tr("Цена: ")
                + money(entry.price()) + " G"));
        card.addView(preview, at(RIGHT_W - 40F, 180F, 20F, 62F));

        TextView name = text(ItemNames.display(entry.item()), 19F, TEXT, TerminalFonts.bold());
        name.setMaxLines(2);
        name.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER);
        card.addView(name, at(RIGHT_W - 40F, 56F, 20F, 250F));

        card.addView(text(tr("Скупщик: ") + (entry.buyer().isBlank() ? "—" : entry.buyer()),
                12F, MUTED, TerminalFonts.body()), at(150F, 24F, 20F, 312F));
        card.addView(tierChip(entry.tier(), 84F, 26F), at(84F, 26F, 232F, 310F));

        card.addView(text(tr("ЦЕНА ЗА 1 ШТ"), 10F, MUTED, TerminalFonts.condensed()),
                at(150F, 16F, 20F, 348F));
        TextView price = text(money(entry.price()) + " G", 16F, GOLD, TerminalFonts.condensed());
        price.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(price, at(146F, 24F, 150F, 344F));

        card.addView(text(tr("ОСТАЛОСЬ КУПИТЬ"), 10F, MUTED, TerminalFonts.condensed()),
                at(150F, 16F, 20F, 378F));
        TextView left = text(formatCount(entry.remaining()) + tr(" шт"), 16F, NUMBERS,
                TerminalFonts.condensed());
        left.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(left, at(146F, 24F, 150F, 374F));

        card.addView(text("КОЛИЧЕСТВО", 10F, MUTED, TerminalFonts.condensed()),
                at(160F, 18F, 20F, 416F));
        TextView maxLabel = text(tr("макс ") + maxSellQty(entry), 10F, NUMBERS,
                TerminalFonts.condensed());
        maxLabel.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(maxLabel, at(100F, 18F, 216F, 416F));

        AbsoluteLayout minus = button("−", 52F, 46F, false);
        minus.setOnClickListener(v -> setSellQty(sellQty - (Screen.hasShiftDown() ? 10 : 1), entry));
        card.addView(minus, at(52F, 46F, 20F, 440F));

        sellQtyField = field(Integer.toString(sellQty), 172F, 46F, "кол-во");
        sellQtyField.setGravity(Gravity.CENTER);
        sellQtyField.addTextChangedListener(simpleWatcher(value -> {
            if (sellQtyUpdating) {
                return;
            }
            long parsed = parseStock(value);
            int max = maxSellQty(entry);
            int next = (int) Math.max(1L, Math.min(max, parsed));
            if (next != sellQty) {
                setSellQty(next, entry);
            }
        }));
        card.addView(sellQtyField, at(172F, 46F, 82F, 440F));

        AbsoluteLayout plus = button("+", 52F, 46F, false);
        plus.setOnClickListener(v -> setSellQty(sellQty + (Screen.hasShiftDown() ? 10 : 1), entry));
        card.addView(plus, at(52F, 46F, 264F, 440F));

        AbsoluteLayout quick16 = button("16", 144F, 38F, false);
        quick16.setOnClickListener(v -> setSellQty(16, entry));
        card.addView(quick16, at(144F, 38F, 20F, 498F));
        AbsoluteLayout quick64 = button("64", 144F, 38F, true);
        quick64.setOnClickListener(v -> setSellQty(64, entry));
        card.addView(quick64, at(144F, 38F, 172F, 498F));

        card.addView(text(tr("Ты получишь:"), 13F, MUTED, TerminalFonts.body()),
                at(150F, 30F, 20F, 550F));
        sellTotalView = text("", 17F, GOLD, TerminalFonts.bold());
        sellTotalView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(sellTotalView, at(146F, 30F, 150F, 550F));

        boolean sellable = !entry.own() && !entry.offline() && entry.fits()
                && data != null && data.ownOnline();
        String status = buySellStatus(entry, data);
        sellStatusView = text(status, 11F, sellable ? MUTED : WARN, TerminalFonts.body());
        sellStatusView.setGravity(Gravity.CENTER);
        card.addView(sellStatusView, at(RIGHT_W - 40F, 54F, 20F, 592F));
        updateSellTotal(entry);

        AbsoluteLayout sell = new AbsoluteLayout(ctx);
        GradientDrawable sellBg = EcoUi.solid(ACCENT, d(12F));
        sellBg.setStroke(Math.max(1, d(1F)), ACCENT);
        sell.setBackground(sellBg);
        sell.setAlpha(sellable ? 1F : 0.55F);
        LinearLayout sellRow = new LinearLayout(ctx);
        sellRow.setOrientation(LinearLayout.HORIZONTAL);
        sellRow.setGravity(Gravity.CENTER);
        sellRow.addView(icon("ph_cart_w", 20F), new LinearLayout.LayoutParams(d(20), d(20)));
        TextView sellLabel = text(tr("ПРОДАТЬ"), 15F, TEXT, TerminalFonts.bold());
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.setMargins(d(10), 0, 0, 0);
        sellRow.addView(sellLabel, labelLp);
        sell.addView(sellRow, new AbsoluteLayout.LayoutParams(d(RIGHT_W - 40F), d(60F), 0, 0));
        if (sellable) {
            sell.setOnClickListener(v -> {
                S2COpenTerminalPacket open = data();
                if (open == null || sellPending) {
                    return;
                }
                sellPending = true;
                v.setEnabled(false);
                v.setAlpha(0.55F);
                TerminalSellPacket.send(open.selfPos(), entry, sellQty);
                if (root != null) {
                    root.postDelayed(() -> {
                        sellPending = false;
                        v.setEnabled(true);
                        v.setAlpha(1F);
                    }, 2500L);
                }
            });
        }
        card.addView(sell, at(RIGHT_W - 40F, 60F, 20F, 748F));
    }

    private String buySellStatus(BuyOrderEntry entry, S2COpenTerminalPacket data) {
        if (entry.offline()) {
            return tr("Терминал скупщика офлайн.");
        }
        if (!entry.fits()) {
            return tr("В МЭ скупщика нет места под этот предмет.");
        }
        if (data == null || !data.ownOnline()) {
            return tr("Твоя консоль не может отдать товар: проверь свою МЭ.");
        }
        if (!entry.funded()) {
            return tr("У скупщика может не хватить глюонов на весь остаток.");
        }
        return tr("Товар уйдёт в МЭ скупщика, глюоны — тебе.");
    }

    private int maxSellQty(BuyOrderEntry entry) {
        return Math.max(1, Math.min(entry.remaining(), BuyOrder.MAX_QUANTITY));
    }

    private void setSellQty(int value, BuyOrderEntry entry) {
        int next = Math.max(1, Math.min(maxSellQty(entry), value));
        sellQty = next;
        sellQtyUpdating = true;
        if (sellQtyField != null) {
            sellQtyField.setText(Integer.toString(next));
        }
        sellQtyUpdating = false;
        updateSellTotal(entry);
    }

    private void updateSellTotal(BuyOrderEntry entry) {
        if (sellTotalView == null || entry == null) {
            return;
        }
        long total;
        try {
            total = Math.multiplyExact(entry.price(), (long) sellQty);
        } catch (ArithmeticException e) {
            total = Long.MAX_VALUE;
        }
        sellTotalView.setText("+" + money(total) + " G");
    }

    private String currentBuyTier() {
        int slots = tiers().size() + 1;
        if (slots <= 1) {
            return "";
        }
        int index = Math.floorMod(buyTierIndex, slots);
        return index == 0 ? "" : tiers().get(index - 1);
    }

    private int nextBuyTierIndex(int direction) {
        int max = Math.max(0, tiers().size());
        int min = Math.max(0, buyAutoTierIndex);
        return Math.max(min, Math.min(max, buyTierIndex + direction));
    }

    private void applyBuyTier() {
        if (buyTierLabelView != null) {
            buyTierLabelView.setText(tr("ТИР: ") + tierLabel(currentBuyTier()));
        }
        if (buyTierButton != null) {
            styleTierButton(buyTierButton, currentBuyTier());
        }
    }

    /* ---------------------------------------------------------------- right */

    private void buildRight(AbsoluteLayout panel) {
        rightHost = new AbsoluteLayout(ctx);
        panel.addView(rightHost, at(RIGHT_W, BOTTOM - 10F - TOP, RIGHT_X, TOP));
        fillRight();
    }

    private void fillRight() {
        if (rightHost == null) {
            return;
        }
        qtyHovered = false;
        rightHost.removeAllViews();
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(18F), d(1F), CARD_EDGE));
        rightHost.addView(card, at(RIGHT_W, BOTTOM - 10F - TOP, 0F, 0F));

        CatalogEntry entry = selectedEntry();
        if (mode == 0 && entry != null) {
            buildLotDetails(card, entry);
        } else if (mode == 1) {
            buildBuyDetails(card, selectedBuyEntry());
        } else {
            buildNetworkSummary(card);
        }
    }

    private void buildLotDetails(AbsoluteLayout card, CatalogEntry entry) {
        boolean sellerOnline = !entry.offline();

        AbsoluteLayout strip = new AbsoluteLayout(ctx);
        GradientDrawable stripBg = EcoUi.solid(INNER, d(10F));
        stripBg.setStroke(Math.max(1, d(1F)), sellerOnline ? 0xFF1E5A45 : 0xFF5A1E1E);
        strip.setBackground(stripBg);
        View stripDot = new View(ctx);
        stripDot.setBackground(EcoUi.solid(sellerOnline ? SUCCESS : DANGER, d(4F)));
        strip.addView(stripDot, at(8F, 8F, 14F, 15F));
        strip.addView(text(sellerOnline ? tr("ПРОДАВЕЦ В СЕТИ") : tr("ПРОДАВЕЦ ОФЛАЙН"),
                11F, sellerOnline ? SUCCESS : DANGER, TerminalFonts.condensed()),
                at(RIGHT_W - 70F, 16F, 28F, 11F));
        card.addView(strip, at(RIGHT_W - 40F, 38F, 20F, 12F));

        AbsoluteLayout preview = new AbsoluteLayout(ctx);
        preview.setBackground(EcoUi.gradient(0xFF0B1424, 0xFF030D1D, d(16F)));
        ItemSurface iconSurface = new ItemSurface(ctx, entry.item());
        preview.addView(iconSurface, at(120F, 120F, (RIGHT_W - 40F - 120F) / 2F, 40F));
        attachTooltip(iconSurface, entry.item(), Component.literal(tr("Цена: ")
                + money(entry.price()) + " G"));
        card.addView(preview, at(RIGHT_W - 40F, 200F, 20F, 62F));

        TextView lotName = text(ItemNames.display(entry.item()), 19F, TEXT,
                TerminalFonts.bold());
        lotName.setMaxLines(2);
        lotName.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        lotName.setGravity(Gravity.CENTER);
        card.addView(lotName, at(RIGHT_W - 40F, 62F, 20F, 274F));

        View sellerDot = new View(ctx);
        sellerDot.setBackground(EcoUi.solid(sellerOnline ? SUCCESS : DANGER, d(4F)));
        card.addView(sellerDot, at(8F, 8F, 20F, 352F));
        TextView sellerView = text(tr("Продавец: ") + (entry.seller().isBlank() ? "—" : entry.seller()),
                12F, MUTED, TerminalFonts.body());
        sellerView.setSingleLine(true);
        sellerView.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(sellerView, at(182F, 26F, 34F, 340F));
        card.addView(tierChip(entry.tier(), 84F, 26F), at(84F, 26F, 232F, 340F));

        // Price as a readable list, like the reference: unit price and one stack.
        int stack = Math.max(1, Math.min(64, entry.item().getMaxStackSize()));
        card.addView(text(tr("1 шт"), 12F, MUTED, TerminalFonts.body()),
                at(110F, 26F, 20F, 384F));
        TextView unitPrice = text(money(effectivePrice(entry)) + " G", 17F, GOLD,
                TerminalFonts.condensed());
        unitPrice.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(unitPrice, at(166F, 26F, 150F, 384F));

        card.addView(text(tr("Стак (") + stack + tr(" шт)"), 12F, MUTED, TerminalFonts.body()),
                at(140F, 26F, 20F, 414F));
        TextView stackPrice = text(money(effectivePrice(entry) * (long) stack) + " G", 17F,
                NUMBERS, TerminalFonts.condensed());
        stackPrice.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(stackPrice, at(166F, 26F, 150F, 414F));

        card.addView(text("КОЛИЧЕСТВО", 10F, MUTED, TerminalFonts.condensed()),
                at(160F, 18F, 20F, 456F));
        TextView maxLabel = text(tr("макс ") + maxQty(entry), 10F, NUMBERS,
                TerminalFonts.condensed());
        maxLabel.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(maxLabel, at(100F, 18F, 216F, 456F));

        AbsoluteLayout minus = button("−", 52F, 46F, false);
        minus.setOnClickListener(v -> setQty(qty - (Screen.hasShiftDown() ? 10 : 1)));
        card.addView(minus, at(52F, 46F, 20F, 480F));

        qtyField = field(Integer.toString(qty), 172F, 46F, "кол-во");
        qtyField.setGravity(Gravity.CENTER);
        qtyField.setOnHoverListener((v, event) -> {
            qtyHovered = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            return false;
        });
        qtyField.addTextChangedListener(simpleWatcher(value -> {
            if (qtyUpdating) {
                return;
            }
            long parsed = parseStock(value);
            int max = maxQty(entry);
            int next = (int) Math.max(1L, Math.min(max, parsed));
            if (next != qty) {
                setQty(next);
            }
        }));
        card.addView(qtyField, at(172F, 46F, 82F, 480F));

        AbsoluteLayout plus = button("+", 52F, 46F, false);
        plus.setOnClickListener(v -> setQty(qty + (Screen.hasShiftDown() ? 10 : 1)));
        card.addView(plus, at(52F, 46F, 264F, 480F));

        AbsoluteLayout quick16 = button("16", 144F, 38F, false);
        quick16.setOnClickListener(v -> setQty(16));
        card.addView(quick16, at(144F, 38F, 20F, 538F));
        AbsoluteLayout quick64 = button("64", 144F, 38F, true);
        quick64.setOnClickListener(v -> setQty(64));
        card.addView(quick64, at(144F, 38F, 172F, 538F));

        card.addView(text(tr("Итого:"), 13F, MUTED, TerminalFonts.body()),
                at(110F, 30F, 20F, 588F));
        totalView = text("", 17F, GOLD, TerminalFonts.bold());
        totalView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(totalView, at(166F, 30F, 150F, 588F));

        card.addView(text(tr("Баланс:"), 12F, MUTED, TerminalFonts.body()),
                at(110F, 28F, 20F, 624F));
        balanceView = text("", 12F, NUMBERS, TerminalFonts.body());
        balanceView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        card.addView(balanceView, at(166F, 28F, 150F, 624F));

        boolean buyable = !entry.own() && !entry.offline() && entry.stock() > 0L
                && entry.fit() && !tierTooHigh(entry)
                && data() != null && data().ownOnline();
        updateTotal(entry);

        statusView = text(buyable ? tr("Товар уйдёт в твою МЭ.")
                        : buyBlockReason(entry), 11F, buyable ? MUTED : WARN,
                TerminalFonts.body());
        statusView.setGravity(Gravity.CENTER);
        card.addView(statusView, at(RIGHT_W - 40F, 34F, 20F, 672F));

        AbsoluteLayout buy = new AbsoluteLayout(ctx);
        GradientDrawable buyBg = EcoUi.solid(ACCENT, d(12F));
        buyBg.setStroke(Math.max(1, d(1F)), ACCENT);
        buy.setBackground(buyBg);
        buy.setAlpha(buyable ? 1F : 0.55F);
        LinearLayout buyRow = new LinearLayout(ctx);
        buyRow.setOrientation(LinearLayout.HORIZONTAL);
        buyRow.setGravity(Gravity.CENTER);
        buyRow.addView(icon("ph_cart_w", 20F), new LinearLayout.LayoutParams(d(20), d(20)));
        TextView buyLabel = text(tr("КУПИТЬ"), 15F, TEXT, TerminalFonts.bold());
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.setMargins(d(10), 0, 0, 0);
        buyRow.addView(buyLabel, labelLp);
        buy.addView(buyRow, new AbsoluteLayout.LayoutParams(d(RIGHT_W - 40F), d(60F), 0, 0));
        if (buyable) {
            buy.setOnClickListener(v -> {
                S2COpenTerminalPacket data = data();
                if (data == null || buyPending) {
                    return;
                }
                buyPending = true;
                v.setEnabled(false);
                v.setAlpha(0.55F);
                TerminalBuyPacket.send(data.selfPos(), entry, qty);
                if (root != null) {
                    // re-enable even when the catalog refresh does not arrive (or is late)
                    root.postDelayed(() -> {
                        buyPending = false;
                        v.setEnabled(true);
                        v.setAlpha(1F);
                    }, 2500L);
                }
            });
        }
        card.addView(buy, at(RIGHT_W - 40F, 60F, 20F, 748F));
    }

    private void buildNetworkSummary(AbsoluteLayout card) {
        card.addView(text(tr("КАК ЭТО РАБОТАЕТ"), 12F, MUTED, TerminalFonts.condensed()),
                at(RIGHT_W - 40F, 22F, 20F, 20F));

        card.addView(text("1. Выбери лот в витрине слева.\n"
                        + "2. Укажи количество: −, + или ввод.\n"
                        + "3. Проверь итог и свой баланс.\n"
                        + "4. Нажми «КУПИТЬ».\n"
                        + "5. Товар придёт в твою МЭ, глюоны уйдут продавцу.",
                13F, MUTED, TerminalFonts.body()), at(RIGHT_W - 40F, 300F, 20F, 56F));

        View rule = new View(ctx);
        rule.setBackground(EcoUi.solid(CARD_EDGE, 0F));
        card.addView(rule, at(RIGHT_W - 40F, 1F, 20F, 372F));

        card.addView(text(tr("Блок ничего не хранит: это консоль доступа к торговой сети. "
                        + "Лоты принадлежат продавцу и переживают поломку блока."),
                12F, MUTED, TerminalFonts.body()), at(RIGHT_W - 40F, 140F, 20F, 392F));
    }

    /* ---------------------------------------------------------------- state */

    private void animateShop(int count) {
        String key = shopPage + "|" + sortField + "|" + sortDesc;
        if (key.equals(shopAnimKey)) {
            return;
        }
        shopAnimKey = key;
        animateRows(shopList, count);
    }

    private void animatePicker() {
        String key = pickerSource + "|" + pickerPage + "|" + pickerQuery;
        if (key.equals(pickerAnimKey)) {
            return;
        }
        pickerAnimKey = key;
        animateRows(pickerGrid, PICKER_ROWS);
    }

    /** Bar at the bottom: server errors/confirmations, since chat is hidden behind the screen. */
    private void buildNotice(AbsoluteLayout panel) {
        noticeBar = new AbsoluteLayout(ctx);
        noticeBar.setBackground(EcoUi.card(0xFF141C2E, 0xFF0A1220, d(12F), d(1F), CARD_EDGE));
        noticeText = text("", 13F, TEXT, TerminalFonts.body());
        noticeText.setGravity(Gravity.CENTER);
        noticeBar.addView(noticeText, at(740F, 44F, 20F, 0F));
        noticeBar.setVisibility(View.GONE);
        panel.addView(noticeBar, at(760F, 46F, CENTER_X + (CENTER_W - 760F) / 2F, BOTTOM - 62F));

        ClientNoticeData.Notice notice = ClientNoticeData.get();
        if (notice != null && System.currentTimeMillis() - notice.at() < 5000L) {
            showNotice(notice);
        }
    }

    private void showNotice(ClientNoticeData.Notice notice) {
        if (notice == null || noticeBar == null || noticeText == null) {
            return;
        }
        if (System.currentTimeMillis() - notice.at() > 5000L) {
            return;
        }
        noticeText.setText(notice.text());
        int color = notice.error() ? DANGER : SUCCESS;
        noticeText.setTextColor(color);
        if (noticeBar.getBackground() instanceof GradientDrawable background) {
            background.setStroke(Math.max(1, d(2F)), color);
        }
        noticeBar.setVisibility(View.VISIBLE);
        noticeBar.setAlpha(0F);
        EcoAnim.fadeIn(noticeBar, 140L);
        noticeShownAt = System.currentTimeMillis();
        if (root != null) {
            root.postDelayed(this::hideNotice, 3600L);
        }
    }

    private void hideNotice() {
        if (noticeBar == null || noticeBar.getVisibility() != View.VISIBLE) {
            return;
        }
        if (System.currentTimeMillis() - noticeShownAt < 3400L) {
            return;
        }
        EcoAnim.fadeOut(noticeBar, 160L, () -> noticeBar.setVisibility(View.GONE));
    }

    /** Purchase confirmation inside the terminal, replacing the old HUD notification card. */
    private void showPurchase(ClientPurchasePopup.Purchase purchase) {
        if (purchase == null || panelRoot == null || purchase.item() == null
                || purchase.item().isEmpty()) {
            return;
        }
        long age = System.currentTimeMillis() - purchase.at();
        if (age > 5000L) {
            return;
        }

        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(EcoUi.card(0xFF15223C, 0xFF0A1424, d(14F), d(2F), SUCCESS));
        card.setOnClickListener(v -> hidePurchasePopup());

        card.addView(iconBox(purchase.item(), 40F), at(40F, 40F, 12F, 22F));

        TextView name = text(ItemNames.display(purchase.item()), 16F, TEXT, TerminalFonts.bold());
        name.setSingleLine(true);
        name.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        card.addView(name, at(264F, 22F, 62F, 12F));

        card.addView(text(purchase.amount() + " ×  ·  " + (purchase.sale() ? "+" : "−")
                        + money(purchase.totalPrice()) + " G",
                14F, purchase.sale() ? SUCCESS : GOLD, TerminalFonts.body()),
                at(264F, 20F, 62F, 38F));

        if (purchasePopup != null && purchasePopup.getParent() instanceof ViewGroup parent) {
            parent.removeView(purchasePopup);
        }
        purchasePopup = card;
        card.setAlpha(0F);
        panelRoot.addView(card, at(340F, 84F, (PW - 340F) / 2F, BOTTOM - 96F));
        EcoAnim.fadeIn(card, 140L);

        if (root != null) {
            long delay = Math.max(800L, 3200L - age);
            root.postDelayed(() -> {
                if (purchasePopup == card) {
                    hidePurchasePopup();
                }
            }, delay);
        }
    }

    private void hidePurchasePopup() {
        AbsoluteLayout popup = purchasePopup;
        if (popup == null) {
            return;
        }
        purchasePopup = null;
        EcoAnim.fadeOut(popup, 150L, () -> {
            if (popup.getParent() instanceof ViewGroup parent) {
                parent.removeView(popup);
            }
        });
    }

    /** Cascading entrance for freshly built rows (COINT UI's staggerIn, 26 ms step). */
    private void animateRows(ViewGroup list, int count) {
        if (list == null || root == null || count <= 0) {
            return;
        }
        root.post(() -> {
            for (int i = 0; i < Math.min(count, list.getChildCount()); i++) {
                EcoAnim.staggerIn(list.getChildAt(i), i, d(14F));
            }
        });
    }

    private void setQty(int value) {
        CatalogEntry entry = selectedEntry();
        int max = entry == null ? 64 : maxQty(entry);
        qty = Math.max(1, Math.min(max, value));
        if (qtyField != null) {
            qtyUpdating = true;
            qtyField.setText(Integer.toString(qty));
            qtyField.setSelection(qtyField.getText().length());
            qtyUpdating = false;
        }
        updateTotal(entry);
    }

    private void updateTotal(CatalogEntry entry) {
        if (entry == null) {
            return;
        }
        long total = effectivePrice(entry) * (long) qty;
        int bps = discountBps(entry);
        String suffix = bps > 0 ? "  −" + (bps / 100) + "%" : "";
        if (totalView != null) {
            totalView.setText(money(total) + " G" + suffix);
        }
        if (balanceView != null) {
            long balance = data() == null ? 0L : data().balance();
            balanceView.setText(money(balance) + " G");
            balanceView.setTextColor(balance >= total ? NUMBERS : DANGER);
        }
    }

    /** Tier discount in basis points, only when the admin enabled it. */
    private int discountBps(CatalogEntry entry) {
        if (!EconomyConfig.tradeTierDiscounts()) {
            return 0;
        }
        int required = TradeTiers.index(entry.tier());
        S2COpenTerminalPacket data = data();
        if (required < 0 || data == null || data.playerTier() <= required) {
            return 0;
        }
        return EconomyConfig.tradeDiscount(data.playerTier() - required);
    }

    /** What the buyer actually pays per unit (same maths as the server's quote). */
    private long effectivePrice(CatalogEntry entry) {
        int bps = discountBps(entry);
        return bps > 0 ? TradeTiers.applyDiscount(entry.price(), bps) : entry.price();
    }

    private int maxQty(CatalogEntry entry) {
        long byStock = Math.max(1L, Math.min(entry.stock(), 65_536L));
        long byLimit = entry.limit() > 0 ? entry.limit() : byStock;
        return (int) Math.max(1L, Math.min(byStock, byLimit));
    }

    private CatalogEntry selectedEntry() {
        List<CatalogEntry> entries = entries();
        return selectedRow >= 0 && selectedRow < entries.size() ? entries.get(selectedRow) : null;
    }

    private List<CatalogEntry> entries() {
        S2COpenTerminalPacket data = data();
        return data == null || data.entries() == null ? List.of() : data.entries();
    }

    private List<CatalogEntry> ownLots() {
        S2COpenTerminalPacket data = data();
        if (data == null) {
            return List.of();
        }
        List<CatalogEntry> own = new ArrayList<>();
        for (CatalogEntry entry : entries()) {
            if (entry.own()) {
                own.add(entry);
            }
        }
        return own;
    }

    private boolean matches(CatalogEntry entry, String query) {
        if (filterMinPrice > 0L && entry.price() < filterMinPrice) {
            return false;
        }
        if (filterMaxPrice > 0L && entry.price() > filterMaxPrice) {
            return false;
        }
        if (filterMinStock > 0L && entry.stock() < filterMinStock) {
            return false;
        }
        if (filterMaxStock > 0L && entry.stock() > filterMaxStock) {
            return false;
        }
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            return true;
        }
        if (entry.seller().toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))) {
            return true;
        }
        return com.coint.economy.trade.ItemSearch.matches(entry.item(), q,
                net.minecraft.client.Minecraft.getInstance().player);
    }

    private boolean tierTooHigh(CatalogEntry entry) {
        int required = TradeTiers.index(entry.tier());
        return required >= 0 && data() != null && data().playerTier() < required;
    }

    private String buyBlockReason(CatalogEntry entry) {
        if (entry.own()) return tr("ЭТО ТВОЙ ЛОТ");
        if (entry.offline()) return tr("ПРОДАВЕЦ ОФЛАЙН");
        if (entry.stock() <= 0L) return tr("НЕТ В МЭ");
        if (tierTooHigh(entry)) {
            return tr("НУЖЕН ТИР ") + TradeTiers.name(TradeTiers.index(entry.tier()));
        }
        if (data() == null || data().ownConsole() == null) return tr("НУЖЕН СВОЙ ТЕРМИНАЛ");
        if (!data().ownOnline()) return tr("СВОЯ МЭ ОФЛАЙН");
        if (!entry.fit()) return tr("МЭ ЗАБИТА");
        if (data() != null && data().balance() < effectivePrice(entry) * (long) qty) {
            return tr("НЕ ХВАТАЕТ ГЛЮОНОВ");
        }
        return tr("КУПИТЬ");
    }

    private int statusColor(CatalogEntry entry) {
        if (entry.own()) return NUMBERS;
        if (tierTooHigh(entry)) return DANGER;
        if (data() == null || data().ownConsole() == null) return WARN;
        if (!data().ownOnline()) return WARN;
        if (entry.offline()) return MUTED;
        if (entry.stock() <= 0L) return DANGER;
        if (!entry.fit()) return WARN;
        return SUCCESS;
    }

    private String rowStatus(CatalogEntry entry) {
        if (!entry.own() && tierTooHigh(entry)) {
            return tr("ТИР ") + TradeTiers.name(TradeTiers.index(entry.tier()));
        }
        if (!entry.own() && (data() == null || data().ownConsole() == null)) {
            return tr("НУЖЕН ТЕРМИНАЛ");
        }
        if (!entry.own() && data() != null && !data().ownOnline()) {
            return tr("СВОЯ МЭ ОФЛАЙН");
        }
        return TerminalLang.t(entry.status());
    }

    /** The console the player is standing at — the only valid target for editing. */
    private net.minecraft.core.BlockPos openConsole() {
        S2COpenTerminalPacket data = data();
        return data == null ? net.minecraft.core.BlockPos.ZERO : data.selfPos();
    }

    private String ownerName() {
        S2COpenTerminalPacket data = data();
        return data == null || data.owner().isBlank() ? "—" : data.owner();
    }

    private List<String> tiers() {
        return EconomyConfig.tradeTiers();
    }

    private String currentTier() {
        int slots = tiers().size() + 1;
        if (slots <= 1) {
            return "";
        }
        int index = Math.floorMod(newTierIndex, slots);
        return index == 0 ? "" : tiers().get(index - 1);
    }

    private int nextTierIndex(int direction) {
        int max = Math.max(0, tiers().size());
        int min = Math.max(0, autoTierIndex);
        return Math.max(min, Math.min(max, newTierIndex + direction));
    }

    /** 0 = no restriction, 1..N = index in the configured tier list. */
    private int tierIndex(String tier) {
        int index = TradeTiers.index(tier);
        return index < 0 ? 0 : index + 1;
    }

    private void applyEditorTier() {
        if (editorTierLabelView != null) {
            editorTierLabelView.setText(tr("ТИР: ") + tierLabel(currentTier()));
        }
        if (editorTierButton != null) {
            styleTierButton(editorTierButton, currentTier());
        }
    }

    private static String tierLabel(String tier) {
        return tier == null || tier.isBlank() ? TerminalLang.t("БЕЗ ТИРА")
                : tier.toUpperCase(Locale.ROOT);
    }

    private static int tierColorIndex(int index) {
        return index < 0 ? MUTED : TIER_COLORS[Math.min(index, TIER_COLORS.length - 1)];
    }

    /** Selected-row outline: the item's era colour, cyan when the lot has no tier. */
    private int frameColor(int catalogIndex) {
        List<CatalogEntry> list = entries();
        if (list == null || catalogIndex < 0 || catalogIndex >= list.size()) {
            return 0xFF62D7FF;
        }
        return frameColor(list.get(catalogIndex));
    }

    private static int frameColor(CatalogEntry entry) {
        int index = entry == null ? -1 : TradeTiers.index(entry.tier());
        return index < 0 ? 0xFF62D7FF : TIER_COLORS[Math.min(index, TIER_COLORS.length - 1)];
    }

    private static int tierColor(String tier) {
        int index = TradeTiers.index(tier);
        return index < 0 ? MUTED : TIER_COLORS[Math.min(index, TIER_COLORS.length - 1)];
    }

    private static String formatCount(long value) {
        if (value >= 1_000_000L) {
            return String.format(Locale.ROOT, "%.1fM", value / 1_000_000D);
        }
        if (value >= 10_000L) {
            return String.format(Locale.ROOT, "%.1fK", value / 1_000D);
        }
        return Long.toString(value);
    }

    private static String shortCount(long value) {
        if (value >= 1_000_000L) {
            return Math.round(value / 1_000_000D) + "M";
        }
        if (value >= 1_000L) {
            return Math.round(value / 1_000D) + "K";
        }
        return Long.toString(value);
    }

    private static long parse(String value) {
        try {
            return Math.max(0L, GluonMath.parse(value == null ? "" : value));
        } catch (RuntimeException e) {
            return 0L;
        }
    }

    private static long parseStock(String value) {
        try {
            return Math.max(0L, Long.parseLong(value == null ? "" : value.trim()));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static long parseLimit(String value) {
        try {
            long parsed = Long.parseLong(value == null ? "" : value.trim());
            return Math.max(1L, Math.min(65_536L, parsed));
        } catch (NumberFormatException e) {
            return 64L;
        }
    }

    private static String money(long units) {
        return GluonMath.format(units);
    }

    /** Localization shortcut for strings composed at runtime. */
    private static String tr(String value) {
        return TerminalLang.t(value);
    }

    /* -------------------------------------------------------------- widgets */

    private TextView label(AbsoluteLayout panel, String value, float px, int color,
                           icyllis.modernui.text.Typeface face, float x, float y, float w, float h) {
        TextView view = text(value, px, color, face);
        panel.addView(view, at(w, h, x, y));
        return view;
    }

    private TextView text(String value, float px, int color, icyllis.modernui.text.Typeface face) {
        return EcoUi.text(ctx, TerminalLang.t(value),
                Math.max(1F, px * s * fontScale * TEXT_SCALE * TerminalFonts.sizeScale()),
                color, face);
    }

    private AbsoluteLayout iconBox(ItemStack stack, float size) {
        AbsoluteLayout box = new AbsoluteLayout(ctx);
        box.setBackground(EcoUi.solid(INNER, d(10F)));
        ItemSurface surface = new ItemSurface(ctx, stack);
        box.addView(surface, at(size - 10F, size - 10F, 5F, 5F));
        attachTooltip(surface, stack, null);
        return box;
    }

    /** Vanilla item tooltip at the cursor; clicking still passes through to the view. */
    private void attachTooltip(View view, ItemStack stack, Component extra) {
        if (view == null || stack == null || stack.isEmpty() || tooltip == null) {
            return;
        }
        view.setOnHoverListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_HOVER_EXIT) {
                tooltip.setStack(ItemStack.EMPTY);
            } else {
                tooltip.setStack(stack, extra);
            }
            return false;
        });
    }

    private AbsoluteLayout tierChip(String tier, float width) {
        return tierChip(tier, width, 22F);
    }

    private AbsoluteLayout tierChip(String tier, float width, float height) {
        AbsoluteLayout chip = new AbsoluteLayout(ctx);
        int color = tierColor(tier);
        GradientDrawable bg = EcoUi.solid(0x22040E17, d(7F));
        bg.setStroke(Math.max(1, d(1F)), color);
        chip.setBackground(bg);
        TextView tv = text(tierLabel(tier), 10F, color, TerminalFonts.condensed());
        tv.setGravity(Gravity.CENTER);
        chip.addView(tv, at(width - 4F, 22F, 2F, Math.max(0F, (height - 22F) / 2F)));
        return chip;
    }

    private AbsoluteLayout badge(String label, int color, float width) {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        GradientDrawable bg = EcoUi.solid(0x14040E17, d(8F));
        bg.setStroke(Math.max(1, d(1F)), color);
        view.setBackground(bg);
        TextView tv = text(label, 11F, color, TerminalFonts.condensed());
        tv.setGravity(Gravity.CENTER);
        view.addView(tv, at(width - 8F, 24F, 4F, 0F));
        return view;
    }

    private void styleTierButton(AbsoluteLayout button, String tier) {
        int color = tierColor(tier);
        if (button.getChildAt(0) instanceof TextView tv) {
            tv.setTextColor(color);
        }
        if (button.getBackground() instanceof GradientDrawable bg) {
            bg.setStroke(Math.max(1, d(2F)), color);
            button.invalidate();
        }
    }

    /** LMB = next era, RMB = previous era (never below the item's own era). */
    private void tierClick(AbsoluteLayout view, Runnable forward, Runnable backward) {
        view.setOnClickListener(v -> {
            EcoSounds.click();
            forward.run();
        });
        view.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    && event.isButtonPressed(MotionEvent.BUTTON_SECONDARY)) {
                EcoSounds.click();
                backward.run();
                return true;
            }
            return false;
        });
    }

    private View emptyState(String message) {
        AbsoluteLayout box = new AbsoluteLayout(ctx);
        box.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(14F), d(1F), CARD_EDGE));
        TextView tv = text(message, 16F, MUTED, TerminalFonts.body());
        box.addView(tv, at(CENTER_W - 60F, 90F, 28F, 26F));
        return box;
    }

    /** Small status chip with a coloured dot: "МЭ В СЕТИ" / "МЭ ОФЛАЙН". */
    private void statusPill(AbsoluteLayout panel, boolean online, float x, float w) {
        AbsoluteLayout pill = new AbsoluteLayout(ctx);
        GradientDrawable bg = EcoUi.solid(INNER, d(10F));
        bg.setStroke(Math.max(1, d(1F)), online ? 0xFF1F7A4D : 0xFF7A1F1F);
        pill.setBackground(bg);
        View dot = new View(ctx);
        dot.setBackground(EcoUi.solid(online ? SUCCESS : DANGER, d(4F)));
        pill.addView(dot, at(8F, 8F, 12F, 11F));
        TextView tv = text(online ? "МЭ В СЕТИ" : "МЭ ОФЛАЙН", 11F,
                online ? SUCCESS : DANGER, TerminalFonts.condensed());
        tv.setGravity(Gravity.CENTER_VERTICAL);
        pill.addView(tv, at(w - 32F, 26F, 26F, 0F));
        panel.addView(pill, at(w, 28F, x, 30F));
    }

    /** Wallet block: coin + label + amount, instead of one cramped text pill. */
    private void walletCard(AbsoluteLayout panel, long balance, float x, float y, float w, float h) {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(EcoUi.card(CARD_TOP, CARD_BOTTOM, d(14F), d(1F), 0xFF2A4A7A));
        card.addView(coinIcon(30F), at(30F, 30F, 12F, 11F));
        card.addView(text("КОШЕЛЁК", 10F, MUTED, TerminalFonts.condensed()),
                at(w - 58F, 18F, 50F, 2F));
        card.addView(text(money(balance) + " G", 18F, GOLD, TerminalFonts.bold()),
                at(w - 58F, 34F, 50F, 18F));
        panel.addView(card, at(w, h, x, y));
    }

    /** Compact pager pill: ‹ page / pages › in one rounded bar. */
    private TextView pager(AbsoluteLayout panel, float x, float y, float w,
                           Runnable prevAction, Runnable nextAction) {
        return pager(panel, x, y, w, 32F, prevAction, nextAction);
    }

    private TextView pager(AbsoluteLayout panel, float x, float y, float w, float h,
                           Runnable prevAction, Runnable nextAction) {
        AbsoluteLayout bar = new AbsoluteLayout(ctx);
        GradientDrawable bg = EcoUi.solid(INNER, d(10F));
        bg.setStroke(Math.max(1, d(1F)), CARD_EDGE);
        bar.setBackground(bg);

        TextView prev = text("‹", 16F, NUMBERS, TerminalFonts.bold());
        prev.setGravity(Gravity.CENTER);
        prev.setOnClickListener(v -> {
            EcoSounds.click();
            prevAction.run();
        });
        bar.addView(prev, at(36F, h, 2F, 0F));

        TextView label = text("1 / 1", 12F, MUTED, TerminalFonts.body());
        label.setGravity(Gravity.CENTER);
        bar.addView(label, at(w - 72F, h, 36F, 0F));

        TextView next = text("›", 16F, NUMBERS, TerminalFonts.bold());
        next.setGravity(Gravity.CENTER);
        next.setOnClickListener(v -> {
            EcoSounds.click();
            nextAction.run();
        });
        bar.addView(next, at(36F, h, w - 38F, 0F));

        panel.addView(bar, at(w, h, x, y));
        return label;
    }

    private void pill(AbsoluteLayout panel, String label, int color, float x, float w) {
        pill(panel, label, color, x, w, false);
    }

    private void pill(AbsoluteLayout panel, String label, int color, float x, float w, boolean coin) {
        AbsoluteLayout pill = new AbsoluteLayout(ctx);
        GradientDrawable bg = EcoUi.solid(INNER, d(9F));
        bg.setStroke(Math.max(1, d(1F)), CARD_EDGE);
        pill.setBackground(bg);
        TextView tv = text(label, 11F, color, TerminalFonts.condensed());
        tv.setGravity(Gravity.CENTER);
        pill.addView(tv, at(coin ? w - 40F : w - 16F, 26F, 8F, 0F));
        if (coin) {
            pill.addView(coinIcon(20F), at(20F, 20F, w - 34F, 3F));
        }
        panel.addView(pill, at(w, 26F, x, 30F));
    }

    private static Drawable coin;

    private Drawable coinDrawable() {
        if (coin == null) {
            try (InputStream in = TerminalFragment.class.getResourceAsStream(
                    "/assets/coint_economy/textures/gui/gluon.png")) {
                if (in != null) {
                    coin = new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
                }
            } catch (Throwable ignored) {
            }
        }
        return coin != null ? coin : EcoUi.solid(GOLD, d(8F));
    }

    private View coinIcon(float size) {
        View view = new View(ctx);
        view.setBackground(coinDrawable());
        return view;
    }

    private AbsoluteLayout button(String label, float w, float h, boolean filled) {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        GradientDrawable bg = filled
                ? EcoUi.solid(ACCENT, d(11F))
                : EcoUi.solid(0xFF041332, d(11F));
        bg.setStroke(Math.max(1, d(2F)), filled ? ACCENT : 0xFF06183B);
        view.setBackground(bg);
        TextView tv = text(label, 14F, filled ? TEXT : NUMBERS, TerminalFonts.bold());
        tv.setGravity(Gravity.CENTER);
        view.addView(tv, at(w, h, 0F, 0F));
        view.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                EcoSounds.click();
            }
            return false;
        });
        return view;
    }

    private EditText field(String value, float w, float h, String hint) {
        EditText edit = new EditText(ctx);
        edit.setText(value == null ? "" : value);
        edit.setHint(TerminalLang.t(hint == null ? "" : hint));
        edit.setHintTextColor(MUTED);
        edit.setTextColor(TEXT);
        edit.setSingleLine(true);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                18F * s * fontScale * TEXT_SCALE * TerminalFonts.sizeScale());
        edit.setTypeface(TerminalFonts.body());
        GradientDrawable bg = EcoUi.solid(INNER, d(10F));
        bg.setStroke(Math.max(1, d(1F)), CARD_EDGE);
        edit.setBackground(bg);
        edit.setPadding(d(12F), 0, d(12F), 0);
        return edit;
    }

    private TextWatcher simpleWatcher(java.util.function.Consumer<String> consumer) {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                consumer.accept(text == null ? "" : text.toString());
            }

            @Override
            public void afterTextChanged(Editable text) {
            }
        };
    }

    private void buildFooter(AbsoluteLayout panel) {
        View rule = new View(ctx);
        rule.setBackground(EcoUi.solid(CARD_EDGE, 0F));
        panel.addView(rule, at(PW - 2F * PAD, 1F, PAD, BOTTOM - 2F));
        panel.addView(text(tr("КОНСОЛЬ · ПРИВАТ · ") + ownerName(), 11F, MUTED,
                TerminalFonts.body()), at(600F, 22F, PAD, BOTTOM + 4F));
        TextView right = text("ТОВАР ИДЁТ ИЗ МЭ В МЭ", 11F, SUCCESS, TerminalFonts.condensed());
        right.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        panel.addView(right, at(600F, 22F, PW - PAD - 600F, BOTTOM + 4F));
    }

    private void columnHeader(AbsoluteLayout panel, String value, float x, float w) {
        TextView tv = text(value, 10F, MUTED, TerminalFonts.condensed());
        tv.setGravity(Gravity.CENTER);
        panel.addView(tv, at(w, 18F, CENTER_X + x, TOP + 34F));
    }

    /** Clickable header: first click sorts, a second one flips the direction. */
    private void sortableHeader(AbsoluteLayout panel, String value, int field, float x, float w) {
        String arrow = sortField == field ? (sortDesc ? " ▼" : " ▲") : "";
        TextView tv = text(value + arrow, 10F, sortField == field ? TEXT : MUTED,
                TerminalFonts.condensed());
        tv.setGravity(Gravity.CENTER);
        tv.setOnClickListener(v -> {
            EcoSounds.click();
            if (sortField == field) {
                sortDesc = !sortDesc;
            } else {
                sortField = field;
                sortDesc = field != 1;   // cheapest first, biggest stock first
            }
            shopPage = 0;
            rebuild();
        });
        panel.addView(tv, at(w, 18F, CENTER_X + x, TOP + 34F));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    /** Dims surface backgrounds only (text stays fully readable), like COINT UI's UiOpacity. */
    private void applyOpacity(View view, float opacity) {
        int alpha = Math.round(255F * Math.max(0.2F, Math.min(1F, opacity)));
        if (view.getBackground() != null) {
            view.getBackground().setAlpha(alpha);
            view.invalidate();
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                applyOpacity(group.getChildAt(i), opacity);
            }
        }
    }

    private void close() {
        try {
            if (Minecraft.getInstance().screen instanceof icyllis.modernui.mc.MuiScreen mui) {
                mui.onBackPressed();
                return;
            }
        } catch (Throwable ignored) {
        }
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null));
    }
}
