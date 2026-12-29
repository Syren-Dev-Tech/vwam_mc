package tech.syren_dev.mod.vwam.data;

import tech.syren_dev.mod.vwam.village.VillageManager;

/**
 * Singleton accessor for registries and managers.
 */
public class RegistryHandler {
    private static final CustomRegistryManager CUSTOM_REGISTRY = new CustomRegistryManager();
    private static VillageManager villageManager = null;
    private static VillagerExperienceConfig villagerExperienceConfig = null;
    private static VillagerLevelRanksConfig villagerLevelRanksConfig = null;

    private RegistryHandler() {
    }

    public static CustomRegistryManager getInstance() {
        return CUSTOM_REGISTRY;
    }

    public static VillageManager getVillageManager() {
        if (villageManager == null) {
            villageManager = new VillageManager();
        }
        return villageManager;
    }

    public static void setVillageManager(VillageManager manager) {
        villageManager = manager;
    }
    
    /**
     * Get the villager experience configuration (loads default if not set)
     */
    public static VillagerExperienceConfig getVillagerExperienceConfig() {
        if (villagerExperienceConfig == null) {
            villagerExperienceConfig = new VillagerExperienceConfig();
        }
        return villagerExperienceConfig;
    }
    
    /**
     * Set a custom villager experience configuration (typically loaded from data packs)
     */
    public static void setVillagerExperienceConfig(VillagerExperienceConfig config) {
        villagerExperienceConfig = config;
    }

    public static VillagerLevelRanksConfig getVillagerLevelRanksConfig() {
        if (villagerLevelRanksConfig == null) {
            villagerLevelRanksConfig = VillagerLevelRanksConfig.defaultConfig();
        }
        return villagerLevelRanksConfig;
    }

    public static void setVillagerLevelRanksConfig(VillagerLevelRanksConfig config) {
        villagerLevelRanksConfig = config;
    }
}
