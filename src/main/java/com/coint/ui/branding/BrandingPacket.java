package com.coint.ui.branding;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Sends the server's menu branding to a joining player. */
public final class BrandingPacket {
    private final String badge;
    private final String serverLine;
    private final String edition;

    public BrandingPacket(String badge, String serverLine, String edition) {
        this.badge = badge == null ? "" : badge;
        this.serverLine = serverLine == null ? "" : serverLine;
        this.edition = edition == null ? "" : edition;
    }

    public static void encode(BrandingPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUtf(packet.badge, 128);
        buffer.writeUtf(packet.serverLine, 256);
        buffer.writeUtf(packet.edition, 16);
    }

    public static BrandingPacket decode(FriendlyByteBuf buffer) {
        return new BrandingPacket(buffer.readUtf(128), buffer.readUtf(256), buffer.readUtf(16));
    }

    public static void handle(BrandingPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        if (!ctx.getDirection().getReceptionSide().isClient()) {
            ctx.setPacketHandled(true);
            return;
        }
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.coint.ui.client.ClientBranding.apply(
                        packet.badge, packet.serverLine, packet.edition)));
        ctx.setPacketHandled(true);
    }
}
