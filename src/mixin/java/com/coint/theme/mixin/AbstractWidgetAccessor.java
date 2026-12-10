package com.coint.theme.mixin;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the protected/private AbstractWidget state to the widget skin mixins. */
@Mixin(AbstractWidget.class)
public interface AbstractWidgetAccessor {
    @Accessor("f_93620_") int coint$x();

    @Accessor("f_93621_") int coint$y();

    @Accessor("f_93618_") int coint$width();

    @Accessor("f_93619_") int coint$height();

    @Accessor("f_93625_") float coint$alpha();

    @Accessor("f_93623_") boolean coint$active();

    @Accessor("f_93622_") boolean coint$hovered();

    @Accessor("f_93616_") boolean coint$focused();

    @Accessor("f_93614_") Component coint$message();
}
