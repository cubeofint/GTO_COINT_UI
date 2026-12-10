package com.coint.economy.client.mui;

import com.coint.economy.client.ClientEconomyCache;
import com.coint.economy.client.DesignTokens;
import com.coint.economy.client.export.EconomyXlsxExport;
import com.coint.economy.economy.EconomyConfig;
import com.coint.economy.economy.EconomySnapshot;
import com.coint.economy.network.EconomyNetwork;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.Drawable;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.text.TextUtils;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * COINT Economy admin dashboard on ModernUI — the live version of
 * {@code docs/admin_dashboard_mockup.html}.
 *
 * <p>The panel takes 95% of the display (this is a full admin instrument, not a light menu).
 * Six tabs are clickable and render their own content: Overview, Prices, Movement, Tops,
 * History, Settings. Data comes from the server snapshot pushed by {@code EconomyNetwork};
 * while the server economy is still empty, {@link DemoData} is shown with a gold DEMO badge
 * so the layout can be reviewed before real numbers exist.</p>
 */
public final class EconomyFragment extends Fragment {
    private static final String[] TAB_NAMES = {"OVERVIEW", "PRICES", "MOVEMENT", "TOPS", "HISTORY", "SETTINGS"};
    private static final String[] TAB_GLYPHS = {"◆ ", "◇ ", "↗ ", "★ ", "↺ ", "● "};
    private static final int[] AVATARS = {
            0xFF62D7FF, 0xFFFF8A65, 0xFFB39DDB, 0xFF80CBC4, 0xFFFFF59D,
            0xFF90CAF9, 0xFFF48FB1, 0xFFA5D6A7, 0xFFFFCC80, 0xFFCE93D8
    };
    private static final String[] RANGE_LABELS = {"24H", "12H", "6H", "1H"};
    private static final int[] RANGE_POINTS = {0, 11, 6, 3};

    private static final NumberFormat GROUP = NumberFormat.getIntegerInstance(Locale.ROOT);
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    /** Currently mounted dashboard, used to re-render when a fresh snapshot arrives. */
    private static EconomyFragment active;

