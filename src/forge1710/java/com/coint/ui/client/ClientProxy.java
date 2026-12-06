package com.coint.ui.client;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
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
    private final KeyBinding menu = new KeyBinding("key.coint_ui.menu", Keyboard.KEY_N, "key.categories.coint_ui");
    private final KeyBinding radio = new KeyBinding(
        "key.coint_ui.radio",
        Keyboard.KEY_RBRACKET,
        "key.categories.coint_ui");
    private Object connection;

    @Override
    public void init() {
        ClientPrefs.load();
        RadioPlayer.setVolume(ClientPrefs.volume());
        ClientRegistry.registerKeyBinding(menu);
        ClientRegistry.registerKeyBinding(radio);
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
        return I18n.format(key, args);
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
        if (menu.isPressed() && (mc.currentScreen == null || mc.currentScreen instanceof CointScreen)) {
            if (mc.currentScreen != null) mc.displayGuiScreen(null);
            else mc.displayGuiScreen(new CointScreen("profile"));
        }
        if (radio.isPressed() && mc.currentScreen == null) mc.displayGuiScreen(new CointScreen("radio"));
        RadioPlayer.tickSpectrum();
    }

    private static void apply(Minecraft mc, Packet packet) {
        switch (packet.part) {
            case "open" -> mc.displayGuiScreen(new CointScreen(packet.tag.getString("tab")));
            case "notice" -> toast(packet.tag.getString("text"));
            case "equipment" -> {
                try {
                    EQUIPMENT
                        .put(UUID.fromString(packet.tag.getString("player")), packet.tag.getCompoundTag("equipped"));
                } catch (IllegalArgumentException ignored) {}
            }
            case "achieved" -> toast(msg("coint_ui.ach.title") + " · " + packet.tag.getInteger("tier"));
            case "tradeClosed" -> {
                VIEWS.remove("trade");
                VIEWS.remove("tradeIncoming");
            }
            case "tradeIncoming" -> {
                VIEWS.put(packet.part, packet.tag);
                toast(msg("coint_gtnh.trade_incoming", packet.tag.getString("from")));
            }
            case "bp" -> {
                int old = view("bp").getInteger("level");
                int now = packet.tag.getInteger("level");
                if (old > 0 && now > old) toast(msg("coint_gtnh.level", now));
                VIEWS.put(packet.part, packet.tag);
            }
            case "wallet" -> {
                VIEWS.put(packet.part, packet.tag);
                VIEWS.put("balance", packet.tag);
            }
            case "caseRoll" -> {
                packet.tag.setLong("received", System.currentTimeMillis());
                VIEWS.put(packet.part, packet.tag);
            }
            default -> VIEWS.put(packet.part, packet.tag);
        }
    }

    public static void toast(String text) {
        if (!text.isBlank()) {
            if (TOASTS.size() >= 5) TOASTS.removeFirst();
            TOASTS.addLast(new Toast(text, System.currentTimeMillis() + 4_000L));
        }
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.gameSettings.showDebugInfo || mc.gameSettings.hideGUI) return;
        int w = event.resolution.getScaledWidth();
        if (ClientPrefs.hud() && view("bp").getInteger("level") > 0) {
            NBTTagCompound bp = view("bp");
            Gui.drawRect(7, 7, 116, 24, 0xD51A2638);
            mc.fontRenderer.drawStringWithShadow(msg("coint_gtnh.level", bp.getInteger("level")), 12, 12, 0xFFFFD166);
            int fill = Math.min(104, Math.max(0, 104 * bp.getInteger("xp") / Math.max(1, bp.getInteger("needed"))));
            Gui.drawRect(10, 22, 10 + fill, 24, 0xFFFFD166);
        }
        while (!TOASTS.isEmpty() && TOASTS.peekFirst().until < System.currentTimeMillis()) TOASTS.removeFirst();
        if (ClientPrefs.toasts() && !TOASTS.isEmpty()) {
            String text = mc.fontRenderer.trimStringToWidth(TOASTS.peekFirst().text, Math.max(32, w - 24));
            int x = (w - mc.fontRenderer.getStringWidth(text)) / 2;
            Gui.drawRect(x - 6, 8, w - x + 6, 24, 0xE51A2638);
            mc.fontRenderer.drawStringWithShadow(text, x, 12, 0xFFFFFFFF);
        }
        if (ClientPrefs.radioOverlay() && RadioPlayer.isOn() && RadioPlayer.station() != null) {
            String track = RadioPlayer.nowPlaying();
            mc.fontRenderer.drawStringWithShadow(
                "♪ " + mc.fontRenderer.trimStringToWidth(
                    track.isBlank() ? RadioPlayer.station()
                        .name() : track,
                    160),
                12,
                28,
                0xFF72DDED);
        }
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
}
