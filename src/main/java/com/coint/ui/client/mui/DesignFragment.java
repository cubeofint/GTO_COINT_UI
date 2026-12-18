package com.coint.ui.client.mui;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.ClientBpCache;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.text.Typeface;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.util.DisplayMetrics;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.view.ViewTreeObserver;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/**
 * Literal port of the Pixso artboard (1920x1080, absolute coordinates).
 *
 * <p>Tabs are data-driven: each entry carries its artboard box plus the offsets of its icon and
 * label, so the active style can move between tabs without touching the geometry.</p>
 *
 * <p>The profile page below the tabs is authored here for now; when the artboard grows the
 * coordinates will be replaced by the exported ones.</p>
 */
public final class DesignFragment extends Fragment {
    private static final float DW = 1920F;
    private static final float DH = 1080F;

    private static final float PANEL_X = 386F;
    private static final float PANEL_Y = 209F;
    private static final float PANEL_W = 1146F;
    private static final float PANEL_H = 660F;
    private static final float PANEL_RADIUS = 31.5F;

    private static final int PANEL_FILL = 0xFF030D1D;
    private static final int PANEL_EDGE_TOP = 0xFF21428F;
    private static final int PANEL_EDGE_BOTTOM = 0xFF13264E;

    private static final int TAB_ACTIVE_TOP = 0xFF175CFF;
    private static final int TAB_ACTIVE_BOTTOM = 0xFF0847A1;
    private static final int TAB_IDLE_FILL = 0xFF041332;
    private static final int TAB_IDLE_EDGE = 0xFF06183B;

    private static final int CARD_TOP = 0xFF0A1A33;
    private static final int CARD_BOTTOM = 0xFF061020;
    private static final int CARD_EDGE = 0xFF13264E;
    private static final int CARD_INNER = 0xFF04101F;

    /** Tab row metrics, in design units: icon box and the gap between icon and label. */
    private static final float ICON_SIZE = 24F;
    private static final float ICON_GAP = 10F;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int GREEN = 0xFF2FE18A;
    private static final int GOLD = 0xFFFFD166;
    private static final int ORANGE = 0xFFFFA500;

    /* artboard tab row: localized label key, x, width, font, icon (icon+text are centred as a group) */
    private static final TabSpec[] TABS = {
            new TabSpec("coint_ui.tab.profile", 30F, 170F, 19.6F, "ic_profile"),
            new TabSpec("coint_ui.tab.battlepass", 220F, 154F, 17.6F, "ic_battlepass"),
            new TabSpec("coint_ui.tab.cases", 394F, 100F, 17.6F, "ic_archive"),
            new TabSpec("coint_ui.tab.quests", 512F, 154F, 17.6F, "ic_quests"),
            new TabSpec("coint_ui.tab.achievements", 686F, 120F, 17.6F, "ic_achievements"),
            new TabSpec("coint_ui.tab.exchange", 826F, 101F, 17.6F, "ic_exchange"),
            new TabSpec("coint_ui.tab.wallet", 947F, 112F, 17.6F, "ic_wallet"),
            new TabSpec("coint_ui.tab.settings", 1079F, 112F, 17.6F, "ic_settings"),
    };

    private final MuiModApi.OnWindowResizeListener resizeListener =
            (width, height, oldWidth, oldHeight) -> {
            var view = getView();
            if (view != null) view.post(this::rebuild);
            else MuiModApi.postToUiThread(this::rebuild);
        };

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;
    private int activeTab;
    /** Tab to select on first build (0 = profile). */
    private int initialTab;
    private boolean animateContentIn;
    private boolean switchingTab;
    private boolean firstBuildDone;
    private int hoveredTab = -1;
    private final List<View> tabViews = new ArrayList<>();
    private View profileLayer;
    private View placeholder;
    private BpTabView bpView;
    private float bpScale = -1F;
    private QuestsTabView questsView;
    private float questsScale = -1F;
    private ExchangeTabView exchangeView;
    private float exchangeScale = -1F;
    private WalletTabView walletView;
    private float walletScale = -1F;
    private CasesTabView casesView;
    private float casesScale = -1F;
    /** First opening of the Cases tab per menu session plays the showcase scroll. */
    private boolean casesShowcasePlayed;
    private TextView profileCoins;
    private LinearLayout profileCoinsChip;
    private TextView profileNick;
    private float profileNickBasePx;
    /** Right edge of the gluon chip (design px); the chip grows to the left from here. */
    private static final float COINS_RIGHT = 802F;
    private static final float COINS_MAX_W = 240F;
    private final Runnable walletListener = () -> { if (root != null) root.post(this::applyProfileCoins); };
    private AchievementsTabView achievementsView;
    private float achievementsScale = -1F;
    private SettingsTabView settingsView;
    private float settingsScale = -1F;
    private TextView bellBadge;
    private View bellButton;
    private boolean notificationsOpen;
    private boolean pollBuilderOpen;
    private boolean pollPopupOpen;
    private String pollPopupId;
    private static volatile boolean PENDING_POLL_BUILDER;
    private TextView profileReputation;
    private final java.util.List<View> tabBadges = new java.util.ArrayList<>();
    /** Font / size / language snapshot: cached tab views are dropped when it changes. */
    private String textPrefsSig = "";
    private TextView statKills, statDeaths, statTime;
    private final Runnable statsListener = () -> { if (root != null) root.post(this::applyStats); };
    private AbsoluteLayout panelView;
    private AbsoluteLayout flyLayer;
    private PanelFxView panelFx;
    private TabAccentView tabAccent;
    private TabWaveView tabWave;
    private CornerGlowView cornerGlow;
    private AmbientBlobsView ambient;
    private AmbientMotesView motes;
    private View panelFill;
    private View canvasView;
    private AbsoluteLayout contentLayer;
    /** Tab whose content is currently attached to {@link #contentLayer} (-1 before build). */
    private int shownTab = -1;
    private int profileBuildToken;
    private int builtScalePct = 100;
    private TextView profileLevelValue;
    private Bar profileXpBar;
    private TextView profileXpText;
    private TextView profileMemberSince;
    private int sessionLevel = -1;
    private boolean sessionPremium;
    private View questPopup;
    /** In-menu popups are queued: level-up and quest rewards often land together. */
    private final java.util.ArrayDeque<Runnable> popupQueue = new java.util.ArrayDeque<>();
    private boolean popupBusy;
    private final com.coint.ui.client.ClientQuestEvents.Listener questListener = (metric, xp, weekly) -> {
        if (root != null) root.post(() -> showQuestDone(metric, xp));
    };
    private final com.coint.ui.client.ClientPopups.Listener popupListener = () -> {
        if (root != null) root.post(this::showClaimDenied);
    };
    private final Runnable cacheSync = () -> { if (root != null) root.post(this::onCacheSync); };
    private TooltipSurface tooltipSurface;

