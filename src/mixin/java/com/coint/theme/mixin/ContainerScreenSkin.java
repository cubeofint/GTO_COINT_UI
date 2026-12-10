package com.coint.theme.mixin;

import com.coint.theme.VanillaSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Tints inventory/chest/crafting panels after their vanilla background texture is drawn. Slot
 * items and labels are rendered later by AbstractContainerScreen, so they stay on top.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerScreenSkin {
    @Shadow(remap = false)
    protected int f_97726_;   // imageWidth

    @Shadow(remap = false)
    protected int f_97727_;   // imageHeight

    @Shadow(remap = false)
    protected int f_97735_;   // leftPos

    @Shadow(remap = false)
    protected int f_97736_;   // topPos

    @Shadow(remap = false)
    protected abstract void m_7286_(GuiGraphics graphics, float partialTick, int mouseX, int mouseY);

    @Redirect(method = "m_88315_",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;m_7286_(Lnet/minecraft/client/gui/GuiGraphics;FII)V"),
            remap = false)
    private void coint$containerBg(AbstractContainerScreen<?> screen, GuiGraphics graphics,
                                   float partialTick, int mouseX, int mouseY) {
        if (VanillaSkin.enabled()) {
            VanillaSkin.containerTint(graphics);
            m_7286_(graphics, partialTick, mouseX, mouseY);
            VanillaSkin.containerTintReset(graphics);
            VanillaSkin.containerPanel(graphics, f_97735_, f_97736_, f_97726_, f_97727_);
        } else {
            m_7286_(graphics, partialTick, mouseX, mouseY);
        }
    }
}
