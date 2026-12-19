package com.coint.ui.client.menu;

import com.coint.ui.client.L10n;
import com.coint.ui.client.mui.MuiFonts;
import com.coint.ui.client.mui.MuiUi;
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
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.TextView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.storage.LevelSummary;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * COINT world selection: the vanilla list re-drawn as glass cards with world icons,
 * last-played info and one-click loading.
 */
public final class SingleplayerFragment extends Fragment {
    private static final float DW = 1920F;
    private static final float DH = 1080F;
    private static final int INK = 0xFFEAF0FF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFF64789C;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int RED = 0xFFFF5A6E;
    private static final Map<String, ImageDrawable> ICONS = new HashMap<>();

    private Context ctx;
    private FrameLayout root;
    private ScrollView scroll;
    private LinearLayout list;
    private float s = 1F;
    private int laidOutW = -1;
    private int laidOutH = -1;
    private boolean rebuildPosted;
    private List<LevelSummary> worlds;
    private boolean loading;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx);
        this.root.setBackground(MuiUi.solid(0xFF03060C, 0F));
        rebuild();
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l;
            int h = b - t;
            if (w > 0 && h > 0 && (w != laidOutW || h != laidOutH)) {
                laidOutW = w;
                laidOutH = h;
                scheduleRebuild();
            }
        });
        loadWorlds();
        return root;
    }

    /** Rebuild on the next UI-thread message, never inside an active layout pass. */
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

    private void rebuild() {
        if (root == null || ctx == null) return;
        if (root.isInLayout()) {
            scheduleRebuild();
            return;
        }
        root.removeAllViews();

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = root.getWidth() > 0 ? root.getWidth() : dm.widthPixels;
        int vh = root.getHeight() > 0 ? root.getHeight() : dm.heightPixels;
        this.s = Math.min(vw / DW, vh / DH);
        if (this.s <= 0F) this.s = 1F;

        root.addView(new TitleBackdropView(ctx), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(d(DW), d(DH), Gravity.CENTER));

        TextView brand = MuiUi.textFixed(ctx, "COINT GTO", 16F * s, INK, MuiUi.brand());
        at(canvas, brand, 510F, 64F, 320F, 26F);

        TextView title = MuiUi.textFixed(ctx, L10n.tr("coint_ui.sp.title"), 32F * s, INK,
                tekturBold());
        at(canvas, title, 510F, 100F, 900F, 44F);

        TextView sub = MuiUi.textFixed(ctx, L10n.tr("coint_ui.sp.subtitle"), 11F * s, MUTED,
                tektur());
        at(canvas, sub, 514F, 148F, 900F, 18F);

        TextView pack = MuiUi.textFixed(ctx, "GREG TECH ODYSSEY", 12F * s, MUTED, tektur());
        pack.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        at(canvas, pack, 1300F, 66F, 500F, 20F);

        this.scroll = new ScrollView(ctx);
        scroll.setFillViewport(true);
        scroll.setBackground(MuiUi.solid(0x00000000, 0F));
        at(canvas, scroll, 510F, 200F, 900F, 600F);

        this.list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (worlds == null) {
            TextView state = MuiUi.textFixed(ctx, L10n.tr("coint_ui.sp.loading"), 16F * s, MUTED,
                    tektur());
            state.setGravity(Gravity.CENTER);
            list.addView(state, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, d(120)));
        } else {
            renderWorlds();
        }

        // bottom actions
        MenuButton create = new MenuButton(ctx, s, L10n.tr("coint_ui.sp.create"), true, false,
                com.coint.ui.client.mui.VectorIcon.PLAY, false,
                () -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> CreateWorldScreen.openFresh(mc, self()));
                });
        at(canvas, create, 490F, 900F, 460F, 64F);

        MenuButton refresh = new MenuButton(ctx, s, L10n.tr("coint_ui.sp.refresh"), false, false,
                com.coint.ui.client.mui.VectorIcon.SWAP, false, this::loadWorlds);
        at(canvas, refresh, 970F, 900F, 220F, 64F);

        MenuButton back = new MenuButton(ctx, s, L10n.tr("coint_ui.sp.back"), false, false,
                com.coint.ui.client.mui.VectorIcon.EXIT, false,
                () -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> mc.setScreen(null));
                });
        at(canvas, back, 1210F, 900F, 220F, 64F);

        TextView legal = MuiUi.textFixed(ctx, L10n.tr("coint_ui.menu.legal1"), 8F * s, DIM,
                tektur());
        MuiUi.fitToWidth(legal, 1200F * s);
        at(canvas, legal, 60F, 1028F, 1220F, 12F);

        TextView version = MuiUi.textFixed(ctx, "COINT GTO · MINECRAFT 1.20.1",
                8F * s, MUTED, tektur());
        version.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        at(canvas, version, 1400F, 1028F, 460F, 12F);
    }

    private void renderWorlds() {
        if (list == null || worlds == null) return;
        list.removeAllViews();
        if (worlds.isEmpty()) {
            TextView empty = MuiUi.textFixed(ctx, L10n.tr("coint_ui.sp.empty"), 16F * s, MUTED,
                    tektur());
            empty.setGravity(Gravity.CENTER);
            list.addView(empty, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, d(120)));
            return;
        }
        for (LevelSummary summary : worlds) {
            list.addView(worldCard(summary), cardParams());
        }
    }

    private View worldCard(LevelSummary summary) {
        FrameLayout card = new FrameLayout(ctx);
        var bg = MuiUi.gradient(0xF20A1424, 0xF4060A12, 14F * s);
        bg.setStroke(Math.max(1, Math.round(1F * s)), 0xFF1C3A6C);
        card.setBackground(bg);
        card.setClickable(!summary.isLocked());
        card.setFocusable(!summary.isLocked());

        View icon = worldIcon(summary);
        if (icon != null) {
            atFrame(card, icon, 14F, 14F, 64F, 64F);
        }

        TextView name = MuiUi.textFixed(ctx, summary.getLevelName(), 18F * s, INK, tekturBold());
        MuiUi.fitToWidth(name, 580F * s);
        atFrame(card, name, 94F, 12F, 600F, 28F);

        TextView info = MuiUi.textFixed(ctx, summary.getInfo().getString(), 11F * s, MUTED,
                tektur());
        MuiUi.fitToWidth(info, 700F * s);
        atFrame(card, info, 94F, 46F, 720F, 20F);

        String action = summary.isLocked() ? L10n.tr("coint_ui.sp.locked")
                : L10n.tr("coint_ui.sp.play");
        TextView play = MuiUi.textFixed(ctx, action, 12F * s,
                summary.isLocked() ? RED : CYAN, tekturBold());
        play.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        atFrame(card, play, 640F, 26F, 236F, 30F);

        card.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            bg.setStroke(Math.max(1, Math.round((1F + 0.4F * (in ? 1 : 0)) * s)),
                    in ? 0xFF3E8DFF : 0xFF1C3A6C);
            card.invalidate();
            play.setTranslationX(in ? -4F * s : 0F);
            return false;
        });
        card.setOnClickListener(v -> {
            if (summary.isLocked()) return;
            com.coint.ui.client.UiSounds.click();
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> mc.createWorldOpenFlows().loadLevel(self(), summary.getLevelId()));
        });
        return card;
    }

    private View worldIcon(LevelSummary summary) {
        try {
            java.nio.file.Path path = summary.getIcon();
            if (path == null || !Files.exists(path)) return fallbackIcon(summary);
            String key = path.toString();
            ImageDrawable drawable = ICONS.get(key);
            if (drawable == null) {
                drawable = new ImageDrawable(new ByteArrayInputStream(Files.readAllBytes(path)));
                ICONS.put(key, drawable);
            }
            ImageView view = new ImageView(ctx);
            view.setImageDrawable(drawable);
            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            view.setBackground(MuiUi.solid(0xFF061020, 6F * s));
            return view;
        } catch (Throwable t) {
            return fallbackIcon(summary);
        }
    }

    private View fallbackIcon(LevelSummary summary) {
        FrameLayout tile = new FrameLayout(ctx);
        tile.setBackground(MuiUi.gradient(0xFF123A6B, 0xFF071528, 6F * s));
        TextView initial = MuiUi.textFixed(ctx, summary.getLevelName().isEmpty() ? "?"
                : summary.getLevelName().substring(0, 1).toUpperCase(), 24F * s, CYAN, tekturBold());
        initial.setGravity(Gravity.CENTER);
        tile.addView(initial, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return tile;
    }

    private void loadWorlds() {
        if (loading) return;
        loading = true;
        Minecraft mc = Minecraft.getInstance();
        new Thread(() -> {
            List<LevelSummary> loaded = new ArrayList<>();
            try {
                var candidates = mc.getLevelSource().findLevelCandidates();
                loaded.addAll(mc.getLevelSource().loadLevelSummaries(candidates).join());
                loaded.sort(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed());
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[MENU] world list failed: {}", t.toString());
            }
            List<LevelSummary> result = loaded;
            icyllis.modernui.mc.MuiModApi.postToUiThread(() -> {
                loading = false;
                worlds = result;
                renderWorlds();
            });
        }, "COINT-WorldList").start();
    }

    /* ------------------------------------------------------------------ helpers */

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

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, d(92));
        lp.setMargins(0, 0, 0, d(12));
        return lp;
    }

    private net.minecraft.client.gui.screens.Screen self() {
        return Minecraft.getInstance().screen;
    }

    private void openLater(java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> factory) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                mc.setScreen(factory.get());
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[MENU] cannot open screen: {}", t.toString());
            }
        });
    }
}
