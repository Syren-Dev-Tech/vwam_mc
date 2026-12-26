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
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Service for healing players and removing negative status effects.
 * 
 * Configuration parameters:
 * - heal_amount: Base health points to restore per level
 * - remove_effects: Whether to remove negative effects (true/false)
 */
public class HealingService implements Service {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:HealingService");
    
    @Override
    public String getId() {
        return "healing";
    }
    
    @Override
    public String canExecute(Player player, Villager villager, ServiceConfiguration config) {
        // Check if player needs healing
        if (player.getHealth() >= player.getMaxHealth()) {
            if (!config.getCustomParamString("remove_effects", "true").equals("true")) {
                return "§cYou are at full health";
            }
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
        int villagerLevel = villager.getVillagerData().getLevel();
        int price = config.calculatePrice(villagerLevel);
        
        // Calculate heal amount based on level
        int baseHealAmount = config.getCustomParamInt("heal_amount", 2);
        float healAmount = baseHealAmount * villagerLevel;
        
        // Heal the player
        float currentHealth = player.getHealth();
        float maxHealth = player.getMaxHealth();
        float newHealth = Math.min(currentHealth + healAmount, maxHealth);
        player.setHealth(newHealth);
        
        // Remove negative effects if configured
        if (config.getCustomParamString("remove_effects", "true").equals("true")) {
            player.removeAllEffects();
        }
        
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
            LOGGER.info("Villager {} leveled up {} levels from healing service", villager.getId(), levelsGained);
        }
        
        LOGGER.debug("Healing service executed: {} healed for {} health", player.getName().getString(), healAmount);
        return null; // Success
    }
    
    @Override
    public String getDisplayName(ServiceConfiguration config) {
        return "Healing";
    }
    
    @Override
    public String getDescription(ServiceConfiguration config) {
        return "Restore health and cure status effects";
    }
}
