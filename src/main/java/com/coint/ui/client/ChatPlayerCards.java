package com.coint.ui.client;

import com.coint.ui.CointUiMod;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Player cards from chat. The server-side chat of this pack formats lines as plain text and
 * breaks vanilla click events, so clicks are resolved geometrically: the chat line and the word
 * under the cursor are computed directly from what {@link ChatComponent} is drawing.
 */
@Mod.EventBusSubscriber(modid = CointUiMod.MOD_ID, value = Dist.CLIENT)
public final class ChatPlayerCards {
    private ChatPlayerCards() {}

    /* ------------------------------------------------------------ component links */

    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent event) {
        try {
            Set<String> names = onlineNames();
            if (names.isEmpty()) return;
            event.setMessage(rewrite(event.getMessage(), names));
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.debug("[Card] chat rewrite skipped: {}", throwable.toString());
        }
    }

    private static Component rewrite(Component component, Set<String> names) {
        if (component.getSiblings().isEmpty()) {
            String text = component.getString();
            if (text.isEmpty()) return component;
            Style base = component.getStyle();
            if (names.contains(text)) {
                return component.copy().withStyle(style -> style
                        .withClickEvent(cardClick(text))
                        .withHoverEvent(cardHover()));
            }
            if (base.getClickEvent() != null) return component;

            String best = null;
            int bestAt = -1;
            for (String name : names) {
                int at = indexOfWord(text, name);
                if (at < 0) continue;
                if (best == null || name.length() > best.length()) {
                    best = name;
                    bestAt = at;
                }
            }
            if (best == null) return component;
            final String nick = best;
            final int nickAt = bestAt;

            MutableComponent out = Component.empty();
            if (nickAt > 0) {
                out.append(Component.literal(text.substring(0, nickAt)).withStyle(base));
            }
            out.append(Component.literal(nick).withStyle(base).withStyle(style -> style
                    .withClickEvent(cardClick(nick))
                    .withHoverEvent(cardHover())));
            String rest = text.substring(nickAt + nick.length());
            if (!rest.isEmpty()) {
                out.append(Component.literal(rest).withStyle(base));
            }
            return out;
        }
        MutableComponent out = component.copy();
        List<Component> children = new ArrayList<>(out.getSiblings());
        out.getSiblings().clear();
        for (Component child : children) {
            out.append(rewrite(child, names));
        }
        return out;
    }

    private static ClickEvent cardClick(String name) {
        return new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/coint card " + name);
    }

    private static HoverEvent cardHover() {
        return new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Карточка игрока"));
    }

    /* --------------------------------------------------------------- click by line */

    @SubscribeEvent
    public static void onClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof ChatScreen)) return;
        if (event.getButton() != 0) return;
        try {
            String nick = nickAt(event.getMouseX(), event.getMouseY());
            debugClick(event.getMouseX(), event.getMouseY(), nick);
            if (nick == null) return;
            event.setCanceled(true);
            com.coint.ui.network.BpNetwork.requestCard(nick);
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.debug("[Card] click lookup skipped: {}", throwable.toString());
        }
    }

    private static int debugClicks;

    private static void debugClick(double mouseX, double mouseY, String nick) {
        if (debugClicks >= 12) return;
        debugClicks++;
        try {
            Minecraft mc = Minecraft.getInstance();
            ChatComponent chat = mc.gui.getChat();
            double scale = chat.getScale();
            double chatX = mouseX / scale - 4.0D;
            double spacing = mc.options.chatLineSpacing().get();
            int lineHeight = Math.max(1, (int) (9.0D * (spacing + 1.0D)));
            double chatY = (mc.getWindow().getGuiScaledHeight() - mouseY - 40.0D)
                    / (scale * lineHeight);
            int index = Mth.floor(chatY + scroll(chat));
            List<GuiMessage.Line> lines = lines(chat);
            String text = index >= 0 && index < lines.size()
                    ? flatten(lines.get(index).content()) : "";
            CointUiMod.LOGGER.info(
                    "[Card] click x={} y={} chatX={} chatY={} idx={}/{} word={} text=[{}]",
                    String.format(java.util.Locale.ROOT, "%.1f", mouseX),
                    String.format(java.util.Locale.ROOT, "%.1f", mouseY),
                    String.format(java.util.Locale.ROOT, "%.1f", chatX),
                    String.format(java.util.Locale.ROOT, "%.2f", chatY),
                    index, lines.size(), nick, text);
        } catch (Throwable throwable) {
            CointUiMod.LOGGER.info("[Card] click debug failed: {}", throwable.toString());
        }
    }

    /** The player nickname drawn under the given screen point, if any. */
    private static String nickAt(double mouseX, double mouseY) {
        Minecraft mc = Minecraft.getInstance();
        ChatComponent chat = mc.gui.getChat();
        double scale = chat.getScale();
        if (scale <= 0.0D) return null;

        // Same mapping vanilla uses in ChatComponent#screenToChatX/Y.
        double chatX = mouseX / scale - 4.0D;
        if (chatX < -4.0D || chatX > chat.getWidth()) return null;

        double spacing = mc.options.chatLineSpacing().get();
        int lineHeight = Math.max(1, (int) (9.0D * (spacing + 1.0D)));
        int linesPerPage = chat.getHeight() / lineHeight;
        double chatY = (mc.getWindow().getGuiScaledHeight() - mouseY - 40.0D)
                / (scale * lineHeight);
        if (chatY < 0.0D || chatY >= linesPerPage) return null;

        int index = Mth.floor(chatY + scroll(chat));
        List<GuiMessage.Line> lines = lines(chat);
        if (index < 0 || index >= lines.size()) return null;

        String text = flatten(lines.get(index).content());
        if (text.isEmpty()) return null;

        int charIndex = -1;
        for (int i = 0; i < text.length(); i++) {
            int left = mc.font.width(text.substring(0, i));
            int right = mc.font.width(text.substring(0, i + 1));
            if (chatX >= left && chatX < right) {
                charIndex = i;
                break;
            }
        }
        if (charIndex < 0) return null;

        int start = charIndex;
        int end = charIndex + 1;
        while (start > 0 && isNameChar(text.charAt(start - 1))) start--;
        while (end < text.length() && isNameChar(text.charAt(end))) end++;
        String word = text.substring(start, end);
        return onlineNames().contains(word) ? word : null;
    }

    private static List<GuiMessage.Line> lines(ChatComponent chat) {
        return ChatInternals.lines(chat);
    }

    private static int scroll(ChatComponent chat) {
        return ChatInternals.scroll(chat);
    }

    private static String flatten(FormattedCharSequence sequence) {
        StringBuilder text = new StringBuilder();
        sequence.accept((index, style, codePoint) -> {
            text.appendCodePoint(codePoint);
            return true;
        });
        return text.toString();
    }

    /* ----------------------------------------------------------------- helpers */

    private static Set<String> onlineNames() {
        Minecraft mc = Minecraft.getInstance();
        Set<String> names = new HashSet<>();
        if (mc.getConnection() != null) {
            for (var info : mc.getConnection().getOnlinePlayers()) {
                if (info != null && info.getProfile() != null) {
                    names.add(info.getProfile().getName());
                }
            }
        }
        if (mc.player != null) names.add(mc.player.getScoreboardName());
        return names;
    }

    private static int indexOfWord(String text, String name) {
        if (name == null || name.isEmpty()) return -1;
        int from = 0;
        while (true) {
            int at = text.indexOf(name, from);
            if (at < 0) return -1;
            boolean leftOk = at == 0 || !isNameChar(text.charAt(at - 1));
            int end = at + name.length();
            boolean rightOk = end >= text.length() || !isNameChar(text.charAt(end));
            if (leftOk && rightOk) return at;
            from = at + 1;
        }
    }

    private static boolean isNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("cointcard")
                .then(Commands.argument("player", StringArgumentType.word())
                        .executes(ctx -> {
                            com.coint.ui.network.BpNetwork.requestCard(
                                    StringArgumentType.getString(ctx, "player"));
                            return 1;
                        })));
    }
}
