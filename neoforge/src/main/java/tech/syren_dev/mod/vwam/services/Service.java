package tech.syren_dev.mod.vwam.services;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonObject;

/**
 * Base interface for all villager services (repair, healing, enchanting, etc.)
 * 
 * Services are configurable actions that villagers can provide to players
 * in exchange for emeralds and reputation requirements.
 */
public interface Service {
    
    /**
     * Get the unique identifier for this service type
     * @return The service ID (e.g., "tool_repair", "armor_repair")
     */
    String getId();
    
    /**
     * Check if this service can be executed given the current context
     * @param player The player requesting the service
     * @param villager The villager providing the service
     * @param config The service configuration
     * @return Error message if unavailable, null if service can be executed
     */
    String canExecute(Player player, Villager villager, ServiceConfiguration config);
    
    /**
     * Execute the service
     * @param player The player receiving the service
     * @param villager The villager providing the service
     * @param config The service configuration with custom parameters
     * @return Error message if execution failed, null if successful
     */
    String execute(Player player, Villager villager, ServiceConfiguration config);
    
    /**
     * Get display text for this service
     * @param config The service configuration
     * @return Display name for the UI
     */
    String getDisplayName(ServiceConfiguration config);
    
    /**
     * Get description text for this service
     * @param config The service configuration
     * @return Description for the UI
     */
    String getDescription(ServiceConfiguration config);
}
