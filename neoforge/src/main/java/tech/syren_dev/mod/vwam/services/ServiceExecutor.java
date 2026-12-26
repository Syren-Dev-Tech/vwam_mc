package tech.syren_dev.mod.vwam.services;

import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.village.VillageDetector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Executes services provided by villagers.
 * 
 * Similar to TradeExecutor but for services instead of item trades.
 * Handles reputation checks, price calculations, and service execution.
 */
public class ServiceExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:ServiceExecutor");
    
    /**
     * Execute a service provided by a villager
     * 
     * @param player The player requesting the service
     * @param villager The villager providing the service
     * @param serviceType The type of service to execute
     * @param village The village manager
     * @param villageConfig The village configuration
     * @param villageId The village ID
     * @return Error message if failed, null if successful
     */
    public static String executeService(Player player, Villager villager, String serviceType, 
                                        VillageManager village, VillageConfiguration villageConfig, 
                                        ResourceLocation villageId) {
        if (player.level().isClientSide || !player.isAlive() || !villager.isAlive()
                || player.level() != villager.level() || player.distanceToSqr(villager) > 64
                || !player.hasLineOfSight(villager)) return "Villager is not accessible";
        String boundVillage = VillageDetector.getVillageId(villager);
        if (boundVillage == null || boundVillage.isEmpty()
                || !ResourceLocation.fromNamespaceAndPath("vwam", boundVillage).equals(villageId))
            return "Villager is not bound to this village";
        VillageManager.Village settlement = village.getVillage(villageId).orElse(null);
        if (settlement == null || settlement.getReputation().getReputation(player.getUUID()) <= 0)
            return "Services require positive village reputation";

        // Get the profession trades to find service config
        ProfessionTrade professionTrade = getProfessionTrade(villager, villageId);
        if (professionTrade == null) {
            return "§cCould not load profession information";
        }
        
        // Find the service configuration
        ProfessionTrade.ServiceOption serviceOption = findServiceOption(professionTrade, serviceType);
        if (serviceOption == null) {
            return "§cService not available from this villager";
        }
        
        if (settlement.getReputation().getReputation(player.getUUID()) < serviceOption.minReputation)
            return "Insufficient reputation";
        if (villager.getVillagerData().getLevel() < serviceOption.minLevel)
            return "Villager level is too low";
        long now = player.level().getGameTime();
        if (ServiceCooldowns.isCoolingDown(villager.getPersistentData(), player.getUUID(), serviceType, now))
            return "This service is still on cooldown";
        ServiceConfiguration serviceConfig = ServiceConfiguration.fromJson(serviceOption.customParams);
        
        // Get the service implementation
        ServiceRegistry registry = ServiceRegistry.getInstance();
        Service service = registry.getService(serviceType).orElse(null);
        if (service == null) {
            return "§cService not found";
        }
        
        // Check if service can be executed
        String canExecuteError = service.canExecute(player, villager, serviceConfig);
        if (canExecuteError != null) {
            return canExecuteError;
        }
        
        // Execute the service
        String executeError = service.execute(player, villager, serviceConfig);
        if (executeError != null) {
            return executeError;
        }
        
        ServiceCooldowns.start(villager.getPersistentData(), player.getUUID(), serviceType, now, serviceOption.cooldownHours);
        LOGGER.debug("Service {} executed successfully for {} by villager {}", 
                     serviceType, player.getName().getString(), villager.getId());
        
        return null; // Success
    }
    
    /**
     * Get the ProfessionTrade for a villager
     */
    private static ProfessionTrade getProfessionTrade(Villager villager, ResourceLocation villageId) {
        try {
            int villagerLevel = villager.getVillagerData().getLevel();
            String customProfession = villager.getPersistentData().getString("CustomProfession");
            ResourceLocation professionId = customProfession.isEmpty()
                ? ResourceLocation.fromNamespaceAndPath("vwam", net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION
                    .getKey(villager.getVillagerData().getProfession()).getPath())
                : ResourceLocation.parse(customProfession);
            
            return RegistryHandler.getInstance().getProfessionTrade(professionId, villagerLevel).orElse(null);
        } catch (Exception e) {
            LOGGER.error("Error getting profession trade for villager {}", villager.getId(), e);
            return null;
        }
    }
    
    /**
     * Find a service option in profession trades
     */
    private static ProfessionTrade.ServiceOption findServiceOption(ProfessionTrade professionTrade, String serviceType) {
        for (ProfessionTrade.ServiceOption option : professionTrade.getServices()) {
            if (option.serviceType.equals(serviceType)) {
                return option;
            }
        }
        return null;
    }
    
}
