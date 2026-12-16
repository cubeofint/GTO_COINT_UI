package com.coint.ui.client.menu;

import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.L10n;
import com.coint.ui.client.mui.MuiAnim;
import com.coint.ui.client.mui.MuiFonts;
import com.coint.ui.client.mui.MuiUi;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.TextView;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraftforge.fml.ModList;

/**
 * The COINT title screen.
 *
 * <p>Laid out on the same 1920x1080 artboard as the dashboard: the wordmark and the tagline live on
 * the left, the action card on the right, and the legal footer always stays at the bottom. The
 * background is a real animated view, not a bitmap, so it reacts to the window size and to the
 * "decorative motion" preference.</p>
 */
public final class TitleFragment extends Fragment {
    private static final float DW = 1920F;
    private static final float DH = 1080F;

    private static final int INK = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFF64789C;
    private static final int CYAN = 0xFF62D7FF;

    private static ImageDrawable SPACE;

    private Context ctx;
    private FrameLayout root;
    private TitleBackdropView backdropView;
    private OrbitView orbitView;
    private TitleMarkView markView;
    private SheenView sheenView;
    private FrameLayout cardView;
    private TextView onlineView;
    private TextView pingView;
    private TextView statusView;
    private OnlineRingView onlineRing;
    private String lastOnline = "";
    private String lastStatus = "";
    private String lastPingText = "";
    private int lastPingState = -1;

