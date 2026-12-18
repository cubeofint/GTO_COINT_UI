package com.coint.ui.network;

import com.coint.ui.CointUiMod;
import com.coint.ui.npc.NpcEntity;
import com.coint.ui.npc.NpcIngredient;
import com.coint.ui.npc.NpcMenuData;
import com.coint.ui.npc.NpcQuests;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server-authoritative daily contract board. */
public final class NpcNetwork {

    private static final String PROTOCOL = "6";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CointUiMod.MOD_ID, "npc"),
            () -> PROTOCOL, NetworkRegistry.acceptMissingOr(PROTOCOL), PROTOCOL::equals);

    private NpcNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(OpenPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OpenPacket::encode).decoder(OpenPacket::decode)
                .consumerMainThread(OpenPacket::handle).add();
        CHANNEL.messageBuilder(ClaimPacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ClaimPacket::encode).decoder(ClaimPacket::decode)
                .consumerMainThread(ClaimPacket::handle).add();
        CHANNEL.messageBuilder(RevealPacket.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RevealPacket::encode).decoder(RevealPacket::decode)
                .consumerMainThread(RevealPacket::handle).add();
        CHANNEL.messageBuilder(RefreshPacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RefreshPacket::encode).decoder(RefreshPacket::decode)
                .consumerMainThread(RefreshPacket::handle).add();
        CHANNEL.messageBuilder(AdminRequestPacket.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AdminRequestPacket::encode).decoder(AdminRequestPacket::decode)
                .consumerMainThread(AdminRequestPacket::handle).add();
        CHANNEL.messageBuilder(AdminDataPacket.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AdminDataPacket::encode).decoder(AdminDataPacket::decode)
                .consumerMainThread(AdminDataPacket::handle).add();
        CHANNEL.messageBuilder(AdminSavePacket.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AdminSavePacket::encode).decoder(AdminSavePacket::decode)
                .consumerMainThread(AdminSavePacket::handle).add();
        CHANNEL.messageBuilder(AdminResultPacket.class, 7, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AdminResultPacket::encode).decoder(AdminResultPacket::decode)
                .consumerMainThread(AdminResultPacket::handle).add();
        CHANNEL.messageBuilder(BuyTokenPacket.class, 8, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BuyTokenPacket::encode).decoder(BuyTokenPacket::decode)
                .consumerMainThread(BuyTokenPacket::handle).add();
        CHANNEL.messageBuilder(BuyTokenResultPacket.class, 9, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BuyTokenResultPacket::encode).decoder(BuyTokenResultPacket::decode)
                .consumerMainThread(BuyTokenResultPacket::handle).add();
        CHANNEL.messageBuilder(Repair.class, 10, net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER)
                .encoder(Repair::encode).decoder(Repair::decode).consumerMainThread(Repair::handle).add();
        CHANNEL.messageBuilder(RepairReply.class, 11, net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RepairReply::encode).decoder(RepairReply::decode).consumerMainThread(RepairReply::handle).add();
    }

    public static void repair(String run, String item, int amount) {
        CHANNEL.sendToServer(new Repair(run, item, amount));
    }

    private record Repair(String run, String item, int amount) {
        private static final java.util.Map<ServerPlayer, Integer> last = new java.util.WeakHashMap<>();
        void encode(FriendlyByteBuf b) { b.writeUtf(run,36).writeUtf(item,96).writeVarInt(amount); }
        static Repair decode(FriendlyByteBuf b) { return new Repair(b.readUtf(36), b.readUtf(96), b.readVarInt()); }
        @SuppressWarnings("unchecked")
        java.util.Map<String,String> request(ServerPlayer p) {
            var npc = NpcQuests.npcNear(p,"Engineer");
            if (npc==null || npc.isStatue() || !npc.isAlive() || p.distanceToSqr(npc)>64 || !p.hasLineOfSight(npc))
                return java.util.Map.of("notice","Подойдите к Игорю на спавне.");
            var era = com.coint.ui.npc.NpcTiers.name(com.coint.ui.npc.NpcTiers.of(p));
            try {
                var type=Class.forName("Crazer.cubeofinterest.cointcoregto.HubGateRepair");
                return (java.util.Map<String,String>)type.getMethod("request",ServerPlayer.class,String.class,
                        String.class,String.class,int.class).invoke(null,p,era,run,item,amount);
            } catch (ClassNotFoundException | NoSuchMethodException unavailable) {
                return java.util.Map.of("notice","Станция пока не принимает детали.");
            } catch (ReflectiveOperationException | LinkageError error) {
                org.apache.logging.log4j.LogManager.getLogger("CointUI:Engineer").error("Repair request failed", error);
                return java.util.Map.of("notice","Нет ответа станции. Проверьте состояние ремонта.");
            }
        }
        static void handle(Repair packet, Supplier<NetworkEvent.Context> ctx) {
            var player=ctx.get().getSender();
            ctx.get().setPacketHandled(true);
            if(player==null || player instanceof net.minecraftforge.common.util.FakePlayer) return;
            if (packet.run == null || packet.run.isBlank() || packet.item == null || packet.item.isBlank()
                    || packet.amount <= 0 || packet.amount > 4096) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RepairReply(
                        java.util.Map.of("notice", "Некорректный запрос ремонта.")));
                return;
            }
            int now=player.server.getTickCount();
            if(now-last.getOrDefault(player,now-3)<3) {
                CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new RepairReply(
                        java.util.Map.of("notice","Дождитесь проверки и обновите список.")));
                return;
            }
            last.put(player,now);
            CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new RepairReply(packet.request(player)));
        }
    }

    private record RepairReply(java.util.Map<String,String> values) {
        void encode(FriendlyByteBuf b) {
            b.writeVarInt(values.size());
            values.forEach((key,value)->b.writeUtf(key,96).writeUtf(value,384));
        }
        static RepairReply decode(FriendlyByteBuf b) {
            var map=new java.util.LinkedHashMap<String,String>();
            int size=b.readVarInt();
            if(size<0 || size>32) throw new IllegalArgumentException("Invalid repair summary");
            for(int i=0;i<size;i++)map.put(b.readUtf(96),b.readUtf(384));
            return new RepairReply(map);
        }
        static void handle(RepairReply packet, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            ctx.get().setPacketHandled(true);
            com.coint.ui.client.mui.NpcFragment.repairReply(packet.values);
        }
    }

    public static void open(ServerPlayer player, NpcEntity npc) {
        if (player == null || npc == null) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new OpenPacket(NpcQuests.build(player, npc.getNpcId())));
    }

    public static void claim(String npcId, int slot) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new ClaimPacket(npcId, slot));
    }

    public static void reveal(String npcId, int slot) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new RevealPacket(npcId, slot));
    }

    public static void refresh(String npcId) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new RefreshPacket(npcId));
    }

    public static void requestAdmin() {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new AdminRequestPacket());
    }

    /** Engineer shop: buy 1..64 Trade Tokens from the server-authoritative shop. */
    public static void buyToken(String npcId, int quantity) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new BuyTokenPacket(npcId == null ? "Engineer" : npcId, quantity));
    }

    public static void saveAdmin(String json) {
        if (!com.coint.ui.client.ServerCompat.isHomeServer()) return;
        CHANNEL.sendToServer(new AdminSavePacket(json));
    }

    public static final class OpenPacket {
        private final NpcMenuData data;

        public OpenPacket(NpcMenuData data) {
            this.data = data;
        }

        static void encode(OpenPacket packet, FriendlyByteBuf buf) {
            NpcMenuData data = packet.data;
            buf.writeUtf(data.npcId(), 32);
            buf.writeUtf(data.tierName(), 24);
            buf.writeVarInt(data.tierIndex());
            buf.writeVarInt(data.picksLeft());
            buf.writeVarInt(data.picksTotal());
            buf.writeVarInt(data.entries().size());
            for (NpcMenuData.Entry entry : data.entries()) {
                buf.writeVarInt(entry.slot());
                buf.writeUtf(entry.kind(), 32);
                buf.writeUtf(entry.tier(), 16);
                buf.writeBoolean(entry.revealed());
                buf.writeBoolean(entry.done());
                buf.writeBoolean(entry.tierOk());
                buf.writeVarInt(entry.rewardXp());
                buf.writeVarInt(entry.rewardG());
                buf.writeUtf(entry.title(), 128);
                buf.writeUtf(entry.description(), 512);
                buf.writeVarInt(entry.rewardItems().size());
                for (net.minecraft.world.item.ItemStack reward : entry.rewardItems()) {
                    buf.writeItemStack(reward, false);
                }
                buf.writeVarInt(entry.ingredients().size());
                for (NpcIngredient ing : entry.ingredients()) {
                    buf.writeUtf(ing.itemId(), 64);
                    buf.writeUtf(ing.fluidId(), 64);
                    buf.writeVarInt(ing.need());
                    buf.writeVarInt(ing.have());
                    buf.writeItemStack(ing.stack() == null
                            ? net.minecraft.world.item.ItemStack.EMPTY : ing.stack(), false);
                }
            }
        }

        static OpenPacket decode(FriendlyByteBuf buf) {
            String npcId = buf.readUtf(32);
            String tierName = buf.readUtf(24);
            int tierIndex = buf.readVarInt();
            int picksLeft = buf.readVarInt();
            int picksTotal = buf.readVarInt();
            int size = Math.max(0, Math.min(64, buf.readVarInt()));
            List<NpcMenuData.Entry> entries = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                int slot = buf.readVarInt();
                String kind = buf.readUtf(32);
                String tier = buf.readUtf(16);
                boolean revealed = buf.readBoolean();
                boolean done = buf.readBoolean();
                boolean tierOk = buf.readBoolean();
                int xp = buf.readVarInt();
                int g = buf.readVarInt();
                String title = buf.readUtf(128);
                String description = buf.readUtf(512);
                int rewardCount = Math.max(0, Math.min(16, buf.readVarInt()));
                List<net.minecraft.world.item.ItemStack> rewards =
                        new ArrayList<>(rewardCount);
                for (int r = 0; r < rewardCount; r++) {
                    rewards.add(buf.readItem());
                }
                int lines = Math.max(0, Math.min(8, buf.readVarInt()));
                List<NpcIngredient> ingredients = new ArrayList<>(lines);
                for (int l = 0; l < lines; l++) {
                    String itemId = buf.readUtf(64);
                    String fluidId = buf.readUtf(64);
                    int need = buf.readVarInt();
                    int have = buf.readVarInt();
                    net.minecraft.world.item.ItemStack stack = buf.readItem();
                    ingredients.add(new NpcIngredient(itemId, fluidId, need, have, stack));
                }
                entries.add(new NpcMenuData.Entry(slot, kind, List.copyOf(ingredients),
                        revealed, done, tierOk, tier, xp, g, title, description,
                        List.copyOf(rewards)));
            }
            return new OpenPacket(new NpcMenuData(npcId, tierName, tierIndex, picksLeft,
                    picksTotal, List.copyOf(entries)));
        }

        static void handle(OpenPacket packet, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            ctx.get().setPacketHandled(true);
            com.coint.ui.client.mui.NpcFragment.open(packet.data);
        }
    }

    public static final class ClaimPacket {
        private final String npcId;
        private final int slot;

        public ClaimPacket(String npcId, int slot) {
            this.npcId = npcId;
            this.slot = slot;
        }

        static void encode(ClaimPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.npcId, 32);
            buf.writeVarInt(packet.slot);
        }

        static ClaimPacket decode(FriendlyByteBuf buf) {
            return new ClaimPacket(buf.readUtf(32), buf.readVarInt());
        }

        static void handle(ClaimPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                NpcQuests.Result result = NpcQuests.claim(player, packet.npcId, packet.slot);
                NpcMenuData data = NpcQuests.build(player, packet.npcId);
                if (result == NpcQuests.Result.OK) {
                    NpcMenuData.Entry entry = data.entries().stream()
                            .filter(e -> e.slot() == packet.slot).findFirst().orElse(null);
                    int xp = entry == null ? 0 : entry.rewardXp();
                    int g = entry == null ? 0 : entry.rewardG();
                    player.displayClientMessage(Component.literal("Контракт выполнен: +"
                                    + xp + " XP, +" + g + " G")
                            .withStyle(ChatFormatting.GOLD), false);
                } else {
                    player.displayClientMessage(Component.literal(errorText(result))
                            .withStyle(ChatFormatting.RED), false);
                }
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenPacket(data));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class RevealPacket {
        private final String npcId;
        private final int slot;

        public RevealPacket(String npcId, int slot) {
            this.npcId = npcId;
            this.slot = slot;
        }

        static void encode(RevealPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.npcId, 32);
            buf.writeVarInt(packet.slot);
        }

        static RevealPacket decode(FriendlyByteBuf buf) {
            return new RevealPacket(buf.readUtf(32), buf.readVarInt());
        }

        static void handle(RevealPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                NpcQuests.Result result = NpcQuests.reveal(player, packet.npcId, packet.slot);
                if (result != NpcQuests.Result.OK) {
                    player.displayClientMessage(Component.literal(errorText(result))
                            .withStyle(ChatFormatting.RED), false);
                }
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new OpenPacket(NpcQuests.build(player, packet.npcId)));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class RefreshPacket {
        private final String npcId;

        public RefreshPacket(String npcId) {
            this.npcId = npcId;
        }

        static void encode(RefreshPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.npcId, 32);
        }

        static RefreshPacket decode(FriendlyByteBuf buf) {
            return new RefreshPacket(buf.readUtf(32));
        }

        static void handle(RefreshPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                NpcEntity npc = NpcQuests.npcNear(player, packet.npcId);
                if (npc != null) open(player, npc);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /* ------------------------------------------------------ contract admin */

    public static final class AdminRequestPacket {
        public AdminRequestPacket() {}

        static void encode(AdminRequestPacket packet, FriendlyByteBuf buf) {}

        static AdminRequestPacket decode(FriendlyByteBuf buf) {
            return new AdminRequestPacket();
        }

        static void handle(AdminRequestPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && player.hasPermissions(2)) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new AdminDataPacket(com.coint.ui.npc.ContractStore.json()));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class AdminDataPacket {
        private final String json;

        public AdminDataPacket(String json) {
            this.json = json;
        }

        static void encode(AdminDataPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.json, 4_000_000);
        }

        static AdminDataPacket decode(FriendlyByteBuf buf) {
            return new AdminDataPacket(buf.readUtf(4_000_000));
        }

        static void handle(AdminDataPacket packet, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            ctx.get().setPacketHandled(true);
            com.coint.ui.client.mui.ContractAdminFragment.open(packet.json);
        }
    }

    public static final class AdminSavePacket {
        private final String json;

        public AdminSavePacket(String json) {
            this.json = json;
        }

        static void encode(AdminSavePacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.json, 4_000_000);
        }

        static AdminSavePacket decode(FriendlyByteBuf buf) {
            return new AdminSavePacket(buf.readUtf(4_000_000));
        }

        static void handle(AdminSavePacket packet, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && player.hasPermissions(2)) {
                java.util.List<String> errors =
                        com.coint.ui.npc.ContractStore.saveJson(packet.json);
                if (errors.isEmpty()) {
                    com.coint.ui.npc.NpcQuests.resetAllOnline(player.getServer());
                }
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new AdminResultPacket(errors, com.coint.ui.npc.ContractStore.json()));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class AdminResultPacket {
        private final java.util.List<String> errors;
        private final String json;

        public AdminResultPacket(java.util.List<String> errors, String json) {
            this.errors = errors;
            this.json = json;
        }

        static void encode(AdminResultPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.errors.size());
            for (String error : packet.errors) buf.writeUtf(error, 512);
            buf.writeUtf(packet.json, 4_000_000);
        }

        static AdminResultPacket decode(FriendlyByteBuf buf) {
            int size = Math.max(0, Math.min(64, buf.readVarInt()));
            java.util.List<String> errors = new java.util.ArrayList<>(size);
            for (int i = 0; i < size; i++) errors.add(buf.readUtf(512));
            return new AdminResultPacket(errors, buf.readUtf(4_000_000));
        }

        static void handle(AdminResultPacket packet, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            ctx.get().setPacketHandled(true);
            com.coint.ui.client.mui.ContractAdminFragment.result(packet.errors, packet.json);
        }
    }

    /* ------------------------------------------------------------- Engineer shop */

    public static final class BuyTokenPacket {
        private final String npcId;
        private final int quantity;

        public BuyTokenPacket(String npcId, int quantity) {
            this.npcId = npcId;
            this.quantity = quantity;
        }

        static void encode(BuyTokenPacket packet, FriendlyByteBuf buf) {
            buf.writeUtf(packet.npcId == null ? "Engineer" : packet.npcId, 32);
            buf.writeVarInt(packet.quantity);
        }

        static BuyTokenPacket decode(FriendlyByteBuf buf) {
            return new BuyTokenPacket(buf.readUtf(32), buf.readVarInt());
        }

        static void handle(BuyTokenPacket packet, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                int qty = Math.max(1, Math.min(NpcQuests.TRADE_TOKEN_MAX_QTY, packet.quantity));
                NpcQuests.Result result = NpcQuests.buyToken(player, packet.npcId, qty);
                boolean ok = result == NpcQuests.Result.OK;
                String message;
                long balance = com.coint.integration.EconomyBridge.balance(player.getUUID());
                if (ok) {
                    long total = NpcQuests.TRADE_TOKEN_PRICE * qty;
                    message = "Куплено: " + qty + " × Торговый токен за "
                            + com.coint.economy.economy.GluonMath.format(total) + " глюонов";
                    player.displayClientMessage(Component.literal(message)
                            .withStyle(ChatFormatting.GOLD), false);
                } else {
                    message = shopErrorText(result);
                    player.displayClientMessage(Component.literal(message)
                            .withStyle(ChatFormatting.RED), false);
                }
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new BuyTokenResultPacket(ok, message, balance));
            }
            ctx.get().setPacketHandled(true);
        }
    }

    public static final class BuyTokenResultPacket {
        private final boolean ok;
        private final String message;
        private final long balance;

        public BuyTokenResultPacket(boolean ok, String message, long balance) {
            this.ok = ok;
            this.message = message == null ? "" : message;
            this.balance = balance;
        }

        static void encode(BuyTokenResultPacket packet, FriendlyByteBuf buf) {
            buf.writeBoolean(packet.ok);
            buf.writeUtf(packet.message, 256);
            buf.writeLong(packet.balance);
        }

        static BuyTokenResultPacket decode(FriendlyByteBuf buf) {
            return new BuyTokenResultPacket(buf.readBoolean(), buf.readUtf(256), buf.readLong());
        }

        static void handle(BuyTokenResultPacket packet, Supplier<NetworkEvent.Context> ctx) {
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                ctx.get().setPacketHandled(true);
                return;
            }
            if (packet.ok) {
                com.coint.ui.client.ClientWallet.setBalance(packet.balance);
            }
            com.coint.ui.client.mui.NpcFragment.shopResult(packet.ok, packet.message);
            ctx.get().setPacketHandled(true);
        }
    }

    private static String shopErrorText(NpcQuests.Result result) {
        return switch (result) {
            case NPC -> "Инженер рядом не найден.";
            case NO_FUNDS -> "Не хватает глюонов.";
            case FULL -> "В инвентаре нет места.";
            case ECONOMY -> "Экономика недоступна.";
            default -> "Не удалось купить токен.";
        };
    }

    private static String errorText(NpcQuests.Result result) {
        return switch (result) {
            case NPC -> "NPC рядом нет.";
            case SLOT -> "Неверный слот.";
            case HIDDEN -> "Сначала открой контракт.";
            case ALREADY -> "Этот контракт уже открыт.";
            case LIMIT -> "На сегодня выбор контрактов закончен — сброс в 00:00 МСК.";
            case DONE -> "Этот контракт уже выполнен.";
            case TIER -> "Твоя эпоха слишком низкая.";
            case ITEMS -> "Не хватает предметов.";
            case FLUIDS -> "Не хватает жидкостей в капсулах или баках.";
            case ECONOMY -> "Экономика недоступна.";
            case NO_FUNDS -> "Не хватает глюонов.";
            case FULL -> "В инвентаре нет места.";
            default -> "Не удалось выполнить контракт.";
        };
    }
}
