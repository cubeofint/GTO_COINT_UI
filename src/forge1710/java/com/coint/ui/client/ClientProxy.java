package com.coint.ui.client;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import org.lwjgl.input.Keyboard;

import com.coint.economy.economy.GluonMath;
import com.coint.ui.client.radio.RadioPlayer;
import com.coint.ui.forge.CommonProxy;
import com.coint.ui.forge.LegacyItems;
import com.coint.ui.network.CointNetwork;
import com.coint.ui.npc.GtnhNpc;
import com.mojang.authlib.GameProfile;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class ClientProxy extends CommonProxy {

    private record Packet(String part, NBTTagCompound tag, Object connection) {}

    private record Toast(String text, long until) {}

    private static final Map<String, NBTTagCompound> VIEWS = new HashMap<>();
    private static final Map<UUID, NBTTagCompound> EQUIPMENT = new HashMap<>();
    private static final ArrayDeque<Toast> TOASTS = new ArrayDeque<>();

    private final ArrayBlockingQueue<Packet> inbox = new ArrayBlockingQueue<>(512);
    private static final KeyBinding MENU = new KeyBinding(
        "key.coint_ui.menu",
        Keyboard.KEY_N,
        "key.categories.coint_ui");
    private static final KeyBinding RADIO = new KeyBinding(
        "key.coint_ui.radio",
        Keyboard.KEY_RBRACKET,
        "key.categories.coint_ui");
    private Object connection;

    @Override
    public void init() {
        ClientPrefs.load();
        RadioPlayer.setVolume(ClientPrefs.volume());
        ClientRegistry.registerKeyBinding(MENU);
        ClientRegistry.registerKeyBinding(RADIO);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        MinecraftForge.EVENT_BUS.register(this);
        CosmeticRenderer cosmetics = new CosmeticRenderer();
        MinecraftForge.EVENT_BUS.register(cosmetics);
        if (Minecraft.getMinecraft()
            .getResourceManager() instanceof net.minecraft.client.resources.IReloadableResourceManager manager) {
            manager.registerReloadListener(cosmetics);
        }
        RenderingRegistry.registerEntityRenderingHandler(GtnhNpc.class, new NpcRenderer());
    }

    public static NBTTagCompound view(String part) {
        NBTTagCompound data = VIEWS.get(part);
        return data == null ? new NBTTagCompound() : data;
    }

    public static NBTTagCompound equipment(UUID player) {
        return EQUIPMENT.get(player);
    }

    public static String msg(String key, Object... args) {
        return CointMenuText.translate(key, args);
    }

    @Override
    public void receive(String part, NBTTagCompound payload, Object source) {
        inbox.offer(new Packet(part, payload, source));
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (connection != mc.getNetHandler()) {
            connection = mc.getNetHandler();
            VIEWS.clear();
            EQUIPMENT.clear();
            TOASTS.clear();
        }
        if (mc.thePlayer == null || connection == null) return;
        for (int i = 0; i < 128; i++) {
            Packet packet = inbox.poll();
            if (packet == null) break;
            if (packet.connection == connection) apply(mc, packet);
        }
        if (MENU.isPressed() && (mc.currentScreen == null || mc.currentScreen instanceof CointScreen
            || mc.currentScreen instanceof CointDashboard)) {
            if (mc.currentScreen != null) mc.displayGuiScreen(null);
            else openScreen(mc, "profile");
        }
        if (RADIO.isPressed() && mc.currentScreen == null) openScreen(mc, "radio");
        RadioPlayer.setSpectrumActive(RadioPlayer.isOn() && ClientPrefs.radioOverlay() && mc.currentScreen == null);
        RadioPlayer.tickSpectrum();
    }

    private static void apply(Minecraft mc, Packet packet) {
        switch (packet.part) {
            case "open" -> openScreen(mc, packet.tag.getString("tab"));
            case "notice" -> toast(packet.tag.getString("text"));
            case "equipment" -> {
                try {
                    UUID owner = UUID.fromString(packet.tag.getString("player"));
                    EntityPlayer player = mc.thePlayer;
                    UUID localId = player.getUniqueID();
                    // The client uses its launcher profile, while an offline server computes its own UUID.
                    if (!owner.equals(localId) && owner
                        .equals(EntityPlayer.func_146094_a(new GameProfile(null, player.getCommandSenderName())))) {
                        owner = localId;
                    }
                    EQUIPMENT.put(owner, packet.tag.getCompoundTag("equipped"));
                } catch (IllegalArgumentException ignored) {}
            }
            case "achieved" -> toast(msg("coint_ui.ach.title") + " · " + packet.tag.getInteger("tier"));
            case "tradeClosed" -> {
                VIEWS.remove("trade");
                VIEWS.remove("tradeIncoming");
                VIEWS.remove("tradeSent");
            }
            case "tradeSent" -> {
                packet.tag.setLong("received", System.nanoTime());
                VIEWS.put(packet.part, packet.tag);
            }
            case "tradeIncoming" -> {
                packet.tag.setLong("received", System.nanoTime());
                VIEWS.put(packet.part, packet.tag);
                toast(msg("coint_gtnh.trade_incoming", packet.tag.getString("from")));
            }
            case "bp" -> {
                NBTTagCompound previous = view("bp");
                int old = previous.getInteger("level");
                int now = packet.tag.getInteger("level");
                if (old > 0 && now > old) {
                    toast(msg("coint_gtnh.level", now));
                    CointDashboard.sound("levelSound", "random.levelup", 0.6F, 1F);
                }
                if (mc.currentScreen instanceof CointDashboard dashboard) dashboard.passUpdated(previous, packet.tag);
                VIEWS.put(packet.part, packet.tag);
            }
            case "wallet" -> {
                VIEWS.put(packet.part, packet.tag);
                VIEWS.put("balance", packet.tag);
            }
            case "caseRoll", "quests" -> {
                packet.tag.setLong("received", System.nanoTime());
                VIEWS.put(packet.part, packet.tag);
            }
            default -> VIEWS.put(packet.part, packet.tag);
        }
    }

    public static void toast(String text) {
        if (!text.isBlank() && !ClientPrefs.option("dnd")) {
            if (TOASTS.size() >= 5) TOASTS.removeFirst();
            TOASTS.addLast(new Toast(text, System.currentTimeMillis() + 4_000L));
        }
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.gameSettings.showDebugInfo || mc.gameSettings.hideGUI) return;
        if (mc.currentScreen instanceof CointDashboard || mc.currentScreen instanceof CointScreen) return;
        int w = event.resolution.getScaledWidth();
        while (!TOASTS.isEmpty() && TOASTS.peekFirst().until < System.currentTimeMillis()) TOASTS.removeFirst();
        if (ClientPrefs.hud() && ClientPrefs.toasts() && !TOASTS.isEmpty()) {
            String text = mc.fontRenderer.trimStringToWidth(TOASTS.peekFirst().text, Math.max(32, w - 24));
            int x = (w - mc.fontRenderer.getStringWidth(text)) / 2;
            Gui.drawRect(x - 6, 8, w - x + 6, 24, 0xE51A2638);
            mc.fontRenderer.drawStringWithShadow(text, x, 12, 0xFFFFFFFF);
        }
        if (ClientPrefs.radioOverlay() && RadioPlayer.isOn() && RadioPlayer.station() != null) {
            radioHud(w, event.resolution.getScaledHeight());
        }
    }

    private static void radioHud(int width, int height) {
        int x = width - 179;
        int y = height - 38;
        CointUiDraw.rounded(x, y, 170, 29, 11, 0xEE173451, 0xEE051328);
        CointUiDraw.rounded(x + 1, y + 1, 168, 27, 10, 0xF40C2135, 0xF4061425);
        CointUiDraw.rounded(x + 5, y + 3, 23, 23, 12, 0xFF216389, 0xFF123456);
        CointUiDraw.rounded(x + 6, y + 4, 21, 21, 11, 0xFF0C2237, 0xFF0A192C);
        for (int i = 0; i < 7; i++) {
            float bar = Math.max(1F, Math.min(10F, RadioPlayer.spectrum(i * 3) * 10F));
            CointUiDraw.rounded(x + 10 + i * 2F, y + 19 - bar, 1.15F, bar, 0F, 0xFF82DDFF, 0xFF3791D6);
        }
        String station = RadioPlayer.station()
            .name();
        String track = RadioPlayer.nowPlaying();
        var font = CointUiDraw.font("fonts/Tektur-Regular.ttf");
        font.draw(font.trim(track.isBlank() ? station : track, 9.5F, 103), x + 34, y + 4, 9.5F, 0xFFF6FAFF);
        font.draw(font.trim(station, 7F, 103), x + 34, y + 16, 7F, 0xFF89A8C6);
        CointUiDraw.rounded(x + 140, y + 6, 22, 17, 7, 0xFF2471CD, 0xFF17508E);
        CointUiDraw.rounded(x + 148, y + 10, 2, 8, 1, 0xFFF6FAFF, 0xFFF6FAFF);
        CointUiDraw.rounded(x + 152, y + 10, 2, 8, 1, 0xFFF6FAFF, 0xFFF6FAFF);
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        if (!ClientPrefs.prices() || LegacyItems.empty(event.itemStack)) return;
        long price = view("publicPrices").getLong(LegacyItems.id(event.itemStack));
        if (price > 0) event.toolTip.add("§a" + msg("coint_gtnh.min_price", GluonMath.format(price)));
    }

    public static void viewRequest(String part) {
        CointNetwork.action("view", part, 0L, 0L);
    }

    static void openScreen(Minecraft mc, String pane) {
        String tab = pane.isBlank() ? "profile" : pane;
        boolean activeTrade = tab.equals("trade") && view("trade").hasKey("other");
        mc.displayGuiScreen(
            CointDashboard.supports(tab) && !activeTrade ? new CointDashboard(tab) : new CointScreen(tab));
    }

    static KeyBinding binding(String key) {
        return key.equals("radio") ? RADIO : MENU;
    }

    static void rebind(String key, int code) {
        Minecraft.getMinecraft().gameSettings.setOptionKeyBinding(binding(key), code);
        KeyBinding.resetKeyBindingArrayAndHash();
    }
}