    /** Opens the menu straight on the cases tab (used when a case screen closes). */
    public DesignFragment initialTab(int tab) {
        this.initialTab = tab;
        return this;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.activeTab = Math.max(0, Math.min(initialTab, TABS.length - 1));
        this.root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    private static DesignFragment CURRENT;

    /** True while a menu text field owns focus: arrows must move the caret, not switch tabs. */
    private static volatile boolean TEXT_FOCUS;

    private final ViewTreeObserver.OnGlobalFocusChangeListener focusListener =
            (oldFocus, newFocus) -> TEXT_FOCUS = newFocus instanceof EditText;

    /** Screen-level hotkeys are only for the menu; chat and other screens keep their keys. */
    public static boolean isTextInputFocused() {
        return TEXT_FOCUS;
    }

    /** Keyboard shortcuts from the screen layer: arrows page the pass / move tabs, Tab cycles. */
    public static boolean handleKey(int keyCode) {
        DesignFragment f = CURRENT;
        if (f == null) return false;
        if (keyCode == 258) {                       // GLFW_KEY_TAB
            f.switchTab((f.activeTab + 1) % TABS.length);
            return true;
        }
        if (keyCode == 263) {                       // GLFW_KEY_LEFT
            if (f.activeTab == 1 && f.bpView != null) {
                f.bpView.pageBy(-1);
            } else {
                f.switchTab((f.activeTab - 1 + TABS.length) % TABS.length);
            }
            return true;
        }
        if (keyCode == 262) {                       // GLFW_KEY_RIGHT
            if (f.activeTab == 1 && f.bpView != null) {
                f.bpView.pageBy(1);
            } else {
                f.switchTab((f.activeTab + 1) % TABS.length);
            }
            return true;
        }
        return false;
    }

    /** Selects a tab by index without going through the tab button. */
    private void switchTab(int index) {
        if (index == activeTab) return;
        UiSounds.click();
        activeTab = index;
        if (root != null) {
            root.post(this::applyTabSwitch);
        } else {
            updateTabs();
        }
    }

    /** Swaps only the content area; the shell/tab strip/fx views stay alive between clicks. */
    private void applyTabSwitch() {
        if (root == null || panelView == null || contentLayer == null) {
            rebuild();
            return;
        }
        if (shownTab == activeTab) return;
        View previous = shownTab >= 0 ? contentView(shownTab) : null;
        if (previous != null && previous.getParent() == contentLayer) {
            contentLayer.removeView(previous);
        }
        shownTab = activeTab;
        attachContent(activeTab);
        fireTabWave();
        applyTabAccent();
        updateTabs();
        applyUiOpacity();
        animateContentIn = false;
        if (activeTab == 0 && canvasView != null) {
            canvasView.postDelayed(this::animateContentIn, 16L);
        } else {
            animateContentIn();
        }
    }

    /** Attaches the content view for {@code tab} into the persistent content layer. */
    private void attachContent(int tab) {
        if (contentLayer == null) return;
        View content = ensureContentView(tab);
        if (content == null) return;
        if (content.getParent() instanceof ViewGroup oldParent) oldParent.removeView(content);
        resetForTab(content);
        if (tab == 0) {
            contentLayer.addView(content, new AbsoluteLayout.LayoutParams(
                    d(PANEL_W), d(PANEL_H), 0, 0));
        } else {
            contentLayer.addView(content, at(1086F, 490F, 30F, 165F));
        }
        shownTab = tab;
        if (tab == 2 && !casesShowcasePlayed && casesView != null) {
            casesShowcasePlayed = true;
            casesView.playShowcase();
        }
    }

    private void fireTabWave() {
        if (tabWave == null || activeTab < 0 || activeTab >= tabViews.size()) return;
        AbsoluteLayout.LayoutParams lp =
                (AbsoluteLayout.LayoutParams) tabViews.get(activeTab).getLayoutParams();
        if (lp != null) {
            tabWave.start(lp.x + lp.width / 2F, d(116F), accentFor(activeTab));
        }
    }

    /** Returns the cached (or pre-warmed, or freshly built) view for a tab. */
    private View ensureContentView(int tab) {
        if (tab == 0) return ensureProfileLayer();
        if (tab == 1) {
            if (bpView == null || Math.abs(bpScale - s) > 1e-4F) {
                View warmed = MuiTabWarmup.take(1, ctx, s);
                bpView = warmed instanceof BpTabView bp ? bp
                        : (BpTabView) MuiTabWarmup.createTab(1, ctx, s);
                bpScale = s;
            }
            return bpView;
        }
        if (tab == 2) {
            if (casesView == null || Math.abs(casesScale - s) > 1e-4F) {
                View warmed = MuiTabWarmup.take(2, ctx, s);
                casesView = warmed instanceof CasesTabView cv ? cv
                        : (CasesTabView) MuiTabWarmup.createTab(2, ctx, s);
                casesScale = s;
            }
            return casesView;
        }
        if (tab == 3) {
            if (questsView == null || Math.abs(questsScale - s) > 1e-4F) {
                View warmed = MuiTabWarmup.take(3, ctx, s);
                questsView = warmed instanceof QuestsTabView qv ? qv
                        : (QuestsTabView) MuiTabWarmup.createTab(3, ctx, s);
                questsScale = s;
            }
            return questsView;
        }
        if (tab == 4) {
            if (achievementsView == null || Math.abs(achievementsScale - s) > 1e-4F) {
                View warmed = MuiTabWarmup.take(4, ctx, s);
                achievementsView = warmed instanceof AchievementsTabView av ? av
                        : (AchievementsTabView) MuiTabWarmup.createTab(4, ctx, s);
                achievementsScale = s;
            }
            return achievementsView;
        }
        if (tab == 5) {
            if (exchangeView == null || Math.abs(exchangeScale - s) > 1e-4F) {
                View warmed = MuiTabWarmup.take(5, ctx, s);
                exchangeView = warmed instanceof ExchangeTabView ev ? ev
                        : (ExchangeTabView) MuiTabWarmup.createTab(5, ctx, s);
                exchangeScale = s;
            }
            return exchangeView;
        }
        if (tab == 6) {
            if (walletView == null || Math.abs(walletScale - s) > 1e-4F) {
                View warmed = MuiTabWarmup.take(6, ctx, s);
                walletView = warmed instanceof WalletTabView wv ? wv
                        : (WalletTabView) MuiTabWarmup.createTab(6, ctx, s);
                walletScale = s;
            }
            return walletView;
        }
        if (tab == 7) {
            if (settingsView == null || Math.abs(settingsScale - s) > 1e-4F) {
                View warmed = MuiTabWarmup.take(7, ctx, s);
                settingsView = warmed instanceof SettingsTabView sv ? sv
                        : (SettingsTabView) MuiTabWarmup.createTab(7, ctx, s);
                settingsScale = s;
            }
            return settingsView;
        }
        return null;
    }

    private View ensureProfileLayer() {
        if (profileLayer != null) return profileLayer;
        AbsoluteLayout layer = new AbsoluteLayout(ctx);
        profileLayer = layer;
        int token = ++profileBuildToken;
        root.postDelayed(() -> buildProfileStage(layer, token, 0), 16L);
        return profileLayer;
    }

    /** Builds the profile page in small UI-thread slices so first open never blocks on it. */
    private void buildProfileStage(AbsoluteLayout layer, int token, int stage) {
        if (token != profileBuildToken || layer != profileLayer || ctx == null) return;
        switch (stage) {
            case 0 -> buildProfileHeader(layer);
            case 1 -> buildProfileStats(layer);
            case 2 -> buildProfileLower(layer);
            default -> {
                applyUiOpacity();
                return;
            }
        }
        applyUiOpacity();
        if (root != null) {
            root.postDelayed(() -> buildProfileStage(layer, token, stage + 1), 16L);
        }
    }

    private View contentView(int tab) {
        return switch (tab) {
            case 0 -> profileLayer;
            case 1 -> bpView;
            case 2 -> casesView;
            case 3 -> questsView;
            case 4 -> achievementsView;
            case 5 -> exchangeView;
            case 6 -> walletView;
            case 7 -> settingsView;
            default -> null;
        };
    }

    /** Cached tab views must be fully opaque when they are attached again. */
    private static void resetForTab(View view) {
        if (view == null) return;
        view.setAlpha(1F);
        view.setTranslationY(0F);
        if (view instanceof icyllis.modernui.view.ViewGroup group) {
            int count = Math.min(10, group.getChildCount());
            for (int i = 0; i < count; i++) {
                View child = group.getChildAt(i);
                child.setAlpha(1F);
                child.setTranslationY(0F);
            }
        }
    }

    /** Fade + short stagger for the tab content, run right after the panel is rebuilt. */
    private void animateContentIn() {
        View content = contentView(activeTab);
        if (content == null || !com.coint.ui.client.ClientPrefs.motionFx()) return;
        float contentAlpha = content.getAlpha();
        content.setAlpha(0F);
        content.setTranslationY(d(10F));
        icyllis.modernui.animation.ValueAnimator in =
                icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
        in.setDuration(220L);
        in.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            content.setAlpha(contentAlpha * t);
            content.setTranslationY(d(10F) * (1F - t));
        });
        in.start();
    }

    public void onStart() {
        super.onStart();
        CURRENT = this;
        if (root != null) {
            root.getViewTreeObserver().addOnGlobalFocusChangeListener(focusListener);
            TEXT_FOCUS = root.findFocus() instanceof EditText;
        }
        MuiModApi.addOnWindowResizeListener(resizeListener);
        ClientBpCache.addListener(cacheSync);
        com.coint.ui.client.ClientQuestEvents.add(questListener);
        com.coint.ui.client.ClientPopups.add(popupListener);
        com.coint.ui.client.ClientStats.addListener(statsListener);
        com.coint.ui.client.ClientWallet.addListener(walletListener);
        com.coint.ui.client.ClientNotifications.addListener(notificationsListener);
        com.coint.ui.client.ClientReputation.addListener(reputationListener);
        com.coint.ui.client.ClientPolls.addListener(pollsListener);
        com.coint.ui.network.BpNetwork.sendToServer(
                new com.coint.ui.network.BpNetwork.WalletRequestPacket());
        com.coint.ui.network.PollNetwork.request();
        if (root != null) root.post(this::consumePendingPollBuilder);
    }

    @Override
    public void onStop() {
        if (CURRENT == this) CURRENT = null;
        profileBuildToken++;
        MuiTabWarmup.invalidate();
        if (root != null) root.getViewTreeObserver().removeOnGlobalFocusChangeListener(focusListener);
        TEXT_FOCUS = false;
        MuiModApi.removeOnWindowResizeListener(resizeListener);
        ClientBpCache.removeListener(cacheSync);
        com.coint.ui.client.ClientQuestEvents.remove(questListener);
        com.coint.ui.client.ClientPopups.remove(popupListener);
        com.coint.ui.client.ClientStats.removeListener(statsListener);
        com.coint.ui.client.ClientWallet.removeListener(walletListener);
        com.coint.ui.client.ClientNotifications.removeListener(notificationsListener);
        com.coint.ui.client.ClientReputation.removeListener(reputationListener);
        com.coint.ui.client.ClientPolls.removeListener(pollsListener);
        super.onStop();
    }

    /** Live profile values + level-up detection (passive XP arrives every 3 s). */
    private void onCacheSync() {
        int need = Math.max(1, com.coint.ui.data.BpData.xpForLevel(ClientBpCache.getLevel()));
        boolean maxed = ClientBpCache.getLevel() >= com.coint.ui.client.ClientRewards.maxTier();
        int xp = maxed ? need : Math.min(Math.max(0, ClientBpCache.getXp()), need);
        if (profileLevelValue != null) MuiNumbers.to(profileLevelValue, ClientBpCache.getLevel());
        if (profileXpBar != null) profileXpBar.setFraction(xp / (float) need);
        if (profileXpText != null) {
            final int needText = need;
            final boolean maxText = maxed;
            MuiNumbers.to(profileXpText, xp, v -> maxText
                    ? com.coint.ui.client.L10n.tr("coint_ui.bp.xp_max")
                    : v + " / " + needText + " XP");
        }

        int level = ClientBpCache.getLevel();
        if (sessionLevel > 0 && level > sessionLevel) {
            showLevelUp(level);
        }
        sessionLevel = level;

        boolean premium = ClientBpCache.isPremium();
        if (premium && !sessionPremium) {
            showPremiumThanks();
        }
        sessionPremium = premium;
    }

    private void queuePopup(Runnable show) {
        if (popupBusy) {
            popupQueue.addLast(show);
            return;
        }
        popupBusy = true;
        show.run();
    }

    private void finishPopup() {
        popupBusy = false;
        Runnable next = popupQueue.pollFirst();
        if (next != null) {
            popupBusy = true;
            next.run();
        }
    }

    /** "Inventory full" popup: same card as the level-up one, different words. */
    private void showClaimDenied() {
        queuePopup(this::showClaimDeniedNow);
    }

    private void showClaimDeniedNow() {
        if (panelView == null) return;

        AbsoluteLayout popup = new AbsoluteLayout(ctx);
        icyllis.modernui.graphics.drawable.GradientDrawable bg =
                new icyllis.modernui.graphics.drawable.GradientDrawable(
                        icyllis.modernui.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xFF17243F, 0xFF0A1222});
        bg.setCornerRadius(d(16));
        bg.setStroke(Math.max(1, d(2)), 0xFFFFD166);
        popup.setBackground(bg);

        View disc = new View(ctx);
        disc.setBackground(MuiUi.solid(0xFFFFD166, d(28)));
        popup.addView(disc, at(56F, 56F, 20F, 20F));
        popup.addView(new VectorIcon(ctx, VectorIcon.LOCK, 0xFF1A1200, d(30F)),
                at(30F, 30F, 33F, 33F));

        addText(popup, L10n.tr("coint_ui.claim.full.title"), 17F, MuiUi.alumni(), 0xFFA9BEE2,
                d(92), d(12), d(340), d(22));
        addText(popup, L10n.tr("coint_ui.claim.full.text"), 20F, MuiUi.alumniBold(), WHITE,
                d(92), d(42), d(344), d(32));

        popup.setAlpha(0F);
        popup.setTranslationY(d(16));
        panelView.addView(popup, at(460F, 96F, 343F, 546F));   // keep the bottom border inside the panel
        UiSounds.questComplete();

        icyllis.modernui.animation.ValueAnimator in =
                icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
        in.setDuration(220L);
        in.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            popup.setAlpha(t);
            popup.setTranslationY(d(16) * (1F - t));
        });
        in.start();

        root.postDelayed(() -> {
            icyllis.modernui.animation.ValueAnimator out =
                    icyllis.modernui.animation.ValueAnimator.ofFloat(1F, 0F);
            out.setDuration(300L);
            out.addUpdateListener(a -> popup.setAlpha((float) a.getAnimatedValue()));
            out.start();
            root.postDelayed(() -> {
                if (popup.getParent() instanceof ViewGroup vg) vg.removeView(popup);
                finishPopup();
            }, 340L);
        }, 2400L);
    }

    /** Small gold toast above the footer. */
    private void showLevelUp(int level) {
        queuePopup(() -> showLevelUpNow(level));
    }

    private void showLevelUpNow(int level) {
        if (panelView == null) return;
        AbsoluteLayout popup = new AbsoluteLayout(ctx);
        icyllis.modernui.graphics.drawable.GradientDrawable bg =
                new icyllis.modernui.graphics.drawable.GradientDrawable(
                        icyllis.modernui.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xFF17243F, 0xFF0A1222});
        bg.setCornerRadius(d(16));
        bg.setStroke(Math.max(1, d(2)), 0xFFFFD166);
        popup.setBackground(bg);

        TextView num = MuiUi.text(ctx, String.valueOf(level), d(34), 0xFFFFD166, MuiUi.alumniBold());
        num.setGravity(icyllis.modernui.view.Gravity.CENTER);
        popup.addView(num, at(64F, 60F, 12F, 4F));

        TextView cap = MuiUi.text(ctx, L10n.tr("coint_ui.levelup.title"), d(14), 0xFFA9BEE2, MuiUi.alumni());
        cap.setGravity(icyllis.modernui.view.Gravity.START | icyllis.modernui.view.Gravity.CENTER_VERTICAL);
        popup.addView(cap, at(220F, 24F, 84F, 10F));

        TextView sub = MuiUi.text(ctx, L10n.tr("coint_ui.levelup.bp"), d(17), WHITE, MuiUi.alumniBold());
        sub.setGravity(icyllis.modernui.view.Gravity.START | icyllis.modernui.view.Gravity.CENTER_VERTICAL);
        popup.addView(sub, at(220F, 26F, 84F, 34F));

        popup.setAlpha(0F);
        popup.setTranslationY(d(16));
        panelView.addView(popup, at(360F, 68F, 393F, 575F));

        icyllis.modernui.animation.ValueAnimator in =
                icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
        in.setDuration(240L);
        in.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            popup.setAlpha(t);
            popup.setTranslationY(d(16) * (1F - t));
        });
        in.start();

        root.postDelayed(() -> {
            icyllis.modernui.animation.ValueAnimator out =
                    icyllis.modernui.animation.ValueAnimator.ofFloat(1F, 0F);
            out.setDuration(300L);
            out.addUpdateListener(a -> popup.setAlpha((float) a.getAnimatedValue()));
            out.start();
            root.postDelayed(() -> {
                if (popup.getParent() instanceof ViewGroup vg) vg.removeView(popup);
                finishPopup();
            }, 340L);
        }, 2300L);
    }

    /** "Quest completed" popup shown on top of the menu. */
    private void showQuestDone(String metric, int xp) {
        queuePopup(() -> showQuestDoneNow(metric, xp));
    }

    private void showQuestDoneNow(String metric, int xp) {
        if (panelView == null) return;
        if (questPopup != null && questPopup.getParent() instanceof ViewGroup old) {
            old.removeView(questPopup);
            questPopup = null;
        }

        AbsoluteLayout popup = new AbsoluteLayout(ctx);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF15223C, 0xFF0A1424});
        bg.setCornerRadius(d(16));
        bg.setStroke(Math.max(1, d(2)), GOLD);
        popup.setBackground(bg);

        View disc = new View(ctx);
        disc.setBackground(MuiUi.solid(GOLD, d(26)));
        popup.addView(disc, at(52F, 52F, 20F, 20F));
        popup.addView(new VectorIcon(ctx, VectorIcon.CHECK, 0xFF1A1200, d(30F)),
                at(30F, 30F, 33F, 33F));

        addText(popup, L10n.tr("coint_ui.quests.toast.title"), 12F, MuiUi.alumni(), GOLD,
                d(86), d(12), d(320), d(16));
        addText(popup, L10n.tr("coint_ui.quest.m."
                        + metric.toLowerCase(java.util.Locale.ROOT)), 21F, MuiUi.alumniBold(), WHITE,
                d(86), d(30), d(320), d(28));
        addText(popup, L10n.tr("coint_ui.quests.reward",
                        String.format(java.util.Locale.ROOT, "%,d", xp).replace(',', ' ')),
                13F, MuiUi.alumni(), MUTED, d(86), d(60), d(200), d(18));

        popup.setAlpha(0F);
        popup.setTranslationY(d(16));
        panelView.addView(popup, at(420F, 92F, 363F, 580F));
        questPopup = popup;

        icyllis.modernui.animation.ValueAnimator in =
                icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
        in.setDuration(240L);
        in.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            popup.setAlpha(t);
            popup.setTranslationY(d(16) * (1F - t));
        });
        in.start();

        root.postDelayed(() -> {
            icyllis.modernui.animation.ValueAnimator out =
                    icyllis.modernui.animation.ValueAnimator.ofFloat(1F, 0F);
            out.setDuration(320L);
            out.addUpdateListener(a -> popup.setAlpha((float) a.getAnimatedValue()));
            out.start();
            root.postDelayed(() -> {
                if (popup.getParent() instanceof ViewGroup vg) vg.removeView(popup);
                if (questPopup == popup) questPopup = null;
                finishPopup();
            }, 360L);
        }, 2900L);
    }

    /** "Thank you for the premium pass" popup: same recipe as the level-up one. */
    private void showPremiumThanks() {
        queuePopup(this::showPremiumThanksNow);
    }

    private void showPremiumThanksNow() {
        if (panelView == null) return;

        AbsoluteLayout popup = new AbsoluteLayout(ctx);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF15223C, 0xFF0A1424});
        bg.setCornerRadius(d(18));
        bg.setStroke(Math.max(1, d(2)), GOLD);
        popup.setBackground(bg);

        ImageView crown = imageResource("textures/gui/premium_crown.png");
        if (crown != null) {
            crown.setScaleType(ImageView.ScaleType.FIT_CENTER);
            popup.addView(crown, at(78F, 78F, 17F, 13F));
        }

        addText(popup, L10n.tr("coint_ui.premium.eyebrow"), 12F, MuiUi.alumni(), MUTED,
                d(106), d(14), d(300), d(18));
        addText(popup, L10n.tr("coint_ui.premium.title"), 22F, MuiUi.alumniBold(), GOLD,
                d(106), d(33), d(300), d(26));
        addText(popup, L10n.tr("coint_ui.premium.text"), 14.5F, MuiUi.alumni(), WHITE,
                d(106), d(62), d(300), d(26));

        popup.setAlpha(0F);
        popup.setTranslationY(d(16));
        panelView.addView(popup, at(420F, 104F, 363F, 575F));

        icyllis.modernui.animation.ValueAnimator in =
                icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
        in.setDuration(260L);
        in.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            popup.setAlpha(t);
            popup.setTranslationY(d(16) * (1F - t));
        });
        in.start();

        root.postDelayed(() -> {
            icyllis.modernui.animation.ValueAnimator out =
                    icyllis.modernui.animation.ValueAnimator.ofFloat(1F, 0F);
            out.setDuration(360L);
            out.addUpdateListener(a -> popup.setAlpha((float) a.getAnimatedValue()));
            out.start();
            root.postDelayed(() -> {
                if (popup.getParent() instanceof ViewGroup vg) vg.removeView(popup);
                finishPopup();
            }, 400L);
        }, 5600L);
    }

    /* ---------------------------------------------------------------- build */

    private void rebuild() {
        if (root == null || ctx == null) return;
        boolean firstBuild = !firstBuildDone;
        firstBuildDone = true;
        // Tab views are cached between rebuilds. A font / text-size / language change makes every
        // cached TextView stale (they hold their typeface), so those instances must be dropped.
        String sig = MuiFonts.current() + "|" + com.coint.ui.client.ClientPrefs.textSize()
                + "|" + com.coint.ui.client.ClientPrefs.language();
        if (!sig.equals(textPrefsSig)) {
            textPrefsSig = sig;
            bpView = null;
            casesView = null;
            casesScale = -1F;
            questsView = null;
            exchangeView = null;
            walletView = null;
            achievementsView = null;
            settingsView = null;
        }
        root.removeAllViews();
        tabViews.clear();
        tabBadges.clear();
        hoveredTab = -1;
        popupQueue.clear();
        popupBusy = false;
        contentLayer = null;
        shownTab = -1;
        profileBuildToken++;
        profileLayer = null;
        settingsView = null;
        settingsScale = -1F;
        profileCoins = null;
        profileCoinsChip = null;
        profileNick = null;
        profileLevelValue = null;
        profileXpBar = null;
        profileXpText = null;
        profileReputation = null;
        profileMemberSince = null;
        statKills = null;
        statDeaths = null;
        statTime = null;
        questPopup = null;

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels;
        int vh = dm.heightPixels;
        if (vw <= 0 || vh <= 0) {
            vw = Minecraft.getInstance().getWindow().getWidth();
            vh = Minecraft.getInstance().getWindow().getHeight();
        }
        this.s = Math.min(vw / DW, vh / DH) * com.coint.ui.client.ClientPrefs.uiScale();
        if (this.s <= 0F) this.s = 1F;

        root.setBackground(MuiUi.solid(0x8C03070C, 0F));
        root.setOnClickListener(v -> closeScreen());

        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(d(DW), d(DH), Gravity.CENTER));

        // ambient blobs now live inside the panel, nothing to add behind it
        canvas.addView(buildPanel(), new AbsoluteLayout.LayoutParams(d(PANEL_W), d(PANEL_H),
                d(PANEL_X), d(PANEL_Y)));
        canvasView = canvas;
        builtScalePct = Math.max(1, com.coint.ui.client.ClientPrefs.uiScalePct());
        canvas.post(() -> {
            canvas.setPivotX(canvas.getWidth() / 2F);
            canvas.setPivotY(canvas.getHeight() / 2F);
        });
        applyUiOpacity();

        // overlay for the "reward flies to the inventory" effect
        flyLayer = new AbsoluteLayout(ctx);
        flyLayer.setClickable(false);
        flyLayer.setFocusable(false);
        canvas.addView(flyLayer, new AbsoluteLayout.LayoutParams(d(DW), d(DH), 0, 0));

        // Full-window modal overlays: the dim covers the whole window on ultrawide monitors
        // instead of only the centred 16:9 artboard; cards centre themselves in the window.
        if (notificationsOpen) {
            root.addView(new NotificationsPanel(ctx, s,
                            () -> {
                                notificationsOpen = false;
                                rebuild();
                            },
                            this::rebuild),
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (pollBuilderOpen) {
            root.addView(new PollBuilderPanel(ctx, s,
                            () -> {
                                pollBuilderOpen = false;
                                rebuild();
                            },
                            this::rebuild),
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (pollPopupOpen) {
            com.coint.ui.polls.PollView poll = com.coint.ui.client.ClientPolls.byId(pollPopupId);
            if (poll != null) {
                root.addView(new PollPopupPanel(ctx, s, poll, pollPopupMore(poll.id),
                                this::closePollPopup, () -> { }),
                        new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        }

        tooltipSurface = MuiUi.sharedTooltip(ctx);
        if (tooltipSurface.getParent() instanceof ViewGroup oldParent) {
            oldParent.removeView(tooltipSurface);
        }
        // setStack(EMPTY) also hides the surface, so it costs nothing while no tooltip is open.
        tooltipSurface.setStack(net.minecraft.world.item.ItemStack.EMPTY);
        root.addView(tooltipSurface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (tooltipSurface != null) tooltipSurface.setUiScale(s);
        applyTabAccent();

        if (animateContentIn || firstBuild) {
            animateContentIn = false;
            if (activeTab == 0) {
                canvas.postDelayed(this::animateContentIn, 30L);
            } else {
                animateContentIn();
            }
        }
    }

    /** Tinted wash colour of the active tab. */
    private static int accentFor(int tab) {
        return switch (tab) {
            case 1 -> 0xFFFFD166;   // battle pass
            case 2 -> 0xFF62D7FF;   // cases
            case 3 -> 0xFF54E0B0;   // quests
            case 4 -> 0xFFBB63FF;   // achievements
            case 5 -> 0xFF2FE18A;   // exchange
            case 6 -> 0xFF7A9BFF;   // wallet
            case 7 -> 0xFF8FA4C8;   // settings
            default -> 0xFF62D7FF;  // profile
        };
    }

    private void applyTabAccent() {
        int accent = accentFor(activeTab);
        if (tabAccent != null) tabAccent.setAccent(accent);
        if (cornerGlow != null) cornerGlow.setAccent(accent);
        if (ambient != null) ambient.setAccent(accent);
        if (motes != null) motes.setAccent(accent);
    }

    private View buildPanel() {
        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        panelView = panel;
        panel.setOnClickListener(v -> { });   // clicks on the panel must not close the screen

        panel.setBackground(panelEdge(com.coint.ui.client.ClientPrefs.menuOpacity()));

        View fill = new View(ctx);
        panelFill = fill;
        fill.setBackground(MuiUi.solid(
                withAlpha(PANEL_FILL, com.coint.ui.client.ClientPrefs.menuOpacity()),
                Math.max(0F, d(PANEL_RADIUS) - 1F)));
        panel.addView(fill, new AbsoluteLayout.LayoutParams(d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));

        // ambient "lava lamp" blobs tint the panel itself (opacity 100% would hide them outside)
        ambient = new AmbientBlobsView(ctx);
        panel.addView(ambient, new AbsoluteLayout.LayoutParams(d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));

        // atmosphere: vignette + grain, then the ambient blobs must stay vivid on top of the vignette
        panelFx = new PanelFxView(ctx);
        panelFx.setCornerRadius(d(PANEL_RADIUS) - 1F);
        panel.addView(panelFx, new AbsoluteLayout.LayoutParams(d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));
        if (ambient.getParent() instanceof ViewGroup oldAmbient) oldAmbient.removeView(ambient);
        panel.addView(ambient, new AbsoluteLayout.LayoutParams(d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));
        tabAccent = new TabAccentView(ctx);
        tabAccent.setCornerRadius(d(PANEL_RADIUS) - 1F);
        panel.addView(tabAccent, new AbsoluteLayout.LayoutParams(
                d(PANEL_W) - 2, d(240), 1, 1));

        // "ink bloom" on tab switch: drawn above the wash, below the content
        tabWave = new TabWaveView(ctx);
        tabWave.setCornerRadius(d(PANEL_RADIUS) - 1F);
        panel.addView(tabWave, new AbsoluteLayout.LayoutParams(
                d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));

        cornerGlow = new CornerGlowView(ctx);
        cornerGlow.setCornerRadius(d(PANEL_RADIUS) - 1F);
        panel.addView(cornerGlow, new AbsoluteLayout.LayoutParams(
                d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));
        motes = new AmbientMotesView(ctx);
        panel.addView(motes, new AbsoluteLayout.LayoutParams(
                d(PANEL_W) - 2, d(PANEL_H) - 2, 1, 1));
        panel.setOnHoverListener((v, event) -> {
            if (cornerGlow != null) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_HOVER_EXIT) {
                    // The panel also receives EXIT when the cursor merely moves onto a child
                    // (a nav tab, a footer button), which used to kill the corner lights.
                    // Only switch them off when the pointer really left the panel.
                    float x = event.getX();
                    float y = event.getY();
                    boolean inside = x > 0F && y > 0F && x < v.getWidth() && y < v.getHeight();
                    if (!inside) cornerGlow.setHovered(false);
                } else {
                    cornerGlow.setHovered(true);
                }
            }
            return false;
        });

        ImageView logo = image("logo");
        if (logo != null) {
            panel.addView(logo, new AbsoluteLayout.LayoutParams(d(91), d(91), d(22), d(3)));
        }

        addTextFixed(panel, "COINT GTO", 23.6F, MuiUi.brand(), WHITE,
                d(126), d(28), d(223), d(23));
        addTextFixed(panel, "CUBE OF INTEREST", 21F, MuiUi.brandLight(), WHITE,
                d(127), d(46), d(223), d(29));
        if (com.coint.ui.client.Edition.expert()) {
            TextView badge = MuiUi.textFixed(ctx, "EXPERT", 13F * s, 0xFFFFD166,
                    MuiUi.alumniBold());
            badge.setGravity(Gravity.CENTER);
            GradientDrawable bg = MuiUi.solid(0x1AFFD166, d(8));
            bg.setStroke(Math.max(1, d(1)), 0xFFFFD166);
            badge.setBackground(bg);
            panel.addView(badge, new AbsoluteLayout.LayoutParams(
                    d(86), d(24), d(360), d(31)));
        }
        addProjectEditor(panel);
        addLimitedServerBanner(panel);
        bellButton = buildBell();
        panel.addView(bellButton, new AbsoluteLayout.LayoutParams(d(46), d(46),
                d(PANEL_W - 70F), d(22)));
        // All tab content lives in one persistent layer; switching tabs only swaps its child.
        contentLayer = new AbsoluteLayout(ctx);
        panel.addView(contentLayer, new AbsoluteLayout.LayoutParams(
                d(PANEL_W), d(PANEL_H), 0, 0));

        // Uniform tab strip: equal widths and equal gaps, margins 30 on both sides.
        float navGap = 12F;
        float navLeft = 30F;
        float navWidth = (PANEL_W - navLeft * 2F - navGap * (TABS.length - 1)) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            TabSpec spec = TABS[i];
            View tab = buildTab(i, spec, navWidth);
            tabViews.add(tab);
            panel.addView(tab, new AbsoluteLayout.LayoutParams(d(navWidth), d(50),
                    d(navLeft + i * (navWidth + navGap)), d(91)));
        }

        placeholder = MuiUi.text(ctx, L10n.tr("coint_ui.placeholder"), 22F * s, MUTED, MuiUi.alumni());
        ((TextView) placeholder).setGravity(Gravity.CENTER);
        placeholder.setVisibility(View.GONE);
        panel.addView(placeholder, new AbsoluteLayout.LayoutParams(d(PANEL_W), d(60), 0, d(330)));

        attachContent(activeTab);
        fireTabWave();
        updateTabs();
        applyUiOpacity();   // after every tab and card is attached
        if (sessionLevel < 0) sessionLevel = ClientBpCache.getLevel();
        sessionPremium = ClientBpCache.isPremium();
        return panel;
    }

    /* ---------------------------------------------------------------- tabs */

    /**
     * Tabs are one centred row: icon, fixed 10px gap, label. Same gap and same vertical centre
     * on every tab, so the row looks even regardless of the caption length.
     */
    private View buildTab(int index, TabSpec spec, float tabWidth) {
        FrameLayout tab = new FrameLayout(ctx);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        ImageView icon = image(spec.icon);
        if (icon != null) {
            row.addView(icon, new LinearLayout.LayoutParams(d(ICON_SIZE), d(ICON_SIZE)));
        } else {
            // no PNG for this tab yet: draw a vector trophy instead of leaving a hole
            row.addView(new VectorIcon(ctx, VectorIcon.TROPHY, WHITE, d(ICON_SIZE)),
                    new LinearLayout.LayoutParams(d(ICON_SIZE), d(ICON_SIZE)));
        }

        TextView label = MuiUi.text(ctx, L10n.tr(spec.labelKey),
                Math.max(1F, spec.fontSize * s), WHITE, MuiUi.alumni());
        label.setGravity(Gravity.CENTER_VERTICAL);
        // Tab buttons have a fixed width: shrink the caption instead of letting it wrap/clip.
        int labelMax = (int) Math.max(d(30F), d(tabWidth) - d(ICON_SIZE) - d(ICON_GAP) - d(14F));
        MuiUi.fitToWidth(label, labelMax);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(d(ICON_GAP), 0, 0, 0);
        row.addView(label, lp);

        tab.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        // notification dot: shown when the tab has something waiting (claimable rewards etc.)
        View badge = new View(ctx);
        GradientDrawable badgeBg = MuiUi.solid(accentFor(index), d(4));
        badge.setBackground(badgeBg);
        badge.setVisibility(View.GONE);
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(d(8), d(8),
                Gravity.TOP | Gravity.END);
        badgeLp.setMargins(0, d(7), d(7), 0);
        tab.addView(badge, badgeLp);
        tabBadges.add(badge);

        tab.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            int next = in ? index : (hoveredTab == index ? -1 : hoveredTab);
            if (next != hoveredTab) {
                hoveredTab = next;
                updateTabs();
            }
            return false;
        });

        tab.setOnClickListener(v -> switchTab(index));
        MuiAnim.press(tab);
        return tab;
    }

    // Optional CointCoreGTO bridge. The server sends access only to authorized staff.
    private void addProjectEditor(AbsoluteLayout panel) {
        try {
            Class<?> editor = Class.forName("Crazer.cubeofinterest.cointcoregto.client.ClientHubReactorAdmin");
            if (!Boolean.TRUE.equals(editor.getMethod("available").invoke(null))) return;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return;
        }
        TextView button = MuiUi.textFixed(ctx, "Мировые проекты", 19F * s, 0xFF75E2FF, MuiUi.alumniBold());
        button.setGravity(Gravity.CENTER);
        GradientDrawable bg = MuiUi.solid(0xFF0A2145, d(14));
        bg.setStroke(Math.max(1, d(1)), 0xFF347399);
        button.setBackground(bg);
        button.setOnHoverListener((v, event) -> {
            boolean hover = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            button.setTextColor(hover ? WHITE : 0xFF75E2FF);
            return false;
        });
        button.setOnClickListener(v -> {
            UiSounds.click();
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                if (mc.getConnection() != null) mc.getConnection().sendCommand("project admin");
            });
        });
        panel.addView(button, new AbsoluteLayout.LayoutParams(d(202), d(44), d(PANEL_W - 288F), d(23)));
    }

    /** Orange notice shown when the current server does not run COINT UI (hub / foreign server). */
    private void addLimitedServerBanner(AbsoluteLayout panel) {
        if (com.coint.ui.client.ServerCompat.isHomeServer()) return;
        AbsoluteLayout banner = new AbsoluteLayout(ctx);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xE62C1D0A, 0xE61A120A});
        bg.setCornerRadius(d(12));
        bg.setStroke(Math.max(1, d(1)), 0xCCFFA53A);
        banner.setBackground(bg);

        View bar = new View(ctx);
        bar.setBackground(MuiUi.solid(0xFFFFB020, d(2)));
        banner.addView(bar, at(4F, 26F, 0F, 10F));

        TextView title = MuiUi.textFixed(ctx, L10n.tr("coint_ui.server.limited.title"),
                12F * s, 0xFFFFC24A, MuiUi.alumniBold());
        title.setSingleLine(true);
        title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        MuiUi.fitToWidth(title, d(352F));
        banner.addView(title, new AbsoluteLayout.LayoutParams(d(352F), d(16F), d(16F), d(5F)));

        TextView text = MuiUi.text(ctx, L10n.tr("coint_ui.server.limited.text"),
                d(12.5F), 0xFFEAF0FF, MuiUi.alumni());
        text.setSingleLine(true);
        text.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        MuiUi.fitToWidth(text, d(352F));
        banner.addView(text, new AbsoluteLayout.LayoutParams(d(352F), d(16F), d(16F), d(23F)));

        panel.addView(banner, at(384F, 46F, 462F, 22F));
    }

    /** Bell in the top-right corner: opens the notification inbox and shows the unread count. */
    private View buildBell() {
        FrameLayout bell = new FrameLayout(ctx);
        GradientDrawable bg = MuiUi.solid(0xFF041332, d(23));
        bg.setStroke(Math.max(1, d(1)), com.coint.ui.client.ClientNotifications.unread() > 0
                ? 0xFFD9A93B : 0xFF2F4A78);
        bell.setBackground(bg);
        bell.setClickable(true);

        VectorIcon icon = new VectorIcon(ctx, VectorIcon.BELL,
                com.coint.ui.client.ClientNotifications.unread() > 0 ? GOLD : MUTED, d(24F));
        bell.addView(icon, new FrameLayout.LayoutParams(d(24), d(24), Gravity.CENTER));

        TextView badge = MuiUi.text(ctx, "", 10F * s, WHITE, MuiUi.alumniBold());
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(MuiUi.solid(0xFFE04A4A, d(9)));
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(d(18), d(18),
                Gravity.TOP | Gravity.END);
        badgeLp.setMargins(0, d(1), d(1), 0);
        bell.addView(badge, badgeLp);
        bellBadge = badge;

        bell.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            GradientDrawable hover = MuiUi.solid(in ? 0xFF0B2145 : 0xFF041332, d(23));
            hover.setStroke(Math.max(1, d(1)), com.coint.ui.client.ClientNotifications.unread() > 0
                    ? 0xFFD9A93B : (in ? 0xFF2F6BD8 : 0xFF2F4A78));
            v.setBackground(hover);
            return false;
        });
        bell.setOnClickListener(v -> {
            UiSounds.click();
            notificationsOpen = !notificationsOpen;
            if (notificationsOpen) pollBuilderOpen = false;
            rebuild();
        });
        MuiAnim.press(bell);
        updateBell();
        return bell;
    }

    /** Refreshes the unread badge without rebuilding the whole panel. */
    private void updateBell() {
        if (bellBadge == null) return;
        int unread = com.coint.ui.client.ClientNotifications.unread();
        bellBadge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        bellBadge.setText(unread > 99 ? "99" : String.valueOf(unread));
    }

    private final Runnable notificationsListener = () -> {
        if (root != null) root.post(this::updateBell);
    };

    private final Runnable reputationListener = () -> {
        if (root != null) root.post(this::applyReputation);
    };

    private final Runnable pollsListener = () -> {
        if (root != null) root.post(this::onPollsChanged);
    };

    /** One-time poll popup: shown when an unanswered poll arrives, never twice. */
    private void onPollsChanged() {
        if (root == null) return;
        if (pollPopupOpen) {
            if (com.coint.ui.client.ClientPolls.byId(pollPopupId) == null) {
                pollPopupOpen = false;
                pollPopupId = null;
            }
            rebuild();
            return;
        }
        maybeShowPollPopup();
    }

    private void maybeShowPollPopup() {
        if (pollPopupOpen || notificationsOpen || pollBuilderOpen || popupBusy) return;
        for (com.coint.ui.polls.PollView poll : com.coint.ui.client.ClientPolls.unanswered()) {
            if (com.coint.ui.client.ClientPollSeen.seen(poll.id)) continue;
            // Shown exactly once: record it before the card is even painted.
            com.coint.ui.client.ClientPollSeen.markSeen(poll.id);
            pollPopupOpen = true;
            pollPopupId = poll.id;
            rebuild();
            return;
        }
    }

    private int pollPopupMore(String currentId) {
        int count = 0;
        for (com.coint.ui.polls.PollView poll : com.coint.ui.client.ClientPolls.unanswered()) {
            if (!poll.id.equals(currentId) && !com.coint.ui.client.ClientPollSeen.seen(poll.id)) {
                count++;
            }
        }
        return count;
    }

    private void closePollPopup() {
        if (pollPopupId != null) com.coint.ui.client.ClientPollSeen.markSeen(pollPopupId);
        pollPopupOpen = false;
        pollPopupId = null;
        rebuild();
    }

    /** Called by the S2C builder packet: opens the constructor in the current or next menu. */
    public static void requestPollBuilder() {
        PENDING_POLL_BUILDER = true;
        DesignFragment current = CURRENT;
        if (current != null) {
            MuiModApi.postToUiThread(current::consumePendingPollBuilder);
        }
    }

    private void consumePendingPollBuilder() {
        if (!PENDING_POLL_BUILDER || root == null) return;
        PENDING_POLL_BUILDER = false;
        notificationsOpen = false;
        pollPopupOpen = false;
        pollPopupId = null;
        pollBuilderOpen = true;
        rebuild();
    }

    /** Notification dot per tab: 1 = battle pass (claimable rewards). */
    private boolean hasTabBadge(int index) {
        if (index != 1) return false;
        int level = com.coint.ui.client.ClientBpCache.getLevel();
        boolean premium = com.coint.ui.client.ClientBpCache.isPremium();
        int cap = Math.min(level, com.coint.ui.client.ClientRewards.maxTier());
        for (int tier = 1; tier <= cap; tier++) {
            if (!com.coint.ui.client.ClientBpCache.isClaimed(tier, false)
                    && !com.coint.ui.client.ClientRewards.get(tier, false).isEmpty()) {
                return true;
            }
            if (premium && !com.coint.ui.client.ClientBpCache.isClaimed(tier, true)
                    && !com.coint.ui.client.ClientRewards.get(tier, true).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void updateTabs() {
        int surfaceAlpha = Math.round(255F * Math.min(1F,
                com.coint.ui.client.ClientPrefs.menuOpacity() + 0.25F));
        for (int i = 0; i < tabViews.size(); i++) {
            View tab = tabViews.get(i);
            boolean hover = i == hoveredTab;            if (i == activeTab) {
                GradientDrawable active = MuiUi.solid(TAB_ACTIVE_TOP, d(10));
                active.setStroke(Math.max(2, d(2)),
                        hover ? 0xFF8FC5FF : TAB_ACTIVE_TOP);
                active.setAlpha(surfaceAlpha);
                tab.setBackground(active);
            } else {
                GradientDrawable idle = MuiUi.solid(TAB_IDLE_FILL, d(10));
                idle.setStroke(Math.max(2, d(2)), hover ? 0xFF2F6BD8 : TAB_IDLE_EDGE);
                idle.setAlpha(surfaceAlpha);
                tab.setBackground(idle);
            }
            if (i < tabBadges.size()) {
                tabBadges.get(i).setVisibility(hasTabBadge(i) ? View.VISIBLE : View.GONE);
            }
        }
        if (placeholder != null) {
            placeholder.setVisibility(View.GONE);
        }
    }

    /** Live preview while the opacity slider is dragged (no rebuild, so the drag continues). */
    private void previewMenuOpacity(int pct) {
        if (panelView == null) return;
        float opacity = Math.max(0.2F, Math.min(1F, pct / 100F));
        panelView.setBackground(panelEdge(opacity));
        if (panelFill != null) {
            panelFill.setBackground(MuiUi.solid(withAlpha(PANEL_FILL, opacity),
                    Math.max(0F, d(PANEL_RADIUS) - 1F)));
        }
        com.coint.ui.client.UiOpacity.apply(panelView, opacity);
    }

    /** Dims every card / tab / button to the current panel opacity. */
    private void applyUiOpacity() {
        if (panelView == null) return;
        float opacity = com.coint.ui.client.ClientPrefs.menuOpacity();
        // The cases tab is reward-heavy: keep it fully solid even with a low menu opacity,
        // otherwise the card art, counts and buttons drown in the world behind the panel.
        if (activeTab == 2) opacity = 1F;
        com.coint.ui.client.UiOpacity.apply(panelView, opacity);
        // the panel itself keeps the exact slider value
        panelView.setBackground(panelEdge(opacity));
        if (panelFill != null) {
            panelFill.setBackground(MuiUi.solid(withAlpha(PANEL_FILL, opacity),
                    Math.max(0F, d(PANEL_RADIUS) - 1F)));
        }
    }

    private GradientDrawable panelEdge(float opacity) {
        GradientDrawable edge = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{withAlpha(PANEL_EDGE_TOP, opacity), withAlpha(PANEL_EDGE_BOTTOM, opacity)});
        edge.setCornerRadius(d(PANEL_RADIUS));
        return edge;
    }

    private static int withAlpha(int color, float opacity) {
        int a = Math.round(255F * Math.max(0F, Math.min(1F, opacity)));
        return (a << 24) | (color & 0xFFFFFF);
    }

    /* ------------------------------------------------------------- profile */

    /** Profile slice 1: avatar, membership, nick + gluon balance. */
    private void buildProfileHeader(AbsoluteLayout layer) {
        // The avatar is a MinecraftSurfaceView: surfaces are drawn in their own pass and
        // would sit on top of modal overlays (notifications, poll builder). Skip it there.
        if (!notificationsOpen && !pollBuilderOpen) {
            layer.addView(buildAvatarCard(), at(210F, 300F, 30F, 165F));
        }
        layer.addView(buildMembership(), at(210F, 42F, 30F, 482F));

        String nick = Minecraft.getInstance().player != null
                ? Minecraft.getInstance().player.getName().getString()
                : "PLAYER";
        profileNick = addText(layer, nick, 34F, MuiUi.alumniBold(), WHITE,
                d(262), d(158), d(340), d(44));
        profileNick.setSingleLine(true);
        profileNick.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        profileNickBasePx = profileNick.getTextSize();
        buildProfileCoins(layer);
        fitProfileNick();

        View dot = new View(ctx);
        dot.setBackground(MuiUi.solid(GREEN, d(5)));
        layer.addView(dot, at(10F, 10F, 262F, 216F));
        addText(layer, L10n.tr("coint_ui.profile.online"), 22F, MuiUi.alumni(), GREEN,
                d(282), d(206), d(240), d(30));
    }

    /** Profile slice 2: level card and the three stat cards. */
    private void buildProfileStats(AbsoluteLayout layer) {
        layer.addView(buildLevelCard(), at(540F, 150F, 262F, 246F));
        buildStats(layer);
    }

    /** Profile slice 3: collection, customization button and external links. */
    private void buildProfileLower(AbsoluteLayout layer) {
        layer.addView(buildCollection(), at(294F, 231F, 822F, 165F));
        layer.addView(buildCustomization(), at(294F, 120F, 822F, 412F));
        buildSocialButtons(layer);
    }

    /** Compact gluon balance next to the nickname (the full card lives in the wallet tab). */
    private void buildProfileCoins(AbsoluteLayout layer) {
        LinearLayout chip = new LinearLayout(ctx);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = MuiUi.solid(0xFF0A1A33, d(10));
        bg.setStroke(Math.max(1, d(1)), 0xFF2F6BD8);
        chip.setBackground(bg);
        chip.setPadding(d(12), d(6), d(12), d(6));

        ImageView icon = image("gluon");
        if (icon != null) {
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            chip.addView(icon, new LinearLayout.LayoutParams(d(32), d(32)));
        }
        profileCoins = MuiUi.text(ctx, coinText(), 21F * s, GOLD, MuiUi.alumniBold());
        profileCoins.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = d(8);
        chip.addView(profileCoins, lp);

        // Pinned to the grid's right edge (802): the chip wraps its content and grows leftwards,
        // so the number never gets clipped no matter how long the balance is.
        FrameLayout holder = new FrameLayout(ctx);
        holder.addView(chip, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, d(46),
                Gravity.END | Gravity.CENTER_VERTICAL));
        layer.addView(holder, at(250F, 40F, COINS_RIGHT - 250F, 165F));
        profileCoinsChip = chip;
        applyProfileCoins();
    }

    private String coinText() {
        return com.coint.ui.client.ClientWallet.available()
                ? com.coint.ui.client.WalletFormat.format(com.coint.ui.client.ClientWallet.balance()) + " G"
                : "—";
    }

    private void applyProfileCoins() {
        if (profileCoins == null) return;
        profileCoins.setText(coinText());
        fitProfileNick();
    }

    /**
     * Keeps the nickname left of the gluon chip: the chip grows leftwards from COINS_RIGHT, so
     * a long nickname shrinks/truncates to the free width instead of running under the chip.
     */
    private void fitProfileNick() {
        if (profileNick == null || profileCoins == null) return;
        float sSafe = Math.max(0.0001F, s);
        int coinPx = MuiUi.textWidth(profileCoins);
        int extraPx = d(24F) + d(8F) + (profileCoinsChip != null
                && profileCoinsChip.getChildCount() > 1 ? d(32F) : 0);
        float chipDesign = (coinPx + extraPx) / sSafe;
        float avail = COINS_RIGHT - 262F - chipDesign - 14F;
        float nickW = Math.max(120F, Math.min(420F, avail));
        int wPx = Math.max(1, d(nickW));
        if (profileNick.getLayoutParams() instanceof AbsoluteLayout.LayoutParams lp
                && lp.width != wPx) {
            lp.width = wPx;
            profileNick.setLayoutParams(lp);
        }
        profileNick.setTextSize(icyllis.modernui.resources.TypedValue.COMPLEX_UNIT_PX,
                profileNickBasePx);
        MuiUi.fitToWidth(profileNick, wPx);
    }

    private View buildAvatarCard() {        FrameLayout card = new FrameLayout(ctx);
        GradientDrawable edge = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{PANEL_EDGE_TOP, PANEL_EDGE_BOTTOM});
        edge.setCornerRadius(d(18));
        card.setBackground(edge);
        card.setPadding(Math.max(1, d(1)), Math.max(1, d(1)), Math.max(1, d(1)), Math.max(1, d(1)));

        View fill = new View(ctx);
        fill.setBackground(MuiUi.solid(0xFF071021, Math.max(0F, d(17))));
        card.addView(fill, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // The live 3D surface brings its own framebuffer and shader pipeline: create it after the
        // first layout pass so the menu appears immediately and the avatar pops in a frame later.
        card.post(() -> {
            try {
                PreviewSurface surface = new PreviewSurface(ctx);
                surface.setAlpha(0F);
                card.addView(surface, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER));
                fadeIn(surface, 0L);
            } catch (Throwable t) {
                CointUiMod.LOGGER.warn("[D2C] preview unavailable: {}", t.toString());
            }
        });
        return card;
    }

    private View buildMembership() {
        boolean premium = ClientBpCache.isPremium();
        int fg = premium ? 0xFF1A1200 : WHITE;

        FrameLayout badge = new FrameLayout(ctx);
        if (premium) {
            ShimmerView shimmer = new ShimmerView(ctx,
                    new int[]{0xFFFFD166, 0xFFFFA500, 0xFFFFE08A, 0xFFF59E0B},
                    0x88FFFFFF);
            badge.addView(shimmer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            GradientDrawable bg = MuiUi.solid(0xFF0A1A33, d(21));
            bg.setStroke(Math.max(1, d(1)), 0xFF21428F);
            badge.setBackground(bg);
        }

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        if (premium) {
            row.addView(new VectorIcon(ctx, VectorIcon.CROWN, fg, d(20F)),
                    new LinearLayout.LayoutParams(d(20), d(18)));
        }
        TextView label = MuiUi.text(ctx,
                L10n.tr(premium ? "coint_ui.profile.premium" : "coint_ui.profile.regular"),
                18F * s, fg, MuiUi.alumniBold());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (premium) lp.setMargins(d(8), 0, 0, 0);
        row.addView(label, lp);
        badge.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return badge;
    }

    private View buildLevelCard() {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(cardBg(d(14)));

        addText(card, "LEVEL", 18F, MuiUi.alumni(), MUTED, d(18), d(12), d(140), d(24));
        profileLevelValue = MuiUi.text(ctx, String.valueOf(ClientBpCache.getLevel()),
                d(46), WHITE, MuiUi.alumniBold());
        profileLevelValue.setGravity(icyllis.modernui.view.Gravity.START
                | icyllis.modernui.view.Gravity.CENTER_VERTICAL);
        card.addView(profileLevelValue, at(140F, 56F, 18F, 34F));

        int need = Math.max(1, com.coint.ui.data.BpData.xpForLevel(ClientBpCache.getLevel()));
        boolean maxed = ClientBpCache.getLevel() >= com.coint.ui.client.ClientRewards.maxTier();
        int xp = maxed ? need : Math.min(Math.max(0, ClientBpCache.getXp()), need);
        Bar bar = new Bar(ctx, xp / (float) need);
        profileXpBar = bar;
        card.addView(bar, at(352F, 14F, 170F, 46F));
        profileXpText = MuiUi.text(ctx, maxed
                ? com.coint.ui.client.L10n.tr("coint_ui.bp.xp_max")
                : xp + " / " + need + " XP", d(18), DIM, MuiUi.alumni());
        profileXpText.setGravity(icyllis.modernui.view.Gravity.START
                | icyllis.modernui.view.Gravity.CENTER_VERTICAL);
        card.addView(profileXpText, at(220F, 24F, 170F, 64F));

        View divider = new View(ctx);
        divider.setBackground(MuiUi.solid(0xFF1A315A, 0F));
        card.addView(divider, new AbsoluteLayout.LayoutParams(d(540), Math.max(1, d(1)), 0, d(106)));

        card.addView(new VectorIcon(ctx, VectorIcon.CALENDAR, MUTED, d(20F)),
                at(20F, 20F, 18F, 118F));
        profileMemberSince = MuiUi.text(ctx,
                L10n.tr("coint_ui.profile.member_since", memberSinceText()),
                17F * s, MUTED, MuiUi.alumni());
        profileMemberSince.setGravity(icyllis.modernui.view.Gravity.START
                | icyllis.modernui.view.Gravity.CENTER_VERTICAL);
        card.addView(profileMemberSince, at(260F, 30F, 46F, 112F));

        profileReputation = MuiUi.text(ctx, reputationText(), 14F * s, DIM, MuiUi.alumni());
        profileReputation.setGravity(icyllis.modernui.view.Gravity.END
                | icyllis.modernui.view.Gravity.CENTER_VERTICAL);
        card.addView(profileReputation, at(202F, 30F, 320F, 112F));
        applyReputation();
        return card;
    }

    private static String reputationText() {
        int up = com.coint.ui.client.ClientReputation.up();
        int down = com.coint.ui.client.ClientReputation.down();
        return L10n.tr("coint_ui.profile.reputation", up, down);
    }

    private void applyReputation() {
        if (profileReputation == null) return;
        profileReputation.setText(reputationText());
        int up = com.coint.ui.client.ClientReputation.up();
        int down = com.coint.ui.client.ClientReputation.down();
        profileReputation.setTextColor(up >= down ? GREEN : 0xFFFF8A8A);
    }

    /** "12.05.2024" from the server's first-join stamp, or a dash when it is unknown. */
    private static String memberSinceText() {
        long stamp = com.coint.ui.client.ClientStats.firstJoin();
        if (stamp <= 0L) return "—";
        return java.time.Instant.ofEpochMilli(stamp)
                .atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    private void buildStats(AbsoluteLayout layer) {
        String[] labels = {
                L10n.tr("coint_ui.profile.stats.kills"),
                L10n.tr("coint_ui.profile.stats.deaths"),
                L10n.tr("coint_ui.profile.stats.online")
        };
        String[] values = statsTexts();
        int[] icons = {VectorIcon.SWORD, VectorIcon.SKULL, VectorIcon.CLOCK};

        float cardW = 172F;
        for (int i = 0; i < 3; i++) {
            AbsoluteLayout card = new AbsoluteLayout(ctx);
            card.setBackground(cardBg(d(14)));

            card.addView(new VectorIcon(ctx, icons[i], DIM, d(26F)),
                    at(26F, 26F, (cardW - 26F) / 2F, 16F));
            addTextCentered(card, labels[i], 18F, MuiUi.alumni(), MUTED,
                    d(0), d(48), d(cardW), d(26));
            TextView value = MuiUi.text(ctx, values[i], 30F * s, WHITE, MuiUi.alumniBold());
            value.setGravity(Gravity.CENTER);
            card.addView(value, new AbsoluteLayout.LayoutParams(d(cardW), d(38), 0, d(72)));
            if (i == 0) statKills = value;
            else if (i == 1) statDeaths = value;
            else statTime = value;

            layer.addView(card, at(cardW, 120F, 262F + i * (cardW + 12F), 412F));
        }
    }

    private String[] statsTexts() {
        return new String[]{
                group(com.coint.ui.client.ClientStats.kills()),
                group(com.coint.ui.client.ClientStats.deaths()),
                L10n.tr("coint_ui.profile.stats.hours",
                        group(com.coint.ui.client.ClientStats.playHours()))
        };
    }

    private void applyStats() {
        if (statKills == null) return;
        String[] v = statsTexts();
        statKills.setText(v[0]);
        statDeaths.setText(v[1]);
        statTime.setText(v[2]);
        if (profileMemberSince != null) {
            profileMemberSince.setText(L10n.tr("coint_ui.profile.member_since", memberSinceText()));
        }
    }

    private static String group(int value) {
        return String.format(java.util.Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    private View buildCollection() {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(cardBg(d(14)));

        int total = com.coint.ui.data.Achievements.ALL.size();
        int earned = 0;
        for (com.coint.ui.data.Achievements.Def def : com.coint.ui.data.Achievements.ALL) {
            com.coint.ui.data.Achievements.Entry entry =
                    com.coint.ui.client.ClientAchievements.find(def.id());
            if (entry != null && entry.tier() > 0) earned++;
        }
        float progress = total <= 0 ? 0F : earned / (float) total;

        card.addView(new VectorIcon(ctx, VectorIcon.TROPHY, GOLD, d(22F)),
                at(22F, 22F, 16F, 12F));
        addText(card, L10n.tr("coint_ui.profile.achievements"), 20F, MuiUi.alumniBold(), WHITE,
                d(48), d(8), d(230), d(30));
        addText(card, L10n.tr("coint_ui.profile.achievements.earned"), 15F, MuiUi.alumni(), MUTED,
                d(16), d(44), d(240), d(20));
        addText(card, earned + " / " + total, 28F, MuiUi.alumniBold(), WHITE,
                d(16), d(64), d(180), d(36));

        Bar bar = new Bar(ctx, progress);
        card.addView(bar, at(262F, 6F, 16F, 102F));

        View divider = new View(ctx);
        divider.setBackground(MuiUi.solid(0x228FA4C8, 0F));
        card.addView(divider, new AbsoluteLayout.LayoutParams(
                d(262), Math.max(1, d(1)), d(16), d(116)));

        addText(card, L10n.tr("coint_ui.profile.achievements.next"), 13F, MuiUi.alumniBold(),
                MUTED, d(16), d(122), d(262), d(16));

        // three closest goals: name + "value / target" + a thin bar, in three even rows
        int row = 0;
        for (com.coint.ui.data.Achievements.Def def : nearestAchievements(3)) {
            float y = 142F + row * 30F;
            TextView name = MuiUi.text(ctx, L10n.tr("coint_ui.ach." + def.id()),
                    14.5F * s, DIM, MuiUi.alumni());
            name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            name.setSingleLine(true);
            MuiUi.fitToWidth(name, d(160F));
            card.addView(name, at(160F, 18F, 16F, y));

            int[] vt = achievementValueTarget(def);
            TextView amount = MuiUi.text(ctx, group(vt[0]) + " / " + group(vt[1]),
                    12.5F * s, MUTED, MuiUi.alumni());
            amount.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            card.addView(amount, at(100F, 18F, 178F, y));

            Bar mini = new Bar(ctx, achievementProgress(def));
            card.addView(mini, at(262F, 3F, 16F, y + 18F));
            row++;
        }
        return card;
    }

    private static int[] achievementValueTarget(com.coint.ui.data.Achievements.Def def) {
        com.coint.ui.data.Achievements.Entry entry =
                com.coint.ui.client.ClientAchievements.find(def.id());
        int value = entry == null ? 0 : entry.value();
        int tier = entry == null ? 0 : entry.tier();
        int target;
        if (def.oneShot() || tier <= 0) target = Math.max(1, def.bronze());
        else if (tier == 1) target = Math.max(1, def.silver());
        else if (tier == 2) target = Math.max(1, def.gold());
        else if (tier == 3) target = Math.max(1, def.platinum());
        else target = Math.max(1, def.legend());
        return new int[]{value, target};
    }

    /** Fraction towards the next tier of one achievement. */
    private static float achievementProgress(com.coint.ui.data.Achievements.Def def) {
        com.coint.ui.data.Achievements.Entry entry =
                com.coint.ui.client.ClientAchievements.find(def.id());
        int value = entry == null ? 0 : entry.value();
        int tier = entry == null ? 0 : entry.tier();
        int target;
        if (def.oneShot() || tier <= 0) target = Math.max(1, def.bronze());
        else if (tier == 1) target = Math.max(1, def.silver());
        else if (tier == 2) target = Math.max(1, def.gold());
        else if (tier == 3) target = Math.max(1, def.platinum());
        else target = Math.max(1, def.legend());
        return Math.min(1F, value / (float) target);
    }

    /** Achievements that are not finished yet, closest to their next reward first. */
    private static java.util.List<com.coint.ui.data.Achievements.Def> nearestAchievements(int limit) {
        java.util.List<com.coint.ui.data.Achievements.Def> list = new java.util.ArrayList<>();
        for (com.coint.ui.data.Achievements.Def def : com.coint.ui.data.Achievements.ALL) {
            com.coint.ui.data.Achievements.Entry entry =
                    com.coint.ui.client.ClientAchievements.find(def.id());
            int tier = entry == null ? 0 : entry.tier();
            if (def.hidden() && tier <= 0) continue;
            boolean done = def.oneShot() ? tier >= 1 : tier >= 5;
            if (done) continue;
            list.add(def);
        }
        list.sort((a, b) -> Float.compare(achievementProgress(b), achievementProgress(a)));
        return list.subList(0, Math.min(limit, list.size()));
    }





    /** Cosmetic entry in the old favourites slot; its height matches the online stat card. */
    private View buildCustomization() {
        FrameLayout card = new FrameLayout(ctx);
        ShimmerView shimmer = new ShimmerView(ctx, new int[]{
                0xFF2168FF, 0xFF0B47A8, 0xFF175CFF, 0xFF0A3A8F
        }, 0x55FFFFFF, d(14F));
        card.addView(shimmer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View border = new View(ctx);
        GradientDrawable borderBg = MuiUi.solid(0x00000000, d(14));
        borderBg.setStroke(Math.max(1, d(1)), 0xFF4C8DFF);
        border.setBackground(borderBg);
        card.addView(border, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView label = MuiUi.text(ctx, L10n.tr("coint_ui.profile.customization"),
                20F * s, WHITE, MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        card.addView(label, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View.OnHoverListener hover = (v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            borderBg.setStroke(Math.max(1, d(in ? 2 : 1)),
                    in ? 0xFFC9E4FF : 0xFF4C8DFF);
            border.invalidate();
            return false;
        };
        card.setOnHoverListener(hover);
        shimmer.setOnHoverListener(hover);
        border.setOnHoverListener(hover);
        label.setOnHoverListener(hover);

        Runnable open = () -> {
            UiSounds.click();
            // Open the ModernUI cosmetics screen directly. The server-driven request packet
            // was not reaching the integrated server, and the screen itself is client-side.
            // Swap the screen on the next tick: replacing it inside a UI click event makes
            // ModernUI iterate its screen list while we mutate it (ConcurrentModificationException).
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            mc.execute(() -> {
                boolean opened = false;
                try {
                    opened = com.coint.cosmetics.client.mui.CosmeticMui.open(false);
                } catch (Throwable t) {
                    com.coint.ui.CointUiMod.LOGGER.warn("[COS] direct open failed: {}", t.toString());
                }
                if (!opened) {
                    com.coint.ui.client.CosmeticsBridge.request();
                }
            });
        };
        card.setOnClickListener(v -> open.run());
        shimmer.setOnClickListener(v -> open.run());
        border.setOnClickListener(v -> open.run());
        label.setOnClickListener(v -> open.run());

        // Some ModernUI builds do not deliver the click here (the shimmer child swallows the
        // gesture), so treat a completed touch inside the card as a click as well.
        View.OnTouchListener touch = (v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    return true;
                case MotionEvent.ACTION_UP:
                    open.run();
                    return true;
                default:
                    return true;
            }
        };
        card.setOnTouchListener(touch);
        shimmer.setOnTouchListener(touch);
        border.setOnTouchListener(touch);
        label.setOnTouchListener(touch);

        // Topmost transparent hit area: guarantees the press is delivered even when a child
        // of the FrameLayout swallows the gesture.
        View hit = new View(ctx);
        card.addView(hit, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        hit.setOnClickListener(v -> open.run());
        hit.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                return true;
            }
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                open.run();
            }
            return true;
        });
        return card;
    }

    /** External links in the bottom strip, just above the footer. */
    private void buildSocialButtons(AbsoluteLayout layer) {
        float y = 596F;
        float h = 48F;
        // five links spread evenly across the content width: no hole in the middle any more
        float gap = 12F;
        float w = (1086F - gap * 4F) / 5F;

        socialButton(layer, 30F, y, w, h, "coint_ui.profile.link.site", "site", null);
        socialButton(layer, 30F + w + gap, y, w, h, "coint_ui.profile.link.forum", "forum", null);
        socialButton(layer, 30F + 2F * (w + gap), y, w, h, "coint_ui.profile.link.guides", "guides", null);
        socialButton(layer, 30F + 3F * (w + gap), y, w, h, "coint_ui.profile.link.discord", "discord", "ic_discord");
        socialButton(layer, 30F + 4F * (w + gap), y, w, h, "coint_ui.profile.link.support", "support", null);
    }

    private void socialButton(AbsoluteLayout layer, float x, float y, float w, float h,
                              String labelKey, String urlKey, String iconName) {
        LinearLayout button = new LinearLayout(ctx);
        button.setOrientation(LinearLayout.HORIZONTAL);
        button.setGravity(Gravity.CENTER);

        GradientDrawable bg = MuiUi.solid(TAB_IDLE_FILL, d(10));
        bg.setStroke(Math.max(2, d(2)), TAB_IDLE_EDGE);
        button.setBackground(bg);

        if (iconName != null) {
            ImageView icon = image(iconName);
            if (icon != null) {
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                button.addView(icon, new LinearLayout.LayoutParams(d(20), d(20)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(d(8), 0, 0, 0);
                TextView label = MuiUi.text(ctx, L10n.tr(labelKey), 17F * s, WHITE,
                        MuiUi.alumniBold());
                button.addView(label, lp);
            } else {
                button.addView(MuiUi.text(ctx, L10n.tr(labelKey), 17F * s, WHITE,
                        MuiUi.alumniBold()));
            }
        } else {
            button.addView(MuiUi.text(ctx, L10n.tr(labelKey), 17F * s, WHITE,
                    MuiUi.alumniBold()));
        }

        button.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            bg.setStroke(Math.max(2, d(2)), in ? 0xFF2F6BD8 : TAB_IDLE_EDGE);
            button.invalidate();
            return false;
        });
        button.setOnClickListener(v -> {
            UiSounds.click();
            openExternal(com.coint.ui.client.ClientPrefs.link(urlKey));
        });
        MuiAnim.press(button);
        layer.addView(button, at(w, h, x, y));
    }

    private void openExternal(String url) {
        if (url == null || url.isBlank()) return;
        try {
            net.minecraft.Util.getPlatform().openUri(url);
        } catch (Throwable ignored) {
            // malformed URL in the config: ignore instead of breaking the menu
        }
    }

    /* -------------------------------------------------------------- helpers */

    private GradientDrawable cardBg(float radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{CARD_TOP, CARD_BOTTOM});
        d.setCornerRadius(radius);
        d.setStroke(Math.max(1, d(1)), CARD_EDGE);
        return d;
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private TextView addText(AbsoluteLayout parent, String value, float fontPx, Typeface face,
                             int color, int x, int y, int w, int h) {
        int boxH = Math.max(h, Math.round(fontPx * s * 1.4F));
        int boxY = y + (h - boxH) / 2;
        TextView tv = MuiUi.text(ctx, value, Math.max(1F, fontPx * s), color, face);
        tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(tv, w);
        parent.addView(tv, new AbsoluteLayout.LayoutParams(w, boxH, x, boxY));
        return tv;
    }

    /** Wordmark variant: fixed face/size, immune to the font picker and the text-size preset. */
    private void addTextFixed(AbsoluteLayout parent, String value, float fontPx,
                              Typeface face, int color, int x, int y, int w, int h) {
        int boxH = Math.max(h, Math.round(fontPx * s * 1.4F));
        int boxY = y + (h - boxH) / 2;
        TextView tv = MuiUi.textFixed(ctx, value, Math.max(1F, fontPx * s), color, face);
        tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(tv, w);
        parent.addView(tv, new AbsoluteLayout.LayoutParams(w, boxH, x, boxY));
    }

    private void addTextCentered(AbsoluteLayout parent, String value, float fontPx, Typeface face,
                                 int color, int x, int y, int w, int h) {
        int boxH = Math.max(h, Math.round(fontPx * s * 1.4F));
        int boxY = y + (h - boxH) / 2;
        TextView tv = MuiUi.text(ctx, value, Math.max(1F, fontPx * s), color, face);
        tv.setGravity(Gravity.CENTER);
        if (w > 0) MuiUi.fitToWidth(tv, w);
        parent.addView(tv, new AbsoluteLayout.LayoutParams(w, boxH, x, boxY));
    }

    private ImageView image(String name) {
        return imageResource("textures/gui/design/" + name + ".png");
    }

    /** Same as {@link #image(String)} but with a path relative to the mod assets. */
    private ImageView imageResource(String relative) {
        ImageDrawable drawable = MuiAssets.load("/assets/coint_ui/" + relative);
        if (drawable == null) return null;
        ImageView view = new ImageView(ctx);
        view.setImageDrawable(drawable);
        view.setScaleType(ImageView.ScaleType.FIT_XY);
        return view;
    }

    /** Reward icon flies from the BP grid to the bottom of the panel ("into the inventory"). */
    private void flyClaimReward(int tier, boolean premium) {
        if (flyLayer == null || ctx == null) return;
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        com.coint.ui.data.BpReward reward = com.coint.ui.client.ClientRewards.get(tier, premium);
        net.minecraft.world.item.ItemStack stack = reward.stack();
        if (stack.isEmpty()) return;   // cosmetics / gluons grant without an item, nothing to fly

        FlyingItemSurface fly = new FlyingItemSurface(ctx, stack);
        fly.setUiScale(s);
        flyLayer.addView(fly, new AbsoluteLayout.LayoutParams(d(DW), d(DH), 0, 0));

        int[] loc = new int[2];
        flyLayer.getLocationInWindow(loc);
        double guiScale = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
        float gs = guiScale <= 0D ? 1F : (float) guiScale;
        float baseX = loc[0] / gs;
        float baseY = loc[1] / gs;

        float startX = baseX + d(PANEL_X + 30F + 196F + 340F);
        float startY = baseY + d(PANEL_Y + 165F + FREE_Y_HINT);
        float endX = baseX + d(PANEL_X + PANEL_W / 2F);
        float endY = baseY + d(PANEL_Y + PANEL_H - 4F);

        // Start the reward at the card the player actually clicked, not at a fixed grid spot.
        if (bpView != null && bpView.lastClaimView() instanceof View claimed
                && claimed.isAttachedToWindow()) {
            int[] cardLoc = new int[2];
            claimed.getLocationInWindow(cardLoc);
            startX = (cardLoc[0] - loc[0]) / gs + claimed.getWidth() / 2F;
            startY = (cardLoc[1] - loc[1]) / gs + claimed.getHeight() / 2F;
        }

        fly.fly(startX, startY, endX, endY, () -> {
            if (flyLayer != null) flyLayer.removeView(fly);
        });
    }

    private static final float FREE_Y_HINT = 170F;

    private void fadeIn(View view, long delay) {
        if (root == null) return;
        root.postDelayed(() -> {
            icyllis.modernui.animation.ValueAnimator anim =
                    icyllis.modernui.animation.ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(220L);
            anim.addUpdateListener(a -> view.setAlpha((float) a.getAnimatedValue()));
            anim.start();
        }, delay);
    }

    /* ------------------------------------------------- callbacks for warm views */

    static void claimRewardToCurrent(int tier, boolean premium) {
        DesignFragment f = CURRENT;
        if (f != null) f.flyClaimReward(tier, premium);
    }

    static void rebuildCurrentScreen() {
        DesignFragment f = CURRENT;
        if (f != null && f.root != null) f.root.post(f::rebuild);
    }

    static void previewOpacityCurrent(int pct) {
        DesignFragment f = CURRENT;
        if (f != null) f.previewMenuOpacity(pct);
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

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }

    private static final class TabSpec {
        final String labelKey;
        final float x;
        final float width;
        final float fontSize;
        final String icon;

        TabSpec(String labelKey, float x, float width, float fontSize, String icon) {
            this.labelKey = labelKey;
            this.x = x;
            this.width = width;
            this.fontSize = fontSize;
            this.icon = icon;
        }
    }
}
