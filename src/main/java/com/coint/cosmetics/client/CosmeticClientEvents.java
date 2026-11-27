package com.coint.cosmetics.client;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticCategory;
import com.coint.cosmetics.particle.CosmeticParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = "coint_ui", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class CosmeticClientEvents {
    private CosmeticClientEvents() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientCosmeticCache.clear();
    }

    /** Winter Wings trail: pink cherry leaves behind the player while flying, if enabled. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        ItemStack back = ClientCosmeticCache.get(player.getUUID(), CosmeticCategory.BACK);
        if (back.isEmpty()) {
            return;
        }
        var key = ForgeRegistries.ITEMS.getKey(back.getItem());
        // Every wing variant (winter_wings, winter_wings_krasnoe_i_beloe, ...) leaves a trail.
        if (key == null || !key.getPath().startsWith("winter_wings")) {
            return;
        }
        String wingId = key.getPath();
        if (!ClientCosmeticSettings.wingTrail(wingId)) {
            return;
        }
        // The palette variant picks the leaf colour; legacy standalone items are resolved too.
        String wingVariant = "";
        if (back.getItem() instanceof com.coint.cosmetics.api.PaletteCosmetic palette) {
            var variant = com.coint.cosmetics.api.CosmeticVariants.variantOfStack(back, palette);
            wingVariant = variant == null ? "" : variant.id();
        }
        SimpleParticleType leaf = switch (wingVariant) {
            case "red_white" -> CosmeticParticles.LEAF_RED_WHITE.get();
            case "black_teal" -> CosmeticParticles.LEAF_BLACK_TEAL.get();
            default -> CosmeticParticles.LEAF.get();
        };
        if (!(player.getAbilities().flying || player.isFallFlying())) {
            return;
        }
        if ((player.tickCount & 3) != 0) {
            return;
        }

        // Spawn behind the torso, not along the look vector: looking straight down used to put
        // leaves right in front of the face. Yaw 0 faces +Z, so "behind" is (sin, -cos).
        double yaw = Math.toRadians(player.yBodyRot);
        double backX = Math.sin(yaw);
        double backZ = -Math.cos(yaw);
        double sideX = Math.cos(yaw);
        double sideZ = Math.sin(yaw);
        var random = player.getRandom();
        int count = 1 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            double side = (random.nextDouble() - 0.5) * 0.9;
            double x = player.getX() + backX * 0.55 + sideX * side;
            double z = player.getZ() + backZ * 0.55 + sideZ * side;
            double y = player.getY() + 1.15 + random.nextDouble() * 0.45;
            double vx = backX * 0.02 + (random.nextDouble() - 0.5) * 0.03;
            double vz = backZ * 0.02 + (random.nextDouble() - 0.5) * 0.03;
            mc.level.addParticle(leaf, x, y, z, vx, -0.01, vz);
        }
    }
}
