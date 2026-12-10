package com.coint.ui.client;

import com.coint.ui.playerinfo.PlayerCardData;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Compact player card next to the chat: hover, drag, saved position. */
@Mod.EventBusSubscriber(modid = com.coint.ui.CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class PlayerCardOverlay {
    private PlayerCardOverlay() {}

    private static final int W = PlayerCardSkin.W;
    private static final int H = PlayerCardSkin.H;
    private static final long OPEN_MS = 150L;
    private static final int DESIGN_W = 1920;
    private static final int DESIGN_H = 1080;

    private enum Act { WRITE, TRADE, PAY, GO, BRING, CLOSE }

    private static boolean dragging;
    private static int dragOffsetX;
    private static int dragOffsetY;
    private static int dragX = Integer.MIN_VALUE;
    private static int dragY = Integer.MIN_VALUE;

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof ChatScreen)) return;
        PlayerCardData card = ClientPlayerCard.pinned;
        if (card == null) return;
        try {
            int[] origin = origin(event.getScreen());
            int hovered = hoverAt(event.getMouseX(), event.getMouseY(), origin);
            int k = PlayerCardSkin.factor();
            ResourceLocation skin = PlayerCardSkin.get(card, k, hovered);
            if (skin == null) return;

            GuiGraphics g = event.getGuiGraphics();
            long now = System.currentTimeMillis();
            float open = Math.min(1f, (now - ClientPlayerCard.pinnedAt) / (float) OPEN_MS);
            float ease = 1f - (float) Math.pow(1f - open, 3);
            float scale = 0.95f + 0.05f * ease;

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            var pose = g.pose();
            pose.pushPose();
            pose.translate(origin[0], origin[1] + H, 0f);
            pose.scale(scale, scale, 1f);
            pose.translate(-origin[0], -(origin[1] + H), 0f);

            int pad = PlayerCardSkin.PAD;
            int fullW = W + pad * 2;
            int fullH = H + pad * 2;
            RenderSystem.setShaderColor(1f, 1f, 1f, ease);
            g.blit(skin, origin[0] - pad, origin[1] - pad, fullW, fullH,
                    0f, 0f, fullW * k, fullH * k, fullW * k, fullH * k);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            drawFace(g, card, origin);
            drawPresence(g, card, origin);
            drawTierTag(g, card, origin, k, now, ease);
            pose.popPose();
        } catch (Throwable throwable) {
            com.coint.ui.CointUiMod.LOGGER.debug("[Card] overlay skipped: {}", throwable.toString());
        }
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        ClientPlayerCard.pinned = null;
        dragging = false;
        dragX = Integer.MIN_VALUE;
        dragY = Integer.MIN_VALUE;
    }

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof ChatScreen)) return;
        if (event.getButton() != 0) return;
        PlayerCardData card = ClientPlayerCard.pinned;
        if (card == null) return;

        int[] origin = origin(event.getScreen());
        int x = (int) event.getMouseX();
        int y = (int) event.getMouseY();
        if (!inside(x, y, origin[0], origin[1], W, H)) {
            ClientPlayerCard.pinned = null;
            return;
        }
        int hovered = hoverAt(x, y, origin);
        event.setCanceled(true);
        if (hovered >= 0) {
            run(Act.values()[hovered], card);
            return;
        }
        dragging = true;
        dragOffsetX = x - origin[0];
        dragOffsetY = y - origin[1];
        dragX = origin[0];
        dragY = origin[1];
    }

    @SubscribeEvent
    public static void onDrag(ScreenEvent.MouseDragged.Pre event) {
        if (!dragging) return;
        if (!(event.getScreen() instanceof ChatScreen)) return;
        Screen screen = event.getScreen();
        dragX = clamp((int) event.getMouseX() - dragOffsetX, 0, Math.max(0, screen.width - W));
        dragY = clamp((int) event.getMouseY() - dragOffsetY, 0, Math.max(0, screen.height - H));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (!dragging) return;
        if (!(event.getScreen() instanceof ChatScreen)) return;
        Screen screen = event.getScreen();
        dragging = false;
        if (dragX != Integer.MIN_VALUE && screen.width > 0 && screen.height > 0) {
            int designX = Math.round(dragX * (float) DESIGN_W / screen.width);
            int designY = Math.round(dragY * (float) DESIGN_H / screen.height);
            ClientPrefs.setCardPosition(designX, designY);
        }
        event.setCanceled(true);
    }

    private static void drawFace(GuiGraphics g, PlayerCardData card, int[] origin) {
        try {
            Minecraft mc = Minecraft.getInstance();
            com.mojang.authlib.GameProfile profile = new com.mojang.authlib.GameProfile(
                    java.util.UUID.fromString(card.uuid), card.name);
            ResourceLocation face = mc.getSkinManager().getInsecureSkinLocation(profile);
            if (face != null) {
                int inset = (PlayerCardSkin.AVATAR_PLATE - PlayerCardSkin.AVATAR_SIZE) / 2;
                g.blit(face, origin[0] + PlayerCardSkin.AVATAR_X + inset,
                        origin[1] + PlayerCardSkin.AVATAR_Y + inset,
                        PlayerCardSkin.AVATAR_SIZE, PlayerCardSkin.AVATAR_SIZE,
                        8f, 8f, 8, 8, 64, 64);
            }
        } catch (Throwable ignored) {
            // unknown skins keep the empty plate
        }
    }

    private static void drawPresence(GuiGraphics g, PlayerCardData card, int[] origin) {
        int x = origin[0] + PlayerCardSkin.AVATAR_X + PlayerCardSkin.AVATAR_PLATE - 7;
        int y = origin[1] + PlayerCardSkin.AVATAR_Y + PlayerCardSkin.AVATAR_PLATE - 7;
        g.fill(x - 1, y - 1, x + 7, y + 7, 0xFF0B1018);
        g.fill(x, y, x + 6, y + 6, card.online ? 0xFF35D07F : 0xFF6D7A8C);
    }

    /** Flowing colour tag for Singularity/Fusion, with the gold PREMIUM suffix when needed. */
    private static void drawTierTag(GuiGraphics g, PlayerCardData card, int[] origin,
                                    int ignoredK, long now, float alpha) {
        if (!PlayerCardSkin.animated(card.privilege)) return;
        int k = PlayerCardSkin.tagFactor();
        ResourceLocation tag = PlayerCardSkin.tag(card.privilege, k);
        if (tag == null) return;

        float[] rgb = flow(card.privilege, now);
        RenderSystem.setShaderColor(rgb[0], rgb[1], rgb[2], alpha);
        g.blit(tag, origin[0] + 50, origin[1] + 26, 170, 16,
                0f, 0f, 170 * k, 16 * k, 170 * k, 16 * k);

        if (card.premium) {
            ResourceLocation premium = PlayerCardSkin.premiumTag(k);
            if (premium != null) {
                int dx = PlayerCardSkin.tagWidth(card.privilege) + 6;
                RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
                g.blit(premium, origin[0] + 50 + dx, origin[1] + 26, 90, 16,
                        0f, 0f, 90 * k, 16 * k, 90 * k, 16 * k);
            }
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    /** 0..1..0 ping-pong colour cycle inside the tier's palette. */
    private static float[] flow(String privilege, long now) {
        float t = (now % 4200L) / 4200f;
        float wave = 1f - Math.abs(2f * t - 1f);
        boolean fusion = "Fusion".equalsIgnoreCase(privilege);
        int from = fusion ? 0xF43F5E : 0x22D3EE;
        int to = fusion ? 0xFF8A3D : 0xA855F7;
        float r = lerp((from >> 16) & 0xFF, (to >> 16) & 0xFF, wave) / 255f;
        float gg = lerp((from >> 8) & 0xFF, (to >> 8) & 0xFF, wave) / 255f;
        float b = lerp(from & 0xFF, to & 0xFF, wave) / 255f;
        return new float[]{r, gg, b};
    }

    private static float lerp(int a, int b, float t) {
        return a + (b - a) * t;
    }

    private static int hoverAt(double mouseX, double mouseY, int[] origin) {
        for (int i = 0; i < PlayerCardSkin.BUTTONS.length; i++) {
            int[] b = PlayerCardSkin.BUTTONS[i];
            if (inside((int) mouseX, (int) mouseY, origin[0] + b[0], origin[1] + b[1],
                    b[2], b[3])) {
                return i;
            }
        }
        return -1;
    }

    private static boolean inside(int x, int y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }

    private static int[] origin(Screen screen) {
        if (dragging && dragX != Integer.MIN_VALUE) {
            return new int[]{dragX, dragY};
        }
        int savedX = ClientPrefs.cardX();
        int savedY = ClientPrefs.cardY();
        if (savedX >= 0 && savedY >= 0) {
            int x = Math.round(savedX * screen.width / (float) DESIGN_W);
            int y = Math.round(savedY * screen.height / (float) DESIGN_H);
            return new int[]{
                    clamp(x, 0, Math.max(0, screen.width - W)),
                    clamp(y, 0, Math.max(0, screen.height - H))
            };
        }
        Minecraft mc = Minecraft.getInstance();
        ChatComponent chat = mc.gui.getChat();
        int chatRight = (int) (4.0D + chat.getWidth() * chat.getScale());
        int x = Math.min(chatRight + 6, Math.max(4, screen.width - W - 4));
        int y = Math.max(4, screen.height - 46 - H);
        return new int[]{x, y};
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void run(Act act, PlayerCardData card) {
        Minecraft mc = Minecraft.getInstance();
        String name = card.name;
        switch (act) {
            case WRITE -> typeCommand(mc, "/pm " + name + " ", card);
            case PAY -> typeCommand(mc, "/pay " + name + " ", card);
            case TRADE -> command(mc, "trade " + name);
            case GO -> command(mc, "tpa " + name);
            case BRING -> command(mc, "tpahere " + name);
            case CLOSE -> ClientPlayerCard.pinned = null;
        }
    }

    private static void typeCommand(Minecraft mc, String text, PlayerCardData card) {
        mc.setScreen(new ChatScreen(text));
        ClientPlayerCard.pinned = card;
    }

    private static void command(Minecraft mc, String command) {
        if (mc.getConnection() != null) mc.getConnection().sendCommand(command);
    }
}
