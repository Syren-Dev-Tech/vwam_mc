package tech.syren_dev.mod.vwam.services;

import tech.syren_dev.mod.vwam.helpers.InventoryHelper;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.data.VillagerExperienceConfig;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.village.VillageDetector;
import tech.syren_dev.mod.vwam.village.VillageReputation;
import tech.syren_dev.mod.vwam.villager.VillagerExperienceManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Service for enchanting items.
 * 
 * Configuration parameters:
 * - enchantment: The enchantment to apply (e.g., "minecraft:sharpness")
 * - max_level: Maximum enchantment level this villager can apply
 * - level_per_rank: How enchantment level scales with villager level
 */
public class EnchantingService implements Service {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:EnchantingService");
    
    @Override
    public String getId() {
        return "enchanting";
    }
    
    @Override
    public String canExecute(Player player, Villager villager, ServiceConfiguration config) {
        // Find an item in main hand to enchant
        ItemStack mainHand = player.containerMenu.getCarried();
        if (mainHand.isEmpty()) {
            mainHand = player.getMainHandItem();
        }
        
        if (mainHand.isEmpty()) {
            return "§cYou need to hold an item to enchant";
        }
        
        // Check reputation
        if (player.getUUID() != null) {
            String villageIdStr = VillageDetector.getVillageId(villager);
            if (villageIdStr != null) {
                ResourceLocation villageId = ResourceLocation.fromNamespaceAndPath("vwam", villageIdStr);
                VillageManager villageManager = RegistryHandler.getVillageManager();
                VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
                if (village != null) {
                    VillageReputation reputation = village.getReputation();
                    if (reputation.getReputation(player.getUUID()) < config.getMinReputation()) {
                        return "§cInsufficient reputation";
                    }
                }
            }
        }
        
        // Check villager level
        int villagerLevel = villager.getVillagerData().getLevel();
        if (villagerLevel < config.getMinVillagerLevel()) {
            return String.format("§cVillager must be at least level %d", config.getMinVillagerLevel());
        }
        
        // Check emeralds
        int price = config.calculatePrice(villagerLevel);
        int playerEmeralds = InventoryHelper.countItemInInventory(player, "minecraft:emerald");
        if (playerEmeralds < price) {
            return String.format("§cNeed %d emeralds, only have %d", price, playerEmeralds);
        }
        
        return null;
    }
    
    @Override
    public String execute(Player player, Villager villager, ServiceConfiguration config) {
        ItemStack item = player.containerMenu.getCarried();
        if (item.isEmpty()) {
            item = player.getMainHandItem();
        }
        
        if (item.isEmpty()) {
            return "§cNo item found to enchant";
        }
        
        int villagerLevel = villager.getVillagerData().getLevel();
        int price = config.calculatePrice(villagerLevel);
        
        // This is a placeholder - actual enchanting would require:
        // 1. Selecting which enchantment to apply
        // 2. Calculating level based on villager level
        // 3. Applying the enchantment with appropriate checks
        
        // For now, just log the service execution
        LOGGER.debug("Enchanting service would be applied to item: {}", item.getItem().getName(item).getString());
        
        // Remove emeralds
        if (!InventoryHelper.removeItemFromInventory(player, "minecraft:emerald", price)) {
            return "§cFailed to remove emeralds";
        }
        
        // Add reputation gain
        if (player.getUUID() != null) {
            String villageIdStr = VillageDetector.getVillageId(villager);
            if (villageIdStr != null) {
                ResourceLocation villageId = ResourceLocation.fromNamespaceAndPath("vwam", villageIdStr);
                VillageManager villageManager = RegistryHandler.getVillageManager();
                VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
                if (village != null) {
                    VillageConfiguration villageConfig = RegistryHandler.getInstance().getVillageConfiguration(villageId).orElse(null);
                    if (villageConfig != null) {
                        VillageReputation reputation = village.getReputation();
                        reputation.addReputation(player.getUUID(), villageConfig.getTradeReputationGain());
                    }
                }
            }
        }
        
        // Award experience to villager
        VillagerExperienceConfig expConfig = RegistryHandler.getVillagerExperienceConfig();
        VillagerExperienceManager experienceManager = new VillagerExperienceManager(villager);
        int levelsGained = experienceManager.addExperience(expConfig.getXpPerTrade());
        if (levelsGained > 0) {
            LOGGER.info("Villager {} leveled up {} levels from enchanting service", villager.getId(), levelsGained);
        }
        
        LOGGER.debug("Enchanting service executed on item: {}", item.getItem().getName(item).getString());
        return null; // Success
    }
    
    @Override
    public String getDisplayName(ServiceConfiguration config) {
        return "Enchanting";
    }
    
    @Override
    public String getDescription(ServiceConfiguration config) {
        return "Apply enchantments to items";
    }
}
