package tech.syren_dev.mod.vwam.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.network.OpenVillagerTradeScreenPacket;
import tech.syren_dev.mod.vwam.ui.VillagerInteractionDialog;
import tech.syren_dev.mod.vwam.ui.VillagerTradeScreen;
import tech.syren_dev.mod.vwam.village.VillageManager;

/**
 * Client-only handler for opening villager trade UI from server packets.
 */
public final class OpenVillagerTradeScreenClientHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsNetwork");

    private OpenVillagerTradeScreenClientHandler() {
    }

    public static void handle(OpenVillagerTradeScreenPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            LOGGER.debug("Client received OpenVillagerInteractionDialog packet for villager {} (profession: {}, village: {})", packet.villagerEntityId, packet.professionId, packet.villageName);

            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) {
                LOGGER.warn("No level on client!");
                return;
            }

            Entity entity = minecraft.level.getEntity(packet.villagerEntityId);
            if (!(entity instanceof LivingEntity livingEntity)) {
                LOGGER.warn("Entity {} is not a living entity!", packet.villagerEntityId);
                return;
            }

            ProfessionTrade professionTrade = packet.parseProfessionTrade().orElseGet(() -> RegistryHandler.getInstance().getProfessionTrade(packet.professionId, packet.villagerLevel)
                    .orElse(new ProfessionTrade(packet.professionId, packet.villagerLevel, new ProfessionTrade.Trade[0], new ProfessionTrade.ServiceOption[0])));

            VillageConfiguration villageConfig = RegistryHandler.getInstance().getVillageConfiguration(packet.villageId).orElse(null);

            if (villageConfig == null) {
                LOGGER.debug("No village configuration found for {}, creating default", packet.villageId);
                villageConfig = new VillageConfiguration(packet.villageId, packet.villageName,
                        64,
                        0.25f,
                        0.75f,
                        1.5f,
                        0.5f,
                        0.0f,
                        1.0f,
                        -1.0f,
                        0.05f,
                        -0.5f,
                        0.5f,
                        0.1f,
                        2.0f,
                        24,
                        160,
                        true,
                        true);
            }

            VillageManager villageManager = RegistryHandler.getVillageManager();

            if (minecraft.player != null) {
                if (livingEntity instanceof Villager villager) {
                    minecraft.setScreen(new VillagerInteractionDialog(minecraft.player, villager, professionTrade, villageManager, villageConfig, packet.villageId, packet.statusMessage, packet.interactionLocked));
                } else {
                    minecraft.setScreen(new VillagerTradeScreen(minecraft.player, livingEntity, professionTrade, villageManager, villageConfig, packet.villageId, packet.statusMessage));
                }
            }
        });
    }
}