    /** ClientSetup posts this to the ModernUI thread while the title screen is open. */
    public void updateStatus() {
        if (onlineView == null) return;
        var state = CointServerStatus.state();
        HubPing reply = state.ping();
        boolean online = reply != null;
        boolean offline = !online && !state.checking();

        String text = state.countText();
        if (!text.equals(lastOnline)) {
            lastOnline = text;
            onlineView.setText(text);
        }
        onlineView.setTextColor(online ? 0xFF2FE18A : offline ? 0xFF93A3B8 : 0xFF7FC8B0);

        // Chip: PING when online, retry countdown when offline, "checking" until the first answer.
        int pingState = state.checking() ? 0 : online ? 1 : 2;
        String pingText;
        if (state.checking()) {
            pingText = L10n.tr("coint_ui.server.checking");
        } else if (online) {
            pingText = L10n.tr("coint_ui.server.ping", reply.millis());
        } else {
            pingText = L10n.tr("coint_ui.server.retry", state.retrySeconds());
        }
        if (pingView != null && !pingText.equals(lastPingText)) {
            lastPingText = pingText;
            pingView.setText(pingText);
        }
        if (pingView != null && pingState != lastPingState) {
            lastPingState = pingState;
            icyllis.modernui.graphics.drawable.GradientDrawable chip = MuiUi.solid(
                    pingState == 1 ? 0xFF0A2A24 : pingState == 2 ? 0xFF23101A : 0xFF0A2028,
                    Math.round(8F * s));
            chip.setStroke(Math.max(1, Math.round(1F * s)),
                    pingState == 1 ? 0x331E7F63 : pingState == 2 ? 0x66A33A4C : 0x331E7F8C);
            pingView.setBackground(chip);
            pingView.setTextColor(pingState == 1 ? 0xFF7FFFD4
                    : pingState == 2 ? 0xFFFF8A9A : 0xFF7FC8B0);
        }

        if (onlineRing != null) {
            onlineRing.setOnline(online ? reply.online() : 0, online ? reply.max() : 0, online, offline);
        }
        if (statusView != null) {
            String status = L10n.tr(online
                    ? (reply.network() ? "coint_ui.server.status_network" : "coint_ui.server.status_hub")
                    : offline ? "coint_ui.server.hub_no_reply" : "coint_ui.server.checking");
            if (!status.equals(lastStatus)) {
                lastStatus = status;
                statusView.setText(status);
                statusView.setTextColor(online ? 0xFF2FE18A : offline ? 0xFFFF6B7C : 0xFF7FC8B0);
            }
        }
    }
    private float s = 1F;
    private int laidOutW = -1;
    private int laidOutH = -1;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx);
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
                rebuild();
            }
        });
        return root;
    }

    private void rebuild() {
        if (root == null || ctx == null) return;
        root.removeAllViews();

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels;
        int vh = dm.heightPixels;
        if (vw <= 0 || vh <= 0) {
            vw = Minecraft.getInstance().getWindow().getWidth();
            vh = Minecraft.getInstance().getWindow().getHeight();
        }
        this.s = Math.min(vw / DW, vh / DH);
        if (this.s <= 0F) this.s = 1F;

        TitleBackdropView backdrop = new TitleBackdropView(ctx);
        this.backdropView = backdrop;
        root.addView(backdrop, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(
                d(DW), d(DH), Gravity.CENTER));

        buildBrand(canvas);

        View divider = new View(ctx);
        divider.setBackground(MuiUi.gradient(0x001C3768, 0x331C3768, 0F));
        at(canvas, divider, 1052F, 300F, 1F, 477F);

        buildOnlineCard(canvas);
        buildCard(canvas);



        buildBottomBar();



        // Decorative animation is intentionally off here: the menu is a static premium layout.
    }

    /* ------------------------------------------------------------------ chrome */

    private void buildTopBar(AbsoluteLayout canvas) {
        String badge = com.coint.ui.client.ClientBranding.badge();
        if (badge.isBlank()) badge = com.coint.ui.config.CointLaunchArgs.badge();
        if (badge.isBlank() && com.coint.ui.client.ClientEdition.expert()) badge = "GTO EXPERT";
        if (!badge.isBlank()) {
            TextView expert = MuiUi.textFixed(ctx, badge, 12F * s, 0xFFFFD166,
                    tekturBold());
            expert.setGravity(Gravity.CENTER);
            GradientDrawable bg = MuiUi.solid(0x1AFFD166, d(9));
            bg.setStroke(Math.max(1, d(1)), 0xFFFFD166);
            expert.setBackground(bg);
            at(canvas, expert, 1250F, 32F, 220F, 24F);
        }

        TextView pack = MuiUi.textFixed(ctx, "GREG TECH ODYSSEY", 14F * s, MUTED, MuiUi.alumniBold());
        pack.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        at(canvas, pack, 1500F, 34F, 380F, 20F);

        TextView build = MuiUi.textFixed(ctx, buildLine(), 11F * s, DIM,
                MuiFonts.loadRaw("/assets/coint_ui/fonts/Inter-Regular.ttf"));
        build.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        at(canvas, build, 1400F, 58F, 480F, 18F);
    }

    private void buildBrand(AbsoluteLayout canvas) {
        ImageView mark = logoImage();
        if (mark != null) {
            at(canvas, mark, 150F, 360F, 150F, 150F);
        }

        TextView wordmark = MuiUi.textFixed(ctx, L10n.tr("coint_ui.brand.name"), 100F * s, INK,
                MuiUi.brand());
        MuiUi.fitToWidth(wordmark, 650F * s);
        at(canvas, wordmark, 330F, 350F, 700F, 110F);

        // Edition tag sits right under the COINT GTO wordmark, in the brand (Palui) face.
        boolean expert = com.coint.ui.client.ClientEdition.expert();
        TextView editionTag = MuiUi.textFixed(ctx, expert ? "EXPERT" : "NORMAL",
                18F * s, expert ? 0xFFFFD166 : MUTED, MuiUi.brand());
        at(canvas, editionTag, 340F, 446F, 320F, 24F);

        TextView tagline = MuiUi.textFixed(ctx, L10n.tr("coint_ui.menu.tagline"), 21F * s, INK,
                tekturBold());
        MuiUi.fitToWidth(tagline, 650F * s);
        at(canvas, tagline, 340F, 498F, 660F, 32F);

        // ModernUI can clip wrapped lines on the title canvas. Fit each localized line.
        String[] lines = L10n.tr("coint_ui.menu.about").split("\n");
        for (int i = 0; i < lines.length; i++) {
            TextView line = MuiUi.textFixed(ctx, lines[i], 17F * s, 0xFFACBFDE, tektur());
            MuiUi.fitToWidth(line, 650F * s);
            at(canvas, line, 340F, 542F + 27F * i, 660F, 26F);
            if (ClientPrefs.motionFx()) entrance(line, 1, 24F * s);
        }

        View rule = new View(ctx);
        rule.setBackground(MuiUi.gradient(0x004169F5, 0x554169F5, 0F));
        at(canvas, rule, 340F, 642F, 440F, 1F);

        String name = Minecraft.getInstance().getUser().getName();
        TextView welcome = MuiUi.textFixed(ctx,
                L10n.tr("coint_ui.menu.welcome", name), 15F * s, 0xFFB7C8E6, tekturBold());
        at(canvas, welcome, 340F, 658F, 520F, 24F);

        if (ClientPrefs.motionFx()) {
            entrance(wordmark, 0, 24F * s);
            entrance(tagline, 1, 24F * s);
            entrance(welcome, 2, 24F * s);
        }
    }

    private void buildOnlineCard(AbsoluteLayout canvas) {
        // A resize replaces the views, even when the last ping hasn't changed.
        lastOnline = lastStatus = lastPingText = "";
        lastPingState = -1;
        float x = 1080F;
        float y = 300F;
        float w = 690F;
        float h = 116F;

        FrameLayout card = new FrameLayout(ctx);
        card.setBackground(MuiUi.gradient(0xF20A1920, 0xF4060E16, 16F * s));
        ((icyllis.modernui.graphics.drawable.GradientDrawable) card.getBackground())
                .setStroke(Math.max(1, Math.round(1F * s)), 0xFF1E4E5C);
        at(canvas, card, x, y, w, h);

        onlineRing = new OnlineRingView(ctx);
        atFrame(card, onlineRing, 22F, 28F, 62F, 62F);

        TextView label = MuiUi.textFixed(ctx, L10n.tr("coint_ui.server.online_label"),
                12F * s, 0xFF7FC8B0, tekturBold());
        atFrame(card, label, 100F, 11F, 320F, 17F);

        onlineView = MuiUi.textFixed(ctx, "", 30F * s, MUTED, tekturBold());
        atFrame(card, onlineView, 100F, 26F, 300F, 38F);

        statusView = MuiUi.textFixed(ctx, "", 13F * s, 0xFF2FE18A, tekturBold());
        atFrame(card, statusView, 100F, 64F, 340F, 20F);

        String serverText = com.coint.ui.client.ClientBranding.serverLine();
        if (serverText.isBlank()) serverText = com.coint.ui.config.CointLaunchArgs.serverLine();
        if (serverText.isBlank()) serverText = "GREG TECH ODYSSEY · COINT GTO";
        TextView server = MuiUi.textFixed(ctx, serverText, 9F * s,
                DIM, tektur());
        atFrame(card, server, 100F, 84F, 340F, 14F);

        View divider = new View(ctx);
        divider.setBackground(MuiUi.gradient(0x001E4E5C, 0x551E4E5C, 0F));
        atFrame(card, divider, 450F, 20F, 1F, 76F);

        pingView = MuiUi.textFixed(ctx, "", 11.5F * s, 0xFF7FFFD4, tekturBold());
        pingView.setGravity(Gravity.CENTER);
        pingView.setBackground(MuiUi.solid(0xFF0A2A24, 8F * s));
        pingView.setPadding(Math.round(9F * s), Math.round(2F * s),
                Math.round(9F * s), Math.round(2F * s));
        pingView.setOnClickListener(v -> CointServerStatus.retryNow());
        atFrame(card, pingView, 474F, 45F, 192F, 26F);

        updateStatus();
    }

    private void buildCard(AbsoluteLayout canvas) {
        float x = 1080F;
        float y = 440F;
        float w = 690F;
        float h = 337F;

        FrameLayout card = new FrameLayout(ctx);
        this.cardView = card;
        card.setBackground(MuiUi.gradient(0xF20A1424, 0xF4060A12, 18F * s));
        ((icyllis.modernui.graphics.drawable.GradientDrawable) card.getBackground())
                .setStroke(Math.max(1, Math.round(1F * s)), 0xFF1E3E78);
        at(canvas, card, x, y, w, h);

        SheenView sheen = new SheenView(ctx, 18F * s);
        this.sheenView = sheen;
        card.addView(sheen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        MenuButton play = new MenuButton(ctx, s, L10n.tr("coint_ui.menu.play"), true, false,
                com.coint.ui.client.mui.VectorIcon.PLAY, true,
                () -> CointServerStatus.play(CointTitleHook.currentTitle()));
        if (!CointServerStatus.primaryAvailable() && !CointServerStatus.mirrorAvailable()) {
            play.setAlpha(0.45F);
            play.setClickable(false);
        }
        atFrame(card, play, 20F, 20F, 650F, 80F);

        MenuButton shop = new MenuButton(ctx, s, L10n.tr("coint_ui.menu.shop"),
                "/assets/coint_economy/textures/gui/icons/ph_cart_w.png",
                () -> openExternal("https://cubeofinterest.ru/shop/catalog/servers/4?gto_mode="
                        + (com.coint.ui.client.ClientEdition.expert() ? "expert" : "normal")));
        atFrame(card, shop, 20F, 112F, 320F, 58F);

        MenuButton discord = new MenuButton(ctx, s, L10n.tr("coint_ui.menu.discord"),
                "/assets/coint_ui/textures/gui/menu/icons/icon_discord.png",
                () -> openExternal(ClientPrefs.link("discord")));
        atFrame(card, discord, 350F, 112F, 320F, 58F);

        MenuButton single = new MenuButton(ctx, s, L10n.tr("coint_ui.menu.singleplayer"),
                false, false, com.coint.ui.client.mui.VectorIcon.USER, false,
                () -> openLater(() -> icyllis.modernui.mc.MuiModApi.get().createScreen(
                        new SingleplayerFragment(), CointTitleHook.subScreenCallback(), self())));
        atFrame(card, single, 20F, 182F, 320F, 56F);

        MenuButton settings = new MenuButton(ctx, s, L10n.tr("coint_ui.menu.settings"),
                false, false, com.coint.ui.client.mui.VectorIcon.GEAR, false,
                () -> openLater(() -> new OptionsScreen(self(), Minecraft.getInstance().options)));
        atFrame(card, settings, 350F, 182F, 320F, 56F);

        // Centre the remaining shortcuts below the two columns.
        atFrame(card, new IconButton(ctx, s, "icon_site.png", false, L10n.tr("coint_ui.menu.site"),
                () -> openExternal(ClientPrefs.link("site"))), 179F, 250F, 67F, 67F);
        atFrame(card, new IconButton(ctx, s, "icon_telegram.png", false, "Telegram",
                () -> openExternal(ClientPrefs.link("telegram"))), 258F, 250F, 67F, 67F);
        atFrame(card, new IconButton(ctx, s, "icon_support.png", false, L10n.tr("coint_ui.menu.support"),
                () -> openExternal(ClientPrefs.link("support"))), 337F, 250F, 67F, 67F);
        atFrame(card, new IconButton(ctx, s, "icon_exit.png", true, L10n.tr("coint_ui.menu.quit"),
                () -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    minecraft.execute(minecraft::stop);
                }), 416F, 250F, 96F, 67F);




    }

    private View chip(CharSequence text, Runnable action) {
        return chip(text, action, false);
    }

    private View chip(CharSequence text, Runnable action, boolean danger) {
        FrameLayout chip = new FrameLayout(ctx);
        chip.setBackground(MuiUi.solid(0xFF0A1526, 10F * s));
        var bg = (icyllis.modernui.graphics.drawable.GradientDrawable) chip.getBackground();
        bg.setStroke(Math.max(1, Math.round(1F * s)), danger ? 0xFF3A1E2A : 0xFF14294C);
        int baseColor = danger ? 0xFFFF7A8A : MUTED;
        TextView label = MuiUi.textFixed(ctx, text, 10.5F * s, baseColor, tekturBold());
        label.setGravity(Gravity.CENTER);
        MuiUi.fitToWidth(label, 140F * s);
        chip.addView(label, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        chip.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != icyllis.modernui.view.MotionEvent.ACTION_HOVER_EXIT;
            label.setTextColor(in ? (danger ? 0xFFFF9AAA : INK) : baseColor);
            bg.setStroke(Math.max(1, Math.round(1F * s)), in ? (danger ? 0xFFFF5A6E : 0xFF2F6BD8) : (danger ? 0xFF3A1E2A : 0xFF14294C));
            chip.invalidate();
            return false;
        });
        chip.setOnClickListener(v -> {
            com.coint.ui.client.UiSounds.click();
            action.run();
        });
        return chip;
    }

    private void buildBottomBar() {
        FrameLayout bar = new FrameLayout(ctx);
        bar.setBackground(MuiUi.solid(0xE6050A14, 0F));
        root.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(96), Gravity.BOTTOM));

        View line = new View(ctx);
        line.setBackground(MuiUi.solid(0x554169F5, 0F));
        bar.addView(line, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, d(1)), Gravity.TOP));

        View accent = new View(ctx);
        accent.setBackground(MuiUi.solid(0xFF4169F5, 0F));
        atFrame(bar, accent, 40F, 20F, 3F, 22F);

        TextView brand = MuiUi.textFixed(ctx, "COINT GTO", 17F * s, INK, MuiUi.brand());
        atFrame(bar, brand, 52F, 16F, 240F, 26F);

        TextView sub = MuiUi.textFixed(ctx, "|  CUBE OF INTEREST", 11F * s, MUTED, tektur());
        atFrame(bar, sub, 228F, 21F, 320F, 20F);

        TextView legal = MuiUi.textFixed(ctx, L10n.tr("coint_ui.menu.legal1"), 9F * s, DIM,
                tektur());
        MuiUi.fitToWidth(legal, 1080F * s);
        atFrame(bar, legal, 52F, 50F, 1100F, 14F);

        TextView legal2 = MuiUi.textFixed(ctx, L10n.tr("coint_ui.menu.legal2"), 9F * s, MUTED,
                tektur());
        atFrame(bar, legal2, 52F, 64F, 900F, 14F);

        TextView build = MuiUi.textFixed(ctx, buildLine(), 10.5F * s, MUTED, tektur());
        build.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        atFrame(bar, build, 1120F, 18F, 750F, 20F);

        TextView mods = MuiUi.textFixed(ctx, L10n.tr("coint_ui.menu.mods_loaded", modCount()),
                9.5F * s, DIM, tektur());
        mods.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        atFrame(bar, mods, 1320F, 44F, 550F, 16F);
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

    private ImageView spaceImage() {
        try {
            if (SPACE == null) {
                try (java.io.InputStream in = TitleFragment.class.getResourceAsStream(
                        "/assets/coint_ui/textures/gui/menu/coint_space.png")) {
                    if (in == null) return null;
                    SPACE = new ImageDrawable(new java.io.ByteArrayInputStream(in.readAllBytes()));
                }
            }
            ImageView view = new ImageView(ctx);
            view.setImageDrawable(SPACE);
            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            return view;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MENU] space background unavailable: {}", t.toString());
            return null;
        }
    }

    /* ----------------------------------------------------------------- actions */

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

    private void openMultiplayer() {
        Minecraft mc = Minecraft.getInstance();
        openLater(() -> mc.options.skipMultiplayerWarning
                ? new JoinMultiplayerScreen(self())
                : new SafetyScreen(self()));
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

    private void entrance(View view, int index, float rise) {
        view.setAlpha(0F);
        view.setTranslationY(rise);
        view.postDelayed(() -> {
            ValueAnimator anim = MuiAnim.spring(ValueAnimator.ofFloat(0F, 1F));
            anim.setDuration(320L);
            anim.addUpdateListener(a -> {
                float p = (float) a.getAnimatedValue();
                view.setAlpha(Math.min(1F, p * 1.5F));
                view.setTranslationY(rise * (1F - p));
            });
            anim.start();
        }, 60L + index * 40L);
    }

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

    private void atFrame(FrameLayout parent, View child, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                d(w), d(h), Gravity.START | Gravity.TOP);
        lp.leftMargin = d(x);
        lp.topMargin = d(y);
        parent.addView(child, lp);
    }
}
