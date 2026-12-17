package com.coint.economy.trade;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** S2C: open the ModernUI board placement debugger with the current values. */
public final class OpenBoardDebugPacket {
    private final float right;
    private final float front;
    private final float up;
    private final float width;
    private final float height;

    public OpenBoardDebugPacket(float right, float front, float up, float width, float height) {
        this.right = right;
        this.front = front;
        this.up = up;
        this.width = width;
        this.height = height;
    }

    public static void encode(OpenBoardDebugPacket m, FriendlyByteBuf buf) {
        buf.writeFloat(m.right);
        buf.writeFloat(m.front);
        buf.writeFloat(m.up);
        buf.writeFloat(m.width);
        buf.writeFloat(m.height);
    }

    public static OpenBoardDebugPacket decode(FriendlyByteBuf buf) {
        return new OpenBoardDebugPacket(buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat());
    }

    public static void handle(OpenBoardDebugPacket m, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        if (!c.getDirection().getReceptionSide().isClient()) {
            c.setPacketHandled(true);
            return;
        }
        TradeBoardGizmo.Data d = TradeBoardGizmo.get();
        d.right = m.right;
        d.front = m.front;
        d.up = m.up;
        d.width = m.width;
        d.height = m.height;
        com.coint.ui.client.mui.MuiDashboard.openBoardDebug();
        c.setPacketHandled(true);
    }
}
