package com.coint.cosmetics.network;

import com.coint.cosmetics.CosmeticMod;
import com.coint.cosmetics.api.CosmeticAccess;
import com.coint.cosmetics.api.CosmeticItem;
import com.coint.cosmetics.api.CosmeticRarity;
import com.coint.cosmetics.client.CosmeticClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server to client: open the /cointcosmetics selection menu.
 * <p>
 * Carries everything the menu needs for access colours and the dev tuner:
 * <ul>
 *   <li>{@code allowedMedals} - staff medal ids granted via permission nodes;</li>
 *   <li>{@code usable} - every cosmetic this player can actually equip right now;</li>
 *   <li>{@code tune} - open in the dev placement tuner mode.</li>
 * </ul>
 */
public record S2COpenCosmeticMenuPacket(List<String> allowedMedals, List<String> usable, boolean tune) {
    public S2COpenCosmeticMenuPacket(FriendlyByteBuf buf) {
        this(readList(buf), readList(buf), buf.readBoolean());
    }

    private static List<String> readList(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<String> values = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            values.add(buf.readUtf(64));
        }
        return values;
    }

    public void encode(FriendlyByteBuf buf) {
        writeList(buf, this.allowedMedals);
        writeList(buf, this.usable);
        buf.writeBoolean(this.tune);
    }

    private static void writeList(FriendlyByteBuf buf, List<String> values) {
        buf.writeVarInt(values.size());
        for (String value : values) {
            buf.writeUtf(value, 64);
        }
    }

    /** Server factory: compute which staff medals this player may see. */
    public static S2COpenCosmeticMenuPacket forPlayer(ServerPlayer player) {
        return forPlayer(player, false);
    }

    public static S2COpenCosmeticMenuPacket forPlayer(ServerPlayer player, boolean tune) {
        return new S2COpenCosmeticMenuPacket(allowedMedalsFor(player), usableFor(player), tune);
    }

    /** Staff medals this player may see in the menu (OP / LuckPerms staff / explicit nodes). */
    public static List<String> allowedMedalsFor(ServerPlayer player) {
        CosmeticAccess.invalidateRank(player.getUUID());
        boolean all = player.hasPermissions(2);
        List<String> allowed = new ArrayList<>();
        for (String id : CosmeticAccess.STAFF_MEDAL_IDS) {
            if (all || CosmeticAccess.canUseMedal(player, id)) {
                allowed.add(id);
            }
        }
        return allowed;
    }

    /** Every cosmetic this player can equip right now (mirrors the equip-time validation). */
    public static List<String> usableFor(ServerPlayer player) {
        List<String> ids = new ArrayList<>();
        for (Item item : CosmeticMod.allCosmetics()) {
            if (!(item instanceof CosmeticItem cosmetic)) {
                continue;
            }
            try {
                String id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item).getPath();
                boolean allowed;
                if (cosmetic.rarity() == CosmeticRarity.STAFF) {
                    allowed = CosmeticAccess.canUseMedal(player, id)
                            && CosmeticAccess.canEquipFromMenu(player, cosmetic);
                } else {
                    allowed = CosmeticAccess.canEquipFromMenu(player, cosmetic);
                }
                if (allowed) {
                    ids.add(id);
                }
            } catch (Throwable ignored) {
                // one broken cosmetic must not take the whole menu down
            }
        }
        return ids;
    }

    public static void handle(S2COpenCosmeticMenuPacket packet, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CosmeticClientPacketHandler.handleOpenMenu(packet.allowedMedals(), packet.usable(),
                        packet.tune());
            }
        });
        context.setPacketHandled(true);
    }
}
