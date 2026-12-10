package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateMachine;
import com.coint.blocks.stargate.StargateMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyUIProvider;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import net.minecraft.network.chat.Component;

/** Test page in the GT machine UI: replay the gate activation animation. */
public final class StargateAnimationTab implements IFancyUIProvider {
    private final StargateMachine machine;

    public StargateAnimationTab(StargateMachine machine) {
        this.machine = machine;
    }

    @Override
    public Widget createMainPage(FancyMachineUIWidget ui) {
        WidgetGroup group = new WidgetGroup(0, 0, 100, 100);
        group.addWidget(new LabelWidget(5, 5,
                Component.translatable("coint_ui.stargate.animation_tab")));
        group.addWidget(new ButtonWidget(10, 30, 80, 20,
                new TextTexture(Component.translatable("coint_ui.stargate.animation_play").getString())
                        .setColor(0xFFFFFF)
                        .setBackgroundTexture(GuiTextures.VANILLA_BUTTON)
                        .setWidth(80),
                cd -> play(true)));
        group.addWidget(new ButtonWidget(10, 55, 80, 20,
                new TextTexture(Component.translatable("coint_ui.stargate.animation_stop").getString())
                        .setColor(0xFFFFFF)
                        .setBackgroundTexture(GuiTextures.VANILLA_BUTTON)
                        .setWidth(80),
                cd -> play(false)));
        group.addWidget(new LabelWidget(5, 80,
                Component.translatable("coint_ui.stargate.animation_hint")));
        return group;
    }

    private void play(boolean start) {
        if (machine.getLevel() == null || !machine.getLevel().isClientSide) return;
        if (machine.getHolder() instanceof StargateMachineBlockEntity gate) {
            if (start) gate.playActivation();
            else gate.stopActivation();
        }
    }

    @Override
    public IGuiTexture getTabIcon() {
        return new ResourceTexture("coint_ui:textures/gui/stargate/play.png");
    }

    @Override
    public Component getTitle() {
        return Component.translatable("coint_ui.stargate.animation_tab");
    }
}
