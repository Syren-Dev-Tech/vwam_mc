package tech.syren_dev.mod.vwam.services;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;

/**
 * Holds configuration for a service instance within a profession.
 * 
 * This includes:
 * - Base price in emeralds
 * - Reputation requirements
 * - Cooldown between uses
 * - Level-based scaling (how service effectiveness scales with villager level)
 * - Custom parameters specific to the service type
 */
public class ServiceConfiguration {
    private final String serviceType;
    private final int basePrice;
    private final double minReputation;
    private final int cooldownHours;
    private final int minVillagerLevel;
    private final int maxVillagerLevel;
    private final Map<String, Object> customParams;
    
    public ServiceConfiguration(String serviceType, int basePrice, double minReputation, 
                                int cooldownHours, int minVillagerLevel, int maxVillagerLevel) {
        this.serviceType = serviceType;
        this.basePrice = basePrice;
        this.minReputation = minReputation;
        this.cooldownHours = cooldownHours;
        this.minVillagerLevel = minVillagerLevel;
        this.maxVillagerLevel = maxVillagerLevel;
        this.customParams = new HashMap<>();
    }
    
    /**
     * Parse a service configuration from JSON
     */
    public static ServiceConfiguration fromJson(JsonObject json) {
        String serviceType = json.get("type").getAsString();
        int basePrice = json.has("price") ? json.get("price").getAsInt() : 1;
        double minReputation = json.has("min_reputation") ? json.get("min_reputation").getAsDouble() : 0.0;
        int cooldownHours = json.has("cooldown_hours") ? json.get("cooldown_hours").getAsInt() : 0;
        int minLevel = json.has("min_level") ? json.get("min_level").getAsInt() : 1;
        int maxLevel = json.has("max_level") ? json.get("max_level").getAsInt() : 5;
        
        ServiceConfiguration config = new ServiceConfiguration(serviceType, basePrice, minReputation, cooldownHours, minLevel, maxLevel);
        
        // Load custom parameters
        if (json.has("params")) {
            JsonObject params = json.getAsJsonObject("params");
            for (String key : params.keySet()) {
                if (params.get(key).isJsonPrimitive()) {
                    var primitive = params.get(key).getAsJsonPrimitive();
                    if (primitive.isNumber()) {
                        config.customParams.put(key, primitive.getAsNumber());
                    } else if (primitive.isBoolean()) {
                        config.customParams.put(key, primitive.getAsBoolean());
                    } else if (primitive.isString()) {
                        config.customParams.put(key, primitive.getAsString());
                    }
                }
            }
        }
        
        return config;
    }
    
    // Getters
    public String getServiceType() {
        return serviceType;
    }
    
    public int getBasePrice() {
        return basePrice;
    }
    
    public double getMinReputation() {
        return minReputation;
    }
    
    public int getCooldownHours() {
        return cooldownHours;
    }
    
    public int getMinVillagerLevel() {
        return minVillagerLevel;
    }
    
    public int getMaxVillagerLevel() {
        return maxVillagerLevel;
    }
    
    /**
     * Calculate the actual price based on villager level
     * Price scales linearly from basePrice at min level to basePrice * 1.5 at max level
     */
    public int calculatePrice(int villagerLevel) {
        if (villagerLevel <= minVillagerLevel) {
            return basePrice;
        }
        if (villagerLevel >= maxVillagerLevel) {
            return (int)(basePrice * 1.5);
        }
        
        // Linear interpolation
        int levelRange = maxVillagerLevel - minVillagerLevel;
        int priceIncrease = (int)(basePrice * 0.5);
        int levelDifference = villagerLevel - minVillagerLevel;
        
        return basePrice + (priceIncrease * levelDifference) / levelRange;
    }
    
    /**
     * Get a custom parameter
     */
    public Object getCustomParam(String key) {
        return customParams.get(key);
    }
    
    /**
     * Get a custom parameter as an integer
     */
    public int getCustomParamInt(String key, int defaultValue) {
        Object value = customParams.get(key);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return defaultValue;
    }
    
    /**
     * Get a custom parameter as a double
     */
    public double getCustomParamDouble(String key, double defaultValue) {
        Object value = customParams.get(key);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return defaultValue;
    }
    
    /**
     * Get a custom parameter as a string
     */
    public String getCustomParamString(String key, String defaultValue) {
        Object value = customParams.get(key);
        if (value instanceof String) {
            return (String) value;
        }
        return defaultValue;
    }
}
