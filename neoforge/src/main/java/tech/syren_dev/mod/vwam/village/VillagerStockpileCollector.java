package tech.syren_dev.mod.vwam.village;

import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Manages automatic stockpile collection from villager inventories.
 * Monitors villager inventory changes and automatically transfers collected items to the village stockpile.
 * 
 * This allows villagers to automatically contribute items they pick up (e.g., harvested crops)
 * to the village stockpile without manual intervention.
 */
public class VillagerStockpileCollector {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerStockpileCollector");
    
    // Legacy key retained for backward compatibility cleanup
    private static final String NBT_INVENTORY_TRACKING = "VWAM_InventoryTracking";
    
    /**
     * Check a villager's inventory for items that should be added to the stockpile.
     * Compares current inventory with tracked inventory state to detect new items.
     * Automatically transfers new items to the stockpile and removes them from the villager.
     * 
     * @param villager The villager to check
     * @param stockpile The stockpile to add items to
     * @return True if items were transferred, false otherwise
     */
    public static boolean collectItemsFromVillager(Villager villager, VillageStockpile stockpile) {
        boolean itemsTransferred = false;

        for (int slot = 0; slot < villager.getInventory().getContainerSize(); slot++) {
            ItemStack stack = villager.getInventory().getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }

            ResourceLocation itemRegistry = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (itemRegistry == null) {
                continue;
            }
            String itemId = itemRegistry.toString();

            int amount = stack.getCount();
            if (amount <= 0) {
                continue;
            }

            int oldStock = stockpile.getQuantity(itemId);
            stockpile.addItems(itemId, amount);
            int newStock = stockpile.getQuantity(itemId);

            VillageWorkEffects.playWorkComplete(villager);

            String villageId = stockpile.getVillageId() != null ? stockpile.getVillageId().toString() : "unknown";
            String villagerName = villager.hasCustomName() && villager.getCustomName() != null ? villager.getCustomName().getString() : "Villager#" + villager.getId();
            LOGGER.debug("Collect all: villager='{}' id={} item={} amount={} village={} stock:{}->{}",
                    villagerName, villager.getId(), itemId, amount, villageId, oldStock, newStock);

            villager.getInventory().setItem(slot, ItemStack.EMPTY);
            itemsTransferred = true;
        }

        // Cleanup legacy tracking blob if present
        CompoundTag villagerTag = villager.getPersistentData();
        if (villagerTag.contains(NBT_INVENTORY_TRACKING, Tag.TAG_COMPOUND)) {
            villagerTag.remove(NBT_INVENTORY_TRACKING);
        }

        return itemsTransferred;
    }
    
    /**
     * Clear inventory tracking for a villager (useful when changing villagers or resetting)
     */
    public static void clearInventoryTracking(Villager villager) {
        villager.getPersistentData().remove(NBT_INVENTORY_TRACKING);
        LOGGER.debug("Cleared inventory tracking for villager {}", villager.getId());
    }
    
    /**
     * Get a summary of what items the villager currently has
     */
    public static Map<String, Integer> getCurrentInventorySummary(Villager villager) {
        Map<String, Integer> summary = new HashMap<>();
        
        for (int slot = 0; slot < villager.getInventory().getContainerSize(); slot++) {
            ItemStack stack = villager.getInventory().getItem(slot);
            if (!stack.isEmpty()) {
                // Get the item's registry name
                ResourceLocation itemRegistry = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (itemRegistry != null) {
                    String itemId = itemRegistry.toString();
                    summary.put(itemId, summary.getOrDefault(itemId, 0) + stack.getCount());
                }
            }
        }
        
        return summary;
    }
    
    /**
     * Check if a villager's inventory has changed since the last check
     */
    public static boolean hasInventoryChanged(Villager villager) {
        for (int slot = 0; slot < villager.getInventory().getContainerSize(); slot++) {
            if (!villager.getInventory().getItem(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
