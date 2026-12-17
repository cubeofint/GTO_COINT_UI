package com.coint.ui.client.mui;

import com.coint.economy.trade.TradeRegistry;
import com.coint.ui.client.ClientPrefs;
import com.coint.ui.client.ClientWallet;
import com.coint.ui.client.L10n;
import com.coint.ui.client.UiOpacity;
import com.coint.ui.client.UiSounds;
import com.coint.ui.client.WalletFormat;
import com.coint.ui.client.npc.NpcPortraitSurface;
import com.coint.ui.npc.NpcIngredient;
import com.coint.ui.npc.NpcKind;
import com.coint.ui.npc.NpcMenuData;
import com.coint.ui.npc.NpcQuests;
import com.coint.ui.network.BpNetwork;
import com.coint.ui.network.NpcNetwork;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import icyllis.modernui.animation.Animator;
import icyllis.modernui.animation.AnimatorListener;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.core.Context;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.drawable.GradientDrawable;
import icyllis.modernui.mc.MuiModApi;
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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Daily engineer board: five tall cards, three of them may be opened per MSK day.
 *
 * <p>All game rules live on the server. The client only animates the flip and sends the slot
 * index; the server decides which contract is behind the card and whether the player still has
 * picks left.</p>
 */
public final class NpcFragment extends Fragment {

    private static final float PANEL_W = 1160F;
    private static final float PANEL_H = 690F;

    private static final float ROW_X = 24F;
    private static final float ROW_W = PANEL_W - 48F;
    private static final float CARD_X = 24F;
    private static final float CARD_W = 214F;
    private static final float CARD_H = 420F;
    private static final float CARD_GAP = 10F;
    private static final float CARDS_Y = 100F;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int MUTED = 0xFF8FA4C8;
    private static final int DIM = 0xFFA9BEE2;
    private static final int GOLD = 0xFFFFD166;
    private static final int NAME = 0xFFFFE066;
    private static final int ORANGE = 0xFFFF8A3D;
    private static final int CYAN = 0xFF62D7FF;
    private static final int GREEN = 0xFF2FE18A;
    private static final int RED = 0xFFFF6B6B;
    private static final int LINE = 0x228FA4C8;

    private static NpcFragment CURRENT;

    private Context ctx;
    private FrameLayout root;
    private TooltipSurface tooltipSurface;
    private NpcMenuData data;
    private String busyQuest;
    private boolean revealBusy;
    private int flipSlot = -1;
    private boolean entrancePlayed;
    private float s = 1F;
    private boolean shopMode;
    private boolean repairMode;
    private java.util.Map<String,String> repair = java.util.Map.of();
    private String selected = "";
    private int quantity;
    private boolean confirming;
    private int shopQty = 1;
    private boolean shopBusy;
    private String shopMessage;
    private int shopMessageColor = GREEN;

    private final MuiModApi.OnWindowResizeListener resizeListener =
            (width, height, oldWidth, oldHeight) -> {
            var view = getView();
            if (view != null) view.post(this::rebuild);
            else MuiModApi.postToUiThread(this::rebuild);
        };

    public NpcFragment(NpcMenuData data) {
        this.data = data;
    }

    /** Called from the network handler: update the open window or open a new one. */
    public static void open(NpcMenuData data) {
        if (data == null) return;
        NpcFragment current = CURRENT;
        if (current != null && current.data != null
                && current.data.npcId().equalsIgnoreCase(data.npcId())) {
            MuiModApi.postToUiThread(() -> current.apply(data));
            return;
        }
        // Never pop the board open over another screen or after the player closed it.
        if (Minecraft.getInstance().screen != null) return;
        MuiDashboard.openNpc(data);
    }

    public void apply(NpcMenuData data) {
        NpcMenuData old = this.data;
        boolean claimed = false;
        if (old != null) {
            for (NpcMenuData.Entry entry : data.entries()) {
                if (!entry.done()) continue;
                NpcMenuData.Entry before = old.entries().stream()
                        .filter(e -> e.slot() == entry.slot())
                        .findFirst().orElse(null);
                if (before != null && !before.done()) {
                    claimed = true;
                    break;
                }
            }
        }
        this.data = data;
        this.busyQuest = null;
        this.revealBusy = false;
        this.flipSlot = findNewReveal(old, data);
        if (this.flipSlot >= 0) UiSounds.reward();
        if (claimed) UiSounds.questComplete();
        if (root != null) rebuild();
    }

    private int findNewReveal(NpcMenuData old, NpcMenuData next) {
        if (old == null || next == null) return -1;
        for (NpcMenuData.Entry entry : next.entries()) {
            if (!entry.revealed()) continue;
            NpcMenuData.Entry before = old.entries().stream()
                    .filter(e -> e.slot() == entry.slot())
                    .findFirst().orElse(null);
            if (before == null || !before.revealed()) return entry.slot();
        }
        return -1;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, DataSet savedInstanceState) {
        this.ctx = requireContext();
        this.root = new FrameLayout(ctx);
        rebuild();
        return root;
    }

    @Override
    public void onStart() {
        super.onStart();
        CURRENT = this;
        MuiModApi.addOnWindowResizeListener(resizeListener);
        if (kind() == NpcKind.ENGINEER) {
            BpNetwork.sendToServer(new BpNetwork.WalletRequestPacket());
        }
    }

    @Override
    public void onStop() {
        if (CURRENT == this) CURRENT = null;
        MuiModApi.removeOnWindowResizeListener(resizeListener);
        if (tooltipSurface != null) tooltipSurface.setStack(ItemStack.EMPTY);
        regrabMouse(Minecraft.getInstance());
        super.onStop();
    }

