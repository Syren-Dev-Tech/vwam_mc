package tech.syren_dev.mod.vwam.data;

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
            int maxLevel = json.has(DataKeys.VillagerExperienceFile.MAX_LEVEL) ? json.get(DataKeys.VillagerExperienceFile.MAX_LEVEL).getAsInt() : DEFAULT_MAX_LEVEL;
            int baseXP = json.has(DataKeys.VillagerExperienceFile.BASE_XP) ? json.get(DataKeys.VillagerExperienceFile.BASE_XP).getAsInt() : DEFAULT_BASE_XP;
            double exponent = json.has(DataKeys.VillagerExperienceFile.EXPONENT) ? json.get(DataKeys.VillagerExperienceFile.EXPONENT).getAsDouble() : DEFAULT_EXPONENT;
            int xpPerTrade = json.has(DataKeys.VillagerExperienceFile.EXPERIENCE_PER_TRADE) ? json.get(DataKeys.VillagerExperienceFile.EXPERIENCE_PER_TRADE).getAsInt() : DEFAULT_XP_PER_TRADE;
            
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
        json.addProperty(DataKeys.VillagerExperienceFile.DESCRIPTION, "Villager experience and leveling configuration");
        json.addProperty(DataKeys.VillagerExperienceFile.MAX_LEVEL, maxLevel);
        json.addProperty(DataKeys.VillagerExperienceFile.BASE_XP, baseXP);
        json.addProperty(DataKeys.VillagerExperienceFile.EXPONENT, exponent);
        json.addProperty(DataKeys.VillagerExperienceFile.EXPERIENCE_PER_TRADE, xpPerTrade);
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
