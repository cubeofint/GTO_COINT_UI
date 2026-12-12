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

    public BrandingPacket(String badge, String serverLine) {
        this.badge = badge == null ? "" : badge;
        this.serverLine = serverLine == null ? "" : serverLine;
    }

    public static void encode(BrandingPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUtf(packet.badge, 128);
        buffer.writeUtf(packet.serverLine, 256);
    }

    public static BrandingPacket decode(FriendlyByteBuf buffer) {
        return new BrandingPacket(buffer.readUtf(128), buffer.readUtf(256));
    }

    public static void handle(BrandingPacket packet, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.coint.ui.client.ClientBranding.apply(packet.badge, packet.serverLine)));
        ctx.setPacketHandled(true);
    }
}
