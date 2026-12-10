package com.coint.theme.mixin;

import com.coint.theme.VanillaSkin;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Replaces the hotbar background/selection sprites; item icons are drawn later by the GUI. */
@Mixin(Gui.class)
public class HotbarSkin {
    @Redirect(method = "m_280518_",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280218_(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"),
            remap = false)
    private void coint$hotbar(GuiGraphics graphics, ResourceLocation texture,
                              int x, int y, int u, int v, int w, int h) {
        VanillaSkin.hotbarBlit(graphics, texture, x, y, u, v, w, h);
    }
}
