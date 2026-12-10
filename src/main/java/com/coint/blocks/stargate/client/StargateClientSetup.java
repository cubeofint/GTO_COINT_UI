package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateRegistration;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Binds the GeckoLib renderer to the Stargate machine block entity. */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class StargateClientSetup {

    private StargateClientSetup() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        var definition = StargateRegistration.gate();
        if (definition == null) return;
        BlockEntityType<?> type = definition.getBlockEntityType();
        if (type == null) return;
        event.registerBlockEntityRenderer((BlockEntityType) type,
                context -> new StargateGeoRenderer());
    }
}
