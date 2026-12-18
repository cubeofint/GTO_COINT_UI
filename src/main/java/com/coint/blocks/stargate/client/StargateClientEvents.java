package com.coint.blocks.stargate.client;

import com.coint.blocks.stargate.StargateRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client guard for the hidden gate cells.
 *
 * <p>Without this, a right-click aimed at an invisible stand-in would be forwarded to the real
 * block on the server (photonium frame, support, casing). GT then re-checks the multiblock, which
 * used to reveal the whole structure for a moment. Clicks on hidden cells are simply swallowed.</p>
 */
@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class StargateClientEvents {

    private StargateClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            StargateClientHiding.tick();
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        StargateClientHiding.clear();
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide) return;
        if (StargateClientHiding.isHidden(event.getPos())
                || event.getLevel().getBlockState(event.getPos()).is(StargateRegistry.SHELL.get())) {
            event.setCanceled(true);
            event.setUseBlock(Event.Result.DENY);
            event.setUseItem(Event.Result.DENY);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** Stops the interaction before the client even builds the use packet. */
    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.hitResult instanceof BlockHitResult hit
                && (StargateClientHiding.isHidden(hit.getBlockPos())
                || mc.level.getBlockState(hit.getBlockPos()).is(StargateRegistry.SHELL.get()))) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }
}
