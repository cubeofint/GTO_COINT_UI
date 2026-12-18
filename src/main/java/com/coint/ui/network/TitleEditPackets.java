package com.coint.ui.network;

import com.coint.ui.npc.TextLabelEntity;
import com.coint.ui.npc.TitleDoc;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Open/save flow of the Shift+RMB title editor. */
public final class TitleEditPackets {
    private TitleEditPackets() {}

    public static void request(int entityId) {
        BpNetwork.sendToServer(new RequestPacket(entityId));
    }

    public static void save(int entityId, String text, String styleJson) {
        BpNetwork.sendToServer(new SavePacket(entityId, text, styleJson));
    }

    public static void delete(int entityId) {
        BpNetwork.sendToServer(new DeletePacket(entityId));
    }

    /** C2S: player pressed Shift+RMB while aiming at a title label. */
    public static final class RequestPacket {
        private final int entityId;

        public RequestPacket(int entityId) { this.entityId = entityId; }

        static void encode(RequestPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entityId);
        }

        static RequestPacket decode(FriendlyByteBuf buf) {
            return new RequestPacket(buf.readVarInt());
        }

        static void handle(RequestPacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            ServerPlayer player = c.getSender();
            if (player != null) {
                Entity e = player.level().getEntity(m.entityId);
                if (!(e instanceof TextLabelEntity label)) {
                    player.displayClientMessage(Component.literal("Тайтл не найден."), true);
                } else if (!player.hasPermissions(2)) {
                    player.displayClientMessage(Component.literal("Нужны OP-права (2)."), true);
                } else if (player.distanceToSqr(label) > 32.0D * 32.0D) {
                    player.displayClientMessage(Component.literal("Тайтл слишком далеко."), true);
                } else {
                    BpNetwork.CHANNEL.send(
                            net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player),
                            new OpenPacket(label.getId(), label.getText(), label.getStyleData()));
                }
            }
            c.setPacketHandled(true);
        }
    }

    /** S2C: opens the editor with the current document. */
    public static final class OpenPacket {
        private final int entityId;
        private final String text;
        private final String styleJson;

        public OpenPacket(int entityId, String text, String styleJson) {
            this.entityId = entityId;
            this.text = text == null ? "" : text;
            this.styleJson = styleJson == null ? "" : styleJson;
        }

        static void encode(OpenPacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entityId);
            buf.writeUtf(m.text, 1024);
            buf.writeUtf(m.styleJson, 32767);
        }

        static OpenPacket decode(FriendlyByteBuf buf) {
            return new OpenPacket(buf.readVarInt(), buf.readUtf(1024), buf.readUtf(32767));
        }

        static void handle(OpenPacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            if (c.getDirection().getReceptionSide().isClient()) {
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                        net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.coint.ui.client.TitleEditorScreen.open(
                                m.entityId, m.text, m.styleJson));
            }
            c.setPacketHandled(true);
        }
    }

    /** C2S: deletes the title label (OP only). */
    public static final class DeletePacket {
        private final int entityId;

        public DeletePacket(int entityId) { this.entityId = entityId; }

        static void encode(DeletePacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entityId);
        }

        static DeletePacket decode(FriendlyByteBuf buf) {
            return new DeletePacket(buf.readVarInt());
        }

        static void handle(DeletePacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            ServerPlayer player = c.getSender();
            if (player != null) {
                Entity e = player.level().getEntity(m.entityId);
                if (!(e instanceof TextLabelEntity label)) {
                    player.displayClientMessage(Component.literal("Тайтл не найден."), true);
                } else if (!player.hasPermissions(2)) {
                    player.displayClientMessage(Component.literal("Нужны OP-права (2)."), true);
                } else if (player.distanceToSqr(label) > 32.0D * 32.0D) {
                    player.displayClientMessage(Component.literal("Тайтл слишком далеко."), true);
                } else {
                    label.discard();
                    player.displayClientMessage(Component.literal("Тайтл удалён."), true);
                }
            }
            c.setPacketHandled(true);
        }
    }

    /** C2S: saves the edited document back to the title label. */
    public static final class SavePacket {
        private final int entityId;
        private final String text;
        private final String styleJson;

        public SavePacket(int entityId, String text, String styleJson) {
            this.entityId = entityId;
            this.text = text == null ? "" : text;
            this.styleJson = styleJson == null ? "" : styleJson;
        }

        static void encode(SavePacket m, FriendlyByteBuf buf) {
            buf.writeVarInt(m.entityId);
            buf.writeUtf(m.text, 1024);
            buf.writeUtf(m.styleJson, 32767);
        }

        static SavePacket decode(FriendlyByteBuf buf) {
            return new SavePacket(buf.readVarInt(), buf.readUtf(1024), buf.readUtf(32767));
        }

        static void handle(SavePacket m, Supplier<NetworkEvent.Context> ctx) {
            NetworkEvent.Context c = ctx.get();
            ServerPlayer player = c.getSender();
            if (player != null) {
                Entity e = player.level().getEntity(m.entityId);
                if (!(e instanceof TextLabelEntity label)) {
                    player.displayClientMessage(Component.literal("Тайтл не найден."), true);
                } else if (!player.hasPermissions(2)) {
                    player.displayClientMessage(Component.literal("Нужны OP-права (2)."), true);
                } else if (player.distanceToSqr(label) > 32.0D * 32.0D) {
                    player.displayClientMessage(Component.literal("Тайтл слишком далеко."), true);
                } else if (m.text.trim().isEmpty()) {
                    player.displayClientMessage(Component.literal("Текст тайтла не может быть пустым."), true);
                } else {
                    TitleDoc doc = TitleDoc.parse(m.text, m.styleJson);
                    label.setDocument(doc);
                    player.displayClientMessage(Component.literal("Тайтл сохранён."), true);
                }
            }
            c.setPacketHandled(true);
        }
    }
}
