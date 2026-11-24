package com.github.syren_dev_tech.vwam.data;

import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Configuration for villager experience and leveling progression.
 * 
 * Supports:
 * - Custom max villager level (default 5, can be higher than vanilla)
 * - Exponential XP growth formula
 * - Configurable XP per trade
 */
public class VillagerExperienceConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerExperienceConfig");
    
    // Defaults matching vanilla
    private static final int DEFAULT_MAX_LEVEL = 5;
    private static final int DEFAULT_BASE_XP = 100;
    private static final double DEFAULT_EXPONENT = 1.5;
    private static final int DEFAULT_XP_PER_TRADE = 20;
    
    private final int maxLevel;
    private final int baseXP;
    private final double exponent;
    private final int xpPerTrade;
    
    /**
     * Create a default configuration
     */
    public VillagerExperienceConfig() {
        this(DEFAULT_MAX_LEVEL, DEFAULT_BASE_XP, DEFAULT_EXPONENT, DEFAULT_XP_PER_TRADE);
    }
    
    /**
     * Create a custom configuration
     */
    public VillagerExperienceConfig(int maxLevel, int baseXP, double exponent, int xpPerTrade) {
        this.maxLevel = Math.max(1, maxLevel);
        this.baseXP = Math.max(1, baseXP);
        this.exponent = Math.max(1.0, exponent);
        this.xpPerTrade = Math.max(1, xpPerTrade);
    }
    
    /**
     * Load from JSON
     */
    public static VillagerExperienceConfig fromJson(JsonObject json) {
        try {
            int maxLevel = json.has("max_level") ? json.get("max_level").getAsInt() : DEFAULT_MAX_LEVEL;
            int baseXP = json.has("base_xp") ? json.get("base_xp").getAsInt() : DEFAULT_BASE_XP;
            double exponent = json.has("exponent") ? json.get("exponent").getAsDouble() : DEFAULT_EXPONENT;
            int xpPerTrade = json.has("experience_per_trade") ? json.get("experience_per_trade").getAsInt() : DEFAULT_XP_PER_TRADE;
            
            VillagerExperienceConfig config = new VillagerExperienceConfig(maxLevel, baseXP, exponent, xpPerTrade);
            LOGGER.debug("Loaded villager experience config: maxLevel={}, baseXP={}, exponent={}, xpPerTrade={}", 
                maxLevel, baseXP, exponent, xpPerTrade);
            return config;
        } catch (Exception e) {
            LOGGER.warn("Failed to load villager experience config, using defaults", e);
            return new VillagerExperienceConfig();
        }
    }
    
    /**
     * Convert to JSON
     */
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("description", "Villager experience and leveling configuration");
        json.addProperty("max_level", maxLevel);
        json.addProperty("base_xp", baseXP);
        json.addProperty("exponent", exponent);
        json.addProperty("experience_per_trade", xpPerTrade);
        return json;
    }
    
    public int getMaxLevel() {
        return maxLevel;
    }
    
    public int getBaseXP() {
        return baseXP;
    }
    
    public double getExponent() {
        return exponent;
    }
    
    public int getXpPerTrade() {
        return xpPerTrade;
    }
    
    @Override
    public String toString() {
        return String.format("VillagerExperienceConfig{maxLevel=%d, baseXP=%d, exponent=%.2f, xpPerTrade=%d}", 
            maxLevel, baseXP, exponent, xpPerTrade);
    }
}
