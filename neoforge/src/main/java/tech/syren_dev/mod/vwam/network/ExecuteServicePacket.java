package tech.syren_dev.mod.vwam.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.services.ServiceExecutor;
import tech.syren_dev.mod.vwam.village.VillageDetector;

/** Only the requested action is supplied by the client; village and prices are server-owned. */
public record ExecuteServicePacket(int villagerEntityId, String serviceType) implements CustomPacketPayload {
    public static final Type<ExecuteServicePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("vwam", "execute_service"));
    @Override public Type<ExecuteServicePacket> type() { return TYPE; }

    public static void handle(ExecuteServicePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.serverLevel().getEntity(packet.villagerEntityId()) instanceof Villager villager)) return;
            String village = VillageDetector.getVillageId(villager);
            if (village == null || village.isEmpty()) return;
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", village);
            String error = ServiceExecutor.executeService(player, villager, packet.serviceType(),
                RegistryHandler.getVillageManager(),
                RegistryHandler.getInstance().getVillageConfiguration(id).orElse(null), id);
            player.displayClientMessage(Component.literal(error == null ? "Service completed" : error), true);
        });
    }
}
