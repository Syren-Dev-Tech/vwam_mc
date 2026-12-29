package tech.syren_dev.mod.vwam.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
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
                return new OpenVillagerTradeScreenPacket(villagerEntityId, villageId, villageName, villagerLevel, professionId, stockpileData, statusMessage, interactionLocked);
            }
        };

        var type = new net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<OpenVillagerTradeScreenPacket>(OpenVillagerTradeScreenPacket.ID);

        event.registrar(OpenVillagerTradeScreenPacket.ID.toString()).playToClient(type, codec, (IPayloadHandler<OpenVillagerTradeScreenPacket>) OpenVillagerTradeScreenPacket::handle);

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
