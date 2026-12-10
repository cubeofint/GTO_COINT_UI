package com.coint.theme.mixin;

import com.coint.theme.VanillaSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Lightens the grey container titles/labels so they read on the blue panels. */
@Mixin(AbstractContainerScreen.class)
public class ContainerLabelSkin {
    @Redirect(method = "m_280003_",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280430_(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I"),
            remap = false)
    private int coint$labelComponent(GuiGraphics g, Font font, Component text,
                                     int x, int y, int color) {
        return VanillaSkin.drawLabel(g, font, text, x, y, color);
    }

    @Redirect(method = "m_280003_",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280614_(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"),
            remap = false)
    private int coint$labelComponentShadow(GuiGraphics g, Font font, Component text,
                                           int x, int y, int color, boolean shadow) {
        return VanillaSkin.drawLabel(g, font, text, x, y, color);
    }

    @Redirect(method = "m_280003_",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280488_(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)I"),
            remap = false)
    private int coint$labelString(GuiGraphics g, Font font, String text,
                                  int x, int y, int color) {
        return VanillaSkin.drawLabel(g, font, text, x, y, color);
    }

    @Redirect(method = "m_280003_",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280056_(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"),
            remap = false)
    private int coint$labelStringShadow(GuiGraphics g, Font font, String text,
                                        int x, int y, int color, boolean shadow) {
        return VanillaSkin.drawLabel(g, font, text, x, y, color);
    }
}
