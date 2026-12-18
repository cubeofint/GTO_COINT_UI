package com.coint.cosmetics.client.mui;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticPlacementKey;
import com.coint.cosmetics.api.CosmeticRarity;
import com.coint.cosmetics.api.CosmeticVariants;
import com.coint.cosmetics.api.PaletteCosmetic;
import com.coint.cosmetics.client.ClientCosmeticCache;
import com.coint.cosmetics.client.ClientMenuData;
import com.coint.cosmetics.network.C2SSelectCosmeticPacket;
import com.coint.cosmetics.network.CosmeticNetwork;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.graphics.drawable.ImageDrawable;
import icyllis.modernui.mc.MuiModApi;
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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * ModernUI port of the cosmetics menu on the 1920x1080 artboard.
 * All numbers are design units, converted once with the artboard scale.
 */
public final class CosmeticFragment extends Fragment {
    public CosmeticFragment() {
        this(false);
    }

    public CosmeticFragment(boolean tuneMode) {
        this.tuneMode = tuneMode;
    }
    private static final float DW = 1920F;
    private static final float DH = 1080F;

    private static final float PANEL_X = 386F;
    private static final float PANEL_Y = 209F;
    private static final float PANEL_W = 1146F;
    private static final float PANEL_H = 660F;
    private static final float PANEL_RADIUS = 31.5F;

    private static final float HEADER_Y = 14F;
    private static final float RAIL_X = 24F;
    /** Rail, card grid and preview share one content band: top {@link #CONTENT_Y}, bottom +552. */
    private static final float RAIL_Y = 92F;
    private static final float RAIL_W = 200F;
    /** 7 * 72 + 6 * 8 = 552 — exactly the height of the centre column and the preview. */
    private static final float RAIL_H = 72F;
    private static final float RAIL_GAP = 8F;
    private static final float CENTER_X = 240F;
    private static final float CARD_W = 166F;
    private static final float CARD_H = 186F;
    private static final float CARD_GAP = 10F;
    /** Main buttons: handoff p.2 (height 48, radius 10-12). */
    private static final float BTN_H = 48F;
    private static final float BTN_RADIUS = 11F;
    private static final float DETAIL_H = 160F;
    /** 2 card rows + gap + detail = the shared content height (552). */
    private static final float CONTENT_H = CARD_H * 2F + CARD_GAP + 10F + DETAIL_H;
    private static final float PREVIEW_X = 772F;
    private static final float PREVIEW_W = 350F;
    /** Preview ends on the same baseline as the rail and the detail buttons. */
    private static final float PREVIEW_H = CONTENT_H;
    private static final float CONTENT_Y = 92F;
    /** 3 columns x 2 rows per page of the cosmetic grid. */
    private static final int PAGE_SIZE = 6;

    /** Selected cosmetic, also rendered as a phantom in the preview. */
    static ItemStack previewStack = ItemStack.EMPTY;
    /** Currently mounted menu, refreshed when the server sends its availability list. */
    private static volatile CosmeticFragment active;

    private final MuiModApi.OnWindowResizeListener resizeListener =
            (width, height, oldWidth, oldHeight) -> {
            var view = getView();
            if (view != null) view.post(this::rebuild);
            else MuiModApi.postToUiThread(this::rebuild);
        };

    private Context ctx;
    private FrameLayout root;
    private float s = 1F;
    private int categoryIndex;
    private int page;
    private int pendingPageSlide;
    private long lastPageWheelAt;
    private AbsoluteLayout pager;
    private boolean settingsOpen;
    private final boolean tuneMode;
    private PlacementGizmo gizmo;
    private TextView tuneCoords;
    private CosmeticTooltip tooltip;
    private boolean ticking;
    private Item selected;

    private AbsoluteLayout rail;
    private AbsoluteLayout center;
    private AbsoluteLayout detail;
    private CosmeticPreviewSurface preview;
    private AmbientBlobsView ambient;
    private PanelFxView panelFx;
    private TabWaveView wave;
    private CornerGlowView glow;
    private int accent = CosmeticsDesign.ACCENT_CYAN;
    /** True only for the first build and category switches — selection rebuilds stay still. */
    private boolean entrance;

