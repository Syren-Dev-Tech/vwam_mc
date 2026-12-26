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
 * Service for repairing damaged tools and equipment.
 * 
 * Configuration parameters:
 * - repair_amount: Base durability points to repair per level (scales with villager level)
 * - max_repair: Maximum durability restoration percentage (0.0 to 1.0)
 */
public class RepairService implements Service {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:RepairService");
    
    @Override
    public String getId() {
        return "tool_repair";
    }
    
    @Override
    public String canExecute(Player player, Villager villager, ServiceConfiguration config) {
        // Find the item in player's main hand that needs repair
        ItemStack mainHand = player.containerMenu.getCarried();
        if (mainHand.isEmpty()) {
            mainHand = player.getMainHandItem();
        }
        
        if (mainHand.isEmpty() || !mainHand.isDamaged()) {
            return "§cYou need to hold a damaged item";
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
        // Find damaged item in main hand
        ItemStack item = player.containerMenu.getCarried();
        if (item.isEmpty()) {
            item = player.getMainHandItem();
        }
        
        if (item.isEmpty() || !item.isDamaged()) {
            return "§cNo damaged item found";
        }
        
        int villagerLevel = villager.getVillagerData().getLevel();
        int price = config.calculatePrice(villagerLevel);
        
        // Calculate repair amount based on level
        int baseRepairAmount = config.getCustomParamInt("repair_amount", 50);
        int repairAmount = baseRepairAmount * villagerLevel;
        
        // Apply repair (reduce damage)
        int currentDamage = item.getDamageValue();
        int maxDurability = item.getMaxDamage();
        int newDamage = Math.max(0, currentDamage - repairAmount);
        item.setDamageValue(newDamage);
        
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
            LOGGER.info("Villager {} leveled up {} levels from repair service", villager.getId(), levelsGained);
        }
        
        LOGGER.debug("Repair service executed: {} repaired item with {} durability points", player.getName().getString(), repairAmount);
        return null; // Success
    }
    
    @Override
    public String getDisplayName(ServiceConfiguration config) {
        return "Tool Repair";
    }
    
    @Override
    public String getDescription(ServiceConfiguration config) {
        return "Repair damaged tools and weapons";
    }
}
