package com.coint.ui.client.mui;

import com.coint.ui.CointUiMod;
import com.coint.ui.client.ClientBpCache;
import com.coint.ui.client.ClientRewards;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiSounds;
import com.coint.ui.data.BpData;
import com.coint.ui.data.BpReward;
import com.coint.ui.network.BpNetwork;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.graphics.drawable.BuiltinIconDrawable;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.text.TextUtils;
import icyllis.modernui.util.ColorStateList;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.view.View;
import icyllis.modernui.widget.AbsoluteLayout;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.ImageView;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Battle pass tab: 5 tiers per page (free + premium rows), up to 144 tiers.
 * Item icons are real 3D models ({@link ItemSurface}); hovering shows Minecraft's own tooltip
 * through a full-panel {@link TooltipSurface}.
 */
public final class BpTabView extends AbsoluteLayout {
    private static final int TIERS_PER_PAGE = 5;

    private static final float PASS_W = 186F;
    private static final float GRID_X = 196F;
    private static final float CARD_W = 170F;
    private static final float CARD_H = 180F;
    private static final float CARD_GAP = 10F;
    private static final float FREE_Y = 78F;
    private static final float PREM_Y = 264F;
    /** Size of the clipped grid box that holds the cards. */
    private static final float GRID_W = 5F * CARD_W + 4F * CARD_GAP;
    private static final float GRID_H = PREM_Y - FREE_Y + CARD_H;

    private static final long SLIDE_MS = 260L;

    /** Number of tiers actually defined by the current pool (144 max). */
    private int maxTier() {
        return Math.max(1, Math.min(com.coint.ui.data.BpRewards.MAX_TIER,
                com.coint.ui.client.ClientRewards.maxTier()));
    }

    private int pages() {
        return Math.max(1, (maxTier() + TIERS_PER_PAGE - 1) / TIERS_PER_PAGE);
    }

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int GOLD = 0xFFFFD166;

    private static final String PREMIUM_URL = "https://cubeofinterest.ru/shop";
    private static final Map<String, ImageDrawable> COSMETIC_CARDS = new HashMap<>();

    private final float s;
    private int page;
    private View claimAllButton;
    private View lastClaimView;
    private AbsoluteLayout gridLayer;
    /** Cards of the page that is sliding out. */
    private final java.util.List<View> outgoing = new java.util.ArrayList<>();
    /** Cards of the page that is sliding in. */
    private final java.util.List<View> incoming = new java.util.ArrayList<>();
    private icyllis.modernui.animation.ValueAnimator slideAnim;
    private int slideToken;
    private Bar xpBar;
    private float xpShown;
    private ValueAnimator xpAnim;
    private TextView levelLabel;
    private TextView xpLabel;
    private TextView seasonLabel;
    private View seasonFill;
    private final Runnable seasonTick = new Runnable() {
        @Override
        public void run() {
            refreshHeader();
            updateSeason();
            if (isAttachedToWindow()) postDelayed(this, 1000L);
        }
    };
    private TextView pagerLabel;
    private TextView pagerHint;
    private int lastLevel = -1;
    private int lastFreeCount = -1;
    private int lastPremCount = -1;
    private final TooltipSurface tooltipSurface;
    private long lastScrollAt;
    /** Shift state captured on mouse-down, because the click may arrive after the key is released. */
    private boolean fastClick;
    private long lastStepAt;    /** {tier, premium, pressedAtMillis} */
    private final java.util.List<long[]> pendingClaims = new java.util.ArrayList<>();
    private static final long CLAIM_TIMEOUT_MS = 6000L;
    private final Runnable refresh = () -> post(this::onSync);
    private final Runnable rewardsRefresh = () -> post(() -> {
        page = Math.min(page, pages() - 1);
        rebuildPage(0F, false);
    });
    private final MuiModApi.OnScrollListener scrollListener = this::onScrollDelta;
    /** Called with (tier, premium) right after the server confirmed a claim. */
    private java.util.function.BiConsumer<Integer, Boolean> claimFx;

    public BpTabView(Context ctx, float scale, TooltipSurface tooltip) {
        this(ctx, scale, tooltip, null);
    }

    public BpTabView(Context ctx, float scale, TooltipSurface tooltip,
                     java.util.function.BiConsumer<Integer, Boolean> claimFx) {
        super(ctx);
        this.s = scale;
        this.tooltipSurface = tooltip;
        this.claimFx = claimFx;
        build();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ClientBpCache.addListener(refresh);
        com.coint.ui.client.ClientRewards.addListener(rewardsRefresh);
        MuiModApi.addOnScrollListener(scrollListener);
        post(seasonTick);
    }

    @Override
    protected void onDetachedFromWindow() {
        ClientBpCache.removeListener(refresh);
        com.coint.ui.client.ClientRewards.removeListener(rewardsRefresh);
        MuiModApi.removeOnScrollListener(scrollListener);
        removeCallbacks(seasonTick);
        resetSlide();
        super.onDetachedFromWindow();
    }

    /**
     * Wheel hook from ModernUI's mixin. It runs on the render thread, so any view mutation has
     * to be bounced to the ModernUI UI thread.
     */
    private void onScrollDelta(double dx, double dy) {
        if (Math.abs(dy) < 0.01D) return;
        long now = System.currentTimeMillis();
        if (now - lastScrollAt < 130L) return;
        lastScrollAt = now;
        final boolean next = dy < 0D;
        MuiModApi.postToUiThread(() -> {
            if (next && page < pages() - 1) {
                UiSounds.click();
                flipTo(page + 1, -1);
            } else if (!next && page > 0) {
                UiSounds.click();
                flipTo(page - 1, 1);
            }
        });
    }

    /* ---------------------------------------------------------------- build */

