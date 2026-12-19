package com.coint.ui.client.menu;

import com.coint.ui.client.ClientEdition;
import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.L10n;
import com.coint.ui.client.mui.MuiFonts;
import com.coint.ui.client.mui.MuiUi;
import com.coint.ui.client.mui.VectorIcon;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.TextView;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.fml.ModList;

/** COINT title screen. Coordinates below are in a centered 1920 × 1080 design space. */
public final class TitleFragment extends Fragment {
    private static final float DW = 1920F;
    private static final float DH = 1080F;
    private static final float LEFT = 150F, PANEL_W = 818F, GAP = 18F;
    private static final float COL_W = (PANEL_W - GAP) / 2, COL_2 = LEFT + COL_W + GAP;
    private static final float ROW_H = 70F, ROW_STEP = ROW_H + 17F, FIRST_ROW = 620F;
    private static final float LAST_ROW = FIRST_ROW + 3 * ROW_STEP;
    private static final int INK = 0xFFEAF0FF;
    private static final int MUTED = 0xFFA8BFDF;
    private static final int DIM = 0xFF8095B8;
    private static final int GREEN = 0xFF3BE6B3;

    private Context ctx;
    private FrameLayout root;
    private final MenuClickGuard clickGuard = new MenuClickGuard();
    private AbsoluteLayout actions, routes;
    private boolean choosingRoute;
    private TextView directPing, mirrorPing;
    private View dot;
    private View signal;
    private TextView statusView;
    private TextView onlineView;
    private TextView scopeView;
    private TextView pingView;
    private TextView reactorCaption;
    private TitleReactor reactor;
    private CointServerStatus.State displayed;
    private int retry;

    /** Called on the ModernUI thread while the title screen is open. */
    public void updateStatus() {
        if (onlineView == null) return;
        if (choosingRoute) {
            updateLatency(directPing, false);
            updateLatency(mirrorPing, true);
        }
        var state = CointServerStatus.state();
        HubPing reply = state.ping();
        boolean online = reply != null;
        int remaining = online || state.checking() ? 0 : state.retrySeconds();
        if (displayed == state && retry == remaining) return;
        displayed = state;
        retry = remaining;
        int color = online ? GREEN : state.checking() ? MUTED : 0xFFFF8390;
        dot.setBackground(MuiUi.solid(color, d(9)));
        signal.setVisibility(online ? View.VISIBLE : View.INVISIBLE);
        statusView.setTextColor(online ? INK : color);
        updateLine(statusView, L10n.tr(online ? "coint_ui.menu.hub_online" : state.checking()
                ? "coint_ui.server.checking" : "coint_ui.server.hub_no_reply"), 20, 148);
        updateLine(onlineView, state.countText(), 26, 160);
        updateLine(scopeView, online ? L10n.tr(reply.network()
                ? "coint_ui.menu.network" : "coint_ui.menu.hub_only") : "", 18, 200);
        pingView.setPadding(online ? d(40) : 0, 0, 0, 0);
        String ping = online ? L10n.tr("coint_ui.menu.ping", reply.millis())
                : state.checking() ? "…" : L10n.tr("coint_ui.server.retry", remaining);
        updateLine(pingView, ping, online ? 20 : 15, online ? 87 : 140);
        HubPing.Reactor progress = online ? reply.reactor() : null;
        reactor.setProgress(state.construction());
        String caption = L10n.tr("coint_ui.menu.construction.projection");
        if (progress == null && state.construction() != null) {
            String percent = java.math.BigDecimal.valueOf(state.construction().basisPoints(), 2).stripTrailingZeros().toPlainString();
            caption = L10n.tr("coint_ui.menu.construction.cached", percent + "%");
        } else if (progress != null && (progress.build() != null || progress.state().equals("collecting") || progress.state().equals("paused"))) {
            String percent = java.math.BigDecimal.valueOf(progress.basisPoints(), 2).stripTrailingZeros().toPlainString();
            String section = progress.build() == null ? "reactor." : "construction.";
            caption = L10n.tr("coint_ui.menu." + section + progress.state(), percent + "%");
        }
        updateLine(reactorCaption, caption, 18, 628);
    }