    /** ModernUI screens can leave the cursor ungrabbed after closing; take it back next tick. */
    private static void regrabMouse(Minecraft mc) {
        mc.execute(() -> {
            if (mc.screen == null) mc.mouseHandler.grabMouse();
        });
    }

    private void rebuild() {
        if (root == null || ctx == null || data == null) return;
        root.removeAllViews();

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int vw = dm.widthPixels;
        int vh = dm.heightPixels;
        if (vw <= 0 || vh <= 0) {
            vw = Minecraft.getInstance().getWindow().getWidth();
            vh = Minecraft.getInstance().getWindow().getHeight();
        }
        float base = Math.min(vw * 0.68F / PANEL_W, vh * 0.68F / PANEL_H);
        float max = Math.min(vw * 0.70F / PANEL_W, vh * 0.70F / PANEL_H);
        this.s = Math.min(base * ClientPrefs.uiScale(), max);
        if (this.s <= 0F) this.s = 1F;

        root.setBackground(MuiUi.solid(0x8C03070C, 0F));
        root.setOnClickListener(v -> closeScreen());

        AbsoluteLayout panel = new AbsoluteLayout(ctx);
        panel.setClickable(true);
        panel.setOnClickListener(v -> { });
        panel.setBackground(MuiUi.card(d(18), d(1)));
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(d(PANEL_W), d(PANEL_H));
        panelParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        panelParams.rightMargin = d(24F);
        root.addView(panel, panelParams);

        buildLeftPreview(vw, vh);

        buildHeader(panel);
        if (kind() == NpcKind.ENGINEER && repairMode) {
            buildRepair(panel);
        } else if (kind() == NpcKind.ENGINEER && shopMode) {
            buildShop(panel);
        } else {
            for (NpcMenuData.Entry entry : data.entries()) {
                if (entry.slot() >= 0 && entry.slot() < 5) buildCard(panel, entry);
            }
            buildFooter(panel);
        }
        entrancePlayed = true;

        if (tooltipSurface == null) tooltipSurface = new TooltipSurface(ctx);
        if (tooltipSurface.getParent() instanceof ViewGroup oldParent) {
            oldParent.removeView(tooltipSurface);
        }
        tooltipSurface.setStack(ItemStack.EMPTY);
        tooltipSurface.setUiScale(s);
        root.addView(tooltipSurface, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        float opacity = ClientPrefs.menuOpacity();
        if (opacity < 0.999F) UiOpacity.apply(panel, opacity);
    }

    private void buildLeftPreview(int vw, int vh) {
        int panelLeft = vw - d(PANEL_W) - d(24F);
        int leftW = Math.max(d(200F), panelLeft - d(16F));
        int leftH = Math.round(Math.min(vh - d(40F), vh * 0.82F));
        int leftTop = Math.max(0, (vh - leftH) / 2);

        AbsoluteLayout left = new AbsoluteLayout(ctx);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(leftW, leftH);
        lp.gravity = Gravity.START | Gravity.TOP;
        lp.leftMargin = d(10F);
        lp.topMargin = leftTop;
        root.addView(left, lp);

        AbsoluteLayout plate = new AbsoluteLayout(ctx);
        plate.setBackground(MuiUi.solid(0x99000000, d(10)));
        int plateW = Math.min(d(280F), Math.max(d(180F), leftW - d(16F)));
        int plateX = Math.max(0, (leftW - plateW) / 2);
        left.addView(plate, new AbsoluteLayout.LayoutParams(plateW, d(64F), plateX, d(28F)));

        NpcKind kind = kind();
        String nameText = kind.matches(data.npcId()) ? L10n.tr(kind.nameKey()) : data.npcId();
        TextView name = MuiUi.text(ctx, nameText,
                fs(26F), kind.nameColor(), MuiUi.alumniBold());
        name.setGravity(Gravity.CENTER);
        plate.addView(name, new AbsoluteLayout.LayoutParams(plateW, d(32F), 0, d(4F)));

        TextView subtitle = MuiUi.text(ctx, L10n.tr(kind.subtitleKey()),
                fs(16F), kind.accent(), MuiUi.alumniBold());
        subtitle.setGravity(Gravity.CENTER);
        plate.addView(subtitle, new AbsoluteLayout.LayoutParams(plateW, d(22F), 0, d(36F)));

        NpcPortraitSurface surface = new NpcPortraitSurface(ctx, data.npcId());
        left.addView(surface, new AbsoluteLayout.LayoutParams(
                leftW, Math.max(1, leftH - d(72F)), 0, d(72F)));
    }

    private void buildHeader(AbsoluteLayout panel) {
        NpcKind kind = kind();
        label(panel, L10n.tr(kind.subtitleKey()), 20F, kind.accent(), MuiUi.alumniBold(),
                24F, 20F, 340F, 30F);

        if (kind == NpcKind.ENGINEER) {
            buildTab(panel, L10n.tr("coint_ui.npc.tab.contracts"), 392F, 124F, !shopMode && !repairMode, () -> {
                if (shopMode || repairMode) {
                    repairMode = false;
                    shopMode = false;
                    shopBusy = false;
                    rebuild();
                }
            });
            buildTab(panel, L10n.tr("coint_ui.npc.tab.shop"), 524F, 124F, shopMode, () -> {
                if (!shopMode) {
                    repairMode = false;
                    shopMode = true;
                    shopMessage = null;
                    rebuild();
                    BpNetwork.sendToServer(new BpNetwork.WalletRequestPacket());
                }
            });
            buildTab(panel, "РЕМОНТ ВРАТ", 656F, 160F, repairMode, () -> {
                shopMode = false;
                shopBusy = false;
                repairMode = true;
                loadRepair(false);
            });
        }

        AbsoluteLayout chip = new AbsoluteLayout(ctx);
        GradientDrawable chipBg = MuiUi.solid(0x1A62D7FF, d(9));
        chipBg.setStroke(Math.max(1, d(1)), 0x5562D7FF);
        chip.setBackground(chipBg);
        TextView tier = MuiUi.text(ctx, L10n.tr("coint_ui.npc.menu.tier", data.tierName()),
                fs(15F), CYAN, MuiUi.alumniBold());
        tier.setGravity(Gravity.CENTER);
        chip.addView(tier, new AbsoluteLayout.LayoutParams(d(240F), d(36F), 0, 0));
        panel.addView(chip, at(240F, 36F, PANEL_W - 240F - 84F, 22F));

        TextView close = MuiUi.text(ctx, "X", fs(20F), MUTED, MuiUi.alumniBold());
        close.setGravity(Gravity.CENTER);
        close.setClickable(true);
        close.setOnClickListener(v -> closeScreen());
        panel.addView(close, at(36F, 36F, PANEL_W - 56F, 20F));

        View rule = new View(ctx);
        rule.setBackground(MuiUi.solid(LINE, 0F));
        panel.addView(rule, at(ROW_W, 1F, ROW_X, 88F));
    }

    private void buildTab(AbsoluteLayout parent, String text, float x, float w,
                          boolean active, Runnable click) {
        AbsoluteLayout tab = new AbsoluteLayout(ctx);
        GradientDrawable bg = active ? MuiUi.gradient(0xFF175CFF, 0xFF0847A1, d(9))
                : MuiUi.solid(0xFF0A1A33, d(9));
        bg.setStroke(Math.max(1, d(1)), active ? 0xFF8FC5FF : 0xFF1C3768);
        tab.setBackground(bg);
        TextView label = MuiUi.text(ctx, text, fs(15F), active ? WHITE : MUTED,
                MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        tab.addView(label, new AbsoluteLayout.LayoutParams(d(w), d(34F), 0, 0));
        tab.setClickable(true);
        tab.setOnClickListener(v -> {
            UiSounds.click();
            click.run();
        });
        parent.addView(tab, at(w, 34F, x, 23F));
    }

    private static boolean repairItem(String key) {
        return key.startsWith("gtceu:") || key.startsWith("gtocore:max_");
    }

    public static void repairReply(java.util.Map<String,String> values) {
        NpcFragment current = CURRENT;
        if (current == null) return;
        MuiModApi.postToUiThread(() -> {
            if (CURRENT != current || !current.repairMode) return;
            current.repair = values;
            current.confirming = false;
            current.selected = values.keySet().stream().filter(key -> repairItem(key) &&
                    !values.get(key).equals("0")).findFirst().orElse("");
            current.quantity = current.number(current.selected);
            current.rebuild();
        });
    }

    private int number(String key) {
        try { return Integer.parseInt(repair.getOrDefault(key,"0")); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private void loadRepair(boolean submit) {
        NpcNetwork.repair(repair.getOrDefault("run",""),submit ? selected : "",submit ? quantity : 0);
        confirming = false;
        selected = "";
        quantity = 0;
        repair = java.util.Map.of("notice",submit ? "Игорь сверяет поставку…" : "Связь с Диспетчером…");
        rebuild();
    }

    private void buildRepair(AbsoluteLayout panel) {
        int total = number("total"), goal = number("goal"), rate = number("rate");
        label(panel,"ПАРАЛЛАКС   /   ВОССТАНОВЛЕНИЕ ПОРТАЛА",22F,CYAN,MuiUi.alumniBold(),24,105,740,34);
        label(panel,goal>0 ? total+"  /  "+goal+"  ОЧКОВ" : "СВЯЗЬ СО СТАНЦИЕЙ",21F,GOLD,
                MuiUi.alumniBold(),804,105,332,34).setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        View track=new View(ctx);
        track.setBackground(MuiUi.solid(0xFF213453,d(4)));
        panel.addView(track,at(1112,8,24,148));
        if(total>0 && goal>0) {
            View fill=new View(ctx);
            fill.setBackground(MuiUi.solid(CYAN,d(4)));
            panel.addView(fill,at(Math.max(2,1112F*total/goal),8,24,148));
        }
        label(panel,"ДЕТАЛИ СВОЕЙ ЭПОХИ     /     HV ×1     EV ×2     IV И ВЫШЕ ×4",19F,MUTED,
                MuiUi.alumniBold(),24,172,740,28);
        int i=0;
        for(var entry:repair.entrySet()) {
            String id=entry.getKey();
            if(!repairItem(id) || i>=8) continue;
            Item item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
            if(item==null || item==Items.AIR) continue;
            var stack=new ItemStack(item);
            int count=number(id);
            boolean active=selected.equals(id);
            var card=new AbsoluteLayout(ctx);
            var bg=MuiUi.solid(active ? 0xFF10375A : 0xFF0C1C33, d(10));
            bg.setStroke(Math.max(1,d(1)),active ? CYAN : 0xFF233B57);
            card.setBackground(bg);
            var image=new ImageView(ctx);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ItemIcons.apply(image,stack);
            card.addView(image,at(44,44,12,16));
            label(card,clean(stack.getHoverName().getString()),20F,count>0?WHITE:MUTED,MuiUi.alumniBold(),66,9,270,27);
            label(card,"К сдаче   "+count,18F,count>0?CYAN:MUTED,MuiUi.alumni(),66,38,260,25);
            card.setClickable(count>0);
            if(count>0)card.setOnClickListener(v->{selected=id;quantity=count;confirming=false;UiSounds.click();rebuild();});
            panel.addView(card,at(344,76,24+(i%2)*354,210+(i/2)*85));
            i++;
        }
        if(i==0)wrapLabel(panel,repair.getOrDefault("notice","Подойдите к Инженеру."),22F,GOLD,MuiUi.alumniBold(),
                32,276,672,102,3);
        var stats=new AbsoluteLayout(ctx);
        stats.setBackground(MuiUi.card(d(12),d(1)));
        panel.addView(stats,at(390,364,746,178));
        label(stats,"Глюоны на этом сервере   /   "+number("credit"),21F,GREEN,MuiUi.alumniBold(),18,10,354,32);
        int y=50;
        for(String key:List.of("top","teams")) {
            label(stats,key.equals("top")?"ИНЖЕНЕРЫ":"КОМАНДЫ",19F,CYAN,MuiUi.alumniBold(),18,y,354,23);
            String[] lines=repair.getOrDefault(key,"").split("\n");
            for(int j=0;j<3;j++)label(stats,(j+1)+"   "+(j<lines.length&&!lines[j].isBlank()?lines[j]:"—"),
                    19F,j==0?GOLD:WHITE,MuiUi.alumni(),18,y+28+24*j,350,24);
            y+=108;
        }
        wrapLabel(stats,"За очко начисляется 1 глюон. Лидерам трёх лучших команд ещё 1 000, 500 и 250 глюонов.",
                18F,MUTED,MuiUi.alumni(),18,268,354,80,3);
        boolean available=!selected.isEmpty() && quantity>0;
        panel.addView(stepButton("−",available&&quantity>1,()->{quantity--;confirming=false;rebuild();}),at(46,44,24,577));
        label(panel,""+quantity,22F,WHITE,MuiUi.alumniBold(),74,577,60,44).setGravity(Gravity.CENTER);
        panel.addView(stepButton("+",available&&quantity<number(selected),()->{quantity++;confirming=false;rebuild();}),at(46,44,138,577));
        int points=Math.min(goal-total,quantity*rate);
        label(panel,available?"За поставку    +"+points+" очк.":"Выберите деталь",18F,CYAN,MuiUi.alumniBold(),216,577,290,44);
        panel.addView(button("ОБНОВИТЬ",195,46,true,0xFF24486B,0xFF132D49,()->loadRepair(false)),at(195,46,514,577));
        panel.addView(button(confirming?"ПОДТВЕРДИТЬ СПИСАНИЕ  × "+quantity:"СДАТЬ ДЕТАЛИ",390,46,available,
                available?0xFF175CFF:0xFF13233C,available?0xFF0847A1:0xFF0B1930,()->{
                    if(confirming)loadRepair(true);else {confirming=true;rebuild();}
                }),at(390,46,746,577));
        label(panel,"Общий ремонт обоих контуров. Списываются только принятые детали, до 64 шт. за раз.",
                18F,MUTED,MuiUi.alumni(),24,636,1112,26);
    }

    /** Engineer shop tab: buy Trade Tokens (150 gluons each) with server-authoritative balance. */
    private void buildShop(AbsoluteLayout panel) {
        long priceUnits = NpcQuests.TRADE_TOKEN_PRICE;
        long totalUnits = priceUnits * shopQty;
        ItemStack tokenStack = new ItemStack(TradeRegistry.TRADE_TOKEN.get());

        AbsoluteLayout card = new AbsoluteLayout(ctx);
        card.setBackground(MuiUi.card(d(14), d(1)));
        panel.addView(card, at(700F, 440F, 24F, 100F));

        AbsoluteLayout iconBox = new AbsoluteLayout(ctx);
        iconBox.setBackground(MuiUi.solid(0x6604101F, d(16)));
        ImageView icon = new ImageView(ctx);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ItemIcons.apply(icon, tokenStack);
        iconBox.addView(icon, new AbsoluteLayout.LayoutParams(d(108F), d(108F), d(6F), d(6F)));
        card.addView(iconBox, at(120F, 120F, 36F, 44F));
        iconBox.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (tooltipSurface != null) tooltipSurface.setStack(in ? tokenStack : ItemStack.EMPTY);
            return false;
        });

        label(card, L10n.tr("coint_ui.npc.shop.token"), 26F, GOLD, MuiUi.alumniBold(),
                184F, 42F, 480F, 36F);
        wrapLabel(card, L10n.tr("coint_ui.npc.shop.token.desc"), 16F, MUTED, MuiUi.alumni(),
                184F, 82F, 480F, 54F, 2);
        label(card, L10n.tr("coint_ui.npc.shop.price", WalletFormat.format(priceUnits)),
                27F, GOLD, MuiUi.alumniBold(), 184F, 146F, 480F, 38F);

        label(card, L10n.tr("coint_ui.npc.shop.qty"), 15F, MUTED, MuiUi.alumniBold(),
                184F, 204F, 300F, 20F);
        boolean minusOn = shopQty > 1 && !shopBusy;
        card.addView(stepButton("-", minusOn, () -> {
            if (shopQty > 1) {
                shopQty--;
                rebuild();
            }
        }), at(40F, 40F, 184F, 228F));
        TextView qtyView = MuiUi.text(ctx, String.valueOf(shopQty), fs(22F), WHITE,
                MuiUi.alumniBold());
        qtyView.setGravity(Gravity.CENTER);
        card.addView(qtyView, at(64F, 40F, 230F, 228F));
        boolean plusOn = shopQty < NpcQuests.TRADE_TOKEN_MAX_QTY && !shopBusy;
        card.addView(stepButton("+", plusOn, () -> {
            if (shopQty < NpcQuests.TRADE_TOKEN_MAX_QTY) {
                shopQty++;
                rebuild();
            }
        }), at(40F, 40F, 300F, 228F));
        label(card, L10n.tr("coint_ui.npc.shop.total", WalletFormat.format(totalUnits)),
                17F, DIM, MuiUi.alumniBold(), 356F, 228F, 320F, 40F);

        boolean economyOn = !ClientWallet.loaded() || ClientWallet.available();
        boolean enoughFunds = !ClientWallet.loaded()
                || ClientWallet.balance() >= totalUnits;
        boolean buyEnabled = !shopBusy && economyOn && enoughFunds;
        String buyText;
        int top = 0xFF175CFF;
        int bottom = 0xFF0847A1;
        if (shopBusy) {
            buyText = "…";
            top = 0xFF12305F;
            bottom = 0xFF0B1930;
        } else if (!economyOn) {
            buyText = L10n.tr("coint_ui.npc.shop.unavailable");
            top = 0xFF0B1930;
            bottom = 0xFF081428;
        } else if (!enoughFunds) {
            buyText = L10n.tr("coint_ui.npc.shop.err.funds");
            top = 0xFF0B1930;
            bottom = 0xFF081428;
        } else {
            buyText = L10n.tr("coint_ui.npc.shop.buy");
        }
        View buy = button(buyText, 300F, 52F, buyEnabled, top, bottom, () -> {
            if (shopBusy) return;
            shopBusy = true;
            shopMessage = null;
            rebuild();
            NpcNetwork.buyToken(data.npcId(), shopQty);
        });
        card.addView(buy, at(300F, 52F, 184F, 316F));

        AbsoluteLayout info = new AbsoluteLayout(ctx);
        info.setBackground(MuiUi.solid(0x3304101F, d(10)));
        panel.addView(info, at(388F, 440F, 736F, 100F));
        String balanceText = ClientWallet.loaded()
                ? WalletFormat.format(ClientWallet.balance()) : "—";
        label(info, L10n.tr("coint_ui.npc.shop.balance", balanceText), 19F, GOLD,
                MuiUi.alumniBold(), 24F, 24F, 340F, 32F);
        View divider = new View(ctx);
        divider.setBackground(MuiUi.solid(LINE, 0F));
        info.addView(divider, at(340F, 1F, 24F, 72F));
        label(info, L10n.tr("coint_ui.npc.shop.owned", String.valueOf(countTokenInInventory())),
                18F, CYAN, MuiUi.alumniBold(), 24F, 92F, 340F, 28F);
        wrapLabel(info, L10n.tr("coint_ui.npc.shop.hint"), 15F, MUTED, MuiUi.alumni(),
                24F, 142F, 340F, 84F, 3);

        AbsoluteLayout footer = new AbsoluteLayout(ctx);
        footer.setBackground(MuiUi.solid(0x3304101F, d(10)));
        panel.addView(footer, at(ROW_W, 96F, ROW_X, 560F));
        if (shopMessage != null && !shopMessage.isBlank()) {
            label(footer, shopMessage, 18F, shopMessageColor, MuiUi.alumniBold(),
                    20F, 14F, 1070F, 30F);
        } else {
            label(footer, L10n.tr("coint_ui.npc.shop.hint"), 15F, MUTED, MuiUi.alumni(),
                    20F, 18F, 1070F, 26F);
        }
    }

    private View stepButton(String text, boolean enabled, Runnable click) {
        AbsoluteLayout step = new AbsoluteLayout(ctx);
        GradientDrawable bg = enabled
                ? MuiUi.gradient(0xFF175CFF, 0xFF0847A1, d(8))
                : MuiUi.solid(0xFF0B1930, d(8));
        if (!enabled) bg.setStroke(Math.max(1, d(1)), 0xFF1C3768);
        step.setBackground(bg);
        TextView label = MuiUi.text(ctx, text, fs(22F), enabled ? WHITE : MUTED,
                MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        step.addView(label, new AbsoluteLayout.LayoutParams(d(40F), d(40F), 0, 0));
        step.setClickable(enabled);
        if (enabled) {
            step.setOnClickListener(v -> {
                UiSounds.click();
                click.run();
            });
        }
        return step;
    }

    private int countTokenInInventory() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0;
        Item token = TradeRegistry.TRADE_TOKEN.get();
        int count = 0;
        for (ItemStack stack : mc.player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(token)) count += stack.getCount();
        }
        for (ItemStack stack : mc.player.getInventory().offhand) {
            if (!stack.isEmpty() && stack.is(token)) count += stack.getCount();
        }
        return count;
    }

    /** Network callback: purchase finished (runs on the client main thread). */
    public static void shopResult(boolean ok, String message) {
        NpcFragment current = CURRENT;
        if (current == null) return;
        MuiModApi.postToUiThread(() -> current.applyShopResult(ok, message));
    }

    private void applyShopResult(boolean ok, String message) {
        this.shopBusy = false;
        this.shopMessage = message == null ? "" : message;
        this.shopMessageColor = ok ? GREEN : RED;
        if (ok) UiSounds.reward();
        if (root != null) rebuild();
    }

    private void buildFooter(AbsoluteLayout panel) {
        AbsoluteLayout footer = new AbsoluteLayout(ctx);
        footer.setBackground(MuiUi.solid(0x3304101F, d(10)));
        panel.addView(footer, at(ROW_W, 96F, ROW_X, 560F));

        label(footer, L10n.tr("coint_ui.npc.picks", data.picksLeft(), data.picksTotal()),
                16F, GOLD, MuiUi.alumniBold(), 16F, 10F, 900F, 22F);
        label(footer, L10n.tr("coint_ui.npc.reset_hint"),
                14F, MUTED, MuiUi.alumni(), 16F, 38F, 1060F, 42F);
    }

    private void buildCard(AbsoluteLayout panel, NpcMenuData.Entry entry) {
        AbsoluteLayout card = new AbsoluteLayout(ctx);
        GradientDrawable normalBg = MuiUi.card(d(14), d(1));
        if (entry.done()) normalBg.setStroke(Math.max(1, d(1)), 0x882FE18A);
        GradientDrawable hoverBg = MuiUi.card(d(14), d(1));
        hoverBg.setStroke(Math.max(1, d(2)), entry.revealed() && entry.tierOk()
                ? 0xAA62D7FF : 0xAAFF8A3D);
        hoverBg.setAlpha(Math.round(255F * Math.min(1F, ClientPrefs.menuOpacity() + 0.25F)));
        card.setBackground(normalBg);
        if (entry.revealed() && !entry.tierOk()) card.setAlpha(0.55F);
        card.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            card.setBackground(in ? hoverBg : normalBg);
            return false;
        });
        panel.addView(card, at(CARD_W, CARD_H, CARD_X + entry.slot() * (CARD_W + CARD_GAP), CARDS_Y));
        if (!entrancePlayed) MuiAnim.staggerIn(card, entry.slot(), d(8F));

