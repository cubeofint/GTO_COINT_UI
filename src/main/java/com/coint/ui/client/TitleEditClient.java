package com.coint.ui.client;

import com.coint.ui.npc.TextLabelEntity;
import com.coint.ui.network.TitleEditPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Shift+RMB on a floating title (OP) opens the title editor. */
@Mod.EventBusSubscriber(modid = "coint_ui", value = Dist.CLIENT)
public final class TitleEditClient {
    private TitleEditClient() {}

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null) return;
            if (!mc.player.isShiftKeyDown()) return;
            TextLabelEntity target = findTarget(mc);
            if (target == null) return;
            event.setCanceled(true);
            event.setSwingHand(false);
            TitleEditPackets.request(target.getId());
        } catch (Throwable ignored) {
            // never break input handling
        }
    }

    private static TextLabelEntity findTarget(Minecraft mc) {
        Player player = mc.player;
        if (player == null || mc.level == null) return null;
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        double reach = 18.0D;
        TextLabelEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (TextLabelEntity label : mc.level.getEntitiesOfClass(TextLabelEntity.class,
                player.getBoundingBox().inflate(reach), e -> e != null && !e.getText().isBlank())) {
            float[] wh = panelWorldSize(label.getText());
            float hw = wh[0];
            float vh = wh[1];
            double x = label.getX(), y = label.getY(), z = label.getZ();
            AABB box = new AABB(x - hw, y - vh - 0.25D, z - hw,
                    x + hw, y + vh + 0.25D, z + hw);
            double t = intersect(eye, look, box, reach);
            if (t >= 0.0D && t < bestDist) {
                bestDist = t;
                best = label;
            }
        }
        return best;
    }

    private static float[] panelWorldSize(String raw) {
        String text = raw == null ? "" : raw.replace("\\n", "\n");
        int maxLine = 1;
        int lines = 0;
        for (String p : text.split("\n", -1)) {
            int len = p.trim().length();
            maxLine = Math.max(maxLine, Math.min(len, 26));
            lines += Math.max(1, (len + 21) / 22);
        }
        float width = Math.min(6.5F, 0.55F + maxLine * 0.115F);
        float height = Math.min(4.0F, 0.22F + lines * 0.30F);
        return new float[]{width * 0.5F, height};
    }

    /** Ray vs AABB, returns hit distance or -1. */
    private static double intersect(Vec3 origin, Vec3 dir, AABB box, double maxDist) {
        double[] o = {origin.x, origin.y, origin.z};
        double[] d = {dir.x, dir.y, dir.z};
        double[] min = {box.minX, box.minY, box.minZ};
        double[] max = {box.maxX, box.maxY, box.maxZ};
        double tmin = 0.0D;
        double tmax = maxDist;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1.0E-7D) {
                if (o[i] < min[i] || o[i] > max[i]) return -1.0D;
            } else {
                double t1 = (min[i] - o[i]) / d[i];
                double t2 = (max[i] - o[i]) / d[i];
                if (t1 > t2) {
                    double tmp = t1;
                    t1 = t2;
                    t2 = tmp;
                }
                tmin = Math.max(tmin, t1);
                tmax = Math.min(tmax, t2);
                if (tmin > tmax) return -1.0D;
            }
        }
        return tmin >= 0.0D && tmin <= maxDist ? tmin : -1.0D;
    }
}
