package com.coint.ui.client;

import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.List;

/**
 * Read-only access to the chat lines {@link ChatComponent} is drawing.
 * Resolved by field type, so it works in production where names are remapped to SRG.
 */
final class ChatInternals {
    private static Field trimmed;
    private static Field scroll;
    private static boolean resolved;
    private static boolean failed;

    private ChatInternals() {}

    @SuppressWarnings("unchecked")
    static List<GuiMessage.Line> lines(ChatComponent chat) {
        resolve();
        if (failed || trimmed == null) return List.of();
        try {
            return (List<GuiMessage.Line>) trimmed.get(chat);
        } catch (Throwable throwable) {
            failed = true;
            return List.of();
        }
    }

    static int scroll(ChatComponent chat) {
        resolve();
        if (failed || scroll == null) return 0;
        try {
            return scroll.getInt(chat);
        } catch (Throwable throwable) {
            failed = true;
            return 0;
        }
    }

    private static synchronized void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            for (Field field : ChatComponent.class.getDeclaredFields()) {
                if (List.class.isAssignableFrom(field.getType()) && isLineList(field)) {
                    field.setAccessible(true);
                    trimmed = field;
                } else if (field.getType() == int.class) {
                    field.setAccessible(true);
                    scroll = field;
                }
            }
            if (trimmed == null) failed = true;
        } catch (Throwable throwable) {
            failed = true;
            com.coint.ui.CointUiMod.LOGGER.warn("[Card] chat fields not found: {}",
                    throwable.toString());
        }
    }

    private static boolean isLineList(Field field) {
        Type generic = field.getGenericType();
        if (!(generic instanceof ParameterizedType parameterized)) return false;
        Type[] args = parameterized.getActualTypeArguments();
        return args.length == 1 && args[0] == GuiMessage.Line.class;
    }
}
