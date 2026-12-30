package tech.syren_dev.mod.vwam.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.fml.loading.FMLEnvironment;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Handles network packet registration
 */
public class NetworkHandler {
    private NetworkHandler() {
        /* This utility class should not be instantiated */
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:NetworkHandler");

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        LOGGER.debug("Registering network packets");

        // Create a StreamCodec for CompoundTag
        /*
         * StreamCodec<RegistryFriendlyByteBuf, CompoundTag> nbtCodec = new StreamCodec<RegistryFriendlyByteBuf, CompoundTag>() { // NOSONAR
         *
         * @Override public void encode(RegistryFriendlyByteBuf buf, CompoundTag value) { buf.writeNbt(value); } // NOSONAR
         *
         * @Override public CompoundTag decode(RegistryFriendlyByteBuf buf) { return buf.readNbt(); } }; // NOSONAR
         */

        // Create a StreamCodec for String
        StreamCodec<RegistryFriendlyByteBuf, String> stringCodec = new StreamCodec<RegistryFriendlyByteBuf, String>() {
            @Override
            public void encode(RegistryFriendlyByteBuf buf, String value) {
                buf.writeUtf(value);
            }

            @Override
            public String decode(RegistryFriendlyByteBuf buf) {
                return buf.readUtf(32767);
            }
        };

        // Register OpenVillagerTradeScreenPacket
        StreamCodec<RegistryFriendlyByteBuf, OpenVillagerTradeScreenPacket> codec = new StreamCodec<>() {
            @Override
            public void encode(RegistryFriendlyByteBuf buf, OpenVillagerTradeScreenPacket packet) {
                buf.writeInt(packet.villagerEntityId);
                buf.writeResourceLocation(packet.villageId);
                buf.writeUtf(packet.villageName);
                buf.writeInt(packet.villagerLevel);
                buf.writeResourceLocation(packet.professionId);
                buf.writeNbt(packet.stockpileData);
                buf.writeUtf(packet.statusMessage);
                buf.writeBoolean(packet.interactionLocked);
                buf.writeUtf(packet.professionTradeJson, 1_000_000);
            }

            @Override
            public OpenVillagerTradeScreenPacket decode(RegistryFriendlyByteBuf buf) {
                int villagerEntityId = buf.readInt();
                ResourceLocation villageId = buf.readResourceLocation();
                String villageName = buf.readUtf(32767);
                int villagerLevel = buf.readInt();
                ResourceLocation professionId = buf.readResourceLocation();
                CompoundTag stockpileData = buf.readNbt();
                String statusMessage = buf.readUtf(32767);
                boolean interactionLocked = buf.readBoolean();
                String professionTradeJson = buf.readUtf(1_000_000);
                return new OpenVillagerTradeScreenPacket(villagerEntityId, villageId, villageName, villagerLevel, professionId, stockpileData, statusMessage, interactionLocked, professionTradeJson);
            }
        };

        var type = new net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<OpenVillagerTradeScreenPacket>(OpenVillagerTradeScreenPacket.ID);

        IPayloadHandler<OpenVillagerTradeScreenPacket> openScreenHandler = (packet, context) -> {
            // No-op on dedicated server; client registers a real handler below.
        };
        if (FMLEnvironment.dist.isClient()) {
            openScreenHandler = tech.syren_dev.mod.vwam.client.OpenVillagerTradeScreenClientHandler::handle;
        }

        event.registrar(OpenVillagerTradeScreenPacket.ID.toString()).playToClient(type, codec, openScreenHandler);

        // Register SyncUILayoutsPacket
        StreamCodec<RegistryFriendlyByteBuf, SyncUILayoutsPacket> syncLayoutsCodec = new StreamCodec<>() {
            private static final int MAX_XML_SIZE = 1_000_000;

            @Override
            public void encode(RegistryFriendlyByteBuf buf, SyncUILayoutsPacket packet) {
                buf.writeInt(packet.layouts.size());
                for (var entry : packet.layouts.entrySet()) {
                    buf.writeResourceLocation(entry.getKey());
                    buf.writeUtf(entry.getValue(), MAX_XML_SIZE);
                }
            }

            @Override
            public SyncUILayoutsPacket decode(RegistryFriendlyByteBuf buf) {
                int size = buf.readInt();
                java.util.Map<ResourceLocation, String> layouts = new java.util.HashMap<>(Math.max(0, size));
                for (int i = 0; i < size; i++) {
                    ResourceLocation id = buf.readResourceLocation();
                    String xml = buf.readUtf(MAX_XML_SIZE);
                    layouts.put(id, xml);
                }
                return new SyncUILayoutsPacket(layouts);
            }
        };

        IPayloadHandler<SyncUILayoutsPacket> syncLayoutsHandler = (packet, context) -> {
            // No-op on dedicated server; client registers a real handler below.
        };
        if (FMLEnvironment.dist.isClient()) {
            syncLayoutsHandler = tech.syren_dev.mod.vwam.client.SyncUILayoutsClientHandler::handle;
        }

        event.registrar(SyncUILayoutsPacket.ID.toString()).playToClient(SyncUILayoutsPacket.TYPE, syncLayoutsCodec, syncLayoutsHandler);

        // Register CloseVillagerTradeScreenPacket
        StreamCodec<RegistryFriendlyByteBuf, CloseVillagerTradeScreenPacket> closeCodec = StreamCodec.composite(ByteBufCodecs.INT, packet -> packet.villagerEntityId, CloseVillagerTradeScreenPacket::new);

        var closeType = new net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<CloseVillagerTradeScreenPacket>(CloseVillagerTradeScreenPacket.ID);

        event.registrar(CloseVillagerTradeScreenPacket.ID.toString()).playToServer(closeType, closeCodec, (IPayloadHandler<CloseVillagerTradeScreenPacket>) CloseVillagerTradeScreenPacket::handle);

        // Register ExecuteTradePacket
        StreamCodec<RegistryFriendlyByteBuf, ExecuteTradePacket> tradeCodec = StreamCodec.composite(ByteBufCodecs.INT, packet -> packet.villagerEntityId, stringCodec, packet -> packet.tradeItem, ByteBufCodecs.BOOL, packet -> packet.isBuyTrade, ResourceLocation.STREAM_CODEC, packet -> packet.villageId, ResourceLocation.STREAM_CODEC, packet -> packet.professionId, ExecuteTradePacket::new);

        var tradeType = new net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<ExecuteTradePacket>(ExecuteTradePacket.ID);

        event.registrar(ExecuteTradePacket.ID.toString()).playToServer(tradeType, tradeCodec, (IPayloadHandler<ExecuteTradePacket>) ExecuteTradePacket::handle);

        StreamCodec<RegistryFriendlyByteBuf, ExecuteServicePacket> serviceCodec = StreamCodec.composite(ByteBufCodecs.INT, ExecuteServicePacket::villagerEntityId, stringCodec, ExecuteServicePacket::serviceType, ExecuteServicePacket::new);
        event.registrar("vwam:execute_service").playToServer(ExecuteServicePacket.TYPE, serviceCodec, ExecuteServicePacket::handle);

        LOGGER.debug("Registered all network packets");
    }
}