    private void build() {
        addText(this, L10n.tr("coint_ui.bp.title"), 33F, MuiUi.alumniBold(), WHITE,
                d(0), d(-8), d(210), d(42), Gravity.START);
        addText(this, L10n.tr("coint_ui.bp.rewards_subtitle"), 17F, MuiUi.alumni(), MUTED,
                d(0), d(38), d(210), d(22), Gravity.START);

        buildLevelPill();

        int need = Math.max(1, BpData.xpForLevel(ClientBpCache.getLevel()));
        boolean maxed = ClientBpCache.getLevel() >= ClientRewards.maxTier();
        int xp = maxed ? need : Math.min(Math.max(0, ClientBpCache.getXp()), need);
        xpBar = new Bar(getContext(), 0F);
        xpBar.setGlowHead(true);
        xpBar.setPulse(true);
        addView(xpBar, new AbsoluteLayout.LayoutParams(d(502), d(16), d(328), d(12)));
        xpLabel = MuiUi.text(getContext(),
                maxed ? L10n.tr("coint_ui.bp.xp_max") : xp + " / " + need + " XP",
                16F * s, DIM, MuiUi.alumni());
        xpLabel.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        addView(xpLabel, new AbsoluteLayout.LayoutParams(d(502), d(18), d(328), d(30)));

        String capNote = null;
        if (com.coint.ui.client.ClientBpCache.getWeekXp()
                >= com.coint.ui.client.ClientBpCache.getWeekCap()) {
            capNote = "Недельный лимит XP достигнут — прогресс приостановлен";
        } else if (com.coint.ui.client.ClientBpCache.getPassiveXp()
                >= com.coint.ui.client.ClientBpCache.getPassiveCap()) {
            capNote = "Дневной лимит пассивного XP достигнут — XP за онлайн больше не начисляется";
        }
        if (capNote != null) {
            TextView cap = MuiUi.text(getContext(), capNote, 14F * s, 0xFFFFA53A, MuiUi.alumniBold());
            cap.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            addView(cap, new AbsoluteLayout.LayoutParams(d(700), d(20), d(328), d(50)));
        }

        // Own clipped container: cards slide inside it and never fly over the pass column.
        gridLayer = new AbsoluteLayout(getContext());
        gridLayer.setClipChildren(true);
        addView(gridLayer, new AbsoluteLayout.LayoutParams(d(GRID_W), d(GRID_H), d(GRID_X), d(FREE_Y)));

        buildPassColumn();
        buildPager();

        int level = Math.max(1, Math.min(maxTier(), ClientBpCache.getLevel()));
        this.page = Math.min(pages() - 1, (level - 1) / TIERS_PER_PAGE);

        buildSeasonBadge();

        lastLevel = ClientBpCache.getLevel();
        lastFreeCount = ClientBpCache.claimedCount(false);
        lastPremCount = ClientBpCache.claimedCount(true);
        rebuildPage(0);

        postDelayed(() -> {
            if (xpBar != null) animateBar(xpBar);
        }, 140L);
    }

    /** Level is plain text in the header row: caption above, number below, no plate behind it. */
    private void buildLevelPill() {
        addText(this, L10n.tr("coint_ui.bp.level"), 12F, MuiUi.alumni(), MUTED,
                d(222), d(0), d(90), d(14), Gravity.CENTER);
        levelLabel = MuiUi.text(getContext(), String.valueOf(ClientBpCache.getLevel()),
                34F * s, WHITE, MuiUi.alumniBold());
        levelLabel.setGravity(Gravity.CENTER);
        addView(levelLabel, new AbsoluteLayout.LayoutParams(d(90), d(36), d(222), d(12)));
    }

