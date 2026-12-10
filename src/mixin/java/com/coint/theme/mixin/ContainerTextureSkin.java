package com.coint.theme.mixin;

import com.coint.theme.ThemeTextures;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Swaps vanilla container textures for the COINT set at blit time. Vanilla mode therefore keeps
 * the untouched vanilla textures - no resource-pack override is shipped.
 */
@Mixin(GuiGraphics.class)
public class ContainerTextureSkin {
    @ModifyVariable(method = "m_280218_", at = @At("HEAD"), argsOnly = true, remap = false)
    private ResourceLocation coint$containerTexture(ResourceLocation texture) {
        return ThemeTextures.map(texture);
    }
}