    private static final CosmeticCategory[] CATEGORIES = {
            CosmeticCategory.HEAD, CosmeticCategory.NECK, CosmeticCategory.BODY,
            CosmeticCategory.BACK, CosmeticCategory.LEGS, CosmeticCategory.PET,
            CosmeticCategory.AURA
    };

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, icyllis.modernui.util.DataSet saved) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        active = this;
        MuiModApi.addOnWindowResizeListener(resizeListener);
        // The menu can be opened client-side (profile card) without the server open packet;
        // ask for the availability list once so Equip/Buy states are always personal and fresh.
        CosmeticNetwork.requestUsable();
    }

    @Override
    public void onStop() {
        if (active == this) active = null;
        MuiModApi.removeOnWindowResizeListener(resizeListener);
        super.onStop();
    }

    /** Called on the client when the server answers the usability request. */
    public static void refreshAvailability() {
        CosmeticFragment fragment = active;
        if (fragment == null) return;
        MuiModApi.postToUiThread(() -> {
            if (active != fragment || fragment.root == null
                    || fragment.rail == null || fragment.center == null) {
                return;
            }
            fragment.entrance = false;
            fragment.buildRail();
            fragment.buildCenter();
        });
    }

    /* --------------------------------------------------------------- layout */

    private void rebuild() {
        if (root == null || ctx == null) {
            return;
        }
        root.removeAllViews();

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels;
        int vh = dm.heightPixels;
        if (vw <= 0 || vh <= 0) {
            vw = Minecraft.getInstance().getWindow().getWidth();
            vh = Minecraft.getInstance().getWindow().getHeight();
        }
        this.s = Math.min(vw / DW, vh / DH) * UiPrefs.uiScale();
        if (this.s <= 0F) {
            this.s = 1F;
        }

        root.setBackground(CosmeticsDesign.solid(0x8C03070C, 0F));
        root.setOnClickListener(v -> close());

        AbsoluteLayout canvas = new AbsoluteLayout(ctx);
        root.addView(canvas, new FrameLayout.LayoutParams(d(DW), d(DH), Gravity.CENTER));

        // Styled hover card, above the whole menu (same look as the COINT UI tooltips).
        // Full-window overlay so it receives hover coordinates in its own view space.
        this.tooltip = new CosmeticTooltip(ctx, s);
        root.addView(tooltip, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (tuneMode) {
            TextView debug = CosmeticsDesign.text(ctx, "DEBUG  •  POSITION TUNER", 30F * s,
                    0xFFFF8A2E, CosmeticsDesign.alumniBold());
            canvas.addView(debug, at(700F, 40F, 24F, 20F));
            TextView hint = CosmeticsDesign.text(ctx,
                    "X / Y / Z — тяни в превью  •  UNDO — шаг назад  •  /coint cos debug confirm — сохранить",
                    18F * s, 0xFFFFB066, CosmeticsDesign.alumni());
            canvas.addView(hint, at(1100F, 28F, 24F, 62F));
        }

        AbsoluteLayout panel = buildPanel();
        canvas.addView(panel, new AbsoluteLayout.LayoutParams(d(PANEL_W), d(PANEL_H),
                d(PANEL_X), d(PANEL_Y)));
        UiOpacity.apply(panel, UiPrefs.menuOpacity());
        // opening motion: the whole panel fades in and rises a little (250 ms spring)
        MuiAnim.staggerIn(panel, 0, d(16F));
    }

    private AbsoluteLayout buildPanel() {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        view.setOnClickListener(v -> {
        });

        GradientDrawable edge = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{CosmeticsDesign.PANEL_EDGE_TOP, CosmeticsDesign.PANEL_EDGE_BOTTOM});
        edge.setCornerRadius(d(PANEL_RADIUS));
        view.setBackground(edge);

        AbsoluteLayout fill = new AbsoluteLayout(ctx);
        fill.setBackground(CosmeticsDesign.solid(CosmeticsDesign.PANEL_FILL, d(PANEL_RADIUS - 1F)));
        view.addView(fill, new AbsoluteLayout.LayoutParams(d(PANEL_W) - d(2F), d(PANEL_H) - d(2F),
                d(1F), d(1F)));

        this.accent = CosmeticsDesign.accentFor(CATEGORIES[categoryIndex]);

        // Atmosphere layer: blobs (ambientFx) -> vignette/grain -> tab wave -> corner glow.
        // All of it lives above the panel fill and below the readable content (DESIGN_SYSTEM §1.12).
        float opacity = UiPrefs.menuOpacity();
        this.ambient = new AmbientBlobsView(ctx);
        this.ambient.setAccent(accent);
        this.ambient.setAlpha(opacity);
        addPanelFx(view, ambient);

        this.panelFx = new PanelFxView(ctx);
        this.panelFx.setCornerRadius(d(PANEL_RADIUS - 1F));
        this.panelFx.setAlpha(opacity);
        addPanelFx(view, panelFx);

        this.wave = new TabWaveView(ctx);
        this.wave.setCornerRadius(d(PANEL_RADIUS - 1F));
        this.wave.setAlpha(opacity);
        addPanelFx(view, wave);

        this.glow = new CornerGlowView(ctx);
        this.glow.setAccent(accent);
        this.glow.setCornerRadius(d(PANEL_RADIUS - 1F));
        addPanelFx(view, glow);

        // One hover owner for the panel: children fire HOVER_EXIT on the parent while the cursor
        // is still inside, so only a real exit (coordinates outside the panel) switches it off.
        view.setOnHoverListener((v, event) -> {
            boolean exit = event.getActionMasked()
                    == icyllis.modernui.view.MotionEvent.ACTION_HOVER_EXIT;
            if (exit && event.getX() >= 0F && event.getY() >= 0F
                    && event.getX() <= d(PANEL_W) && event.getY() <= d(PANEL_H)) {
                return false;
            }
            if (glow != null) {
                glow.setHovered(!exit);
            }
            return false;
        });

        this.entrance = true;
        buildHeader(view);
        buildPreview(view);

        this.rail = new AbsoluteLayout(ctx);
        view.addView(rail, new AbsoluteLayout.LayoutParams(d(RAIL_W), d(RAIL_H * 7 + RAIL_GAP * 6),
                d(RAIL_X), d(RAIL_Y)));
        buildRail();

        this.center = new AbsoluteLayout(ctx);
        // Mouse wheel over the card grid flips pages; wheel over the 3D preview still zooms it.
        this.center.setOnGenericMotionListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_SCROLL) {
                float delta = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
                if (Math.abs(delta) > 0.01F) {
                    long now = System.currentTimeMillis();
                    if (now - lastPageWheelAt < 130L) {
                        return true;
                    }
                    lastPageWheelAt = now;
                    List<Item> items = itemsFor(CATEGORIES[categoryIndex]);
                    int totalPages = Math.max(1, (items.size() + PAGE_SIZE - 1) / PAGE_SIZE);
                    if (totalPages > 1) {
                        click();
                        turnPage(delta < 0F ? 1 : -1, totalPages);
                    }
                    return true;
                }
            }
            return false;
        });
        view.addView(center, new AbsoluteLayout.LayoutParams(d(CARD_W * 3 + CARD_GAP * 2),
                d(CONTENT_H), d(CENTER_X), d(CONTENT_Y)));

        ensureSelection();
        buildCenter();
        this.entrance = false;
        syncTune();
        return view;
    }

    /** Adds a full-panel, rounded effect layer right above the panel fill. */
    private void addPanelFx(AbsoluteLayout panel, View layer) {
        panel.addView(layer, new AbsoluteLayout.LayoutParams(d(PANEL_W) - d(2F), d(PANEL_H) - d(2F),
                d(1F), d(1F)));
    }

    private void buildHeader(AbsoluteLayout panel) {
        ImageDrawable logo = CosmeticsDesign.image("/assets/coint_cosmetics/textures/gui/logo.png");
        if (logo != null) {
            ImageView image = new ImageView(ctx);
            image.setImageDrawable(logo);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            panel.addView(image, at(91F, 91F, 22F, 3F));
        }

        // Same header geometry as the COINT UI artboard (logo 91 @ 22,3; text at 126/28 and 127/46).
        panel.addView(CosmeticsDesign.text(ctx, tr("coint_cosmetics.menu.title"), 23.6F * s,
                CosmeticsDesign.WHITE, CosmeticsDesign.title()), at(360F, 24F, 126F, 28F));
        panel.addView(CosmeticsDesign.text(ctx, tr("coint_cosmetics.menu.subtitle"), 20F * s,
                CosmeticsDesign.DIM, CosmeticsDesign.alumni()), at(430F, 26F, 127F, 48F));

        AbsoluteLayout close = new AbsoluteLayout(ctx);
        GradientDrawable closeBg = CosmeticsDesign.solid(CosmeticsDesign.BUTTON_FILL, d(10F));
        closeBg.setStroke(Math.max(1, d(2F)), CosmeticsDesign.BUTTON_EDGE);
        close.setBackground(closeBg);
        hoverBorder(close, closeBg, CosmeticsDesign.BUTTON_EDGE,
                CosmeticsDesign.HOVER_EDGE, 2F, 2F);
        close.setOnClickListener(v -> {
            click();
            close();
        });
        ImageDrawable x = CosmeticsDesign.image("/assets/coint_cosmetics/textures/gui/icons/ui_close.png");
        if (x != null) {
            ImageView icon = new ImageView(ctx);
            icon.setImageDrawable(x);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            close.addView(icon, at(16F, 16F, 12F, 12F));
        }
        panel.addView(close, at(40F, 40F, PANEL_W - 64F, HEADER_Y));

        // Pagination controls for categories with more than one page (3x2 cards per page).
        this.pager = new AbsoluteLayout(ctx);
        panel.addView(pager, at(148F, 36F, PANEL_W - 64F - 16F - 148F, HEADER_Y + 2F));
    }

    private void buildRail() {
        rail.removeAllViews();
        for (int i = 0; i < CATEGORIES.length; i++) {
            final int index = i;
            CosmeticCategory category = CATEGORIES[i];
            boolean active = i == categoryIndex;
            float y = i * (RAIL_H + RAIL_GAP);

            AbsoluteLayout row = new AbsoluteLayout(ctx);
            GradientDrawable bg;
            int idleEdge;
            int hoverEdge;
            if (active) {
                // handoff p.1: solid #175CFF, no gradient
                bg = CosmeticsDesign.solid(CosmeticsDesign.TAB_ACTIVE, d(10F));
                idleEdge = CosmeticsDesign.TAB_ACTIVE;
                hoverEdge = CosmeticsDesign.TAB_ACTIVE_HOVER_EDGE;
            } else {
                bg = CosmeticsDesign.solid(CosmeticsDesign.TAB_IDLE_FILL, d(10F));
                idleEdge = CosmeticsDesign.TAB_IDLE_EDGE;
                hoverEdge = CosmeticsDesign.HOVER_EDGE;
            }
            bg.setStroke(Math.max(1, d(2F)), idleEdge);
            row.setBackground(bg);
            hoverBorder(row, bg, idleEdge, hoverEdge, 2F, 2F);
            row.setOnClickListener(v -> {
                click();
                categoryIndex = index;
                page = 0;
                settingsOpen = false;
                selected = null;
                // accent + ink bloom for the new category (DESIGN_SYSTEM §6, TabWaveView)
                this.accent = CosmeticsDesign.accentFor(category);
                if (ambient != null) {
                    ambient.setAccent(accent);
                }
                if (glow != null) {
                    glow.setAccent(accent);
                }
                if (wave != null) {
                    wave.start(d(RAIL_X + RAIL_W / 2F), d(RAIL_Y + y + RAIL_H / 2F), accent);
                }
                // No entrance cascade on tab switches: the whole window used to slide/drop again
                // on every click. The cascade is a one-shot effect for opening the menu.
                this.entrance = false;
                buildRail();
                ensureSelection();
                buildCenter();
            });

            ImageDrawable icon = CosmeticsDesign.image(
                    "/assets/coint_cosmetics/textures/gui/icons/" + category.id() + ".png");
            if (icon != null) {
                ImageView image = new ImageView(ctx);
                image.setImageDrawable(icon);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                row.addView(image, at(30F, 30F, 14F, 21F));
            }
            row.addView(CosmeticsDesign.text(ctx, tr(category.displayNameKey()), 22F * s,
                    active ? CosmeticsDesign.WHITE : CosmeticsDesign.TEXT, CosmeticsDesign.alumni()),
                    at(130F, RAIL_H, 52F, 0F));

            rail.addView(row, at(RAIL_W, RAIL_H, 0F, y));
            if (entrance) {
                MuiAnim.staggerIn(row, i, d(10F));
            }
        }
    }

    private void buildCenter() {
        if (center == null) {
            return;
        }
        center.removeAllViews();

        List<Item> items = itemsFor(CATEGORIES[categoryIndex]);
        int slide = pendingPageSlide;
        pendingPageSlide = 0;
        int totalPages = Math.max(1, (items.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (page < 0) page = 0;
        if (page >= totalPages) page = totalPages - 1;
        int start = page * PAGE_SIZE;
        int pageCount = Math.min(PAGE_SIZE, Math.max(0, items.size() - start));
        if (items.isEmpty()) {
            TextView empty = CosmeticsDesign.text(ctx, tr("coint_cosmetics.menu.empty"), 24F * s,
                    CosmeticsDesign.MUTED, CosmeticsDesign.alumni());
            empty.setGravity(Gravity.CENTER);
            center.addView(empty, at(CARD_W * 3 + CARD_GAP * 2, CARD_H * 2, 0F, 0F));
        } else if (pageCount > 0) {
            boolean selectedVisible = false;
            for (int i = start; i < start + pageCount; i++) {
                if (items.get(i) == selected) {
                    selectedVisible = true;
                    break;
                }
            }
            if (!selectedVisible) {
                selected = items.get(start);
                settingsOpen = false;
                previewStack = previewOf(selected);
            }
        }
        for (int slot = 0; slot < pageCount; slot++) {
            Item item = items.get(start + slot);
            int col = slot % 3;
            int row = slot / 3;
            AbsoluteLayout card = buildCard(item, item == selected);
            center.addView(card,
                    at(CARD_W, CARD_H, col * (CARD_W + CARD_GAP), row * (CARD_H + CARD_GAP)));
            if (entrance) {
                MuiAnim.staggerIn(card, slot + 1, d(12F));
            } else if (slide != 0) {
                MuiAnim.pageIn(card, slot, slide * d(34F));
            }
        }
        updatePager(page, totalPages, slide);

        float detailY = CARD_H * 2 + CARD_GAP + 10F;
        this.detail = new AbsoluteLayout(ctx);
        center.addView(detail, at(CARD_W * 3 + CARD_GAP * 2, DETAIL_H, 0F, detailY));
        buildDetail();
        if (entrance) {
            MuiAnim.staggerIn(detail, 7, d(12F));
        } else if (slide != 0) {
            MuiAnim.pageIn(detail, Math.min(pageCount, 3), slide * d(24F));
        }
        syncTune();
    }

    private void updatePager(int currentPage, int totalPages, int slide) {
        if (pager == null) {
            return;
        }
        pager.removeAllViews();
        if (totalPages <= 1) {
            pager.setVisibility(View.GONE);
            return;
        }
        pager.setVisibility(View.VISIBLE);
        AbsoluteLayout prev = roundButton("ui_prev");
        prev.setTooltipText("Предыдущая страница");
        prev.setOnClickListener(v -> {
            click();
            turnPage(-1, totalPages);
        });
        pager.addView(prev, at(34F, 34F, 0F, 1F));
        TextView label = CosmeticsDesign.text(ctx, (currentPage + 1) + " / " + totalPages,
                17F * s, CosmeticsDesign.TEXT, CosmeticsDesign.alumniBold());
        label.setGravity(Gravity.CENTER);
        pager.addView(label, at(68F, 34F, 40F, 1F));
        if (slide != 0) {
            MuiAnim.pageIn(label, 0, slide * d(12F));
        }
        AbsoluteLayout next = roundButton("ui_next");
        next.setTooltipText("Следующая страница");
        next.setOnClickListener(v -> {
            click();
            turnPage(1, totalPages);
        });
        pager.addView(next, at(34F, 34F, 114F, 1F));
    }

    private void turnPage(int delta, int totalPages) {
        if (totalPages <= 1) {
            return;
        }
        int newPage = (page + delta + totalPages) % totalPages;
        if (newPage == page) {
            return;
        }
        page = newPage;
        pendingPageSlide = delta > 0 ? 1 : -1;
        List<Item> items = itemsFor(CATEGORIES[categoryIndex]);
        int start = page * PAGE_SIZE;
        if (start < items.size()) {
            selected = items.get(start);
            settingsOpen = false;
            previewStack = previewOf(selected);
        }
        buildCenter();
    }

    private AbsoluteLayout buildCard(Item item, boolean active) {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        boolean canUse = canUse(item);
        // Available cards (the player can equip them now) get a green rim; locked cards keep the
        // neutral card edge and show the lock badge instead.
        int idleEdge = active ? accent
                : canUse ? CosmeticsDesign.CARD_AVAILABLE_EDGE : CosmeticsDesign.CARD_EDGE;
        GradientDrawable bg = CosmeticsDesign.card(d(14F), d(2F), idleEdge);
        if (active) {
            bg.setStroke(Math.max(1, d(2F)), accent);
        }
        card.setBackground(bg);
        // One hover owner for the whole card (handoff p.5): only the border changes.
        hoverBorder(card, bg, idleEdge,
                active ? CosmeticsDesign.TAB_ACTIVE_HOVER_EDGE : CosmeticsDesign.HOVER_EDGE, 2F, 2F);

        // Equipped card keeps a soft breathing rim (DESIGN_SYSTEM §6, PulseGlowView).
        if (isEquipped(item)) {
            PulseGlowView pulse = new PulseGlowView(ctx, accent, d(14F), d(14F));
            card.addView(pulse, at(CARD_W, CARD_H, 0F, 0F));
        }

        card.setOnClickListener(v -> {
            click();
            selected = item;
            settingsOpen = false;
            previewStack = previewOf(item);
            buildCenter();
        });

        String id = itemId(item);
        ImageDrawable art = CosmeticsDesign.image(
                "/assets/coint_cosmetics/textures/gui/cards/" + id + ".png");
        if (art != null) {
            ImageView image = new ImageView(ctx);
            image.setImageDrawable(art);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            card.addView(image, at(CARD_W - 20F, CARD_H - 46F, 10F, 6F));
            if (isDonate(item)) {
                card.addView(new CardSparklesView(ctx), at(CARD_W - 20F, CARD_H - 46F, 10F, 6F));
            }
        }

        TextView name = CosmeticsDesign.text(ctx, cardName(item), 16F * s,
                canUse ? CosmeticsDesign.TEXT : CosmeticsDesign.MUTED, CosmeticsDesign.alumni());
        name.setGravity(Gravity.CENTER);
        // Rendered on top of the card art: two lines are allowed to overlap the wings a bit
        // rather than being clipped by a one-line strip under the picture.
        name.setMaxLines(2);
        card.addView(name, at(CARD_W - 10F, 46F, 5F, CARD_H - 50F));

        if (isEquipped(item)) {
            addBadge(card, "card_check");
        } else if (!canUse) {
            addBadge(card, "card_lock");
        }
        return card;
    }

    /** Donate cosmetics get the golden-glow card art and code-animated sparkles. */
    private static boolean isDonate(Item item) {
        return item instanceof CosmeticItem cosmetic && cosmetic.rarity() == CosmeticRarity.DONATE;
    }

    private void addBadge(AbsoluteLayout card, String icon) {
        ImageDrawable art = CosmeticsDesign.image(
                "/assets/coint_cosmetics/textures/gui/icons/" + icon + ".png");
        if (art == null) {
            return;
        }
        ImageView image = new ImageView(ctx);
        image.setImageDrawable(art);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        card.addView(image, at(29F, 29F, CARD_W - 35F, 6F));
    }

    private void buildDetail() {
        detail.removeAllViews();
        if (tooltip != null) {
            tooltip.hide();
        }
        if (selected == null) {
            return;
        }

        detail.setBackground(CosmeticsDesign.card(d(14F), d(1F), CosmeticsDesign.CARD_EDGE));
        if (settingsOpen) {
            buildSettings();
            return;
        }

        List<View> hoverTargets = new ArrayList<>();

        ImageDrawable art = CosmeticsDesign.image(
                "/assets/coint_cosmetics/textures/gui/cards/" + itemId(selected) + ".png");
        ImageView artView = null;
        if (art != null) {
            artView = new ImageView(ctx);
            artView.setImageDrawable(art);
            artView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            detail.addView(artView, at(76F, 76F, 16F, 14F));
            if (isDonate(selected)) {
                detail.addView(new CardSparklesView(ctx), at(76F, 76F, 16F, 14F));
            }
            hoverTargets.add(artView);
        }

        TextView detailName = CosmeticsDesign.text(ctx, itemName(selected), 24F * s,
                CosmeticsDesign.WHITE, CosmeticsDesign.alumniBold());
        detailName.setSingleLine(true);
        detailName.setEllipsize(icyllis.modernui.text.TextUtils.TruncateAt.END);
        detail.addView(detailName, at(360F, 26F, 104F, 18F));
        hoverTargets.add(detailName);

        CosmeticRarity rarity = selected instanceof CosmeticItem cosmetic
                ? cosmetic.rarity() : CosmeticRarity.FREE;
        String label = tr("coint_cosmetics.rarity." + rarity.name().toLowerCase(Locale.ROOT));
        TextView pill = CosmeticsDesign.text(ctx, label, 13F * s, CosmeticsDesign.WHITE,
                CosmeticsDesign.alumniBold());
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(pillBackground(rarity));
        float pillW = Math.max(76F, label.length() * 10.5F + 24F);
        detail.addView(pill, at(pillW, 26F, 104F, 54F));
        hoverTargets.add(pill);

        // Second row, right side: palette swatches for multi-colour cosmetics, otherwise the
        // cosmetic slot. Keeps the row spanning the full card instead of leaving a dead half.
        float rightEdge = CARD_W * 3 + CARD_GAP * 2 - 16F;
        if (selected instanceof PaletteCosmetic palette && palette.palette().size() > 1) {
            String current = previewVariantId();
            if (palette.variantsAsButtons()) {
                // Seat selector (pets): text buttons "Левое плечо | Голова | Правое плечо"
                // instead of colour dots; the label stays on one line.
                float labelX = 192F;
                float labelW = 54F;
                TextView seatLabel = CosmeticsDesign.text(ctx, tr(palette.menuLabelKey()),
                        13F * s, CosmeticsDesign.MUTED, CosmeticsDesign.alumni());
                seatLabel.setSingleLine(true);
                seatLabel.setGravity(Gravity.CENTER_VERTICAL);
                detail.addView(seatLabel, at(labelW, 28F, labelX, 54F));

                int count = palette.palette().size();
                float gap = 6F;
                float btnX = labelX + labelW + 8F;
                float btnW = (rightEdge - btnX - gap * (count - 1)) / count;
                float x = btnX;
                for (PaletteCosmetic.Variant variant : palette.palette()) {
                    boolean active = variant.id().equals(current);
                    AbsoluteLayout chip = seatButton(tr(variant.nameKey()), btnW, 28F, active);
                    chip.setOnClickListener(v -> {
                        click();
                        chooseVariant(palette, variant);
                    });
                    detail.addView(chip, at(btnW, 28F, x, 54F));
                    hoverTargets.add(chip);
                    x += btnW + gap;
                }
            } else {
                int count = palette.palette().size();
                float dotsW = count * 28F - 6F;
                float dotX = rightEdge - dotsW;
                float labelX = dotX - 54F;
                TextView colorLabel = CosmeticsDesign.text(ctx, tr(palette.menuLabelKey()),
                        13F * s, CosmeticsDesign.MUTED, CosmeticsDesign.alumni());
                colorLabel.setSingleLine(true);
                detail.addView(colorLabel, at(46F, 26F, labelX, 54F));
                float x = dotX;
                for (PaletteCosmetic.Variant variant : palette.palette()) {
                    boolean active = variant.id().equals(current);
                    View dot = new View(ctx);
                    GradientDrawable dotBg = CosmeticsDesign.solid(variant.swatch(), d(11F));
                    dotBg.setStroke(Math.max(1, d(active ? 3F : 2F)),
                            active ? CosmeticsDesign.WHITE : CosmeticsDesign.CARD_EDGE);
                    dot.setBackground(dotBg);
                    dot.setClickable(true);
                    dot.setTooltipText(tr(variant.nameKey()));
                    dot.setOnClickListener(v -> {
                        click();
                        chooseVariant(palette, variant);
                    });
                    detail.addView(dot, at(22F, 22F, x, 56F));
                    hoverTargets.add(dot);
                    x += 28F;
                }
            }
        } else if (selected instanceof CosmeticItem cosmetic) {
            TextView slot = CosmeticsDesign.text(ctx,
                    tr("coint_cosmetics.menu.slot") + "  ·  "
                            + tr(cosmetic.category().displayNameKey()),
                    14F * s, CosmeticsDesign.MUTED, CosmeticsDesign.alumni());
            slot.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            detail.addView(slot, at(190F, 26F, rightEdge - 190F, 54F));
            hoverTargets.add(slot);
        }

        // The description lives in a styled hover card instead of the panel body: the panel keeps
        // only the name, the rarity badge, the palette and the settings gear (when one exists).
        String description = itemDesc(selected);
        if (!description.isEmpty() && tooltip != null) {
            String title = itemName(selected);
            View.OnHoverListener hover = (v, event) -> {
                boolean exit = event.getActionMasked()
                        == icyllis.modernui.view.MotionEvent.ACTION_HOVER_EXIT;
                // All targets are direct children of the detail card, so their local coords can be
                // shifted into card space. Moving between children fires EXIT while still inside.
                float x = v.getX() + event.getX();
                float y = v.getY() + event.getY();
                boolean inside = x >= 0F && y >= 0F
                        && x <= detail.getWidth() && y <= detail.getHeight();
                if (exit) {
                    if (inside) {
                        return false;
                    }
                    tooltip.hide();
                } else {
                    tooltip.show(title, description);
                }
                return false;
            };
            detail.setOnHoverListener(hover);
            for (View target : hoverTargets) {
                target.setOnHoverListener(hover);
            }
        }

        boolean equipped = isEquipped(selected);
        boolean canUse = canUse(selected);
        float detailW = CARD_W * 3 + CARD_GAP * 2;
        float btnGap = 10F;
        float btnW = (detailW - 32F - btnGap * 2F) / 3F;
        float btnX = (detailW - (btnW * 3F + btnGap * 2F)) / 2F;

        // Gear: settings for equipped cosmetics that expose them (aura speed, wing trail).
        if (equipped && selected instanceof CosmeticItem cosmetic && cosmetic.hasSettings()) {
            AbsoluteLayout gear = roundButton("ui_gear");
            gear.setOnClickListener(v -> {
                click();
                settingsOpen = true;
                buildDetail();
            });
            detail.addView(gear, at(32F, 32F, CARD_W * 3 + CARD_GAP * 2 - 44F, 10F));
        }

        String primaryLabel = equipped ? tr("coint_cosmetics.menu.equipped_label")
                : canUse ? tr("coint_cosmetics.menu.equip") : tr("coint_cosmetics.menu.buy");
        // Exactly one shimmer CTA per screen: equip (blue) or buy (gold, premium).
        View primary;
        if (equipped) {
            primary = action(primaryLabel, btnW, BTN_H, true);
        } else {
            primary = cta(primaryLabel, btnW, BTN_H, !canUse);
        }
        primary.setOnClickListener(v -> {
            click();
            if (equipped) {
                return;
            }
            if (canUse) {
                try {
                    CosmeticNetwork.sendSelectCosmeticFromClient(
                            new C2SSelectCosmeticPacket(itemId(selected), previewVariantId()));
                } catch (Throwable t) {
                    com.coint.ui.CointUiMod.LOGGER.warn("[COS] send select failed: {}", t.toString());
                }
            } else {
                openShop();
            }
            refreshLater();
        });
        detail.addView(primary, at(btnW, BTN_H, btnX, DETAIL_H - BTN_H - 8F));

        AbsoluteLayout secondary = action(tr("coint_cosmetics.menu.unequip"), btnW, BTN_H, !equipped);
        secondary.setOnClickListener(v -> {
            click();
            if (!equipped || !(selected instanceof CosmeticItem cosmetic)) {
                return;
            }
            try {
                CosmeticNetwork.requestUnequip(cosmetic.category());
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[COS] send unequip failed: {}", t.toString());
            }
            refreshLater();
        });
        detail.addView(secondary, at(btnW, BTN_H, btnX + btnW + btnGap, DETAIL_H - BTN_H - 8F));

        AbsoluteLayout reset = action(tr("coint_cosmetics.menu.reset"), btnW, BTN_H, false);
        reset.setOnClickListener(v -> {
            click();
            resetAll();
            refreshLater();
        });
        detail.addView(reset, at(btnW, BTN_H, btnX + 2F * (btnW + btnGap), DETAIL_H - BTN_H - 8F));
    }

    private void buildSettings() {
        detail.removeAllViews();
        String id = itemId(selected);
        float setBtnW = (CARD_W * 3F + CARD_GAP * 2F - 32F - 24F) / 4F;

        detail.addView(CosmeticsDesign.text(ctx, tr("coint_cosmetics.settings.title"), 19F * s,
                CosmeticsDesign.WHITE, CosmeticsDesign.alumniBold()), at(320F, 26F, 16F, 10F));

        AbsoluteLayout back = action(tr("coint_cosmetics.menu.close"), 84F, 34F, false);
        back.setOnClickListener(v -> {
            click();
            settingsOpen = false;
            buildDetail();
        });
        detail.addView(back, at(84F, 34F, CARD_W * 3 + CARD_GAP * 2 - 96F, 10F));

        if (selected instanceof CosmeticItem auraItem
                && auraItem.category() == CosmeticCategory.AURA) {
            detail.addView(CosmeticsDesign.text(ctx, tr("coint_cosmetics.settings.aura_speed"), 16F * s,
                    CosmeticsDesign.MUTED, CosmeticsDesign.alumni()), at(280F, 24F, 16F, 52F));
            float current = com.coint.cosmetics.client.ClientCosmeticSettings.auraSpeed(id);
            float[] steps = {0.5F, 1.0F, 1.5F, 2.0F};
            for (int i = 0; i < steps.length; i++) {
                final float value = steps[i];
                boolean active = Math.abs(current - value) < 0.05F;
                AbsoluteLayout chip = active
                        ? accentButton(String.format(Locale.ROOT, "%.1fx", value), 76F, 34F)
                        : action(String.format(Locale.ROOT, "%.1fx", value), 76F, 34F, false);
                chip.setOnClickListener(v -> {
                    click();
                    com.coint.cosmetics.client.ClientCosmeticSettings.setAuraSpeed(id, value);
                    buildDetail();
                });
                detail.addView(chip, at(setBtnW, 34F, 16F + i * (setBtnW + 8F), 88F));
            }
        } else if (id.startsWith("winter_wings")) {
            detail.addView(CosmeticsDesign.text(ctx, tr("coint_cosmetics.settings.wing_trail"), 16F * s,
                    CosmeticsDesign.MUTED, CosmeticsDesign.alumni()), at(280F, 24F, 16F, 52F));
            boolean on = com.coint.cosmetics.client.ClientCosmeticSettings.wingTrail(id);
            AbsoluteLayout toggle = on
                    ? accentButton(tr("coint_cosmetics.settings.on"), 110F, 34F)
                    : action(tr("coint_cosmetics.settings.off"), 110F, 34F, false);
            toggle.setOnClickListener(v -> {
                click();
                com.coint.cosmetics.client.ClientCosmeticSettings.setWingTrail(id, !on);
                com.coint.cosmetics.network.CosmeticNetwork.sendTrail(id, !on);
                buildDetail();
            });
            detail.addView(toggle, at(200F, 34F, 16F, 88F));
        } else {
            detail.addView(CosmeticsDesign.text(ctx, tr("coint_cosmetics.settings.gear_hint"), 16F * s,
                    CosmeticsDesign.MUTED, CosmeticsDesign.alumni()), at(400F, 30F, 16F, 72F));
        }
    }

    private GradientDrawable pillBackground(CosmeticRarity rarity) {
        int top;
        int bottom;
        switch (rarity) {
            case STAFF -> {
                top = CosmeticsDesign.STAFF_TOP;
                bottom = CosmeticsDesign.STAFF_BOTTOM;
            }
            case DONATE -> {
                top = CosmeticsDesign.DONATE_TOP;
                bottom = CosmeticsDesign.DONATE_BOTTOM;
            }
            default -> {
                top = CosmeticsDesign.FREE_TOP;
                bottom = CosmeticsDesign.FREE_BOTTOM;
            }
        }
        GradientDrawable bg = CosmeticsDesign.gradient(top, bottom, d(12F));
        bg.setStroke(Math.max(1, d(1F)), 0x55FFFFFF);
        return bg;
    }

    /** Plain button (handoff p.2): solid fill + 2px border, hover changes the border only. */
    private AbsoluteLayout action(String label, float width, float height, boolean disabled) {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        int edge = disabled ? CosmeticsDesign.BUTTON_DISABLED_EDGE : CosmeticsDesign.BUTTON_EDGE;
        GradientDrawable bg = CosmeticsDesign.solid(
                disabled ? CosmeticsDesign.BUTTON_DISABLED_FILL : CosmeticsDesign.BUTTON_FILL, d(10F));
        bg.setStroke(Math.max(1, d(2F)), edge);
        view.setBackground(bg);
        TextView text = CosmeticsDesign.text(ctx, label, 17F * s,
                disabled ? CosmeticsDesign.MUTED : CosmeticsDesign.WHITE, CosmeticsDesign.alumniBold());
        text.setGravity(Gravity.CENTER);
        view.addView(text, at(width, height, 0F, 0F));
        if (!disabled) {
            hoverBorder(view, bg, edge, CosmeticsDesign.HOVER_EDGE, 2F, 2F);
        }
        return view;
    }

    /** Compact labelled seat chip (pet palette): active uses the tab accent fill. */
    private AbsoluteLayout seatButton(String label, float width, float height, boolean active) {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        GradientDrawable bg = CosmeticsDesign.solid(
                active ? CosmeticsDesign.TAB_ACTIVE : CosmeticsDesign.BUTTON_FILL, d(9F));
        int edge = active ? CosmeticsDesign.TAB_ACTIVE : CosmeticsDesign.BUTTON_EDGE;
        bg.setStroke(Math.max(1, d(2F)), edge);
        view.setBackground(bg);
        TextView text = CosmeticsDesign.text(ctx, label, 13F * s,
                active ? CosmeticsDesign.WHITE : CosmeticsDesign.MUTED,
                active ? CosmeticsDesign.alumniBold() : CosmeticsDesign.alumni());
        text.setSingleLine(true);
        text.setGravity(Gravity.CENTER);
        view.addView(text, at(width, height, 0F, 0F));
        hoverBorder(view, bg, edge,
                active ? CosmeticsDesign.TAB_ACTIVE_HOVER_EDGE : CosmeticsDesign.HOVER_EDGE, 2F, 2F);
        return view;
    }

    /** Selected state (active chip / toggle): solid #175CFF, hover only lightens the border. */
    private AbsoluteLayout accentButton(String label, float width, float height) {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        GradientDrawable bg = CosmeticsDesign.solid(CosmeticsDesign.TAB_ACTIVE, d(10F));
        bg.setStroke(Math.max(1, d(2F)), CosmeticsDesign.TAB_ACTIVE);
        view.setBackground(bg);
        TextView text = CosmeticsDesign.text(ctx, label, 17F * s,
                CosmeticsDesign.WHITE, CosmeticsDesign.alumniBold());
        text.setGravity(Gravity.CENTER);
        view.addView(text, at(width, height, 0F, 0F));
        hoverBorder(view, bg, CosmeticsDesign.TAB_ACTIVE,
                CosmeticsDesign.TAB_ACTIVE_HOVER_EDGE, 2F, 2F);
        return view;
    }

    /**
     * The single shimmering CTA of the screen (handoff p.3): the gradient and the moving band
     * live in {@link ShimmerView} and run at a true 45 degrees; the border overlay handles hover
     * without stopping the animation.
     */
    private FrameLayout cta(String label, float width, float height, boolean gold) {
        FrameLayout view = new FrameLayout(ctx);
        ShimmerView shimmer = gold
                ? ShimmerView.gold(ctx, d(BTN_RADIUS))
                : new ShimmerView(ctx, CosmeticsDesign.SHIMMER_BLUE,
                CosmeticsDesign.SHIMMER_BLUE_HIGHLIGHT, d(BTN_RADIUS));
        view.addView(shimmer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View border = new View(ctx);
        int idleEdge = gold ? CosmeticsDesign.GOLD : 0xFF4C8DFF;
        int hoverEdge = gold ? 0xFFFFE9AE : 0xFFC9E4FF;
        GradientDrawable bg = CosmeticsDesign.solid(0x00000000, d(BTN_RADIUS));
        bg.setStroke(Math.max(1, d(2F)), idleEdge);
        border.setBackground(bg);
        view.addView(border, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView text = CosmeticsDesign.text(ctx, label, 17F * s,
                gold ? 0xFF2A1B00 : CosmeticsDesign.WHITE, CosmeticsDesign.alumniBold());
        text.setGravity(Gravity.CENTER);
        view.addView(text, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        hoverBorder(view, bg, idleEdge, hoverEdge, 2F, 2F, shimmer, border, text);
        return view;
    }

    /**
     * Border-only hover (handoff p.2/p.5). Fill and alpha never change, otherwise the control
     * looks disabled. All targets share one listener, so there is a single hover writer.
     */
    private void hoverBorder(View owner, GradientDrawable bg, int idleColor, int hoverColor,
                             float idleWidth, float hoverWidth, View... alsoTargets) {
        View.OnHoverListener listener = (v, event) -> {
            boolean in = event.getActionMasked() != icyllis.modernui.view.MotionEvent.ACTION_HOVER_EXIT;
            bg.setStroke(Math.max(1, d(in ? hoverWidth : idleWidth)), in ? hoverColor : idleColor);
            owner.invalidate();
            return false;
        };
        owner.setOnHoverListener(listener);
        for (View extra : alsoTargets) {
            extra.setOnHoverListener(listener);
        }
    }

    private void buildPreview(AbsoluteLayout panel) {
        AbsoluteLayout frame = new AbsoluteLayout(ctx);
        frame.setBackground(CosmeticsDesign.card(d(14F), d(1F), CosmeticsDesign.CARD_EDGE));

        try {
            this.preview = new CosmeticPreviewSurface(ctx);
            frame.addView(preview, at(PREVIEW_W - 20F, PREVIEW_H - 90F, 10F, 10F));
        } catch (Throwable ignored) {
            // surface unavailable
        }

        try {
            this.gizmo = new PlacementGizmo(ctx);
            this.gizmo.setVisibility(View.GONE);
            frame.addView(gizmo, at(96F, 96F, 16F, 14F));
        } catch (Throwable ignored) {
            // gizmo is optional
        }

        if (tuneMode) {
            this.tuneCoords = CosmeticsDesign.text(ctx, "", 16F * s, 0xFFFFB066,
                    CosmeticsDesign.alumniBold());
            frame.addView(tuneCoords, at(230F, 24F, 118F, 14F));

            AbsoluteLayout undo = action("UNDO", 96F, 28F, false);
            undo.setOnClickListener(v -> {
                click();
                if (TuneHistory.undo()) {
                    updateTuneCoords();
                    if (preview != null) {
                        preview.invalidate();
                    }
                }
            });
            frame.addView(undo, at(96F, 26F, 16F, 116F));
            startTunerTicker();
        }

        TextView hint = CosmeticsDesign.text(ctx, tr("coint_cosmetics.menu.preview_hint"), 18F * s,
                CosmeticsDesign.MUTED, CosmeticsDesign.alumni());
        hint.setGravity(Gravity.CENTER);
        frame.addView(hint, at(PREVIEW_W - 110F, 24F, 55F, PREVIEW_H - 40F));

        AbsoluteLayout front = roundButton("ui_rotate_ccw");
        front.setTooltipText(tr("coint_cosmetics.menu.front_view"));
        front.setOnClickListener(v -> {
            click();
            if (preview != null) {
                preview.setBack(false);
            }
        });
        frame.addView(front, at(36F, 36F, 10F, PREVIEW_H - 46F));

        AbsoluteLayout back = roundButton("ui_rotate");
        back.setTooltipText(tr("coint_cosmetics.menu.back_view"));
        back.setOnClickListener(v -> {
            click();
            if (preview != null) {
                preview.setBack(true);
            }
        });
        frame.addView(back, at(36F, 36F, PREVIEW_W - 46F, PREVIEW_H - 46F));

        panel.addView(frame, at(PREVIEW_W, PREVIEW_H, PREVIEW_X, CONTENT_Y));
        if (entrance) {
            MuiAnim.staggerIn(frame, 6, d(12F));
        }
    }

    private AbsoluteLayout roundButton(String iconName) {
        AbsoluteLayout view = new AbsoluteLayout(ctx);
        GradientDrawable bg = CosmeticsDesign.solid(CosmeticsDesign.BUTTON_FILL, d(10F));
        bg.setStroke(Math.max(1, d(2F)), CosmeticsDesign.BUTTON_EDGE);
        view.setBackground(bg);
        hoverBorder(view, bg, CosmeticsDesign.BUTTON_EDGE, CosmeticsDesign.HOVER_EDGE, 2F, 2F);
        ImageDrawable icon = CosmeticsDesign.image(
                "/assets/coint_cosmetics/textures/gui/icons/" + iconName + ".png");
        if (icon != null) {
            ImageView image = new ImageView(ctx);
            image.setImageDrawable(icon);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            view.addView(image, at(20F, 20F, 8F, 8F));
        }
        return view;
    }

    /* --------------------------------------------------------------- helpers */

    /** Live coordinate readout in the tuner (refreshed a few times per second). */
    private void startTunerTicker() {
        if (this.ticking) {
            return;
        }
        this.ticking = true;
        updateTuneCoords();
        if (root != null) {
            root.postDelayed(this::tickTuner, 200L);
        }
    }

    private void tickTuner() {
        if (!this.tuneMode || root == null || root.getParent() == null || tuneCoords == null) {
            this.ticking = false;
            return;
        }
        updateTuneCoords();
        root.postDelayed(this::tickTuner, 200L);
    }

    private void updateTuneCoords() {
        if (this.tuneCoords == null || selected == null) {
            return;
        }
        var p = com.coint.cosmetics.client.ClientOffsetOverrides.current(tuneKey(selected));
        this.tuneCoords.setText(String.format(Locale.ROOT, "x %.3f   y %.3f   z %.3f",
                p.offsetX(), p.offsetY(), p.offsetZ()));
    }

    /** Placement key for the selected item, including the active variant for palette pets. */
    private String tuneKey(Item item) {
        String id = itemId(item);
        if (item instanceof PaletteCosmetic palette) {
            String variant = previewVariantId();
            if (variant.isEmpty()) {
                PaletteCosmetic.Variant def = palette.defaultVariant();
                variant = def == null ? "" : def.id();
            }
            return CosmeticPlacementKey.of(id, variant);
        }
        return id;
    }

    /** Keeps the gizmo pointed at the selected item (and active seat); visible in tuner mode. */
    private void syncTune() {
        if (selected == null) {
            return;
        }
        String id = itemId(selected);
        String key = tuneKey(selected);
        if (tuneMode) {
            com.coint.cosmetics.client.ClientOffsetOverrides.debugItem = key;
        }
        String debug = com.coint.cosmetics.client.ClientOffsetOverrides.debugItem;
        boolean show = tuneMode || key.equals(debug) || id.equals(debug);
        if (gizmo != null) {
            gizmo.setItem(key);
            gizmo.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    private void ensureSelection() {        List<Item> items = itemsFor(CATEGORIES[categoryIndex]);
        if (selected == null || !items.contains(selected)) {
            selected = items.isEmpty() ? null : items.get(0);
        }
        previewStack = selected == null ? ItemStack.EMPTY : previewOf(selected);
    }

    /**
     * Stack used for the 3D preview: the worn stack when the item is equipped (so the preview
     * shows its real colour), otherwise the item with the last palette variant picked.
     */
    private ItemStack previewOf(Item item) {
        if (!(item instanceof PaletteCosmetic palette)) {
            return new ItemStack(item);
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && item instanceof CosmeticItem cosmetic) {
            ItemStack worn = ClientCosmeticCache.get(mc.player.getUUID(), cosmetic.category());
            if (!worn.isEmpty() && worn.getItem() == item) {
                return worn.copyWithCount(1);
            }
        }
        ItemStack stack = new ItemStack(item);
        CosmeticVariants.setVariant(stack,
                com.coint.cosmetics.client.ClientCosmeticSettings.variant(itemId(item)));
        return stack;
    }

    /** Applies a palette variant to the preview and, when equipped, to the worn copy. */
    private void chooseVariant(PaletteCosmetic palette, PaletteCosmetic.Variant variant) {
        if (selected == null) {
            return;
        }
        String id = itemId(selected);
        com.coint.cosmetics.client.ClientCosmeticSettings.setVariant(id, variant.id());
        if (previewStack.isEmpty()) {
            previewStack = new ItemStack(selected);
        }
        CosmeticVariants.setVariant(previewStack, variant.id());
        if (isEquipped(selected)) {
            CosmeticNetwork.sendSelectCosmeticFromClient(new C2SSelectCosmeticPacket(id, variant.id()));
        }
        buildDetail();
        syncTune();
        updateTuneCoords();
    }

    /** Palette variant currently shown in the preview (empty string = default). */
    private String previewVariantId() {
        if (selected instanceof PaletteCosmetic palette && !previewStack.isEmpty()) {
            PaletteCosmetic.Variant variant = CosmeticVariants.variantOfStack(previewStack, palette);
            return variant == null ? "" : variant.id();
        }
        return "";
    }

    private List<Item> itemsFor(CosmeticCategory category) {
        List<Item> items = new ArrayList<>();
        for (Item item : CosmeticMod.allCosmetics()) {
            if (!(item instanceof CosmeticItem cosmetic)) {
                continue;
            }
            if (anchorFor(cosmetic.category()) != category) {
                continue;
            }
            if (cosmetic.rarity() == CosmeticRarity.STAFF
                    && (!canUse(item)
                    || !ClientMenuData.allowedMedals().contains(itemId(item)))) {
                continue;
            }
            if (cosmetic.hiddenFromMenu()) {
                continue;
            }
            items.add(item);
        }
        return items;
    }

    private static CosmeticCategory anchorFor(CosmeticCategory category) {
        return switch (category) {
            case MEDAL_ANCHOR, BODY_ANCHOR_1, BODY_ANCHOR_2, BODY_ANCHOR_3 -> CosmeticCategory.BODY;
            case HEAD_EXTRA, HEAD_FACE, HEAD_VISOR -> CosmeticCategory.HEAD;
            default -> category;
        };
    }

    private boolean canUse(Item item) {
        Set<String> usable = ClientMenuData.usable();
        if (usable != null) return usable.contains(itemId(item));
        // Before the server list arrives only free cosmetics are assumed available; donate and
        // staff items stay locked/buyable until confirmed instead of flashing "Equip".
        return item instanceof CosmeticItem cosmetic && cosmetic.rarity() == CosmeticRarity.FREE;
    }

    /** True only for the exact item in the slot (medals/visors share one category). */
    private boolean isEquipped(Item item) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(item instanceof CosmeticItem cosmetic)) {
            return false;
        }
        ItemStack worn = ClientCosmeticCache.get(mc.player.getUUID(), cosmetic.category());
        return !worn.isEmpty() && worn.getItem() == item;
    }

    private void resetAll() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        for (CosmeticCategory category : CosmeticCategory.values()) {
            if (!ClientCosmeticCache.get(mc.player.getUUID(), category).isEmpty()) {
                CosmeticNetwork.requestUnequip(category);
            }
        }
    }

    private void refreshLater() {
        try {
            // Only the card grid + detail depend on the equipped state; rebuilding the whole
            // panel (and the 3D preview surface) caused a visible 0.5 s hitch. No entrance
            // animation here: the grid must not replay the cascade after every equip click.
            root.postDelayed(() -> {
                if (center == null) {
                    return;
                }
                entrance = false;
                buildRail();
                buildCenter();
            }, 220L);
        } catch (Throwable ignored) {
            // no-op
        }
    }

    private void openShop() {
        try {
            // Cosmetics are shared between Normal and Expert, so the link has no mode param.
            net.minecraft.Util.getPlatform().openUri(
                    com.coint.ui.client.ShopLinks.cosmetics());
        } catch (Throwable ignored) {
            // no browser
        }
    }

    /** ModernUI screens close through the screen itself (calling setScreen off-thread crashes). */
    private void close() {
        if (tooltip != null) {
            tooltip.hide();
        }
        try {
            var current = Minecraft.getInstance().screen;
            if (current instanceof icyllis.modernui.mc.MuiScreen mui) {
                mui.onBackPressed();
                return;
            }
        } catch (Throwable ignored) {
            // fall through
        }
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null));
    }

    private static void click() {
        com.coint.cosmetics.client.UiSounds.click();
    }

    private static String itemId(Item item) {
        var key = ForgeRegistries.ITEMS.getKey(item);
        return key == null ? "" : key.getPath();
    }

    private static String tr(String key) {
        String value = Component.translatable(key).getString();
        return value.equals(key) ? key : value;
    }

    private static String itemName(Item item) {
        String key = "item." + CosmeticMod.MOD_ID + "." + itemId(item);
        String value = Component.translatable(key).getString();
        return value.equals(key) ? itemId(item) : value;
    }

    /** Short label for cards: an explicit {@code .card} lang key first, then "Медаль (Куратор)" -> "Куратор". */
    private static String cardName(Item item) {
        String key = "item." + CosmeticMod.MOD_ID + "." + itemId(item) + ".card";
        String custom = Component.translatable(key).getString();
        if (!custom.equals(key)) {
            return custom;
        }
        String name = itemName(item);
        int open = name.lastIndexOf('(');
        int close = name.lastIndexOf(')');
        if (open >= 0 && close > open) {
            return name.substring(open + 1, close).trim();
        }
        return name;
    }

    private static String itemDesc(Item item) {
        String key = "item." + CosmeticMod.MOD_ID + "." + itemId(item) + ".desc";
        String value = Component.translatable(key).getString();
        return value.equals(key) ? "" : value;
    }

    private int d(float design) {
        return Math.round(design * s);
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }
}
