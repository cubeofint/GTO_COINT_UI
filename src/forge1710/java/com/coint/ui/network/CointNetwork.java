package com.coint.ui.network;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;

import com.coint.ui.CointUiMod;
import com.coint.ui.forge.LegacyServer;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

/** Forge's packet handlers run on Netty. Game state is changed only at tick boundaries. */
public final class CointNetwork {

    private static final int MAX_DS = 262_144;
    private static final int MAX_TEXT = 256;
    private static final int MAX_ARGS = 54;
    private static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("coint1710");
    private static final ArrayBlockingQueue<Pending> SERVER_QUEUE = new ArrayBlockingQueue<>(512);

    private record Pending(NetHandlerPlayServer handler, Action request) {}

    private CointNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(ActionHandler.class, Action.class, 0, Side.SERVER);
        CHANNEL.registerMessage(ViewHandler.class, View.class, 1, Side.CLIENT);
    }

    public static void send(EntityPlayerMP player, String part, NBTTagCompound payload) {
        CHANNEL.sendTo(new View(part, payload), player);
    }

    public static void action(String verb, String text, long value, long revision, int... args) {
        CHANNEL.sendToServer(new Action(verb, text, value, revision, args));
    }

    public static void drain() {
        for (int i = 0; i < 128; i++) {
            Pending pending = SERVER_QUEUE.poll();
            if (pending == null) return;
            EntityPlayerMP player = pending.handler.playerEntity;
            if (player.playerNetServerHandler != pending.handler
                || LegacyServer.player(player.getUniqueID()) != player) {
                continue;
            }
            try {
                ServerActions.execute(player, pending.request);
            } catch (RuntimeException e) {
                CointUiMod.LOGGER
                    .warn("COINT action {} failed for {}", pending.request.verb, player.getCommandSenderName(), e);
                BpNetwork.notice(player, "Ошибка выполнения действия.");
            }
        }
    }

    public static void clear() {
        SERVER_QUEUE.clear();
    }

    public static final class Action implements IMessage {

        String verb = "";
        String text = "";
        long value;
        long revision;
        int[] args = {};
        boolean valid;

        public Action() {}

        private Action(String verb, String text, long value, long revision, int[] args) {
            this.verb = verb;
            this.text = text;
            this.value = value;
            this.revision = revision;
            this.args = args;
        }

        @Override
        public void toBytes(ByteBuf out) {
            ByteBufUtils.writeUTF8String(out, verb);
            ByteBufUtils.writeUTF8String(out, text);
            out.writeLong(value)
                .writeLong(revision);
            out.writeByte(args.length);
            for (int arg : args) out.writeInt(arg);
        }

        @Override
        public void fromBytes(ByteBuf in) {
            if (in.readableBytes() > 2 * MAX_TEXT + MAX_ARGS * 4 + 128) return;
            try {
                verb = ByteBufUtils.readUTF8String(in);
                text = ByteBufUtils.readUTF8String(in);
                if (verb.length() > 24 || text.getBytes(StandardCharsets.UTF_8).length > MAX_TEXT) return;
                value = in.readLong();
                revision = in.readLong();
                int count = in.readUnsignedByte();
                if (count > MAX_ARGS || in.readableBytes() != count * 4) return;
                args = new int[count];
                for (int i = 0; i < count; i++) args[i] = in.readInt();
                valid = true;
            } catch (RuntimeException ignored) {
                valid = false;
            }
        }
    }

    public static final class ActionHandler implements IMessageHandler<Action, IMessage> {

        @Override
        public IMessage onMessage(Action message, MessageContext context) {
            if (message.valid) SERVER_QUEUE.offer(new Pending(context.getServerHandler(), message));
            return null;
        }
    }

    public static final class View implements IMessage {

        private String part;
        private NBTTagCompound payload;

        public View() {}

        private View(String part, NBTTagCompound payload) {
            this.part = part;
            this.payload = payload;
        }

        @Override
        public void toBytes(ByteBuf out) {
            try {
                byte[] data = CompressedStreamTools.compress(payload);
                if (data.length > MAX_DS) return;
                ByteBufUtils.writeUTF8String(out, part);
                out.writeBytes(data);
            } catch (IOException e) {
                CointUiMod.LOGGER.warn("Cannot serialize COINT view {}", part, e);
            }
        }

        @Override
        public void fromBytes(ByteBuf in) {
            if (!in.isReadable() || in.readableBytes() > MAX_DS + 40) return;
            try {
                part = ByteBufUtils.readUTF8String(in);
                byte[] data = new byte[in.readableBytes()];
                in.readBytes(data);
                payload = CompressedStreamTools.func_152457_a(data, new NBTSizeTracker(4L * 1024 * 1024));
            } catch (IOException | RuntimeException ignored) {
                payload = null;
            }
        }
    }

    public static final class ViewHandler implements IMessageHandler<View, IMessage> {

        @Override
        public IMessage onMessage(View message, MessageContext context) {
            if (message.payload != null) {
                CointUiMod.proxy.receive(message.part, message.payload, context.netHandler);
            }
            return null;
        }
    }
}
