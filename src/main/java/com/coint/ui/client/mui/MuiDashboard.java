package com.coint.ui.client.mui;

/**
 * Entry point for the COINT menu (ModernUI artboard).
 *
 * <p>ModernUI ships with GregTech Odyssey, so the screen is built from real views.</p>
 */
public final class MuiDashboard {
    private MuiDashboard() {}

    /** Our screens must never pause the integrated server: XP keeps ticking while the menu is open. */
    private static final icyllis.modernui.mc.ScreenCallback CALLBACK =
            new icyllis.modernui.mc.ScreenCallback() {
                @Override
                public boolean isPauseScreen() {
                    return false;
                }

                /** No gaussian blur: it costs a full-screen post-process every frame. */
                @Override
                public boolean shouldBlurBackground() {
                    return false;
                }

                /** No vanilla dirt backdrop either; the root view paints a light scrim instead. */
                @Override
                public boolean hasDefaultBackground() {
                    return false;
                }
            };

    /** @return true when the ModernUI screen was opened. */
    public static boolean open() {
        try {
            openScreen(new DesignFragment());
            return true;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open menu: {}", t.toString());
            return false;
        }
    }

    /** Trade window (opened by the server when both players agree). */
    public static boolean openTrade() {
        try {
            openScreen(new TradeFragment());
            return true;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open trade: {}", t.toString());
            return false;
        }
    }

    /** Case opening screen (digital case, CS:GO style reel). Safe to call from the UI thread. */
    public static boolean openCase(String caseId) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        mc.execute(() -> {
            try {
                openScreen(new CaseOpenFragment(caseId));
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open case: {}", t.toString());
            }
        });
        return true;
    }

    /** Back to the cases tab after an opening; wraps back to the render thread. */
    public static boolean openCases() {
        return openTab(2);
    }

    /** Open the COINT menu straight on the quests tab (daily/weekly). */
    public static boolean openQuests() {
        return openTab(3);
    }

    /** Open the COINT menu straight on the battle-pass tab. */
    public static boolean openBattlePass() {
        return openTab(1);
    }

    private static boolean openTab(int tab) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        mc.execute(() -> {
            try {
                openScreen(new DesignFragment().initialTab(tab));
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open tab {}: {}", tab, t.toString());
            }
        });
        return true;
    }

    /** Board placement debugger (opened by {@code /coint econ exchange debugboard}). */
    public static boolean openBoardDebug() {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        mc.execute(() -> {
            try {
                openScreen(new com.coint.economy.trade.client.TradeBoardDebugFragment());
            } catch (Throwable t) {
                com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open board debug: {}", t.toString());
            }
        });
        return true;
    }

    /** Engineer contracts window (server sends the quest state right before this call). */
    public static boolean openNpc(com.coint.ui.npc.NpcMenuData data) {
        try {
            openScreen(new NpcFragment(data));
            return true;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open NPC window: {}", t.toString());
            return false;
        }
    }

    /** Contract admin editor (OP 2). */
    public static boolean openContractAdmin(String json) {
        try {
            openScreen(new com.coint.ui.client.mui.ContractAdminFragment(json));
            return true;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open contract admin: {}", t.toString());
            return false;
        }
    }

    /** Interactive leaderboard board (opened by right-clicking the world screen). */
    public static boolean openLeaderboard(String json, String type) {
        try {
            openScreen(new com.coint.ui.client.mui.LeaderboardFragment(json, type));
            return true;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open leaderboard: {}", t.toString());
            return false;
        }
    }

    /** Admin metrics screen ({@code /coint metrics}). */
    public static boolean openMetrics(String json) {
        try {
            openScreen(new MetricsFragment(json));
            return true;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open metrics: {}", t.toString());
            return false;
        }
    }

    /** Graphical battle-pass editor (OP 2, {@code /coint bp editor}). */
    public static boolean openBpEditor(String json) {
        try {
            openScreen(new BpEditorFragment(json));
            return true;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open BP editor: {}", t.toString());
            return false;
        }
    }

    /** Graphical case editor (OP 2, {@code /coint cases editor}). */
    public static boolean openCaseEditor(String json) {
        try {
            openScreen(new CaseEditorFragment(json));
            return true;
        } catch (Throwable t) {
            com.coint.ui.CointUiMod.LOGGER.warn("[MUI] cannot open case editor: {}", t.toString());
            return false;
        }
    }

    private static void openScreen(icyllis.modernui.fragment.Fragment fragment) {        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        mc.setScreen(icyllis.modernui.mc.MuiModApi.get().createScreen(fragment, CALLBACK));
    }
}
