package com.coint.economy.client.mui;

import com.mojang.blaze3d.systems.RenderSystem;
import icyllis.modernui.core.Context;
import icyllis.modernui.mc.MinecraftSurfaceView;
import icyllis.modernui.view.View;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/**
 * Full-panel surface that renders Minecraft's own item tooltip (all lines, including mods,
 * enchantments and attributes) at the cursor.
 *
 * <p>Surfaces are drawn after the view tree, so this overlay is always on top of cards and
 * item icons. Same implementation as COINT_UI's {@code TooltipSurface}.</p>
 */
public final class TooltipSurface extends MinecraftSurfaceView {
    private ItemStack stack = ItemStack.EMPTY;
    private List<Component> text = null;
    private Component extra = null;

    public TooltipSurface(Context context) {
        super(context);
        setRenderer(new Renderer() {
            @Override
            public void onSurfaceChanged(int width, int height) {
            }

            @Override
            public void onDraw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                               double guiScale, float alpha) {
                try {
                    draw(graphics, mouseX, mouseY, guiScale);
                } catch (Throwable t) {
                    // a broken tooltip must never take the whole screen down
                    setVisibility(View.GONE);
                }
            }
        });
    }

    public void setStack(ItemStack stack) {
        setStack(stack, null);
    }

    /** Item tooltip plus one extra line (used for the economy market price). */
    public void setStack(ItemStack stack, Component extraLine) {
        this.text = null;
        this.extra = extraLine;
        this.stack = stack == null ? ItemStack.EMPTY : stack;
        setVisibility(this.stack.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Generic tooltip: a list of text lines, same vanilla look as item tooltips. */
    public void setText(List<Component> lines) {
        this.stack = ItemStack.EMPTY;
        this.extra = null;
        this.text = lines == null || lines.isEmpty() ? null : lines;
        setVisibility(this.text == null ? View.GONE : View.VISIBLE);
    }

    private void draw(GuiGraphics g, int mouseX, int mouseY, double guiScale) {
        if (stack.isEmpty() && (text == null || text.isEmpty())) return;
        Minecraft mc = Minecraft.getInstance();
        float gs = guiScale <= 0D ? 1F : (float) guiScale;

        int[] location = new int[2];
        getLocationInWindow(location);
        int x = Math.round(mouseX - location[0] / gs) + 14;
        int y = Math.round(mouseY - location[1] / gs) + 14;

        if (text != null && !text.isEmpty()) {
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            // 5-arg overload: no ItemStack, otherwise vanilla dereferences it.
            g.renderTooltip(mc.font, text, java.util.Optional.empty(), x, y);
            return;
        }

        List<Component> lines = new ArrayList<>(
                stack.getTooltipLines(mc.player, TooltipFlag.Default.NORMAL));
        if (extra != null) lines.add(extra);
        if (stack.getCount() > 1) {
            lines.add(Component.literal("×" + stack.getCount()).withStyle(ChatFormatting.GRAY));
        }

        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        g.renderTooltip(mc.font, lines, stack.getTooltipImage(), stack, x, y);
    }
}