        if (!entry.revealed()) {
            buildHiddenCard(card, entry);
        } else {
            buildRevealedCard(card, entry);
        }

        if (entry.revealed() && entry.slot() == flipSlot) {
            flipSlot = -1;
            if (ClientPrefs.motionFx()) {
                card.setScaleX(0.03F);
                ValueAnimator anim = ValueAnimator.ofFloat(0.03F, 1F);
                anim.setDuration(220);
                anim.addUpdateListener(a -> card.setScaleX((float) a.getAnimatedValue()));
                anim.start();
            }
        }
    }

    private void buildHiddenCard(AbsoluteLayout card, NpcMenuData.Entry entry) {
        label(card, L10n.tr("coint_ui.npc.hidden_contract"), 18F, GOLD, MuiUi.alumniBold(),
                10F, 22F, 194F, 26F).setGravity(Gravity.CENTER);
        label(card, "?", 72F, MUTED, MuiUi.alumniBold(),
                10F, 100F, 194F, 100F).setGravity(Gravity.CENTER);
        wrapLabel(card, L10n.tr("coint_ui.npc.hidden_random"), 14F, MUTED, MuiUi.alumni(),
                10F, 208F, 194F, 42F, 2);

        boolean canOpen = data.picksLeft() > 0 && !revealBusy;
        String text = canOpen
                ? L10n.tr("coint_ui.npc.hidden_open")
                : L10n.tr("coint_ui.npc.hidden_limit");
        View button = button(text, 182F, 42F, canOpen,
                canOpen ? 0xFF175CFF : 0xFF0B1930,
                canOpen ? 0xFF0847A1 : 0xFF081428,
                () -> startReveal(card, entry.slot()));
        card.addView(button, at(182F, 42F, 16F, 340F));
    }

    private void buildRevealedCard(AbsoluteLayout card, NpcMenuData.Entry entry) {
        List<NpcIngredient> ingredients = entry.ingredients();
        boolean ready = entry.tierOk() && !entry.done() && allSatisfied(ingredients);
        if (ready && ClientPrefs.motionFx()) {
            PulseGlowView glow = new PulseGlowView(ctx, 0xFF62D7FF, d(14), d(5));
            glow.setClickable(false);
            glow.setFocusable(false);
            card.addView(glow, new AbsoluteLayout.LayoutParams(d(CARD_W), d(CARD_H), 0, 0));
        }

        NpcIngredient primary = ingredients.isEmpty() ? null : ingredients.get(0);
        ItemStack stack = ingredientStack(primary);
        AbsoluteLayout iconBox = new AbsoluteLayout(ctx);
        iconBox.setBackground(MuiUi.solid(0x6604101F, d(12)));
        ImageView icon = new ImageView(ctx);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (!stack.isEmpty()) ItemIcons.apply(icon, stack);
        iconBox.addView(icon, new AbsoluteLayout.LayoutParams(d(56F), d(56F), d(4F), d(4F)));
        card.addView(iconBox, at(64F, 64F, 75F, 18F));

        String title = entry.title() == null || entry.title().isBlank()
                ? L10n.tr("coint_ui.npc.quest." + entry.kind() + ".title", entry.tier())
                : entry.title();
        String desc = entry.description() == null || entry.description().isBlank()
                ? L10n.tr("coint_ui.npc.quest." + entry.kind() + ".desc", entry.tier())
                : entry.description();
        label(card, title, 19F, WHITE, MuiUi.alumniBold(), 10F, 96F, 194F, 28F)
                .setGravity(Gravity.CENTER);
        wrapLabel(card, desc, 15F, MUTED, MuiUi.alumni(), 10F, 128F, 194F, 42F, 2);

        int rows = Math.min(3, ingredients.size());
        float rowsTop = 172F + (3 - rows) * 19F;
        for (int i = 0; i < rows; i++) {
            ingredientRow(card, ingredients.get(i), rowsTop + i * 38F);
        }

        label(card, L10n.tr("coint_ui.npc.reward", entry.rewardXp(), entry.rewardG()),
                18F, GOLD, MuiUi.alumniBold(), 10F, 296F, 194F, 20F)
                .setGravity(Gravity.CENTER);
        rewardIcons(card, entry.rewardItems());

        boolean busy = String.valueOf(entry.slot()).equals(busyQuest);
        String buttonText;
        boolean enabled = false;
        int top = 0xFF175CFF;
        int bottom = 0xFF0847A1;
        if (entry.done()) {
            buttonText = L10n.tr("coint_ui.npc.claimed");
            top = 0xFF0B2A1D;
            bottom = 0xFF071A12;
        } else if (!entry.tierOk()) {
            buttonText = L10n.tr("coint_ui.npc.not_enough");
            top = 0xFF1A0D12;
            bottom = 0xFF12080C;
        } else if (busy) {
            buttonText = "…";
            top = 0xFF12305F;
            bottom = 0xFF0B1930;
        } else if (ready) {
            buttonText = L10n.tr("coint_ui.npc.turnin");
            enabled = true;
        } else {
            buttonText = L10n.tr("coint_ui.npc.not_enough");
            top = 0xFF0B1930;
            bottom = 0xFF081428;
        }

        View button = button(buttonText, 182F, 38F, enabled, top, bottom,
                () -> {
                    busyQuest = String.valueOf(entry.slot());
                    rebuild();
                    NpcNetwork.claim(data.npcId(), entry.slot());
                });
        card.addView(button, at(182F, 38F, 16F, 356F));

        final ItemStack tip = stack;
        card.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (tooltipSurface != null) tooltipSurface.setStack(in ? tip : ItemStack.EMPTY);
            card.setBackground(in ? hoverBackground(entry) : normalBackground(entry));
            return false;
        });
        card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) {
                if (tooltipSurface != null) tooltipSurface.setStack(ItemStack.EMPTY);
            }
        });
    }

    /** Up to four reward item icons under the XP/G line, centred in the card. */
    private void rewardIcons(AbsoluteLayout card, List<ItemStack> rewards) {
        if (rewards == null || rewards.isEmpty()) return;
        int count = Math.min(4, rewards.size());
        float size = 18F;
        float gap = 4F;
        float total = count * size + (count - 1) * gap;
        float x = (CARD_W - total) / 2F;
        for (int i = 0; i < count; i++) {
            ItemStack reward = rewards.get(i);
            if (reward.isEmpty()) continue;
            AbsoluteLayout box = new AbsoluteLayout(ctx);
            box.setBackground(MuiUi.solid(0x5504101F, d(5)));
            ImageView icon = new ImageView(ctx);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ItemIcons.apply(icon, reward);
            box.addView(icon, new AbsoluteLayout.LayoutParams(d(14F), d(14F), d(2F), d(2F)));
            card.addView(box, at(size, size, x + i * (size + gap), 320F));
            box.setOnHoverListener((v, event) -> {
                boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
                if (tooltipSurface != null) tooltipSurface.setStack(in ? reward : ItemStack.EMPTY);
                return true;
            });
        }
    }

    /** One line of a multi-item / fluid contract: centred icon + name above a centred amount. */
    private void ingredientRow(AbsoluteLayout card, NpcIngredient ing, float y) {
        AbsoluteLayout row = new AbsoluteLayout(ctx);
        ItemStack stack = ingredientStack(ing);

        AbsoluteLayout iconBox = new AbsoluteLayout(ctx);
        iconBox.setBackground(MuiUi.solid(0x5504101F, d(6)));
        ImageView icon = new ImageView(ctx);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (!stack.isEmpty()) ItemIcons.apply(icon, stack);
        iconBox.addView(icon, new AbsoluteLayout.LayoutParams(d(16F), d(16F), d(1F), d(1F)));

        TextView name = MuiUi.text(ctx, ingredientName(ing), fs(17F),
                WHITE, MuiUi.alumniBold());
        name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        name.setSingleLine(true);
        MuiUi.fitToWidth(name, d(166F));

        // Centre the icon + name pair inside the 198px row instead of pinning it to the left.
        float textPx = MuiUi.textWidth(name);
        float iconPx = d(18F);
        float gapPx = d(4F);
        int startPx;
        int nameW;
        if (textPx <= 1F) {
            startPx = d(2F);
            nameW = d(166F);
        } else {
            startPx = Math.max(0, Math.round((d(198F) - iconPx - gapPx - textPx) / 2F));
            nameW = Math.min(d(198F), Math.round(textPx) + 2);
        }
        row.addView(iconBox, new AbsoluteLayout.LayoutParams(d(18F), d(18F), startPx, 0));
        row.addView(name, new AbsoluteLayout.LayoutParams(
                nameW, d(18F), startPx + (int) iconPx + (int) gapPx, 0));

        String text = amount(ing.have()) + " / " + amount(ing.need()) + (ing.fluid() ? " mB" : "");
        TextView value = MuiUi.text(ctx, text, fs(19F),
                ing.satisfied() ? GREEN : DIM, MuiUi.alumniBold());
        value.setGravity(Gravity.CENTER);
        value.setSingleLine(true);
        MuiUi.fitToWidth(value, d(194F));
        row.addView(value, at(198F, 20F, 0F, 18F));

        card.addView(row, at(198F, 38F, 8F, y));

        row.setOnHoverListener((v, event) -> {
            boolean in = event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
            if (tooltipSurface != null) tooltipSurface.setStack(in ? stack : ItemStack.EMPTY);
            // Consume so the card-level listener does not replace this line's tooltip.
            return true;
        });
        row.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) {
                if (tooltipSurface != null) tooltipSurface.setStack(ItemStack.EMPTY);
            }
        });
    }

    /** Fluid name for cells/tanks, item name otherwise. */
    private String ingredientName(NpcIngredient ing) {
        if (ing.fluid()) {
            net.minecraft.world.level.material.Fluid fluid =
                    ForgeRegistries.FLUIDS.getValue(new ResourceLocation(ing.fluidId()));
            if (fluid != null && fluid != net.minecraft.world.level.material.Fluids.EMPTY) {
                return clean(new FluidStack(fluid, 1).getDisplayName().getString());
            }
        }
        ItemStack stack = ingredientStack(ing);
        return stack.isEmpty() ? "?" : clean(stack.getHoverName().getString());
    }

    /** Item/fluid names occasionally contain literal legacy colour codes (§e, §r...). */
    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("(?i)\u00a7[0-9a-fk-orx]", "");
    }

    private boolean allSatisfied(List<NpcIngredient> ingredients) {
        if (ingredients.isEmpty()) return false;
        for (NpcIngredient ing : ingredients) {
            if (!ing.satisfied()) return false;
        }
        return true;
    }

    /** Builds the display stack, filling the cell with the contract fluid so the tooltip is right. */
    private ItemStack ingredientStack(NpcIngredient ing) {
        if (ing == null) return ItemStack.EMPTY;
        if (ing.stack() != null && !ing.stack().isEmpty()) return ing.stack();
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(ing.itemId()));
        if (item == null || item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        if (!ing.fluid()) return stack;
        net.minecraft.world.level.material.Fluid fluid =
                ForgeRegistries.FLUIDS.getValue(new ResourceLocation(ing.fluidId()));
        if (fluid == null || fluid == net.minecraft.world.level.material.Fluids.EMPTY) return stack;
        IFluidHandlerItem handler = stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM)
                .resolve().orElse(null);
        if (handler == null) return stack;
        handler.fill(new FluidStack(fluid, ing.need()), IFluidHandler.FluidAction.EXECUTE);
        return handler.getContainer();
    }

    private static String amount(int value) {
        return String.format(java.util.Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    private NpcKind kind() {
        return NpcKind.of(data == null ? "Engineer" : data.npcId());
    }

    private GradientDrawable normalBackground(NpcMenuData.Entry entry) {
        GradientDrawable bg = MuiUi.card(d(14), d(1));
        if (entry.done()) bg.setStroke(Math.max(1, d(1)), 0x882FE18A);
        bg.setAlpha(Math.round(255F * Math.min(1F, ClientPrefs.menuOpacity() + 0.25F)));
        return bg;
    }

    private GradientDrawable hoverBackground(NpcMenuData.Entry entry) {
        GradientDrawable bg = MuiUi.card(d(14), d(1));
        bg.setStroke(Math.max(1, d(2)), entry.tierOk() ? 0xAA62D7FF : 0xAAFF8A3D);
        bg.setAlpha(Math.round(255F * Math.min(1F, ClientPrefs.menuOpacity() + 0.25F)));
        return bg;
    }

    private void startReveal(View card, int slot) {
        if (revealBusy || data.picksLeft() <= 0) return;
        revealBusy = true;
        if (!ClientPrefs.motionFx()) {
            NpcNetwork.reveal(data.npcId(), slot);
            return;
        }
        ValueAnimator anim = ValueAnimator.ofFloat(1F, 0.03F);
        anim.setDuration(110);
        anim.addUpdateListener(a -> card.setScaleX((float) a.getAnimatedValue()));
        anim.addListener(new AnimatorListener() {
            @Override
            public void onAnimationEnd(Animator animation) {
                NpcNetwork.reveal(data.npcId(), slot);
            }
        });
        anim.start();
    }

    private TextView wrapLabel(AbsoluteLayout parent, String text, float fontPx, int color,
                               Typeface face, float x, float y, float w, float h, int maxLines) {
        TextView view = MuiUi.text(ctx, text, fs(fontPx), color, face);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(false);
        view.setMaxLines(maxLines);
        view.setLineSpacing(0F, 0.95F);
        parent.addView(view, at(w, h, x, y));
        return view;
    }

    private TextView label(AbsoluteLayout parent, String text, float fontPx, int color,
                           Typeface face, float x, float y, float w, float h) {
        TextView view = MuiUi.text(ctx, text, fs(fontPx), color, face);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        if (w > 0) MuiUi.fitToWidth(view, d(w));
        parent.addView(view, at(w, h, x, y));
        return view;
    }

    private View button(String text, float w, float h, boolean enabled,
                        int top, int bottom, Runnable click) {
        AbsoluteLayout button = new AbsoluteLayout(ctx);
        GradientDrawable bg = MuiUi.gradient(top, bottom, d(10));
        button.setBackground(bg);
        if (enabled && ClientPrefs.motionFx()) {
            ShimmerView shimmer = new ShimmerView(ctx,
                    new int[]{0xFF2168FF, 0xFF0B47A8, 0xFF175CFF, 0xFF0A3A8F},
                    0x55FFFFFF, d(10F));
            shimmer.setClickable(false);
            shimmer.setFocusable(false);
            button.addView(shimmer, new AbsoluteLayout.LayoutParams(d(w), d(h), 0, 0));
        }
        TextView label = MuiUi.text(ctx, text, fs(17F),
                enabled ? WHITE : MUTED, MuiUi.alumniBold());
        label.setGravity(Gravity.CENTER);
        MuiUi.fitToWidth(label, d(w - 16F));
        button.addView(label, new AbsoluteLayout.LayoutParams(d(w), d(h), 0, 0));
        button.setClickable(enabled);
        if (enabled) button.setOnClickListener(v -> {
            UiSounds.click();
            click.run();
        });
        return button;
    }

    private void closeScreen() {
        UiSounds.click();
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.screen instanceof icyllis.modernui.mc.MuiScreen mui) {
                // Proper ModernUI back-press: pops the screen from its stack and releases input.
                mui.onBackPressed();
                return;
            }
        } catch (Throwable ignored) {
            // fall through to the vanilla path
        }
        mc.setScreen(null);
        regrabMouse(mc);
    }

    private int d(float design) {
        return Math.max(0, Math.round(design * s));
    }

    private float fs(float px) {
        return Math.max(1F, px * s);
    }

    private AbsoluteLayout.LayoutParams at(float w, float h, float x, float y) {
        return new AbsoluteLayout.LayoutParams(d(w), d(h), d(x), d(y));
    }
}