    private void updateLine(TextView view, String text, float size, float width) {
        view.setTextSize(icyllis.modernui.resources.TypedValue.COMPLEX_UNIT_PX, size * s);
        view.setText(text);
        MuiUi.fitToWidth(view, width * s);
    }

    private float s = 1F;
    private int laidOutW = -1;
    private int laidOutH = -1;
    private boolean rebuildPosted;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                if (clickGuard.beforeDispatch(event)) return true;
                boolean handled = super.dispatchTouchEvent(event);
                clickGuard.afterDispatch(event);
                return handled;
            }
        };
        this.root.setBackground(MuiUi.solid(0xFF03060C, 0F));
        rebuild();
        // ModernUI's DisplayMetrics can be in a different density than the view coordinates, which
        // made the artboard shrink on ultrawide fullscreen. The laid-out size is authoritative.
        root.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int w = right - left;
            int h = bottom - top;
            if (w > 0 && h > 0 && (w != laidOutW || h != laidOutH)) {
                laidOutW = w;
                laidOutH = h;
                scheduleRebuild();
            }
        });
        return root;
    }

    /**
     * Rebuild on the next UI-thread message instead of inside {@code onLayout}: removing the
     * hovered view during layout detaches its ModernUI tooltip window from WindowGroup mid-loop,
     * which crashes {@code WindowGroup.onLayout} with an NPE.
     */
    private void scheduleRebuild() {
        if (root == null || rebuildPosted) return;
        rebuildPosted = true;
        if (!root.post(() -> {
            rebuildPosted = false;
            if (root == null || !root.isAttachedToWindow()) return;
            rebuild();
        })) {
            rebuildPosted = false;
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        clickGuard.onResume();
    }

    private void rebuild() {
        if (root == null || ctx == null) return;
        if (root.isInLayout()) {
            scheduleRebuild();
            return;
        }
        root.removeAllViews();

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = laidOutW > 0 ? laidOutW : dm.widthPixels;
        int vh = laidOutH > 0 ? laidOutH : dm.heightPixels;
        if (vw <= 0 || vh <= 0) {
            vw = Minecraft.getInstance().getWindow().getWidth();
            vh = Minecraft.getInstance().getWindow().getHeight();
        }
        this.s = Math.min(vw / DW, vh / DH);
        if (this.s <= 0F) this.s = 1F;

        root.addView(new TitleBackdropView(ctx), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(d(DW), d(DH), Gravity.CENTER));
        buildHeader(canvas);
        buildBrand(canvas);
        buildReactor(canvas);
        buildStatus(canvas);
        actions = new AbsoluteLayout(ctx);
        routes = new AbsoluteLayout(ctx);
        canvas.addView(actions, new AbsoluteLayout.LayoutParams(d(DW), d(DH), 0, 0));
        canvas.addView(routes, new AbsoluteLayout.LayoutParams(d(DW), d(DH), 0, 0));
        buildActions(actions);
        buildRoutes(routes);
        showRoutes(choosingRoute);
        buildFooter(canvas);
        displayed = null;
        updateStatus();
    }

    private TextView text(String value, float size, int color, float width, boolean bold) {
        TextView view = MuiUi.textFixed(ctx, value, size * s, color, bold ? tekturBold() : tektur());
        MuiUi.fitToWidth(view, width * s);
        return view;
    }

    private View line(int color) {
        View view = new View(ctx);
        view.setBackground(MuiUi.solid(color, 0F));
        return view;
    }

    private void buildHeader(AbsoluteLayout canvas) {
        at(canvas, new VectorIcon(ctx, VectorIcon.USER, 0xFF6399FF, 44F * s), 116, 35, 44, 44);
        String name = Minecraft.getInstance().getUser().getName();
        at(canvas, text(L10n.tr("coint_ui.menu.welcome", name), 26, INK, 920, true), 185, 29, 930, 56);
        at(canvas, line(0xBE376CD1), 116, 108, 1688, 1);
    }

    private void buildBrand(AbsoluteLayout canvas) {
        ImageView mark = logoImage();
        if (mark != null) at(canvas, mark, LEFT, 154, 152, 152);
        TextView wordmark = MuiUi.textFixed(ctx, L10n.tr("coint_ui.brand.name"), 100 * s, INK, MuiUi.brand());
        MuiUi.fitToWidth(wordmark, 634 * s);
        at(canvas, wordmark, 331, 143, 646, 105);
        boolean expert = ClientEdition.expert();
        TextView edition = MuiUi.textFixed(ctx, expert ? "EXPERT" : "NORMAL",
                24 * s, expert ? 0xFFFFCA54 : 0xFF7DBFFF, MuiUi.brand());
        at(canvas, edition, 337, 234, 380, 40);
        at(canvas, text(L10n.tr("coint_ui.menu.tagline"), 32, INK, 813, true), 152, 330, PANEL_W, 48);
    }

    private void buildReactor(AbsoluteLayout canvas) {
        reactor = new TitleReactor(ctx);
        at(canvas, reactor, 1000, 134, 834, 662);
        reactorCaption = text("", 18, 0xFF93DFFF, 628, false);
        reactorCaption.setGravity(Gravity.CENTER);
        at(canvas, reactorCaption, 1097, 803, 640, 36);

        MenuButton news = MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.news"), VectorIcon.BELL,
                null, () -> openExternal("https://cubeofinterest.ru/news/gto-rassvet"));
        news.setTooltipText(L10n.tr("coint_ui.menu.news_hint"));
        at(canvas, news, 1285, LAST_ROW + 4, 264, ROW_H - 8);
    }

    private void buildStatus(AbsoluteLayout canvas) {
        FrameLayout strip = new FrameLayout(ctx);
        var bg = MuiUi.gradient(0xDB0A182F, 0xE2040D1D, 16 * s);
        bg.setStroke(d(1), 0xFF29518B);
        strip.setBackground(bg);
        strip.setOnClickListener(v -> CointServerStatus.retryNow());
        atPanel(canvas, strip, LEFT, 410, PANEL_W, 62);

        dot = new View(ctx);
        atFrame(strip, dot, 24, 23, 16, 16);
        statusView = text("", 20, INK, 148, false);
        atFrame(strip, statusView, 53, 1, 152, 60);
        atFrame(strip, line(0x9E5381C6), 210, 14, 1, 34);
        atFrame(strip, new VectorIcon(ctx, VectorIcon.USER, INK, 32 * s), 239, 15, 32, 32);
        onlineView = text("", 26, INK, 160, true);
        onlineView.setGravity(Gravity.CENTER);
        atFrame(strip, onlineView, 277, 1, 164, 60);
        scopeView = text("", 18, 0xFFC7D8F7, 200, false);
        atFrame(strip, scopeView, 455, 1, 205, 60);
        atFrame(strip, line(0x9E5381C6), 664, 14, 1, 34);
        FrameLayout bars = new FrameLayout(ctx);
        for (int i = 0; i < 4; i++) {
            atFrame(bars, line(GREEN), i * 8, 18 - 6 * i, 5, 7 + 6 * i);
        }
        signal = bars;
        atFrame(strip, bars, 687, 18, 32, 26);
        pingView = text("", 20, INK, 136, true);
        pingView.setGravity(Gravity.CENTER);
        atFrame(strip, pingView, 671, 1, 140, 60);
    }

    private void buildActions(AbsoluteLayout canvas) {
        MenuButton play = MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.play"), VectorIcon.PLAY,
                null, () -> CointServerStatus.play(CointTitleHook.currentTitle()));
        if (!CointServerStatus.primaryAvailable() && !CointServerStatus.mirrorAvailable()) {
            play.setAlpha(0.45F);
            play.setClickable(false);
        }
        atPanel(canvas, play, LEFT, 500, PANEL_W, 94);
        String icons = "/assets/coint_ui/textures/gui/menu/icons/";
        MenuButton[] actions = {
                MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.shop"), VectorIcon.WALLET,
                        "/assets/coint_economy/textures/gui/icons/ph_cart_w.png",
                        () -> openExternal("https://cubeofinterest.ru/shop/catalog/servers/4?gto_mode="
                                + (ClientEdition.expert() ? "expert" : "normal"))),
                MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.discord"), VectorIcon.HEX,
                        icons + "icon_discord.png", () -> openExternal(ClientPrefs.link("discord"))),
                MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.singleplayer"), VectorIcon.USER, null,
                        () -> openLater(() -> icyllis.modernui.mc.MuiModApi.get().createScreen(
                                new SingleplayerFragment(), CointTitleHook.subScreenCallback(), self()))),
                MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.settings"), VectorIcon.GEAR, null,
                        () -> openLater(() -> new OptionsScreen(self(), Minecraft.getInstance().options))),
                MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.site"), VectorIcon.HEX,
                        icons + "icon_site.png", () -> openExternal(ClientPrefs.link("site"))),
                MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.telegram"), VectorIcon.HEX,
                        icons + "icon_telegram.png", () -> openExternal(ClientPrefs.link("telegram"))),
                MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.support"), VectorIcon.HEX,
                        icons + "icon_support.png", () -> openExternal(ClientPrefs.link("support"))),
                MenuButton.title(ctx, s, L10n.tr("coint_ui.menu.quit"), VectorIcon.EXIT,
                        icons + "icon_exit.png", () -> Minecraft.getInstance().stop())
        };
        for (int i = 0; i < actions.length; i++) {
            float x = i % 2 == 0 ? LEFT : COL_2;
            atPanel(canvas, actions[i], x, FIRST_ROW + (i / 2) * ROW_STEP, COL_W, ROW_H);
        }
    }

    void showRoutes(boolean show) {
        if (routes == null) return;
        choosingRoute = show;
        actions.setVisibility(show ? View.GONE : View.VISIBLE);
        routes.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            updateLatency(directPing, false);
            updateLatency(mirrorPing, true);
        }
    }

    private void buildRoutes(AbsoluteLayout canvas) {
        atPanel(canvas, text(L10n.tr("coint_ui.menu.route.title"), 34, INK, PANEL_W, true),
                LEFT, 500, PANEL_W, 55);
        directPing = routeButton(canvas, false, 578, CointServerStatus.primaryAvailable());
        mirrorPing = routeButton(canvas, true, 732, CointServerStatus.mirrorAvailable());
        MenuButton back = new MenuButton(ctx, s, L10n.tr("coint_ui.sp.back"), false, false,
                VectorIcon.CLOSE, true, () -> CointTitleHook.showRoutes(false));
        atPanel(canvas, back, LEFT, LAST_ROW, 224, ROW_H);
    }

    private TextView routeButton(AbsoluteLayout canvas, boolean mirror, float y, boolean available) {
        String key = mirror ? "coint_ui.menu.route.mirror" : "coint_ui.menu.route.direct";
        MenuButton button = MenuButton.route(ctx, s, L10n.tr(key), mirror, () -> {
            Screen parent = CointTitleHook.currentTitle();
            Minecraft mc = Minecraft.getInstance();
            if (parent != null && mc.screen == parent && mc.level == null) {
                CointServerStatus.connect(mirror, parent);
            }
        });
        atPanel(canvas, button, LEFT, y, PANEL_W, 134);
        String hint = L10n.tr(available ? key + "_hint" : "coint_ui.menu.route.unconfigured");
        atFrame(button, text(hint, 19, MUTED, 500, false), 92, 72, 506, 34);
        if (!available) {
            button.setEnabled(false);
            button.setAlpha(0.45F);
            return null;
        }
        TextView latency = text("", 20, GREEN, 152, true);
        latency.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        atFrame(button, latency, 606, 0, 154, 134);
        return latency;
    }

    private void updateLatency(TextView view, boolean mirror) {
        if (view == null) return;
        long ms = CointServerStatus.latency(mirror);
        String value = ms == HubPing.CHECKING ? "…" : ms == HubPing.NO_REPLY
                ? L10n.tr("coint_ui.menu.route.no_reply") : L10n.tr("coint_ui.menu.ping", ms);
        if (value.contentEquals(view.getText())) return;
        view.setTextColor(ms > 0 ? GREEN : ms == HubPing.NO_REPLY ? 0xFFFFCA54 : MUTED);
        updateLine(view, value, 20, 152);
    }

    private void buildFooter(AbsoluteLayout canvas) {
        at(canvas, line(0xBE376CD1), 70, 998, 1780, 1);
        at(canvas, text("CUBE OF INTEREST", 16, MUTED, 540, false), 78, 1009, 550, 26);
        at(canvas, text(L10n.tr("coint_ui.menu.legal1"), 11, DIM, 1090, false), 78, 1040, 1100, 19);
        TextView build = text(buildLine(), 16, MUTED, 712, false);
        build.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        at(canvas, build, 1122, 1009, 720, 26);
        TextView mods = text(L10n.tr("coint_ui.menu.mods_loaded", modCount()), 12, DIM, 512, false);
        mods.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        at(canvas, mods, 1322, 1040, 520, 19);
    }

    private static ImageDrawable LOGO;

    private ImageView logoImage() {
        try {
            if (LOGO == null) {
                try (java.io.InputStream in = TitleFragment.class.getResourceAsStream(
                        "/assets/coint_ui/textures/gui/menu/coint_mark.png")) {
                    if (in == null) return null;
                    LOGO = new ImageDrawable(new java.io.ByteArrayInputStream(in.readAllBytes()));
                }
            }
            ImageView view = new ImageView(ctx);
            view.setImageDrawable(LOGO);
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            return view;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MENU] logo unavailable: {}", t.toString());
            return null;
        }
    }

    private Screen self() {
        Screen screen = Minecraft.getInstance().screen;
        return screen != null ? screen : null;
    }

    /**
     * Buttons run on ModernUI's UI thread; both the vanilla screen constructor and
     * {@code Minecraft.setScreen} touch RenderSystem, so they must run on the render thread.
     * The factory is called there, which is why the callers pass a supplier and not a screen.
     */
    private void openLater(java.util.function.Supplier<Screen> factory) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            try {
                minecraft.setScreen(factory.get());
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[MENU] cannot open screen: {}", t.toString());
            }
        });
    }

    private void openExternal(String url) {
        if (url == null || url.isBlank()) return;
        Minecraft.getInstance().execute(() -> {
            try {
                Util.getPlatform().openUri(url);
            } catch (Throwable ignored) {
                // malformed config entry: do not break the menu
            }
        });
    }

    /* ------------------------------------------------------------------ helpers */

    private int modCount() {
        try {
            return ModList.get().size();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private String buildLine() {
        String version = "dev";
        try {
            version = ModList.get().getModContainerById("coint_ui")
                    .map(c -> c.getModInfo().getVersion().toString())
                    .orElse("dev");
        } catch (Throwable ignored) {
            // keep dev
        }
        return "MINECRAFT " + SharedConstants.getCurrentVersion().getName()
                + "  ·  COINT GTO " + version;
    }

    private static Typeface tektur() {
        return MuiFonts.loadRaw("/assets/coint_ui/fonts/Tektur-Regular.ttf");
    }

    private static Typeface tekturBold() {
        return MuiFonts.loadRaw("/assets/coint_ui/fonts/Tektur-SemiBold.ttf");
    }

    private int d(float design) {
        return Math.max(1, Math.round(design * s));
    }

    private void at(AbsoluteLayout parent, View child, float x, float y, float w, float h) {
        parent.addView(child, new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y)));
    }

    // Round shared column edges, not individual widths, so all button rows end at the same pixel.
    private void atPanel(AbsoluteLayout parent, View child, float x, float y, float w, float h) {
        int left = d(x);
        parent.addView(child, new AbsoluteLayout.LayoutParams(d(x + w) - left, d(h), left, d(y)));
    }

    private void atFrame(FrameLayout parent, View child, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                d(w), d(h), Gravity.START | Gravity.TOP);
        lp.leftMargin = d(x);
        lp.topMargin = d(y);
        parent.addView(child, lp);
    }
}
