package tech.syren_dev.mod.vwam.trading;

import tech.syren_dev.mod.vwam.data.RegistryHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Utility class for calculating trade-related metrics. Handles calculations for item counts, values, and other trade mechanics.
 */
public class TradeCalculations {
    private TradeCalculations() {
        /* This utility class should not be instantiated */
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsTrading");

    /**
     * Calculate how many items are needed to equal 1 emerald based on the item's value. This takes into consideration the item's value from the items.json definition.
     *
     * Example: minecraft:stick has a value of 0.0312, so 1/0.0312 ≈ 32 sticks per 1 emerald
     *
     * @param itemId The Minecraft item ID (e.g., "minecraft:stick")
     * @return The number of items needed to equal 1 emerald. Returns 1 if item not found.
     */
    public static int getItemCountPerEmerald(String itemId) {
        try {
            var itemRegistry = RegistryHandler.getInstance().getItemRegistry();
            if (itemRegistry.hasItem(itemId)) {
                var itemDef = itemRegistry.getItem(itemId);
                if (itemDef.isPresent()) {
                    return itemDef.get().getQuantityPerEmerald();
                }
            }
            LOGGER.warn("Item {} not found in registry, using default value of 1", itemId);
            return 1;
        } catch (Exception e) {
            LOGGER.error("Error calculating item count per emerald for {}", itemId, e);
            return 1; // Default fallback
        }
    }

    /**
     * Calculate how many items are needed to equal a specific number of emeralds.
     *
     * @param itemId The Minecraft item ID
     * @param emeraldCount The number of emeralds
     * @return The number of items needed
     */
    public static int getItemCountForEmeralds(String itemId, int emeraldCount) {
        return getItemCountPerEmerald(itemId) * emeraldCount;
    }

    /**
     * Calculate the value (in emeralds) for a specific quantity of an item.
     *
     * @param itemId The Minecraft item ID
     * @param quantity The quantity of items
     * @return The emerald value
     */
    public static double getEmeraldValue(String itemId, int quantity) {
        try {
            var itemRegistry = RegistryHandler.getInstance().getItemRegistry();
            if (itemRegistry.hasItem(itemId)) {
                var itemDef = itemRegistry.getItem(itemId);
                if (itemDef.isPresent()) {
                    return itemDef.get().getTotalCost(quantity);
                }
            }
            return quantity; // Default: 1 item = 1 emerald
        } catch (Exception e) {
            LOGGER.error("Error calculating emerald value for {}", itemId, e);
            return quantity;
        }
    }
}