    private Context ctx;
    private FrameLayout root;
    private FrameLayout contentHost;
    private TooltipSurface tooltipSurface;
    private final TextView[] tabViews = new TextView[TAB_NAMES.length];
    private final TextView[] chipViews = new TextView[RANGE_LABELS.length];
    private TextView liveBadge;
    private ChartView chart;
    private float s = 1F;
    private int selected;
    private int chartRange;
    private boolean live;
    private boolean demo;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx);
        active = this;
        build();
        return root;
    }

    @Override
    public void onDestroyView() {
        if (active == this) active = null;
        contentHost = null;
        chart = null;
        tooltipSurface = null;
        super.onDestroyView();
    }

    /** Called from the snapshot packet handler on the client thread. */
    public static void onSnapshotUpdated() {
        EconomyFragment f = active;
        if (f != null) f.refresh();
    }

    private void refresh() {
        if (contentHost == null) return;
        contentHost.post(() -> {
            if (contentHost != null) renderContent();
        });
    }

    /* --------------------------------------------------------------- skeleton */

    private void build() {
        int vw = 0;
        int vh = 0;
        try {
            var dm = ctx.getResources().getDisplayMetrics();
            vw = dm.widthPixels;
            vh = dm.heightPixels;
        } catch (Throwable ignored) { }
        if (vw <= 0 || vh <= 0) {
            Minecraft mc = Minecraft.getInstance();
            vw = mc.getWindow().getWidth();
            vh = mc.getWindow().getHeight();
        }
        this.s = Math.min(vw / 1920F, vh / 1080F);
        if (this.s <= 0F) this.s = 1F;

        int panelW = Math.max(320, Math.round(vw * 0.95F));
        int panelH = Math.max(240, Math.round(vh * 0.95F));

        root.setBackground(EcoUi.solid(DesignTokens.BG, 0F));
        root.setOnClickListener(v -> closeScreen());

        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        GradientDrawable edge = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{DesignTokens.PANEL_EDGE_TOP, 0xFF254BA2, DesignTokens.PANEL_EDGE_BOTTOM});
        edge.setCornerRadius(d(30));
        panel.setBackground(edge);
        panel.setOnClickListener(v -> { });

        AbsoluteLayout inner = new AbsoluteLayout(ctx);
        inner.setBackground(EcoUi.solid(DesignTokens.PANEL_FILL, Math.max(0F, d(29))));
        inner.setOnClickListener(v -> { });
        panel.addView(inner, new AbsoluteLayout.LayoutParams(panelW - 2, panelH - 2, 1, 1));

        // AbsoluteLayout does not subtract x/y from MATCH_PARENT, so the column gets an
        // explicit size — otherwise content overflows the panel on the right and bottom.
        int innerW = panelW - 2;
        int innerH = panelH - 2;
        int padX = d(18);
        int padY = d(12);
        LinearLayout column = EcoUi.vbox(ctx);
        inner.addView(column, new AbsoluteLayout.LayoutParams(
                Math.max(0, innerW - padX * 2), Math.max(0, innerH - padY * 2), padX, padY));

        column.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(76), 0F));
        column.addView(buildTabs(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(52), 0F));

        contentHost = new FrameLayout(ctx);
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F);
        contentLp.setMargins(0, d(10), 0, 0);
        column.addView(contentHost, contentLp);

        root.addView(panel, new FrameLayout.LayoutParams(panelW, panelH, Gravity.CENTER));

        // Tooltip overlay: surfaces paint after the view tree, so the vanilla item tooltip
        // is always on top of the cards and 3D icons.
        tooltipSurface = new TooltipSurface(ctx);
        tooltipSurface.setStack(ItemStack.EMPTY);
        root.addView(tooltipSurface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        selectTab(0);
    }

    /* ----------------------------------------------------------------- header */

    private View buildHeader() {
        LinearLayout head = EcoUi.hbox(ctx);

        View logo = new View(ctx);
        logo.setBackground(loadLogo());
        head.addView(logo, new LinearLayout.LayoutParams(d(64), d(64)));

        LinearLayout brand = EcoUi.vbox(ctx);
        brand.setPadding(d(14), 0, 0, 0);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleRow = EcoUi.hbox(ctx);
        TextView title = EcoUi.text(ctx, "COINT GTO", d(36), DesignTokens.TEXT, EcoUi.brand());
        titleRow.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        titleRow.addView(EcoUi.gap(ctx, d(12)));
        TextView admin = pill("ADMIN", DesignTokens.DANGER, DesignTokens.TEXT, d(14));
        admin.setPadding(d(10), d(4), d(10), d(4));
        titleRow.addView(admin, wrap());
        brand.addView(titleRow, wrap());
        brand.addView(EcoUi.heading(ctx, "CUBE OF INTEREST", d(16), DesignTokens.MUTED), wrap());
        head.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1F));

        TextView badge = EcoUi.heading(ctx, "DEMO", d(15), DesignTokens.GOLD);
        this.liveBadge = badge;
        head.addView(badge, wrap());
        head.addView(EcoUi.gap(ctx, d(14)));

        TextView export = EcoUi.heading(ctx, "EXPORT XLSX", d(14), DesignTokens.TEXT);
        export.setGravity(Gravity.CENTER);
        export.setPadding(d(12), d(6), d(12), d(6));
        GradientDrawable exportBg = EcoUi.gradient(0xFF14724B, 0xFF0A3D2A, d(8));
        exportBg.setStroke(Math.max(1, d(1)), DesignTokens.GREEN);
        export.setBackground(exportBg);
        export.setOnClickListener(v -> exportXlsx(export));
        head.addView(export, wrap());
        head.addView(EcoUi.gap(ctx, d(10)));

        TextView close = EcoUi.text(ctx, "×", d(32), DesignTokens.MUTED);
        close.setGravity(Gravity.CENTER);
        close.setBackground(EcoUi.solid(0x330F1830, d(21)));
        close.setOnClickListener(v -> closeScreen());
        head.addView(close, new LinearLayout.LayoutParams(d(44), d(44)));
        return head;
    }

    /** Writes the currently displayed snapshot (demo or live) to {@code coint_exports/*.xlsx}. */
    private void exportXlsx(TextView button) {
        try {
            EconomySnapshot real = ClientEconomyCache.getSnapshot();
            boolean liveNow = real.accounts() > 0 || real.ledgerSize() > 0;
            EconomySnapshot snap = (selected == 1 || liveNow) ? real : DemoData.get();

            Path file = EconomyXlsxExport.export(snap, !liveNow);
            button.setText("SAVED ✓");

            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                Component link = Component.literal(file.getFileName().toString())
                        .withStyle(style -> style
                                .withColor(ChatFormatting.AQUA)
                                .withUnderlined(true)
                                .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE,
                                        file.toAbsolutePath().toString())));
                mc.player.sendSystemMessage(Component.literal("[COINT] Экспорт в Excel: ")
                        .withStyle(ChatFormatting.GOLD).append(link));
            }
            if (root != null) {
                root.postDelayed(() -> button.setText("EXPORT XLSX"), 2600L);
            }
        } catch (Throwable t) {
            button.setText("FAILED");
            com.coint.economy.CointEconomyMod.LOGGER.warn("[ECO] xlsx export failed: {}", t.toString());
            if (root != null) {
                root.postDelayed(() -> button.setText("EXPORT XLSX"), 3000L);
            }
        }
    }

    private Drawable loadLogo() {
        try (InputStream in = EconomyFragment.class.getResourceAsStream(
                "/assets/coint_economy/textures/gui/coint_logo.png")) {
            if (in != null) {
                return new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
            }
        } catch (Throwable ignored) { }
        return EcoUi.solid(0xFFEAF0FF, d(12));
    }

    /* ------------------------------------------------------------------- tabs */

    private View buildTabs() {
        LinearLayout tabs = EcoUi.hbox(ctx);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            TextView tab = EcoUi.strong(ctx, TAB_GLYPHS[i] + TAB_NAMES[i], d(18), DesignTokens.MUTED);
            tab.setGravity(Gravity.CENTER);
            final int index = i;
            tab.setOnClickListener(v -> selectTab(index));
            tabViews[i] = tab;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1F);
            lp.setMargins(i == 0 ? 0 : d(8), 0, 0, 0);
            tabs.addView(tab, lp);
        }
        styleTabs();
        return tabs;
    }

    private void styleTabs() {
        for (int i = 0; i < tabViews.length; i++) {
            TextView tab = tabViews[i];
            if (tab == null) continue;
            boolean on = i == selected;
            tab.setTextColor(on ? DesignTokens.TEXT : DesignTokens.MUTED);
            GradientDrawable bg = on
                    ? EcoUi.gradient(DesignTokens.BLUE, DesignTokens.BLUE_DARK, d(9))
                    : EcoUi.solid(DesignTokens.TAB_IDLE, d(9));
            bg.setStroke(Math.max(1, d(1)), on ? DesignTokens.ACCENT : DesignTokens.TAB_IDLE_EDGE);
            tab.setBackground(bg);
        }
    }

    private void selectTab(int index) {
        this.selected = Math.max(0, Math.min(index, TAB_NAMES.length - 1));
        styleTabs();
        renderContent();
    }

    private void renderContent() {
        if (contentHost == null) return;
        if (tooltipSurface != null) tooltipSurface.setStack(ItemStack.EMPTY);
        contentHost.removeAllViews();
        chart = null;

        EconomySnapshot real = ClientEconomyCache.getSnapshot();
        live = real.accounts() > 0 || real.ledgerSize() > 0;
        demo = !live;
        if (liveBadge != null) {
            liveBadge.setText(live ? "LIVE" : "DEMO");
            liveBadge.setTextColor(live ? DesignTokens.GREEN : DesignTokens.GOLD);
        }
        EconomySnapshot snap = (selected == 1 || live) ? real : DemoData.get();

        View content = switch (selected) {
            case 1 -> pricesTab(snap);
            case 2 -> movementTab(snap);
            case 3 -> topsTab(snap);
            case 4 -> historyTab(snap);
            case 5 -> settingsTab(snap);
            default -> overviewTab(snap);
        };
        contentHost.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /* --------------------------------------------------------------- overview */

    private View overviewTab(EconomySnapshot snap) {
        LinearLayout col = EcoUi.vbox(ctx);
        col.addView(kpiRow(snap), row(0.17F, 0));
        col.addView(overviewMid(snap), row(0.35F, d(8)));
        col.addView(overviewBottom(snap), row(0.48F, d(8)));
        return col;
    }

    private View kpiRow(EconomySnapshot snap) {
        LinearLayout row = EcoUi.hbox(ctx);
        row.addView(kpiCard("●", DesignTokens.GOLD, "MONEY SUPPLY",
                value(snap.moneySupply()), trend(snap.supplyTrend())), hWeight(1F, 0));
        row.addView(kpiCard("◆", DesignTokens.ACCENT, "CIRCULATING",
                value(snap.circulating()), trend(snap.circulatingTrend())), hWeight(1F, d(10)));
        row.addView(kpiCard("●", DesignTokens.GOLD, "24H VOLUME",
                value(snap.volume24h()), trend(snap.volumeTrend())), hWeight(1F, d(10)));
        row.addView(kpiCard("★", DesignTokens.MUTED, "PLAYERS",
                nf(snap.accounts()), trend(snap.playersTrend())), hWeight(1F, d(10)));
        return row;
    }

    private View kpiCard(String glyph, int glyphColor, String label, String value, String trend) {
        LinearLayout card = cardBox();
        LinearLayout inner = EcoUi.hbox(ctx);
        TextView icon = EcoUi.text(ctx, glyph, d(30), glyphColor);
        icon.setGravity(Gravity.CENTER);
        inner.addView(icon, new LinearLayout.LayoutParams(d(46), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout texts = EcoUi.vbox(ctx);
        texts.setPadding(d(10), 0, 0, 0);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        texts.addView(EcoUi.heading(ctx, label, d(15), DesignTokens.MUTED), wrap());
        texts.addView(EcoUi.heading(ctx, value, d(42), DesignTokens.TEXT), wrap());
        texts.addView(EcoUi.strong(ctx, trend, d(14), trendColor(trend)), wrap());
        inner.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1F));
        card.addView(inner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return card;
    }

    private View overviewMid(EconomySnapshot snap) {
        LinearLayout row = EcoUi.hbox(ctx);
        row.addView(chartCard("CURRENCY MOVEMENT", snap), hWeight(1.62F, 0));
        row.addView(topsCard(snap, 5), hWeight(1F, d(10)));
        return row;
    }

    private View overviewBottom(EconomySnapshot snap) {
        LinearLayout row = EcoUi.hbox(ctx);
        row.addView(playersTable(snap, 8), hWeight(1.62F, 0));
        row.addView(txCard(snap, 6), hWeight(1F, d(10)));
        return row;
    }

    /* ------------------------------------------------------------------ chart */

    private View chartCard(String title, EconomySnapshot snap) {
        LinearLayout card = cardBox();

        LinearLayout head = EcoUi.hbox(ctx);
        head.addView(cardTitle(title), wrap());
        View flex = new View(ctx);
        head.addView(flex, new LinearLayout.LayoutParams(0, 1, 1F));
        for (int i = 0; i < RANGE_LABELS.length; i++) {
            TextView chip = pill(RANGE_LABELS[i], i == chartRange ? DesignTokens.PRIMARY : 0x660F1830,
                    i == chartRange ? DesignTokens.TEXT : DesignTokens.MUTED, d(12));
            final int index = i;
            chip.setOnClickListener(v -> selectRange(index));
            chipViews[i] = chip;
            LinearLayout.LayoutParams lp = wrap();
            lp.setMargins(i == 0 ? 0 : d(6), 0, 0, 0);
            head.addView(chip, lp);
        }
        card.addView(head, fullWrap());

        ChartView view = new ChartView(ctx, s, snap.chart());
        view.setVisiblePoints(RANGE_POINTS[chartRange]);
        this.chart = view;
        card.addView(view, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));

        card.addView(axisRow(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(20), 0F));
        return card;
    }

    private void selectRange(int index) {
        this.chartRange = Math.max(0, Math.min(index, RANGE_LABELS.length - 1));
        if (chart != null) chart.setVisiblePoints(RANGE_POINTS[chartRange]);
        for (int i = 0; i < chipViews.length; i++) {
            TextView chip = chipViews[i];
            if (chip == null) continue;
            boolean on = i == chartRange;
            chip.setTextColor(on ? DesignTokens.TEXT : DesignTokens.MUTED);
            chip.setBackground(EcoUi.solid(on ? DesignTokens.PRIMARY : 0x660F1830, d(10)));
        }
    }

    private View axisRow() {
        LinearLayout axis = EcoUi.hbox(ctx);
        String[] labels = {"-24H", "-19H", "-14H", "-9H", "-4H", "NOW"};
        for (String label : labels) {
            TextView tv = EcoUi.heading(ctx, label, d(12), DesignTokens.MUTED);
            tv.setGravity(Gravity.CENTER);
            axis.addView(tv, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1F));
        }
        return axis;
    }

    /* ------------------------------------------------------------------- tops */

    private View topsCard(EconomySnapshot snap, int limit) {
        LinearLayout card = cardBox();
        card.addView(cardTitle("TOP POSITIONS"), wrap());

        List<EconomySnapshot.TopPlayer> top = snap.top();
        if (top.isEmpty()) {
            card.addView(emptyRow("НЕТ ДАННЫХ — ВЫДАЙ ГЛЮОНЫ ЧЕРЕЗ /coint econ grant"),
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
            return card;
        }
        long max = Math.max(1L, top.get(0).balance());
        int count = Math.min(limit, top.size());
        for (int i = 0; i < count; i++) {
            card.addView(topPositionRow(i, top.get(i), max),
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        }
        // keep the card balanced when there are fewer than `limit` rows
        for (int i = count; i < limit; i++) {
            card.addView(new View(ctx), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        }
        return card;
    }

    private View topPositionRow(int index, EconomySnapshot.TopPlayer p, long max) {
        LinearLayout r = EcoUi.hbox(ctx);
        r.addView(EcoUi.heading(ctx, String.valueOf(index + 1), d(16), DesignTokens.MUTED),
                fixed(d(26)));
        r.addView(avatar(index), new LinearLayout.LayoutParams(d(28), d(28)));
        TextView name = EcoUi.text(ctx, p.name(), d(15), DesignTokens.TEXT);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(d(130),
                ViewGroup.LayoutParams.MATCH_PARENT);
        nameLp.setMargins(d(8), 0, 0, 0);
        r.addView(name, nameLp);

        BarView bar = new BarView(ctx, s).fraction(p.balance() / (float) max);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(0, d(12), 1F);
        barLp.setMargins(d(8), 0, d(8), 0);
        r.addView(bar, barLp);

        r.addView(EcoUi.strong(ctx, "● " + money(p.balance()), d(15), DesignTokens.GOLD), wrap());
        return r;
    }

    /* --------------------------------------------------------------- players */

    private View playersTable(EconomySnapshot snap, int limit) {
        LinearLayout card = cardBox();
        card.addView(cardTitle("TOP PLAYERS BY GLUONS"), wrap());

        LinearLayout head = EcoUi.hbox(ctx);
        head.addView(EcoUi.heading(ctx, "#", d(13), DesignTokens.MUTED), fixed(d(28)));
        head.addView(EcoUi.heading(ctx, "PLAYER", d(13), DesignTokens.MUTED), fixed(d(215)));
        head.addView(EcoUi.heading(ctx, "BALANCE", d(13), DesignTokens.MUTED), fixed(d(130)));
        head.addView(EcoUi.heading(ctx, "SHARE", d(13), DesignTokens.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1F));
        head.addView(EcoUi.heading(ctx, "%", d(13), DesignTokens.MUTED), fixed(d(62)));
        card.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(22), 0F));

        List<EconomySnapshot.TopPlayer> top = snap.top();
        if (top.isEmpty()) {
            card.addView(emptyRow("ЖУРНАЛ ПУСТ — ГЛЮОНОВ ПОКА НИ У КОГО"),
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
            return card;
        }
        long max = Math.max(1L, top.get(0).balance());
        int count = Math.min(limit, top.size());
        for (int i = 0; i < count; i++) {
            EconomySnapshot.TopPlayer p = top.get(i);
            LinearLayout r = EcoUi.hbox(ctx);
            r.addView(EcoUi.text(ctx, String.valueOf(i + 1), d(14), DesignTokens.MUTED), fixed(d(28)));
            LinearLayout player = EcoUi.hbox(ctx);
            player.addView(avatar(i), new LinearLayout.LayoutParams(d(24), d(24)));
            TextView name = EcoUi.text(ctx, p.name(), d(16), DesignTokens.TEXT);
            name.setMaxLines(1);
            name.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1F);
            nameLp.setMargins(d(8), 0, 0, 0);
            player.addView(name, nameLp);
            r.addView(player, fixed(d(215)));
            r.addView(EcoUi.strong(ctx, money(p.balance()), d(15), DesignTokens.GOLD), fixed(d(130)));

            BarView bar = new BarView(ctx, s).fraction(p.balance() / (float) max);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(0, d(10), 1F);
            barLp.setMargins(0, 0, d(10), 0);
            r.addView(bar, barLp);
            r.addView(EcoUi.text(ctx, String.format(Locale.ROOT, "%.1f%%", p.share()),
                    d(13), DesignTokens.MUTED), fixed(d(62)));
            card.addView(r, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        }
        return card;
    }

    /* ------------------------------------------------------------ transactions */

    private View txCard(EconomySnapshot snap, int limit) {
        LinearLayout card = cardBox();
        card.addView(cardTitle("RECENT TRANSACTIONS"), wrap());

        List<EconomySnapshot.Transaction> list = snap.transactions();
        if (list.isEmpty()) {
            card.addView(emptyRow("ОПЕРАЦИЙ ЕЩЁ НЕ БЫЛО"),
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
            return card;
        }
        int count = Math.min(limit, list.size());
        for (int i = 0; i < count; i++) {
            card.addView(txRow(list.get(i)), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        }
        for (int i = count; i < limit; i++) {
            card.addView(new View(ctx), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        }
        return card;
    }

    private View txRow(EconomySnapshot.Transaction t) {
        LinearLayout r = EcoUi.hbox(ctx);
        r.addView(typePill(t.type()), fixed(d(84)));

        TextView desc = EcoUi.text(ctx, describe(t), d(15), DesignTokens.TEXT);
        desc.setMaxLines(1);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1F);
        descLp.setMargins(d(8), 0, d(6), 0);
        r.addView(desc, descLp);

        boolean minus = "BURN".equals(t.type()) || "TRANSFER".equals(t.type());
        String amount = (minus ? "−" : "+") + money(t.amount());
        r.addView(EcoUi.strong(ctx, amount, d(15),
                minus ? DesignTokens.DANGER : DesignTokens.GREEN), wrap());
        r.addView(EcoUi.text(ctx, time(t.time()), d(13), DesignTokens.MUTED), fixed(d(52)));
        return r;
    }

    private View typePill(String type) {
        int color = switch (type) {
            case "MINT" -> 0xFF1E8F5A;
            case "BURN" -> DesignTokens.DANGER;
            case "ADMIN" -> 0xFFD6A62B;
            default -> DesignTokens.PRIMARY;
        };
        LinearLayout holder = EcoUi.hbox(ctx);
        holder.addView(pill(type, color, DesignTokens.TEXT, d(11)), fixed(d(80)));
        return holder;
    }

    private String describe(EconomySnapshot.Transaction t) {
        return switch (t.type()) {
            case "MINT" -> "Minted" + (t.reason().isBlank() ? "" : " · " + t.reason())
                    + " → " + t.to();
            case "BURN" -> "Burned from " + t.from() + (t.reason().isBlank() ? "" : " · " + t.reason());
            case "ADMIN" -> "Admin adjustment" + (t.reason().isBlank() ? "" : " · " + t.reason());
            default -> t.from() + " → " + t.to();
        };
    }

    /* ---------------------------------------------------------------- prices */

    private View pricesTab(EconomySnapshot snap) {
        LinearLayout col = EcoUi.vbox(ctx);

        List<EconomySnapshot.PriceRow> prices = snap.prices();
        long total = 0L;
        long max = 1L;
        for (EconomySnapshot.PriceRow p : prices) {
            total += p.price();
            if (p.price() > max) max = p.price();
        }
        long avg = prices.isEmpty() ? 0L : total / prices.size();

        LinearLayout kpis = EcoUi.hbox(ctx);
        kpis.addView(kpiCard("◇", DesignTokens.ACCENT, "PRICED ITEMS",
                nf(snap.priceCount() > 0 ? snap.priceCount() : prices.size()), "PRICE LIST"), hWeight(1F, 0));
        kpis.addView(kpiCard("●", DesignTokens.GOLD, "AVERAGE PRICE", money(avg), "GLUONS"), hWeight(1F, d(10)));
        kpis.addView(kpiCard("◆", DesignTokens.ACCENT, "CATALOG VALUE", money(total), "GLUONS"), hWeight(1F, d(10)));
        col.addView(kpis, row(0.17F, 0));

        LinearLayout card = cardBox();
        LinearLayout pricesHead = EcoUi.hbox(ctx);
        pricesHead.addView(cardTitle("ITEM PRICES"), wrap());
        View pricesFlex = new View(ctx);
        pricesHead.addView(pricesFlex, new LinearLayout.LayoutParams(0, 1, 1F));
        String priceSource = snap.priceSource();
        if (priceSource != null && !priceSource.isBlank()) {
            pricesHead.addView(pill(priceSource, sourceColor(priceSource), DesignTokens.TEXT, d(11)),
                    wrap());
        }
        card.addView(pricesHead, fullWrap());
        LinearLayout head = EcoUi.hbox(ctx);
        head.addView(new View(ctx), fixed(d(48)));
        head.addView(EcoUi.heading(ctx, "ITEM", d(13), DesignTokens.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1F));
        head.addView(EcoUi.heading(ctx, "SHARE", d(13), DesignTokens.MUTED), fixed(d(200)));
        head.addView(EcoUi.heading(ctx, "PRICE", d(13), DesignTokens.MUTED), fixed(d(120)));
        card.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(24), 0F));

        if (prices.isEmpty()) {
            card.addView(emptyRow("ЦЕНЫ НЕ ЗАДАНЫ — /coint econ price set <item> <price>"),
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        } else {
            int count = Math.min(12, prices.size());
            for (int i = 0; i < count; i++) {
                EconomySnapshot.PriceRow p = prices.get(i);
                ItemStack stack = stackOf(p.itemId());

                LinearLayout r = EcoUi.hbox(ctx);
                r.setPadding(d(2), 0, d(2), 0);
                r.setBackground(EcoUi.solid(0x00000000, d(8)));

                ItemSurface icon = stack.isEmpty() ? null : newIcon(stack);
                if (icon != null) {
                    r.addView(icon, new LinearLayout.LayoutParams(d(36), d(36)));
                } else {
                    r.addView(new View(ctx), new LinearLayout.LayoutParams(d(36), d(36)));
                }

                LinearLayout cell = EcoUi.vbox(ctx);
                cell.setGravity(Gravity.CENTER_VERTICAL);
                cell.setPadding(d(10), 0, d(6), 0);

                CharSequence nameText = stack.isEmpty()
                        ? p.itemId() : McText.of(stack.getHoverName());
                TextView name = EcoUi.text(ctx, nameText, d(15),
                        stack.isEmpty() ? DesignTokens.MUTED : rarityColor(stack));
                name.setMaxLines(1);
                name.setEllipsize(TextUtils.TruncateAt.END);
                cell.addView(name, wrap());

                TextView idText = EcoUi.text(ctx, p.itemId(), d(11), DesignTokens.MUTED);
                idText.setMaxLines(1);
                idText.setEllipsize(TextUtils.TruncateAt.START);

                LinearLayout idLine = EcoUi.hbox(ctx);
                idLine.addView(idText, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1F));
                String src = p.source() == null ? "" : p.source();
                if (!src.isEmpty()) {
                    TextView badge = pill(src, sourceColor(src), DesignTokens.TEXT, d(9));
                    LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(d(42), d(17));
                    badgeLp.setMargins(d(6), 0, 0, 0);
                    idLine.addView(badge, badgeLp);
                }
                cell.addView(idLine, fullWrap());

                r.addView(cell, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.MATCH_PARENT, 1F));

                BarView bar = new BarView(ctx, s).fraction(p.price() / (float) max);
                LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(d(200), d(11));
                barLp.setMargins(d(8), 0, d(14), 0);
                r.addView(bar, barLp);
                r.addView(EcoUi.strong(ctx, money(p.price()), d(15), DesignTokens.GOLD),
                        fixed(d(120)));

                if (!stack.isEmpty() && tooltipSurface != null) {
                    final ItemStack hoverStack = stack;
                    final Component marketLine = marketLine(p);
                    r.setOnHoverListener((v, event) -> {
                        boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                        tooltipSurface.setStack(in ? hoverStack : ItemStack.EMPTY,
                                in ? marketLine : null);
                        v.setBackground(EcoUi.solid(in ? 0x22175CFF : 0x00000000, d(8)));
                        return false;
                    });
                }

                card.addView(r, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
            }
            for (int i = count; i < 12; i++) {
                card.addView(new View(ctx), new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
            }
            if (snap.priceCount() > count || prices.size() > count) {
                int priceTotal = Math.max(snap.priceCount(), prices.size());
                TextView more = EcoUi.text(ctx, "+" + (priceTotal - count) + " MORE ITEMS",
                        d(13), DesignTokens.MUTED);
                more.setGravity(Gravity.CENTER);
                card.addView(more, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, d(24), 0F));
            }
        }
        col.addView(card, row(1F, d(8)));

        LinearLayout hint = cardBox();
        hint.addView(EcoUi.text(ctx,
                "Задать цену: /coint econ price set <item> <price> · убрать: /coint econ price remove <item>",
                d(15), DesignTokens.MUTED), wrap());
        col.addView(hint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(46), 0F));
        return col;
    }

    /* -------------------------------------------------------------- movement */

    private View movementTab(EconomySnapshot snap) {
        LinearLayout col = EcoUi.vbox(ctx);

        long net = snap.netEmission24h();
        LinearLayout kpis = EcoUi.hbox(ctx);
        kpis.addView(kpiCard("▲", DesignTokens.GREEN, "MINTED 24H", value(snap.minted24h()), "ISSUED"),
                hWeight(1F, 0));
        kpis.addView(kpiCard("▼", DesignTokens.DANGER, "BURNED 24H", value(snap.burned24h()), "REMOVED"),
                hWeight(1F, d(10)));
        kpis.addView(kpiCard("◆", DesignTokens.ACCENT, "TRANSFERRED 24H", value(snap.transferred24h()), "PLAYERS"),
                hWeight(1F, d(10)));
        kpis.addView(kpiCard("◆", net >= 0 ? DesignTokens.GREEN : DesignTokens.DANGER, "NET EMISSION",
                value(net), net >= 0 ? "SUPPLY GROWS" : "SUPPLY SHRINKS"), hWeight(1F, d(10)));
        col.addView(kpis, row(0.40F, 0));

        col.addView(chartCard("SUPPLY MOVEMENT", snap), row(1.35F, d(8)));
        col.addView(volumeByType(snap), row(0.72F, d(8)));
        return col;
    }

    private View volumeByType(EconomySnapshot snap) {
        LinearLayout card = cardBox();
        card.addView(cardTitle("VOLUME BY TYPE - 24H"), wrap());

        long sum = Math.max(1L, snap.minted24h() + snap.burned24h() + snap.transferred24h());
        card.addView(volumeRow("MINT", snap.minted24h(), sum, DesignTokens.GREEN), rowExact(40));
        card.addView(volumeRow("BURN", snap.burned24h(), sum, DesignTokens.DANGER), rowExact(40));
        card.addView(volumeRow("TRANSFER", snap.transferred24h(), sum, DesignTokens.ACCENT), rowExact(40));
        card.addView(filler(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        return card;
    }

    private View volumeRow(String label, long value, long sum, int color) {
        LinearLayout r = EcoUi.hbox(ctx);
        r.addView(EcoUi.heading(ctx, label, d(14), DesignTokens.MUTED), fixed(d(110)));
        BarView bar = new BarView(ctx, s);
        bar.setFillColor(color);
        bar.fraction(value / (float) sum);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(0, d(12), 1F);
        barLp.setMargins(0, 0, d(14), 0);
        r.addView(bar, barLp);
        r.addView(EcoUi.strong(ctx, money(value), d(15), DesignTokens.TEXT), fixed(d(140)));
        return r;
    }

    /* ------------------------------------------------------------------- tops */

    private View topsTab(EconomySnapshot snap) {
        LinearLayout row = EcoUi.hbox(ctx);

        LinearLayout card = cardBox();
        card.addView(cardTitle("TOP PLAYERS BY GLUONS"), wrap());
        LinearLayout head = EcoUi.hbox(ctx);
        head.addView(EcoUi.heading(ctx, "#", d(13), DesignTokens.MUTED), fixed(d(34)));
        head.addView(EcoUi.heading(ctx, "PLAYER", d(13), DesignTokens.MUTED), fixed(d(260)));
        head.addView(EcoUi.heading(ctx, "BALANCE", d(13), DesignTokens.MUTED), fixed(d(150)));
        head.addView(EcoUi.heading(ctx, "SHARE", d(13), DesignTokens.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1F));
        head.addView(EcoUi.heading(ctx, "%", d(13), DesignTokens.MUTED), fixed(d(70)));
        card.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(24), 0F));

        List<EconomySnapshot.TopPlayer> top = snap.top();
        if (top.isEmpty()) {
            card.addView(emptyRow("НЕТ ДАННЫХ — ВЫДАЙ ГЛЮОНЫ ЧЕРЕЗ /coint econ grant"),
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        } else {
            long max = Math.max(1L, top.get(0).balance());
            for (int i = 0; i < top.size(); i++) {
                EconomySnapshot.TopPlayer p = top.get(i);
                LinearLayout r = EcoUi.hbox(ctx);
                r.addView(EcoUi.heading(ctx, String.valueOf(i + 1), d(15), DesignTokens.MUTED), fixed(d(34)));
                LinearLayout player = EcoUi.hbox(ctx);
                player.addView(avatar(i), new LinearLayout.LayoutParams(d(26), d(26)));
                TextView name = EcoUi.text(ctx, p.name(), d(16), DesignTokens.TEXT);
                name.setMaxLines(1);
                name.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.MATCH_PARENT, 1F);
                nameLp.setMargins(d(9), 0, 0, 0);
                player.addView(name, nameLp);
                r.addView(player, fixed(d(260)));
                r.addView(EcoUi.strong(ctx, money(p.balance()), d(15), DesignTokens.GOLD), fixed(d(150)));
                BarView bar = new BarView(ctx, s).fraction(p.balance() / (float) max);
                LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(0, d(12), 1F);
                barLp.setMargins(0, 0, d(12), 0);
                r.addView(bar, barLp);
                r.addView(EcoUi.text(ctx, String.format(Locale.ROOT, "%.1f%%", p.share()),
                        d(14), DesignTokens.MUTED), fixed(d(70)));
                card.addView(r, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
            }
        }
        row.addView(card, hWeight(1.6F, 0));

        LinearLayout side = EcoUi.vbox(ctx);
        List<EconomySnapshot.TopPlayer> tops = snap.top();
        side.addView(concentrationCard(snap, topShare(tops, 1), topShare(tops, 5), topShare(tops, 10)),
                row(1F, 0));
        row.addView(side, hWeight(1F, d(10)));
        return row;
    }

    private double topShare(List<EconomySnapshot.TopPlayer> top, int n) {
        double sum = 0D;
        for (int i = 0; i < Math.min(n, top.size()); i++) sum += top.get(i).share();
        return sum;
    }

    private View concentrationCard(EconomySnapshot snap, double share1, double share5, double share10) {
        LinearLayout card = cardBox();
        card.addView(cardTitle("CONCENTRATION"), wrap());

        card.addView(metricRow("TOP 1 SHARE", String.format(Locale.ROOT, "%.1f%%", share1),
                Math.min(1F, (float) share1 / 100F), DesignTokens.GOLD), rowExact(58));
        card.addView(metricRow("TOP 5 SHARE", String.format(Locale.ROOT, "%.1f%%", share5),
                Math.min(1F, (float) share5 / 100F), DesignTokens.ACCENT), rowExact(58));
        card.addView(metricRow("TOP 10 SHARE", String.format(Locale.ROOT, "%.1f%%", share10),
                Math.min(1F, (float) share10 / 100F), DesignTokens.PRIMARY), rowExact(58));

        card.addView(divider(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, d(1)), 0F));

        card.addView(infoRow("HOLDERS", nf(snap.accounts())), rowExact(34));
        card.addView(infoRow("CIRCULATING", money(snap.circulating())), rowExact(34));
        card.addView(infoRow("MONEY SUPPLY", money(snap.moneySupply())), rowExact(34));
        card.addView(filler(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        return card;
    }

    private View metricRow(String label, String value, float fraction, int color) {
        LinearLayout r = EcoUi.vbox(ctx);
        LinearLayout line = EcoUi.hbox(ctx);
        line.addView(EcoUi.heading(ctx, label, d(13), DesignTokens.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F));
        line.addView(EcoUi.strong(ctx, value, d(16), DesignTokens.TEXT), wrap());
        r.addView(line, wrap());
        BarView bar = new BarView(ctx, s);
        bar.setFillColor(color);
        bar.fraction(fraction);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(10));
        barLp.setMargins(0, d(6), 0, 0);
        r.addView(bar, barLp);
        return r;
    }

    private View infoRow(String label, String value) {
        LinearLayout r = EcoUi.hbox(ctx);
        r.addView(EcoUi.heading(ctx, label, d(13), DesignTokens.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1F));
        r.addView(EcoUi.strong(ctx, value, d(16), DesignTokens.GOLD), wrap());
        return r;
    }

    /* ---------------------------------------------------------------- history */

    private View historyTab(EconomySnapshot snap) {
        LinearLayout card = cardBox();
        LinearLayout titleRow = EcoUi.hbox(ctx);
        titleRow.addView(cardTitle("LEDGER HISTORY"), wrap());
        View flex = new View(ctx);
        titleRow.addView(flex, new LinearLayout.LayoutParams(0, 1, 1F));
        titleRow.addView(EcoUi.heading(ctx,
                snap.ledgerSize() + " ENTRIES · " + money(snap.volume24h()) + " GLUONS / 24H",
                d(13), DesignTokens.MUTED), wrap());
        card.addView(titleRow, fullWrap());

        LinearLayout head = EcoUi.hbox(ctx);
        head.addView(EcoUi.heading(ctx, "#", d(13), DesignTokens.MUTED), fixed(d(40)));
        head.addView(EcoUi.heading(ctx, "TYPE", d(13), DesignTokens.MUTED), fixed(d(104)));
        head.addView(EcoUi.heading(ctx, "DETAILS", d(13), DesignTokens.MUTED),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1F));
        head.addView(EcoUi.heading(ctx, "AMOUNT", d(13), DesignTokens.MUTED), fixed(d(150)));
        head.addView(EcoUi.heading(ctx, "TIME", d(13), DesignTokens.MUTED), fixed(d(70)));
        card.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(24), 0F));

        List<EconomySnapshot.Transaction> list = snap.transactions();
        if (list.isEmpty()) {
            card.addView(emptyRow("ЖУРНАЛ ПУСТ"),
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
            return card;
        }
        for (int i = 0; i < list.size(); i++) {
            EconomySnapshot.Transaction t = list.get(i);
            LinearLayout r = EcoUi.hbox(ctx);
            r.addView(EcoUi.text(ctx, String.valueOf(i + 1), d(13), DesignTokens.MUTED), fixed(d(40)));
            r.addView(typePill(t.type()), fixed(d(104)));
            TextView desc = EcoUi.text(ctx, describe(t), d(15), DesignTokens.TEXT);
            desc.setMaxLines(1);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            r.addView(desc, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1F));
            boolean minus = "BURN".equals(t.type()) || "TRANSFER".equals(t.type());
            r.addView(EcoUi.strong(ctx, (minus ? "−" : "+") + money(t.amount()), d(15),
                    minus ? DesignTokens.DANGER : DesignTokens.GREEN), fixed(d(150)));
            r.addView(EcoUi.text(ctx, time(t.time()), d(13), DesignTokens.MUTED), fixed(d(70)));
            card.addView(r, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        }
        return card;
    }

    /* --------------------------------------------------------------- settings */

    private View settingsTab(EconomySnapshot snap) {
        LinearLayout row = EcoUi.hbox(ctx);

        LinearLayout left = EcoUi.vbox(ctx);
        LinearLayout snapshot = cardBox();
        snapshot.addView(cardTitle("SNAPSHOT"), wrap());
        snapshot.addView(infoRow("SOURCE", "SERVER"), rowExact(34));
        snapshot.addView(infoRow("MODE", demo ? "DEMO DATA" : "ON DEMAND"), rowExact(34));
        snapshot.addView(infoRow("GENERATED", snap.generatedAt() == 0L ? "-" : time(snap.generatedAt())),
                rowExact(34));
        snapshot.addView(infoRow("ACCOUNTS", nf(snap.accounts())), rowExact(34));
        snapshot.addView(infoRow("LEDGER ENTRIES", nf(snap.ledgerSize())), rowExact(34));
        snapshot.addView(filler(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        snapshot.addView(actionButton("REFRESH NOW", () -> EconomyNetwork.requestSnapshot()),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, d(40), 0F));
        left.addView(snapshot, row(1F, 0));

        LinearLayout prices = cardBox();
        prices.addView(cardTitle("PRICE SOURCE"), wrap());
        prices.addView(infoRow("ENTRIES", nf(snap.priceCount() > 0
                ? snap.priceCount() : snap.prices().size())), rowExact(34));
        prices.addView(infoRow("SOURCE", snap.priceSource().isBlank() ? "-" : snap.priceSource()),
                rowExact(34));
        prices.addView(infoRow("STORAGE", "config/coint_economy/pricecalc"), rowExact(34));
        prices.addView(infoRow("EDIT", "/coint econ price set"), rowExact(34));
        prices.addView(filler(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        left.addView(prices, row(1F, d(8)));
        row.addView(left, hWeight(1F, 0));

        LinearLayout right = EcoUi.vbox(ctx);
        LinearLayout access = cardBox();
        access.addView(cardTitle("ACCESS"), wrap());
        access.addView(infoRow("CURRENT", "OP LEVEL 2"), rowExact(34));
        access.addView(infoRow("PLANNED NODE", "coint_economy.admin"), rowExact(34));
        access.addView(infoRow("OPEN", "/coint econ dashboard"), rowExact(34));
        access.addView(filler(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        right.addView(access, row(1F, 0));

        LinearLayout backend = cardBox();
        backend.addView(cardTitle("BACKEND SYNC"), wrap());
        backend.addView(infoRow("STATUS", "OFFLINE"), rowExact(34));
        backend.addView(infoRow("DIRECTION", "TBD"), rowExact(34));
        backend.addView(EcoUi.text(ctx,
                "Синхронизация с бэкендом не подключена: глюоны живут в памяти сервера до рестарта.",
                d(13), DesignTokens.MUTED),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F));
        right.addView(backend, row(1F, d(8)));
        row.addView(right, hWeight(1F, d(10)));
        return row;
    }

    private TextView actionButton(String label, Runnable action) {
        TextView button = EcoUi.heading(ctx, label, d(15), DesignTokens.TEXT);
        button.setGravity(Gravity.CENTER);
        GradientDrawable bg = EcoUi.gradient(DesignTokens.BLUE, DesignTokens.BLUE_DARK, d(8));
        bg.setStroke(Math.max(1, d(1)), DesignTokens.ACCENT);
        button.setBackground(bg);
        button.setOnClickListener(v -> {
            action.run();
            button.setText("REQUESTED...");
        });
        return button;
    }

    /* ---------------------------------------------------------------- helpers */

    private LinearLayout cardBox() {
        LinearLayout box = EcoUi.vbox(ctx);
        GradientDrawable bg = EcoUi.gradient(DesignTokens.CARD_TOP, DesignTokens.CARD_BOTTOM, d(10));
        bg.setStroke(Math.max(1, d(1)), DesignTokens.CARD_EDGE);
        box.setBackground(bg);
        box.setPadding(d(16), d(12), d(16), d(12));
        return box;
    }

    private TextView cardTitle(String text) {
        return EcoUi.heading(ctx, text, d(20), DesignTokens.TEXT);
    }

    private TextView pill(String text, int bg, int fg, float size) {
        TextView tv = EcoUi.heading(ctx, text, size, fg);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(EcoUi.solid(bg, d(10)));
        return tv;
    }

    private View avatar(int index) {
        View v = new View(ctx);
        GradientDrawable g = EcoUi.solid(AVATARS[Math.abs(index) % AVATARS.length], d(5));
        g.setStroke(Math.max(1, d(1)), 0x6662D7FF);
        v.setBackground(g);
        return v;
    }

    private View emptyRow(String text) {
        TextView tv = EcoUi.text(ctx, text, d(16), DesignTokens.MUTED);
        tv.setGravity(Gravity.CENTER);
        return tv;
    }

    private View divider() {
        View v = new View(ctx);
        v.setBackground(EcoUi.solid(DesignTokens.CARD_EDGE, 0F));
        return v;
    }

    private ItemStack stackOf(String itemId) {
        try {
            ResourceLocation id = ResourceLocation.tryParse(itemId);
            if (id == null) return ItemStack.EMPTY;
            return BuiltInRegistries.ITEM.getOptional(id)
                    .map(ItemStack::new).orElse(ItemStack.EMPTY);
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    /** Fresh 3D icon per row. Surfaces must not be reused across renders: the old row keeps
     *  them as children, and re-adding a parented view throws (that blanked the Prices tab). */
    private ItemSurface newIcon(ItemStack stack) {
        try {
            return new ItemSurface(ctx, stack);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Rarity colour of the item name, so diamonds/naquadah read the same as in inventories. */
    private int rarityColor(ItemStack stack) {
        try {
            Integer rgb = stack.getRarity().color.getColor();
            if (rgb != null) return 0xFF000000 | rgb;
        } catch (Throwable ignored) { }
        return DesignTokens.TEXT;
    }

    private int sourceColor(String source) {
        return switch (source) {
            case "MAN" -> DesignTokens.ACCENT;
            case "CMP" -> DesignTokens.PRIMARY;
            case "FLAT" -> DesignTokens.GOLD;
            default -> DesignTokens.MUTED;
        };
    }

    /** Extra vanilla-tooltip line: gluon price + price source + recipe used by the calculator. */
    private Component marketLine(EconomySnapshot.PriceRow p) {
        StringBuilder sb = new StringBuilder("Рынок: ").append(money(p.price())).append(" глюонов");
        if (p.source() != null && !p.source().isBlank()) sb.append(" · ").append(p.source());
        if (p.recipe() != null && !p.recipe().isBlank() && !"flat".equals(p.recipe())) {
            sb.append(" · ").append(p.recipe());
        }
        return Component.literal(sb.toString()).withStyle(ChatFormatting.GOLD);
    }

    private View filler() {
        return new View(ctx);
    }

    private String value(long v) {
        return money(v);
    }

    /** Money: fixed-point milli-gluons rendered with up to three decimals. */
    private String money(long units) {
        return com.coint.economy.economy.GluonMath.format(units);
    }

    private String nf(long v) {
        return GROUP.format(v);
    }

    private String trend(double percent) {
        return String.format(Locale.ROOT, "%s %.1f%%", percent >= 0D ? "▲" : "▼", Math.abs(percent));
    }

    private int trendColor(String trend) {
        if (trend.startsWith("▲")) return DesignTokens.GREEN;
        if (trend.startsWith("▼")) return DesignTokens.DANGER;
        return DesignTokens.MUTED;
    }

    private String time(long epochMillis) {
        return Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(HHMM);
    }

    private LinearLayout.LayoutParams row(float weight, int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, weight);
        lp.setMargins(0, topMargin, 0, 0);
        return lp;
    }

    private LinearLayout.LayoutParams rowExact(float designHeight) {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(designHeight), 0F);
    }

    private LinearLayout.LayoutParams hWeight(float weight, int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, weight);
        lp.setMargins(leftMargin, 0, 0, 0);
        return lp;
    }

    private LinearLayout.LayoutParams fixed(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams fullWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }

    private void closeScreen() {
        try {
            net.minecraft.client.gui.screens.Screen current = Minecraft.getInstance().screen;
            if (current instanceof icyllis.modernui.mc.MuiScreen mui) {
                mui.onBackPressed();
                return;
            }
        } catch (Throwable ignored) {
            // fall through
        }
        Minecraft.getInstance().setScreen(null);
    }
}
