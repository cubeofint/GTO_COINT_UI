package com.coint.ui.client.menu;

import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.L10n;
import com.coint.ui.client.mui.MuiFonts;
import com.coint.ui.client.mui.MuiUi;
import com.coint.ui.client.mui.MuiDashboard;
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
import net.minecraft.client.Minecraft;import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.network.chat.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

/**
 * COINT pause menu: a glass card over the dimmed world.
 *
 * <p>Pauses singleplayer through {@link icyllis.modernui.mc.ScreenCallback#isPauseScreen()}; all
 * vanilla actions (advancements, stats, options, LAN, mods, save & quit) are preserved.</p>
 */
public final class PauseFragment extends Fragment {
    private static final float DW = 1920F;
    private static final float DH = 1080F;
    private static final int INK = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFF64789C;
    private static final int CYAN = 0xFF62D7FF;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GOLD = 0xFFFFD166;
    private static final int GREEN = 0xFF2FE18A;

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;
    private int builtW = -1;
    private int builtH = -1;
    private View hourFill;
    private View caseFill;
    private View claimHit;
    private View claimGlow;
    private ImageView caseIcon;
    private TextView hourRemain;
    private TextView caseState;
    private TextView caseProgress;
    private static final float HOUR_TRACK_W = 220F;
    private static final float CASE_TRACK_W = 150F;
    private static ImageDrawable GLUON_ART;
    private static boolean GLUON_ART_FAILED;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx) {
            @Override
            public boolean dispatchTouchEvent(icyllis.modernui.view.MotionEvent event) {
                int action = event.getActionMasked();
                long now = System.currentTimeMillis();
                // A sub-screen (options, stats, LAN) closes on mouse release; that release is
                // delivered to this menu right after resume and looks like a second click.
                if (swallowGesture) {
                    if (now > swallowGestureUntil) {
                        swallowGesture = false;
                    } else {
                        if (action == icyllis.modernui.view.MotionEvent.ACTION_UP) {
                            swallowGesture = false;
                        }
                        return true;
                    }
                }
                // Double-click guard: a second press within 180 ms of the previous release is
                // swallowed together with its release, so pause-menu buttons fire once.
                if (action == icyllis.modernui.view.MotionEvent.ACTION_DOWN) {
                    if (lastTouchUpAt > 0L && now - lastTouchUpAt < REPEAT_CLICK_MS) {
                        swallowRepeatGesture = true;
                        return true;
                    }
                    swallowRepeatGesture = false;
                } else if (swallowRepeatGesture) {
                    if (action == icyllis.modernui.view.MotionEvent.ACTION_UP
                            || action == icyllis.modernui.view.MotionEvent.ACTION_CANCEL) {
                        swallowRepeatGesture = false;
                        if (action == icyllis.modernui.view.MotionEvent.ACTION_UP) {
                            lastTouchUpAt = now;
                        }
                    }
                    return true;
                } else if (action == icyllis.modernui.view.MotionEvent.ACTION_UP
                        && lastTouchUpAt > 0L && now - lastTouchUpAt < REPEAT_CLICK_MS) {
                    // Duplicate release without a fresh press (leftover from a sub-screen).
                    lastTouchUpAt = now;
                    return true;
                }
                boolean handled = super.dispatchTouchEvent(event);
                if (action == icyllis.modernui.view.MotionEvent.ACTION_UP) {
                    lastTouchUpAt = now;
                }
                return handled;
            }
        };
        this.root.setBackground(MuiUi.solid(0xD9050912, 0F));
        rebuild();
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l;
            int h = b - t;
            // onCreateView already built for the display size; only rebuild on a real size change.
            if (w > 0 && h > 0 && (w != builtW || h != builtH)) {
                rebuild();
            }
        });
        return root;
    }

    private void rebuild() {
        if (root == null || ctx == null) return;
        root.removeAllViews();
        root.setBackground(MuiUi.solid(0xD9050912, 0F));

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = root.getWidth() > 0 ? root.getWidth() : dm.widthPixels;
        int vh = root.getHeight() > 0 ? root.getHeight() : dm.heightPixels;
        this.builtW = vw;
        this.builtH = vh;
        this.s = Math.min(vw / DW, vh / DH);
        if (this.s <= 0F) this.s = 1F;

        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(d(DW), d(DH), Gravity.CENTER));

        boolean singleplayer = Minecraft.getInstance().hasSingleplayerServer();
        float w = 540F;
        float inner = w - 48F;
        float resumeY = 86F;
        float row2Y = 152F;
        float lanY = 212F;
        float modsY = singleplayer ? 270F : 212F;
        float rewardsY = modsY + 64F;
        float rewardsH = 112F;
        // Social row: four tiles plus a wider quit tile, aligned to the rewards block edges
        // (full inner width 492 = 4*80 + 124 + 4*12).
        float socialGap = 12F;
        float socialSide = 80F;
        float socialQuitW = 124F;
        float socialX = 24F;
        float socialY = rewardsY + rewardsH + 12F;
        float socialH = 72F;
        boolean limitedServer = !com.coint.ui.client.ServerCompat.isHomeServer();
        float limitNoticeH = limitedServer ? 42F : 0F;
        float h = socialY + socialH + 22F + limitNoticeH;
        float x = (DW - w) / 2F;
        float y = (DH - h) / 2F;

        FrameLayout card = new FrameLayout(ctx);
        card.setBackground(MuiUi.gradient(0xF60A1424, 0xF7060A12, 20F * s));
        ((icyllis.modernui.graphics.drawable.GradientDrawable) card.getBackground())
                .setStroke(Math.max(1, Math.round(1F * s)), 0xFF1E3E78);
        at(canvas, card, x, y, w, h);

        TextView title = MuiUi.textFixed(ctx, L10n.tr("coint_ui.pause.title"), 32F * s, INK,
                tekturBold());
        atFrame(card, title, 26F, 18F, 280F, 40F);

        String player = Minecraft.getInstance().getUser().getName();
        TextView who = MuiUi.textFixed(ctx, player, 12F * s, MUTED, tektur());
        who.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        atFrame(card, who, 260F, 26F, 254F, 20F);

        MenuButton resume = new MenuButton(ctx, s, L10n.tr("coint_ui.pause.resume"), true, false,
                com.coint.ui.client.mui.VectorIcon.PLAY, true, this::resume);
        atFrame(card, resume, 24F, resumeY, inner, 58F);

        MenuButton stats = new MenuButton(ctx, s, L10n.tr("coint_ui.pause.stats"), false, false,
                com.coint.ui.client.mui.VectorIcon.CHART, false,
                () -> openLater(() -> {
                    var mc = Minecraft.getInstance();
                    if (mc.player == null) return null;
                    return new StatsScreen(self(), mc.player.getStats());
                }));
        atFrame(card, stats, 24F, row2Y, 240F, 52F);

        MenuButton options = new MenuButton(ctx, s, L10n.tr("coint_ui.menu.settings"), false, false,
                com.coint.ui.client.mui.VectorIcon.GEAR, false,
                () -> openLater(() -> new OptionsScreen(self(), Minecraft.getInstance().options)));
        atFrame(card, options, 276F, row2Y, 240F, 52F);

        if (singleplayer) {
            MenuButton lan = new MenuButton(ctx, s, L10n.tr("coint_ui.pause.lan"), false, false,
                    com.coint.ui.client.mui.VectorIcon.HEX, false,
                    () -> openLater(() -> new ShareToLanScreen(self())));
            atFrame(card, lan, 24F, lanY, inner, 50F);
        }

        MenuButton quests = new MenuButton(ctx, s, L10n.tr("coint_ui.pause.quests"), false, false,
                com.coint.ui.client.mui.VectorIcon.LIST, false, MuiDashboard::openQuests);
        atFrame(card, quests, 24F, modsY, 240F, 50F);

        MenuButton battlePass = new MenuButton(ctx, s, L10n.tr("coint_ui.pause.battlepass"), false, false,
                com.coint.ui.client.mui.VectorIcon.CROWN, false, MuiDashboard::openBattlePass);
        atFrame(card, battlePass, 276F, modsY, 240F, 50F);

        // Online-time rewards: 15 G per hour, one Scrap case per 3 h of daily play.
        AbsoluteLayout rewards = new AbsoluteLayout(ctx);
        icyllis.modernui.graphics.drawable.GradientDrawable rewardsBg =
                MuiUi.gradient(0xF00A1728, 0xF0060E18, d(12));
        rewardsBg.setStroke(Math.max(1, d(1)), 0xFF1E3E78);
        rewards.setBackground(rewardsBg);
        atFrame(card, rewards, 24F, rewardsY, inner, rewardsH);

        addLabel(rewards, "ЗА КАЖДЫЙ ЧАС ОНЛАЙНА", 12.5F, MUTED, tektur(),
                14F, 2F, 236F, 16F, Gravity.START);
        ImageView gluon = new ImageView(ctx);
        gluon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        gluon.setImageDrawable(gluonArt());
        rewards.addView(gluon, lp(44F, 44F, 14F, 15F));
        addLabel(rewards, "15 G + " + com.coint.ui.event.PlayRewards.HOURLY_XP + " XP",
                22F, GOLD, tekturBold(),
                66F, 20F, 176F, 34F, Gravity.START);
        hourRemain = addLabel(rewards, "Осталось 60 мин", 15.5F, DIM, tektur(),
                14F, 62F, 236F, 20F, Gravity.START);
        AbsoluteLayout hourTrack = new AbsoluteLayout(ctx);
        hourTrack.setBackground(MuiUi.solid(0xFF14233D, d(4)));
        hourFill = new View(ctx);
        hourFill.setBackground(MuiUi.solid(0xFFFFD166, d(4)));
        hourTrack.addView(hourFill, lp(0F, 8F, 0F, 0F));
        rewards.addView(hourTrack, lp(HOUR_TRACK_W, 8F, 14F, 92F));

        View divider = new View(ctx);
        divider.setBackground(MuiUi.solid(0x331E3E78, d(1)));
        rewards.addView(divider, lp(1F, 92F, 244F, 10F));

        // Cap notice: passive XP is paid hourly and capped per day; quests/contracts have a
        // weekly soft cap. Tell the player why progress stopped instead of letting them guess.
        String capNote = null;
        if (com.coint.ui.client.ClientBpCache.getWeekXp()
                >= com.coint.ui.client.ClientBpCache.getWeekCap()) {
            capNote = "Недельный лимит XP достигнут (" 
                    + com.coint.ui.client.ClientBpCache.getWeekXp() + " XP) — прогресс приостановлен";
        } else if (com.coint.ui.client.ClientBpCache.getPassiveXp()
                >= com.coint.ui.client.ClientBpCache.getPassiveCap()) {
            capNote = "Дневной лимит пассивного XP достигнут ("
                    + com.coint.ui.client.ClientBpCache.getPassiveCap() + " XP)";
        }
        if (capNote != null) {
            TextView capText = MuiUi.text(ctx, capNote, 11.5F * s, 0xFFFFA53A, tektur());
            FrameLayout.LayoutParams capParams =
                    new FrameLayout.LayoutParams(d(inner), d(16));
            capParams.leftMargin = d(24F);
            capParams.topMargin = d(rewardsY + rewardsH + 2F);
            card.addView(capText, capParams);
        }

        // Gold "ready to claim" frame around the daily case; pulses while the reward waits.
        claimGlow = new AbsoluteLayout(ctx);
        icyllis.modernui.graphics.drawable.GradientDrawable glowBg =
                MuiUi.gradient(0x2EFFD166, 0x08FFD166, d(10));
        glowBg.setStroke(Math.max(1, d(2)), 0xFFFFD166);
        claimGlow.setBackground(glowBg);
        claimGlow.setVisibility(View.GONE);
        rewards.addView(claimGlow, lp(inner - 252F, rewardsH - 10F, 248F, 4F));

        com.coint.ui.cases.CaseDefinition caseDef =
                com.coint.ui.cases.CaseCatalog.byId("scrap");
        if (caseDef != null) {
            icyllis.modernui.graphics.drawable.ImageDrawable art =
                    com.coint.ui.client.mui.CasesTabView.caseArt(
                            com.coint.ui.cases.CaseCatalog.artFile(caseDef));
            if (art != null) {
                caseIcon = new icyllis.modernui.widget.ImageView(ctx);
                caseIcon.setScaleType(icyllis.modernui.widget.ImageView.ScaleType.FIT_CENTER);
                caseIcon.setImageDrawable(art);
                rewards.addView(caseIcon, lp(56F, 56F, 258F, 14F));
            }
        }

        addLabel(rewards, (caseDef == null ? "SCRAP" : caseDef.name).toUpperCase(), 13.5F,
                WHITE, tekturBold(), 320F, 10F, 164F, 20F, Gravity.START);
        caseState = addLabel(rewards, "0 / 1", 12.5F, GREEN, tekturBold(),
                320F, 32F, 164F, 18F, Gravity.START);
        caseProgress = addLabel(rewards, "0 мин / 3 ч", 11.5F, DIM, tektur(),
                320F, 52F, 164F, 16F, Gravity.START);
        AbsoluteLayout caseTrack = new AbsoluteLayout(ctx);
        caseTrack.setBackground(MuiUi.solid(0xFF14233D, d(4)));
        caseFill = new View(ctx);
        caseFill.setBackground(MuiUi.solid(0xFF62D7FF, d(4)));
        caseTrack.addView(caseFill, lp(0F, 8F, 0F, 0F));
        rewards.addView(caseTrack, lp(CASE_TRACK_W, 8F, 320F, 86F));

        // Invisible hit area over the daily case: the player clicks it to move the case into the
        // case inventory once the server marks it ready.
        claimHit = new AbsoluteLayout(ctx);
        claimHit.setBackground(MuiUi.solid(0x00000000, d(10)));
        claimHit.setVisibility(View.GONE);
        claimHit.setOnClickListener(v -> {
            com.coint.ui.client.UiSounds.click();
            com.coint.ui.network.BpNetwork.claimPlayRewards();
        });
        claimHit.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            v.setBackground(MuiUi.solid(in ? 0x26FFD166 : 0x00000000, d(10)));
            return false;
        });
        rewards.addView(claimHit, lp(inner - 250F, rewardsH - 12F, 250F, 6F));

        updateRewards();

        // Social row: four compact square tiles plus a wider quit tile (main-menu icons).
        String quitTip = singleplayer ? "Сохранить и выйти" : "Отключиться";
        float step = socialSide + socialGap;
        IconButton site = new IconButton(ctx, s, "icon_site.png", false, "Сайт",
                () -> openExternal(ClientPrefs.link("site")));
        atFrame(card, site, socialX, socialY, socialSide, socialH);
        IconButton discord = new IconButton(ctx, s, "icon_discord.png", false, "Discord",
                () -> openExternal(ClientPrefs.link("discord")));
        atFrame(card, discord, socialX + step, socialY, socialSide, socialH);
        IconButton telegram = new IconButton(ctx, s, "icon_telegram.png", false,
                "Наш чат в Telegram", () -> openExternal(ClientPrefs.link("telegram")));
        atFrame(card, telegram, socialX + step * 2F, socialY, socialSide, socialH);
        IconButton support = new IconButton(ctx, s, "icon_support.png", false, "Поддержка",
                () -> openExternal(ClientPrefs.link("support")));
        atFrame(card, support, socialX + step * 3F, socialY, socialSide, socialH);
        IconButton quit = new IconButton(ctx, s, "icon_exit.png", true, quitTip,
                this::saveAndQuit);
        atFrame(card, quit, socialX + step * 4F, socialY, socialQuitW, socialH);

        if (limitedServer) {
            AbsoluteLayout notice = new AbsoluteLayout(ctx);
            notice.setBackground(MuiUi.gradient(0xE62C1D0A, 0xE61A120A, d(10)));
            try {
                ((icyllis.modernui.graphics.drawable.GradientDrawable) notice.getBackground())
                        .setStroke(Math.max(1, d(1)), 0xCCFFA53A);
            } catch (Throwable ignored) {
            }
            TextView noticeText = MuiUi.textFixed(ctx,
                    L10n.tr("coint_ui.server.limited.title") + "  ·  "
                            + L10n.tr("coint_ui.server.limited.text"),
                    12F * s, 0xFFFFC24A, tekturBold());
            noticeText.setGravity(Gravity.CENTER);
            noticeText.setSingleLine(true);
            MuiUi.fitToWidth(noticeText, d(inner - 24F));
            notice.addView(noticeText, new AbsoluteLayout.LayoutParams(
                    d(inner - 24F), d(32F), d(12F), 0));
            atFrame(card, notice, 24F, socialY + socialH + 10F, inner, 32F);
        }
    }

    private void resume() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(null));
    }

    @Override
    public void onStart() {
        super.onStart();
        com.coint.ui.network.BpNetwork.requestPlayRewards();
    }

    /** Called from the client tick while this screen is open. */
    public void updateRewards() {
        if (hourFill == null || hourRemain == null) return;
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) {
            // Cached home-server numbers must not look live or claimable on a hub/foreign server.
            hourRemain.setText("Только на домашнем сервере");
            setFill(hourFill, HOUR_TRACK_W, 0F);
            if (caseState != null) {
                caseState.setText("—");
                caseState.setTextColor(MUTED);
                caseState.setAlpha(1F);
            }
            if (caseProgress != null) {
                caseProgress.setText("Доступно на домашнем сервере");
                caseProgress.setTextColor(MUTED);
            }
            if (caseFill != null) setFill(caseFill, CASE_TRACK_W, 0F);
            if (claimHit != null) claimHit.setVisibility(View.GONE);
            if (claimGlow != null) claimGlow.setVisibility(View.GONE);
            if (caseIcon != null) {
                caseIcon.setScaleX(1F);
                caseIcon.setScaleY(1F);
            }
            return;
        }
        com.coint.ui.client.ClientPlayRewards.Data data =
                com.coint.ui.client.ClientPlayRewards.get();
        int hourSeconds = data == null ? 0 : data.hourSeconds();
        int hourTotal = data == null || data.hourTotal() <= 0 ? 3600 : data.hourTotal();
        int dailySeconds = data == null ? 0 : data.dailySeconds();
        int cases = data == null ? 0 : data.cases();
        int maxCases = data == null ? 1 : data.maxCases();
        boolean claimed = data != null && data.claimed();

        int hourLeft = Math.max(0, hourTotal - hourSeconds);
        int minutes = (hourLeft + 59) / 60;
        hourRemain.setText("Осталось " + minutes + " мин");
        setFill(hourFill, HOUR_TRACK_W, hourSeconds / (float) hourTotal);

        caseProgress.setTextColor(DIM);
        if (cases > 0 && !claimed) {
            caseState.setText("ЗАБРАТЬ");
            caseState.setTextColor(GOLD);
            caseProgress.setText("Нажми, чтобы забрать");
            caseProgress.setTextColor(0xFFE8C77A);
            setFill(caseFill, CASE_TRACK_W, 1F);
        } else if (claimed || cases >= maxCases) {
            caseState.setText(maxCases <= 1 ? "ПОЛУЧЕНО" : "ВСЁ ПОЛУЧЕНО");
            caseState.setTextColor(GREEN);
            caseProgress.setText("Сброс в 00:00");
            setFill(caseFill, CASE_TRACK_W, 1F);
        } else {
            caseState.setText("0 / " + maxCases);
            caseState.setTextColor(MUTED);
            int left = Math.max(0, 3 * 3600 - dailySeconds);
            caseProgress.setText(duration(left) + " / 3 ч");
            setFill(caseFill, CASE_TRACK_W, dailySeconds / (3F * 3600F));
        }
        if (claimHit != null) {
            claimHit.setVisibility(cases > 0 && !claimed ? View.VISIBLE : View.GONE);
        }
        boolean ready = cases > 0 && !claimed;
        if (claimGlow != null) {
            claimGlow.setVisibility(ready ? View.VISIBLE : View.GONE);
        }
        if (ready) {
            // 1.8 s breathing pulse on the frame, the label and the case art.
            float phase = 0.5F + 0.5F * (float) Math.sin(System.currentTimeMillis() / 280.0D);
            if (claimGlow != null) claimGlow.setAlpha(0.35F + 0.65F * phase);
            caseState.setAlpha(0.55F + 0.45F * phase);
            if (caseIcon != null) {
                float scale = 1F + 0.055F * phase;
                caseIcon.setScaleX(scale);
                caseIcon.setScaleY(scale);
            }
        } else {
            caseState.setAlpha(1F);
            if (caseIcon != null) {
                caseIcon.setScaleX(1F);
                caseIcon.setScaleY(1F);
            }
        }
    }

    private void setFill(View fill, float trackW, float ratio) {
        if (fill == null) return;
        AbsoluteLayout.LayoutParams lp = new AbsoluteLayout.LayoutParams(
                d(trackW * Math.max(0F, Math.min(1F, ratio))), d(8F), 0, 0);
        fill.setLayoutParams(lp);
    }

    private static String duration(int seconds) {
        int mins = Math.max(0, (seconds + 59) / 60);
        if (mins < 60) return mins + " мин";
        return (mins / 60) + " ч " + (mins % 60) + " мин";
    }

    private TextView addLabel(AbsoluteLayout parent, String value, float px, int color,
                              Typeface face, float x, float y, float w, float h, int gravity) {
        TextView tv = MuiUi.textFixed(ctx, value, px * s, color, face);
        tv.setGravity(gravity | Gravity.CENTER_VERTICAL);
        at(parent, tv, x, y, w, h);
        return tv;
    }

    private static ImageDrawable gluonArt() {
        if (GLUON_ART == null && !GLUON_ART_FAILED) {
            String path = "/assets/coint_ui/textures/gui/design/gluon.png";
            try (InputStream in = PauseFragment.class.getResourceAsStream(path)) {
                if (in == null) {
                    GLUON_ART_FAILED = true;
                } else {
                    GLUON_ART = new ImageDrawable(new ByteArrayInputStream(in.readAllBytes()));
                }
            } catch (Throwable t) {
                GLUON_ART_FAILED = true;
                com.coint.ui.CointUiMod.LOGGER.warn("[PAUSE] cannot load gluon art: {}", t.toString());
            }
        }
        return GLUON_ART;
    }

    private void saveAndQuit() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                boolean singleplayer = mc.hasSingleplayerServer();
                if (mc.level != null) mc.level.disconnect();
                if (singleplayer) {
                    mc.clearLevel(new GenericDirtMessageScreen(Component.translatable("menu.savingLevel")));
                }
                mc.clearLevel();
                mc.setScreen(null);
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[MENU] save & quit failed: {}", t.toString());
            }
        });
    }

    private void openExternal(String url) {
        if (url == null || url.isBlank()) return;
        Minecraft.getInstance().execute(() -> {
            try {
                net.minecraft.Util.getPlatform().openUri(url);
            } catch (Throwable ignored) {
            }
        });
    }

    private View chip(CharSequence text, Runnable action) {
        FrameLayout chip = new FrameLayout(ctx);
        chip.setBackground(MuiUi.solid(0xFF0A1526, 10F * s));
        ((icyllis.modernui.graphics.drawable.GradientDrawable) chip.getBackground())
                .setStroke(Math.max(1, Math.round(1F * s)), 0xFF14294C);
        TextView label = MuiUi.textFixed(ctx, text, 10.5F * s, MUTED, tekturBold());
        label.setGravity(Gravity.CENTER);
        chip.addView(label, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        chip.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            label.setTextColor(in ? INK : MUTED);
            return false;
        });
        chip.setOnClickListener(v -> {
            com.coint.ui.client.UiSounds.click();
            action.run();
        });
        return chip;
    }

    /**
     * Menu buttons open vanilla sub-screens (options, stats, LAN). When such a screen closes,
     * the release of the closing click is delivered to the pause menu below it, which looks
     * like a double click (settings -> back -> settings again). Ignore clicks for a short
     * moment only when returning from a sub-screen; opening the pause menu itself via ESC
     * stays instant, so a fast ESC -> Settings click works on the first try.
     */
    private static long suppressClicksUntil;
    /** True while the first leftover gesture after a sub-screen is swallowed. */
    private static volatile boolean swallowGesture;
    private static long swallowGestureUntil;
    private static boolean awaitingSubscreenReturn;

    /** Repeat-press guard window for pause-menu buttons. */
    private static final long REPEAT_CLICK_MS = 180L;
    private long lastTouchUpAt;
    private boolean swallowRepeatGesture;

    @Override
    public void onResume() {
        super.onResume();
        lastTouchUpAt = 0L;
        swallowRepeatGesture = false;
        if (awaitingSubscreenReturn) {
            awaitingSubscreenReturn = false;
            long now = System.currentTimeMillis();
            suppressClicksUntil = now + 300L;
            swallowGesture = true;
            swallowGestureUntil = now + 250L;
        } else {
            // Fresh pause menu (ESC / unfocus): no startup cooldown or leftover swallow.
            suppressClicksUntil = 0L;
            swallowGesture = false;
            swallowGestureUntil = 0L;
        }
    }

    private void openLater(java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> factory) {
        if (System.currentTimeMillis() < suppressClicksUntil) {
            return;
        }
        // The release that closes the sub-screen arrives at this menu; swallow one gesture,
        // but only for a short window so a keyboard exit (ESC) does not eat the next click.
        awaitingSubscreenReturn = true;
        swallowGesture = true;
        swallowGestureUntil = System.currentTimeMillis() + 250L;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                var screen = factory.get();
                if (screen != null) mc.setScreen(screen);
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[MENU] cannot open pause action: {}", t.toString());
            }
        });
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

    private AbsoluteLayout.LayoutParams lp(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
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

    private net.minecraft.client.gui.screens.Screen self() {
        return Minecraft.getInstance().screen;
    }
}
