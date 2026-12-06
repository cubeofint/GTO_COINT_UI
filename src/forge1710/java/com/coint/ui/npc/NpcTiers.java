package com.coint.ui.npc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.entity.player.EntityPlayerMP;

import com.coint.economy.economy.EconomyConfig;

public final class NpcTiers {

    private NpcTiers() {}

    public static List<String> all() {
        List<String> tiers = new ArrayList<>();
        tiers.add("stone");
        tiers.addAll(EconomyConfig.tradeTiers());
        return tiers;
    }

    public static int of(EntityPlayerMP player) {
        if (player.getTeam() != null && EconomyConfig.tradeTiersFromTeam()) {
            int tier = index(
                player.getTeam()
                    .getRegisteredName());
            if (tier >= 0) return tier;
        }
        return 0;
    }

    public static int index(String name) {
        if (name == null) return -1;
        List<String> tiers = all();
        for (int i = 0; i < tiers.size(); i++) {
            if (tiers.get(i)
                .equalsIgnoreCase(name.trim())) return i;
        }
        return -1;
    }

    public static String name(int index) {
        List<String> tiers = all();
        return index >= 0 && index < tiers.size() ? tiers.get(index)
            .toUpperCase(Locale.ROOT) : "—";
    }
}