    /** Free / premium pass cards on the left. */
    private void buildPassColumn() {
        boolean premium = ClientBpCache.isPremium();

        AbsoluteLayout free = new AbsoluteLayout(getContext());
        free.setBackground(cardBg(d(14), 0xFF0A1A33, 0xFF061020, 0xFF13264E, 1F));
        // No lock icon: the free pass is always active, the icon only took space from the title.
        addPassTitle(free, "coint_ui.bp.pass_free", WHITE, 34F, 23F, 0F);
        addText(free, L10n.tr("coint_ui.bp.active"), 18F, MuiUi.alumniBold(), GREEN,
                d(0), d(134), d(PASS_W), d(22), Gravity.CENTER);
        addView(free, at(PASS_W, CARD_H, 0F, FREE_Y));

        AbsoluteLayout prem = new AbsoluteLayout(getContext());

        if (premium) {
            // unlocked: brighter gold gradient + moving shimmer
            prem.addView(new ShimmerView(getContext(),
                    new int[]{0xFF45330C, 0xFF1A1206, 0xFF5A4512, 0xFF150E04},
                    0x70FFE28F, d(14)),
                    at(PASS_W, CARD_H, 0F, 0F));
            // rim glow lives inside the card: no clipping by the tab, no overlap with neighbours
            prem.addView(new PulseGlowView(getContext(), GOLD, d(14), d(9)),
                    at(PASS_W, CARD_H, 0F, 0F));
        } else {
            // locked: soft dark-gold gradient, no halo
            prem.addView(new ShimmerView(getContext(),
                    new int[]{0xFF1A1407, 0xFF0C0904, 0xFF241A08, 0xFF0B0803},
                    0x26FFD166, d(14)),
                    at(PASS_W, CARD_H, 0F, 0F));
        }
        // gradient fill first, then a transparent rounded border drawn on top of it
        GradientDrawable premBorder = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x00000000});
        premBorder.setCornerRadius(d(14));
        premBorder.setStroke(Math.max(1, d(premium ? 2 : 1)), premium ? GOLD : 0x99FFD166);
        View premBorderView = new View(getContext());
        premBorderView.setBackground(premBorder);
        prem.addView(premBorderView, at(PASS_W, CARD_H, 0F, 0F));

        prem.addView(new VectorIcon(getContext(), VectorIcon.CROWN, GOLD, d(22F)),
                at(22F, 22F, (PASS_W - 22F) / 2F, 6F));
        // Same block width as the free card, both lines scaled to it; crown takes the top 28px.
        addPassTitle(prem, "coint_ui.bp.pass_premium", premium ? GOLD : WHITE, 32F, 23F,
                passTitleBlockPx);

        AbsoluteLayout button = new AbsoluteLayout(getContext());
        button.setBackground(goldButtonBg(false));
        addText(button, L10n.tr(premium ? "coint_ui.bp.active" : "coint_ui.bp.upgrade"), 18F, MuiUi.alumniBold(),
                0xFF1A1200, d(0), d(0), d(146), d(36), Gravity.CENTER);
        button.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            v.setBackground(goldButtonBg(in));
            return false;
        });
        if (!premium) {
            button.setOnClickListener(v -> {
                UiSounds.click();
                try {
                    net.minecraft.Util.getPlatform().openUri(PREMIUM_URL);
                } catch (Throwable t) {
                    CointUiMod.LOGGER.warn("[BP] cannot open store: {}", t.toString());
                }
            });
        }
        prem.addView(button, at(146F, 36F, 20F, 128F));

        addView(prem, at(PASS_W, CARD_H, 0F, PREM_Y));
    }

    /** Width of the free-pass title block (px); the premium title is aligned to the same edges. */
    private float passTitleBlockPx;

    /**
     * Two-line pass title: the second word is scaled up until it matches the width of the first,
     * so "БЕСПЛАТНЫЙ / ПРОПУСК" reads as one block instead of two unrelated lines. The premium
     * card passes the free card's block width, so both cards have the same text edges.
     */
    private void addPassTitle(AbsoluteLayout card, String key, int color, float topY, float size1,
                              float targetW) {
        String[] lines = L10n.tr(key).split("\n");

        TextView first = MuiUi.text(getContext(), lines[0], size1 * s, color, MuiUi.alumniBold());
        first.setGravity(Gravity.CENTER);
        first.setSingleLine(true);
        MuiUi.fitToWidth(first, d(PASS_W - 24F));
        float firstW = MuiUi.textWidth(first);
        if (targetW <= 0F) {
            targetW = firstW;
            passTitleBlockPx = firstW;
        }
        // Premium's first word is shorter than the shared block width: scale it up so both lines
        // start and end on the same vertical edges (the orange lines on the reference).
        float px1 = first.getTextSize();
        if (targetW > 0F && firstW > 0F && firstW < targetW - 0.5F) {
            px1 = Math.min(px1 * 2.2F, px1 * (targetW / firstW));
            first.setTextSize(icyllis.modernui.resources.TypedValue.COMPLEX_UNIT_PX, px1);
            firstW = MuiUi.textWidth(first);
        }
        float firstH = px1 / Math.max(0.0001F, s) * 1.45F;
        card.addView(first, at(PASS_W, firstH, 0F, topY));

        if (lines.length < 2 || lines[1].isEmpty()) return;
        TextView second = MuiUi.text(getContext(), lines[1], size1 * s, color, MuiUi.alumniBold());
        second.setGravity(Gravity.CENTER);
        second.setSingleLine(true);
        float secondW = MuiUi.textWidth(second);
        float px = second.getTextSize();
        if (targetW > 0F && secondW > 0F) {
            px = Math.min(px * 2.2F, px * (targetW / secondW));
        }
        second.setTextSize(icyllis.modernui.resources.TypedValue.COMPLEX_UNIT_PX, px);
        card.addView(second, at(PASS_W, px / Math.max(0.0001F, s) * 1.4F, 0F, topY + firstH - d(3F)));
    }

    private void buildSeasonBadge() {
        AbsoluteLayout badge = new AbsoluteLayout(getContext());

        addText(badge, L10n.tr("coint_ui.bp.season_left"), 15F, MuiUi.alumni(), MUTED,
                d(0), d(0), d(240), d(18), Gravity.END);

        // Clock + time are one row aligned to the right edge, so the icon always hugs the text.
        FrameLayout seasonRow = new FrameLayout(getContext());
        LinearLayout seasonLine = new LinearLayout(getContext());
        seasonLine.setOrientation(LinearLayout.HORIZONTAL);
        seasonLine.setGravity(Gravity.CENTER_VERTICAL);

        seasonLine.addView(new VectorIcon(getContext(), VectorIcon.CLOCK, MUTED, d(20F)),
                new LinearLayout.LayoutParams(d(20), d(20)));

        seasonLabel = MuiUi.text(getContext(), "", 22F * s, WHITE, MuiUi.alumniBold());
        seasonLabel.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams timeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        timeLp.leftMargin = d(7);
        seasonLine.addView(seasonLabel, timeLp);

        seasonRow.addView(seasonLine, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.CENTER_VERTICAL));
        badge.addView(seasonRow, new AbsoluteLayout.LayoutParams(d(240), d(30), 0, d(19)));

        // season progress line under the timer, right-aligned with it
        AbsoluteLayout line = new AbsoluteLayout(getContext());
        View track = new View(getContext());
        track.setBackground(MuiUi.solid(0xFF14254A, d(2)));
        line.addView(track, at(150F, 4F, 0F, 0F));
        seasonFill = new View(getContext());
        seasonFill.setBackground(MuiUi.solid(0xFF62D7FF, d(2)));
        line.addView(seasonFill, at(0F, 4F, 0F, 0F));
        badge.addView(line, at(150F, 4F, 90F, 47F));

        addView(badge, new AbsoluteLayout.LayoutParams(d(240), d(58), d(846), d(2)));
        updateSeason();
    }

    private void updateSeason() {
        if (seasonLabel == null) return;
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.LocalDateTime seasonStart = ClientRewards.seasonStart();
        java.time.LocalDateTime seasonEnd = ClientRewards.seasonEnd();
        if (seasonStart == null) seasonStart = com.coint.ui.data.RewardPools.DEFAULT_SEASON_START;
        if (seasonEnd == null) seasonEnd = com.coint.ui.data.RewardPools.DEFAULT_SEASON_END;
        long total = Math.max(0L, java.time.Duration.between(now, seasonEnd).getSeconds());
        long days = total / 86400L;
        long hours = (total % 86400L) / 3600L;
        long mins = (total % 3600L) / 60L;
        long secs = total % 60L;
        seasonLabel.setText(String.format(java.util.Locale.ROOT,
                "%dд %02d:%02d:%02d", days, hours, mins, secs));
        boolean urgent = days < 7L;
        seasonLabel.setTextColor(urgent ? 0xFFFFA500 : 0xFFFFFFFF);

        if (seasonFill != null) {
            long full = Math.max(1L,
                    java.time.Duration.between(seasonStart, seasonEnd).getSeconds());
            long left = Math.max(0L, java.time.Duration.between(seasonStart, now).getSeconds());
            float fraction = Math.max(0.02F, Math.min(1F, left / (float) full));
            AbsoluteLayout.LayoutParams lp =
                    (AbsoluteLayout.LayoutParams) seasonFill.getLayoutParams();
            lp.width = Math.max(2, d(150F * fraction));
            seasonFill.setLayoutParams(lp);
            seasonFill.setBackground(MuiUi.solid(urgent ? 0xFFFFA500 : 0xFF62D7FF, d(2)));
        }
    }

    private void buildPager() {
        float w = 220F;
        int x = Math.round((1086F - w) / 2F);
        AbsoluteLayout pager = new AbsoluteLayout(getContext());

        ImageView prev = chevron(true);
        prev.setOnClickListener(v -> stepPage(-1));
        pager.addView(prev, at(36F, 36F, 0F, 0F));

        pagerLabel = MuiUi.text(getContext(), "", 23F * s, WHITE, MuiUi.alumniBold());
        pagerLabel.setGravity(Gravity.CENTER);
        pager.addView(pagerLabel, at(148F, 36F, 36F, 0F));

        ImageView next = chevron(false);
        next.setOnClickListener(v -> stepPage(1));
        pager.addView(next, at(36F, 36F, 184F, 0F));

        addView(pager, at(w, 36F, x, 452F));

        // Hover hint for the arrows: hold Shift to jump five pages. It sits to the right of the
        // pager so it never lands on the premium reward cards above.
        pagerHint = MuiUi.text(getContext(), L10n.tr("coint_ui.bp.page_hint"),
                12F * s, MUTED, MuiUi.alumni());
        pagerHint.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        pagerHint.setVisibility(View.GONE);
        addView(pagerHint, at(150F, 36F, 666F, 452F));

        View.OnHoverListener hintHover = (v, event) -> {
            if (pagerHint != null) {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                pagerHint.setVisibility(in ? View.VISIBLE : View.GONE);
            }
            return false;
        };
        prev.setOnHoverListener(hintHover);
        next.setOnHoverListener(hintHover);

        // Grab Shift on press: ModernUI may deliver the click slightly later, after the key is out.
        View.OnTouchListener shiftProbe = (v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                fastClick = shiftPressed();
            }
            return false;
        };
        prev.setOnTouchListener(shiftProbe);
        next.setOnTouchListener(shiftProbe);

        // "claim everything" button, bottom right of the grid
        AbsoluteLayout claimAll = new AbsoluteLayout(getContext());
        GradientDrawable claimBg = MuiUi.solid(0xFF0A1A33, d(10));
        claimBg.setStroke(Math.max(1, d(2)), GOLD);
        claimAll.setBackground(claimBg);
        addText(claimAll, L10n.tr("coint_ui.bp.claim_all"), 16F, MuiUi.alumniBold(), GOLD,
                d(0), d(0), d(270), d(40), Gravity.CENTER);
        claimAll.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            v.setBackground(in ? MuiUi.solid(0xFF1A2A12, d(10)) : claimBg);
            return false;
        });
        claimAll.setOnClickListener(v -> {
            UiSounds.click();
            com.coint.ui.network.BpNetwork.sendToServer(
                    new com.coint.ui.network.BpNetwork.ClaimAllPacket());
        });
        claimAllButton = claimAll;
        addView(claimAll, at(270F, 40F, 816F, 446F));
        updatePagerLabel();
    }

    /** One page, or five while Shift is held. */
    /** Page flip from a keyboard shortcut. */
    public void pageBy(int direction) {
        stepPage(direction);
    }

    private void stepPage(int direction) {        long now = System.currentTimeMillis();
        if (now - lastStepAt < 140L) return;   // a click must never fire twice
        lastStepAt = now;
        boolean shift = shiftPressed();
        boolean fast = fastClick || shift;
        fastClick = false;
        int step = fast ? 5 : 1;
        int target = Math.max(0, Math.min(pages() - 1, page + direction * step));
        CointUiMod.LOGGER.info("[BP] pager dir={} shift={} fastClick={} page={}->{}",
                direction, shift, fast, page, target);
        if (target == page) return;
        UiSounds.click();
        flipTo(target, direction > 0 ? -1 : 1);
    }

    /** Shift state straight from GLFW (both keys) plus the MC keybind. */
    private static boolean shiftPressed() {
        try {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            long window = mc.getWindow().getWindow();
            if (org.lwjgl.glfw.GLFW.glfwGetKey(window, org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT)
                    == org.lwjgl.glfw.GLFW.GLFW_PRESS
                    || org.lwjgl.glfw.GLFW.glfwGetKey(window, org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT)
                    == org.lwjgl.glfw.GLFW.GLFW_PRESS) {
                return true;
            }
            return mc.options != null && mc.options.keyShift.isDown();
        } catch (Throwable t) {
            return net.minecraft.client.gui.screens.Screen.hasShiftDown();
        }
    }

    private ImageView chevron(boolean left) {
        ImageView view = new ImageView(getContext());
        view.setClickable(true);   // ImageView needs this explicitly or clicks are swallowed
        BuiltinIconDrawable icon = new BuiltinIconDrawable(getContext().getResources(),
                left ? BuiltinIconDrawable.CHEVRON_LEFT : BuiltinIconDrawable.CHEVRON_RIGHT);
        icon.setTintList(ColorStateList.valueOf(MUTED));
        view.setImageDrawable(icon);
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setPadding(d(6), d(6), d(6), d(6));
        view.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            icon.setTintList(ColorStateList.valueOf(in ? WHITE : MUTED));
            v.invalidate();
            return false;
        });
        return view;
    }

    private void updatePagerLabel() {
        if (pagerLabel != null) pagerLabel.setText((page + 1) + " / " + pages());
    }

    /* ----------------------------------------------------------------- page */

    private void onSync() {
        boolean confirmed = false;
        java.util.Iterator<long[]> it = pendingClaims.iterator();
        while (it.hasNext()) {
            long[] claim = it.next();
            if (ClientBpCache.isClaimed((int) claim[0], claim[1] == 1)) {
                confirmed = true;
                it.remove();
                if (claimFx != null) {
                    int tier = (int) claim[0];
                    boolean prem = claim[1] == 1;
                    // defer one frame: the sync pass may run before layout on first open
                    post(() -> claimFx.accept(tier, prem));
                }
            } else if (System.currentTimeMillis() - claim[2] > CLAIM_TIMEOUT_MS) {
                // refused by the server (e.g. full inventory) — stop waiting for it
                it.remove();
            }
        }

        refreshHeader();

        int level = ClientBpCache.getLevel();
        int prevLevel = lastLevel;
        int freeCount = ClientBpCache.claimedCount(false);
        int premCount = ClientBpCache.claimedCount(true);
        boolean structural = level != lastLevel
                || freeCount != lastFreeCount || premCount != lastPremCount;
        if (level != prevLevel && levelLabel != null) {
            levelLabel.setText(String.valueOf(level));
            if (level > prevLevel && prevLevel > 0) popScale(levelLabel);
        }
        lastLevel = level;
        lastFreeCount = freeCount;
        lastPremCount = premCount;

        if (structural) rebuildPage(0F, false);
        updateClaimAllVisibility();
        if (confirmed) {
            UiSounds.reward();
            flashClaim();
        }
    }

    /**
     * Pulls level / XP straight from the client cache. Called on every sync and once a second,
     * so a missed packet can never leave the header stale.
     */
    private void refreshHeader() {
        int level = ClientBpCache.getLevel();
        int need = Math.max(1, BpData.xpForLevel(level));
        boolean maxed = level >= ClientRewards.maxTier();
        int xp = maxed ? need : Math.min(Math.max(0, ClientBpCache.getXp()), need);
        if (xpBar != null) animateXp(xp / (float) need);
        if (xpLabel != null) {
            final int needText = need;
            final boolean maxText = maxed;
            MuiNumbers.to(xpLabel, xp, v -> maxText
                    ? L10n.tr("coint_ui.bp.xp_max")
                    : v + " / " + needText + " XP");
        }
        if (levelLabel != null && level != lastLevel) MuiNumbers.to(levelLabel, level);
    }

    /** Nothing left to claim -> the bulk button disappears. */
    private void updateClaimAllVisibility() {
        if (claimAllButton == null) return;
        int level = Math.min(com.coint.ui.data.BpRewards.MAX_TIER, ClientBpCache.getLevel());
        boolean any = false;
        for (int tier = 1; tier <= level && !any; tier++) {
            if (!ClientBpCache.isClaimed(tier, false) && !ClientRewards.get(tier, false).isEmpty()) {
                any = true;
                break;
            }
            if (ClientBpCache.isPremium() && !ClientBpCache.isClaimed(tier, true)
                    && !ClientRewards.get(tier, true).isEmpty()) {
                any = true;
            }
        }
        claimAllButton.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    /** Short green bloom over the grid when a reward actually lands. */
    private void flashClaim() {
        View flash = new View(getContext());
        flash.setBackground(MuiUi.solid(0x332FE18A, d(14)));
        addView(flash, new AbsoluteLayout.LayoutParams(d(1086), d(490), 0, 0));
        ValueAnimator anim = ValueAnimator.ofFloat(0.55F, 0F);
        anim.setDuration(420L);
        anim.addUpdateListener(a -> flash.setAlpha((float) a.getAnimatedValue()));
        anim.start();
        postDelayed(() -> removeView(flash), 460L);
    }

    private void flipTo(int newPage, int direction) {
        this.page = newPage;
        hideTooltip();
        if (com.coint.ui.client.ClientPrefs.pageAnimation()) {
            slideTo(-direction);      // direction -1 = forward (cards leave to the left)
        } else {
            rebuildPage(0F, false);
        }
        updatePagerLabel();
        if (pagerLabel != null) {
            pagerLabel.setAlpha(0F);
            ValueAnimator anim = ValueAnimator.ofFloat(0F, 1F);
            anim.setDuration(160L);
            anim.addUpdateListener(a -> pagerLabel.setAlpha((float) a.getAnimatedValue()));
            anim.start();
        }
    }

    private void hideTooltip() {
        if (tooltipSurface != null) tooltipSurface.setStack(ItemStack.EMPTY);
    }

    private void rebuildPage(float fromX) {
        rebuildPage(fromX, true);
    }

    private void rebuildPage(float fromX, boolean animate) {
        if (gridLayer == null) return;
        page = Math.min(page, pages() - 1);
        hideTooltip();
        resetSlide();
        gridLayer.removeAllViews();
        addPageCards();
        if (animate) animateCards();
        com.coint.ui.client.UiOpacity.apply(this,
                com.coint.ui.client.ClientPrefs.menuOpacity());
        updateClaimAllVisibility();
        pagerLabel.setText((page + 1) + " / " + pages());
    }

    /** Adds the cards of the current page to the grid (free row on top, premium row below). */
    private void addPageCards() {
        int max = maxTier();
        for (int i = 0; i < TIERS_PER_PAGE; i++) {
            int tier = page * TIERS_PER_PAGE + i + 1;
            if (tier > max) break;   // 1..75: empty reward slots stay visible as empty cards
            float x = i * (CARD_W + CARD_GAP);

            View free = buildCard(tier, false, i, GRID_X + x, FREE_Y);
            View prem = buildCard(tier, true, i, GRID_X + x, PREM_Y);
            gridLayer.addView(free, at(CARD_W, CARD_H, x, 0F));
            gridLayer.addView(prem, at(CARD_W, CARD_H, x, PREM_Y - FREE_Y));
        }
    }

    /**
     * Carousel: the outgoing page slides one full grid width out, the incoming page slides in
     * from the opposite side. Both rows move together as one block.
     *
     * <p>3D item icons are hidden for the duration: a MinecraftSurfaceView paints after the view
     * tree and ignores the clip box, so a moving icon would be drawn outside the panel.</p>
     */
    private void slideTo(int dir) {
        if (gridLayer == null) return;
        resetSlide();
        final int token = ++slideToken;

        outgoing.clear();
        for (int i = 0; i < gridLayer.getChildCount(); i++) {
            outgoing.add(gridLayer.getChildAt(i));
        }
        addPageCards();
        for (int i = gridLayer.getChildCount() - outgoing.size(); i < gridLayer.getChildCount(); i++) {
            incoming.add(gridLayer.getChildAt(i));
        }

        final float travel = d(GRID_W + 60F) * dir;
        for (View v : incoming) v.setTranslationX(travel);
        setSurfacesVisible(false);

        slideAnim = ValueAnimator.ofFloat(0F, 1F);
        slideAnim.setDuration(SLIDE_MS);
        slideAnim.addUpdateListener(a -> {
            float t = ease((float) a.getAnimatedValue());
            for (View v : outgoing) v.setTranslationX(-travel * t);
            for (View v : incoming) v.setTranslationX(travel * (1F - t));
        });
        slideAnim.start();

        postDelayed(() -> {
            if (token == slideToken) resetSlide();
        }, SLIDE_MS + 40L);
    }

    /** Puts every card back at rest and drops the outgoing page. */
    private void resetSlide() {
        slideToken++;
        if (slideAnim != null) {
            slideAnim.cancel();
            slideAnim = null;
        }
        if (gridLayer != null) {
            for (View v : outgoing) {
                if (v.getParent() == gridLayer) gridLayer.removeView(v);
            }
        }
        outgoing.clear();
        for (View v : incoming) {
            v.setTranslationX(0F);
            v.setScaleX(1F);
            v.setScaleY(1F);
        }
        incoming.clear();
        setSurfacesVisible(true);
    }

    /** Shows or hides every 3D item preview inside the grid (they ignore parent alpha/clip). */
    private void setSurfacesVisible(boolean visible) {
        if (gridLayer == null) return;
        for (int i = 0; i < gridLayer.getChildCount(); i++) {
            setSurfaceVisibility(gridLayer.getChildAt(i), visible);
        }
    }

    private static void setSurfaceVisibility(View view, boolean visible) {
        if (view instanceof ItemSurface) {
            view.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
            return;
        }
        if (view instanceof icyllis.modernui.view.ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                setSurfaceVisibility(group.getChildAt(i), visible);
            }
        }
    }

    private static float t01(float t) {
        return t < 0F ? 0F : Math.min(t, 1F);
    }

    private static float ease(float t) {
        float inv = 1F - t;
        return 1F - inv * inv * inv;
    }

    private void animateCards() {
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        for (int i = 0; i < gridLayer.getChildCount(); i++) {
            View card = gridLayer.getChildAt(i);
            card.setAlpha(0F);
            card.setTranslationY(d(10));
            ValueAnimator anim = MuiAnim.spring(ValueAnimator.ofFloat(0F, 1F));
            anim.setDuration(220L);
            anim.setStartDelay(i * 22L);
            anim.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                card.setAlpha(Math.min(1F, t * 1.4F));
                card.setTranslationY(d(10) * (1F - t));
            });
            anim.start();
        }
    }

    private View buildCard(int tier, boolean premium, int column, float cardX, float cardY) {
        BpReward reward = ClientRewards.get(tier, premium);
        boolean empty = reward.isEmpty();
        boolean money = reward.isGluons();
        boolean caseReward = reward.isCase();
        com.coint.ui.cases.CaseDefinition caseDef = caseReward
                ? com.coint.ui.cases.CaseCatalog.find(reward.caseId()) : null;
        ItemStack stack = reward.stack();
        boolean levelOk = tier <= ClientBpCache.getLevel();
        boolean passOk = !premium || ClientBpCache.isPremium();
        boolean claimed = ClientBpCache.isClaimed(tier, premium);
        boolean claimable = !empty && levelOk && passOk && !claimed;
        // Locked premium cards are not "current" for the player yet.
        boolean current = tier == ClientBpCache.getLevel() && passOk;
        boolean jubilee = tier % 5 == 0;

        AbsoluteLayout card = new AbsoluteLayout(getContext());
        final SoftShadowView[] iconShadow = new SoftShadowView[1];

        int top, bottom, hoverTop, hoverBottom, border, hoverBorder;
        float borderWidth;
        if (jubilee) {
            top = 0xFF201906; bottom = 0xFF0D0A04;
            hoverTop = 0xFF2B2209; hoverBottom = 0xFF151006;
            border = GOLD; hoverBorder = 0xFFFFE49A; borderWidth = 2F;
        } else if (premium) {
            top = 0xFF171305; bottom = 0xFF0B0803;
            hoverTop = 0xFF221A07; hoverBottom = 0xFF110D05;
            border = claimed ? 0x88FFD166 : 0xBBFFD166; hoverBorder = GOLD; borderWidth = 1.5F;
        } else {
            top = 0xFF0A1A33; bottom = 0xFF061020;
            hoverTop = 0xFF0D2242; hoverBottom = 0xFF081528;
            border = claimed ? 0xFF1E4D3A : claimable ? 0xFF2F6BD8 : 0xFF13264E;
            hoverBorder = claimable ? CYAN : border; borderWidth = 1F;
        }
        GradientDrawable normalBg = cardBg(d(14), top, bottom, border, borderWidth);
        GradientDrawable hoverBg = cardBg(d(14), hoverTop, hoverBottom, hoverBorder,
                Math.min(3F, borderWidth + 0.5F));
        card.setBackground(normalBg);

        // The player's current tier breathes: one rim for the free row, and both rows once the
        // premium pass is owned (locked premium cards never get here: passOk is false for them).
        if (current) {
            card.addView(new PulseGlowView(getContext(), premium || jubilee ? GOLD : CYAN,
                            d(14), d(8)),
                    at(CARD_W, CARD_H, 0F, 0F));
        }

        // cursor spotlight under the content
        SpotlightView spot = new SpotlightView(getContext(),
                premium || jubilee ? GOLD : CYAN, d(120F));
        spot.setStrength(0F);
        card.addView(spot, at(CARD_W, CARD_H, 0F, 0F));

        AbsoluteLayout chip = new AbsoluteLayout(getContext());
        GradientDrawable chipBg = MuiUi.solid(current ? 0xFF0F2B4A : 0xFF04101F, d(11));
        chipBg.setStroke(Math.max(1, d(1)), current ? CYAN : 0xFF13264E);
        chip.setBackground(chipBg);
        addText(chip, String.valueOf(tier), 16F, MuiUi.alumniBold(), current ? CYAN : DIM,
                d(0), d(0), d(36), d(22), Gravity.CENTER);
        card.addView(chip, at(36F, 22F, 10F, 7F));

        if (current) {
            AbsoluteLayout badge = new AbsoluteLayout(getContext());
            GradientDrawable badgeBg = MuiUi.solid(0xFF0F2B4A, d(10));
            badgeBg.setStroke(Math.max(1, d(1)), CYAN);
            badge.setBackground(badgeBg);
            addText(badge, L10n.tr("coint_ui.bp.current"), 12F, MuiUi.alumniBold(), CYAN,
                    d(0), d(0), d(72), d(20), Gravity.CENTER);
            card.addView(badge, at(72F, 20F, 52F, 8F));
        }

        if (jubilee) {
            card.addView(new VectorIcon(getContext(), VectorIcon.STAR, GOLD, d(18F)),
                    at(18F, 18F, CARD_W - 28F, 7F));
        }

        if (!empty) {
            if (caseReward) {
                ImageDrawable art = caseDef == null ? null
                        : CasesTabView.caseArt(com.coint.ui.cases.CaseCatalog.artFile(caseDef));
                if (art != null) {
                    ImageView view = new ImageView(getContext());
                    view.setImageDrawable(art);
                    view.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    card.addView(view, at(86F, 86F, (CARD_W - 86F) / 2F, 20F));
                    fadeIn(view, 140 + column * 18L);
                } else {
                    card.addView(new VectorIcon(getContext(), VectorIcon.CROWN, GOLD, d(56F)),
                            at(56F, 56F, (CARD_W - 56F) / 2F, 34F));
                }
            } else if (money) {
                // Gluons are not an item: draw the wallet crystal instead of an item model.
                ImageView view = new ImageView(getContext());
                view.setImageDrawable(gluonArt());
                view.setScaleType(ImageView.ScaleType.FIT_CENTER);
                card.addView(view, at(72F, 72F, (CARD_W - 72F) / 2F, 26F));
                fadeIn(view, 140 + column * 18L);
            } else {
                ImageDrawable art = cosmeticCard(stack);
                if (art != null) {
                    // Cosmetics have no usable item model here, so show the official card art.
                    ImageView view = new ImageView(getContext());
                    view.setImageDrawable(art);
                    view.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    card.addView(view, at(68F, 68F, (CARD_W - 68F) / 2F, 24F));
                    fadeIn(view, 140 + column * 18L);
                } else {
                    // Baked icon: the 3D model is rendered once into a texture, so the tooltip (and
                    // everything else) is a normal view above it - no GL overlay, no z-order games.
                    SoftShadowView shadow = new SoftShadowView(getContext());
                    card.addView(shadow, at(78F, 22F, (CARD_W - 78F) / 2F, 77F));
                    iconShadow[0] = shadow;
                    ImageView icon = new ImageView(getContext());
                    icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    ItemIcons.apply(icon, stack);
                    float iconX = (CARD_W - 74F) / 2F;
                    card.addView(icon, at(74F, 74F, iconX, 26F));
                    fadeIn(icon, 140 + column * 18L);
                }
            }
        }

        CharSequence name = empty ? "—"
                : money ? L10n.tr("coint_ui.bp.gluons")
                : caseReward ? (caseDef != null ? caseDef.name : reward.caseId())
                : McText.of(stack.getHoverName());
        TextView title = MuiUi.text(getContext(), name, 18F * s, WHITE, MuiUi.alumni());
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        // Name sits under the preview with a real gap, so a two-line item never touches the model.
        card.addView(title, at(CARD_W - 16F, 44F, 8F, 98F));

        if (money) {
            addText(card, "+" + BpReward.money(reward.units()), 18F, MuiUi.alumniBold(),
                    premium || jubilee ? GOLD : CYAN, d(0), d(124), d(CARD_W), d(22), Gravity.CENTER);
        } else if (!empty && (caseReward ? reward.caseCount() : stack.getCount()) > 1) {
            // Stack count: vanilla slot placement, hugging the bottom-right corner of the preview.
            // Width comes from the measured text, so any font family/size keeps it in the corner.
            int shown = caseReward ? reward.caseCount() : stack.getCount();
            TextView count = MuiUi.text(getContext(), String.valueOf(shown), 16F * s,
                    0xFFFFFFFF, MuiUi.alumniBold());
            count.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            int countW = Math.max(d(18F), MuiUi.textWidth(count) + d(4F));
            card.addView(count, new AbsoluteLayout.LayoutParams(
                    countW, d(20F), d(120F) - countW, d(80F)));
        }

        if (!empty) {
            if (!passOk) {
                card.addView(new VectorIcon(getContext(), VectorIcon.LOCK, GOLD, d(15F)),
                        at(15F, 15F, (CARD_W - 15F) / 2F, 141F));
                addText(card, L10n.tr("coint_ui.bp.locked_hint"), 11F, MuiUi.alumniBold(), GOLD,
                        d(6F), d(158F), d(CARD_W - 12F), d(16F), Gravity.CENTER);
            } else {
                String status = null;
                int statusColor = MUTED;
                if (claimed) {
                    status = L10n.tr("coint_ui.bp.claimed");
                    statusColor = GREEN;
                } else if (claimable) {
                    status = L10n.tr("coint_ui.bp.claim");
                    statusColor = CYAN;
                }
                if (status != null) {
                    addText(card, status, 16F, MuiUi.alumniBold(), statusColor,
                            d(0), d(152), d(CARD_W), d(22), Gravity.CENTER);
                }
            }
        }

        if (!empty) {
            card.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                if (tooltipSurface != null) {
                    if (money) {
                        tooltipSurface.setText(in ? moneyTooltip(reward) : null);
                    } else if (caseReward) {
                        tooltipSurface.setText(in ? caseTooltip(reward, caseDef) : null);
                    } else {
                        tooltipSurface.setStack(in ? stack : ItemStack.EMPTY);
                    }
                }
                spot.moveTo(event.getX(), event.getY());
                spot.setStrength(in ? 1F : 0F);
                if (iconShadow[0] != null) iconShadow[0].setStrength(in ? 1F : 0F);
                v.setBackground(in ? hoverBg : normalBg);
                return false;
            });
            card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) { }
                @Override public void onViewDetachedFromWindow(View v) { hideTooltip(); }
            });
        }

        if (claimable) {
            card.setOnClickListener(v -> {
                UiSounds.click();
                lastClaimView = v;
                pendingClaims.add(new long[]{tier, premium ? 1 : 0, System.currentTimeMillis()});
                BpNetwork.sendToServer(new BpNetwork.ClaimPacket(tier, premium));
                shrink(v);
            });
        }
        return card;
    }

    /** The claimed card collapses before its reward flies to the hotbar. */
    public View lastClaimView() {
        return lastClaimView;
    }

    /* --------------------------------------------------------------- effects */

    private void pulse(View view) {
        ValueAnimator anim = ValueAnimator.ofFloat(0F, 1F);
        anim.setDuration(220L);
        anim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float k = 1F + 0.05F * (float) Math.sin(t * Math.PI);
            view.setScaleX(k);
            view.setScaleY(k);
        });
        anim.start();
    }

    /** Level-up pop: briefly enlarges the level number and springs back. */
    private void popScale(View view) {
        if (!com.coint.ui.client.ClientPrefs.motionFx()) return;
        ValueAnimator anim = MuiAnim.spring(ValueAnimator.ofFloat(0F, 1F));
        anim.setDuration(460L);
        anim.addUpdateListener(a -> {
            float p = Math.max(0F, Math.min(1F, (float) a.getAnimatedValue()));
            float k = 1F + 0.42F * (float) Math.sin(p * Math.PI);
            view.setScaleX(k);
            view.setScaleY(k);
        });
        anim.start();
    }

    private void shrink(View view) {
        ValueAnimator anim = ValueAnimator.ofFloat(0F, 1F);
        anim.setDuration(140L);
        anim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float k = 1F - 0.14F * t;
            view.setScaleX(k);
            view.setScaleY(k);
            view.setAlpha(1F - 0.55F * t);
        });
        anim.start();
        // If the server is slow, do not leave the card half-transparent forever.
        postDelayed(() -> {
            if (view.isAttachedToWindow()) {
                view.setScaleX(1F);
                view.setScaleY(1F);
                view.setAlpha(1F);
            }
        }, 750L);
    }

    private void fadeIn(View view, long delay) {
        view.setAlpha(0F);
        ValueAnimator anim = ValueAnimator.ofFloat(0F, 1F);
        anim.setDuration(220L);
        anim.setStartDelay(delay);
        anim.addUpdateListener(a -> view.setAlpha((float) a.getAnimatedValue()));
        anim.start();
    }

    /** Glides the XP bar to the new value so passive XP growth looks alive. */
    private void animateXp(float target) {
        if (xpBar == null) return;
        float from = xpShown;
        xpShown = target;
        if (Math.abs(target - from) < 0.0015F) {
            xpBar.setFraction(target);
            return;
        }
        if (xpAnim != null) xpAnim.cancel();
        ValueAnimator anim = ValueAnimator.ofFloat(from, target);
        anim.setDuration(300L);
        anim.addUpdateListener(a -> xpBar.setFraction((float) a.getAnimatedValue()));
        anim.start();
        xpAnim = anim;
    }

    private void animateBar(Bar bar) {
        int need = Math.max(1, BpData.xpForLevel(ClientBpCache.getLevel()));
        boolean maxed = ClientBpCache.getLevel() >= ClientRewards.maxTier();
        float target = maxed ? 1F
                : Math.min(1F, Math.max(0F, ClientBpCache.getXp() / (float) need));
        ValueAnimator anim = ValueAnimator.ofFloat(0F, target);
        anim.setDuration(700L);
        anim.addUpdateListener(a -> bar.setFraction((float) a.getAnimatedValue()));
        anim.start();
        if (target >= 1F) bar.setPulse(false);
    }

    /* --------------------------------------------------------------- helpers */

    /** Card art published by COINT Cosmetics: textures/gui/cards/<item path>.png */
    /** Wallet crystal used on money reward cards; loaded once and shared by every card. */
    private static ImageDrawable GLUON_ART;
    private static boolean GLUON_ART_FAILED;

    private ImageDrawable gluonArt() {
        if (GLUON_ART == null && !GLUON_ART_FAILED) {
            String path = "/assets/coint_ui/textures/gui/design/gluon.png";
            try (InputStream in = BpTabView.class.getResourceAsStream(path)) {
                if (in == null) {
                    GLUON_ART_FAILED = true;
                } else {
                    GLUON_ART = new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
                }
            } catch (Throwable t) {
                GLUON_ART_FAILED = true;
                CointUiMod.LOGGER.warn("[BP] cannot load gluon art: {}", t.toString());
            }
        }
        return GLUON_ART;
    }

    /** Tooltip for a case reward: the case is virtual, so the lines are built by hand. */
    private java.util.List<net.minecraft.network.chat.Component> caseTooltip(
            BpReward reward, com.coint.ui.cases.CaseDefinition def) {
        String name = def != null ? def.name : reward.caseId();
        return java.util.List.of(
                net.minecraft.network.chat.Component.literal(name)
                        .withStyle(net.minecraft.ChatFormatting.GOLD),
                net.minecraft.network.chat.Component.literal("Кейс боевого пропуска ×" + reward.caseCount())
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** Tooltip for a money reward: no item stack exists, so the lines are built by hand. */
    private java.util.List<net.minecraft.network.chat.Component> moneyTooltip(BpReward reward) {
        return java.util.List.of(
                net.minecraft.network.chat.Component.literal(L10n.tr("coint_ui.bp.gluons"))
                        .withStyle(net.minecraft.ChatFormatting.AQUA),
                net.minecraft.network.chat.Component.literal(BpReward.money(reward.units()))
                        .withStyle(net.minecraft.ChatFormatting.GOLD),
                net.minecraft.network.chat.Component.literal(L10n.tr("coint_ui.bp.gluons_hint"))
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    private ImageDrawable cosmeticCard(ItemStack stack) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null || !"coint_cosmetics".equals(key.getNamespace())) return null;
        String id = key.getPath();
        ImageDrawable cached = COSMETIC_CARDS.get(id);
        if (cached != null) return cached;
        try {
            ResourceLocation png = new ResourceLocation("coint_cosmetics", "textures/gui/cards/" + id + ".png");
            var resource = Minecraft.getInstance().getResourceManager().getResource(png);
            if (resource.isEmpty()) return null;
            try (InputStream in = resource.get().open()) {
                ImageDrawable drawable = new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
                COSMETIC_CARDS.put(id, drawable);
                return drawable;
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private GradientDrawable cardBg(float radius, int top, int bottom, int border, float borderWidth) {
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bottom});
        bg.setCornerRadius(radius);
        bg.setStroke(Math.max(1, d(borderWidth)), border);
        return bg;
    }

    private GradientDrawable goldButtonBg(boolean hover) {
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                hover ? new int[]{0xFFFFE08A, 0xFFFFB43A} : new int[]{GOLD, 0xFFFFA500});
        bg.setCornerRadius(d(18));
        bg.setStroke(Math.max(1, d(1)), 0x66FFE9A8);
        return bg;
    }

    private TextView addText(AbsoluteLayout parent, String value, float fontPx,
                             icyllis.modernui.text.Typeface face, int color,
                             int x, int y, int w, int h, int gravity) {
        TextView tv = MuiUi.text(getContext(), value, Math.max(1F, fontPx * s), color, face);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(tv, w);
        parent.addView(tv, new AbsoluteLayout.LayoutParams(w, h, x, y));
        return tv;
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }
}
