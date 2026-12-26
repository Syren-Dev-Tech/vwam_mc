package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Manager for loading and storing custom professions, workstations, profession trades, and village configurations.
 *
 * Loads built-in data files directly from the mod JAR using ClassLoader.
 */
public class CustomRegistryManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsRegistry");

    private final Map<ResourceLocation, CustomProfession> professions = new HashMap<>();
    private final Map<ResourceLocation, CustomWorkstation> workstations = new HashMap<>();
    private final Map<ResourceLocation, Map<Integer, ProfessionTrade>> professionTrades = new HashMap<>();
    private final Map<ResourceLocation, VillageConfiguration> villages = new HashMap<>();
    private final ItemRegistry itemRegistry = new ItemRegistry();
    private VillagerNameConfig villagerNameConfig = VillagerNameConfig.defaultConfig();
    private VillageNamePartsConfig villageNamePartsConfig = VillageNamePartsConfig.defaultConfig();
    private VillageEntityConfig villageEntityConfig = VillageEntityConfig.defaultConfig();
    private WorkshopSpaceConfig workshopSpaceConfig = WorkshopSpaceConfig.defaultConfig();
    private tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig reputationTriggerConfig = tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig.defaultConfig();
    private GlobalVillagerScheduleConfig globalVillagerScheduleConfig = GlobalVillagerScheduleConfig.defaults();
    private ProfessionWorkScheduleConfig professionWorkScheduleConfig = ProfessionWorkScheduleConfig.defaults();
    private ProfessionProductionRulesConfig professionProductionRulesConfig = ProfessionProductionRulesConfig.defaults();

    public void loadDataPacks(ResourceManager resourceManager) {
        LOGGER.debug("Loading custom villager professions, workstations, trades, and village configurations...");

        try {
            // Load items first (needed for profession trade lookups)
            itemRegistry.loadItems();

            // Load profession names from registry
            String[] professionFiles = loadProfessionNamesFromRegistry();
            String[] workstationFiles = professionFiles; // Same as professions
            String[] villageFiles = {"default"};

            loadProfessions(professionFiles);
            loadWorkstations(workstationFiles);
            loadVillageConfigurations(villageFiles);
            loadVillagerExperienceConfig(); // Load experience configuration
            loadNamingConfigs();
            loadVillageEntityConfig();
            loadWorkshopSpaceConfig();
            loadReputationTriggerConfig();
            loadGlobalVillagerScheduleConfig();
            loadProfessionWorkScheduleConfig();
            loadProfessionProductionRulesConfig();

            LOGGER.debug("Loaded {} items, {} professions, {} workstations, {} profession trade sets, {} village configs", itemRegistry.getItemCount(), professions.size(), workstations.size(), professionTrades.size(), villages.size());
        } catch (Exception e) {
            LOGGER.error("Error loading data", e);
        }
    }

    private void loadProfessions(String[] professionFiles) {
        LOGGER.debug("Loading {} professions from JAR...", professionFiles.length);
        int count = 0;

        for (String filename : professionFiles) {
            try {
                String path = "data/vwam/professions/" + filename + ".json";
                InputStream stream = getClass().getClassLoader().getResourceAsStream(path);

                if (stream != null) {
                    loadProfessionFromStream(stream, filename);
                    stream.close();
                    count++;
                } else {
                    LOGGER.warn("File not found in JAR: {}", path);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load profession: {}", filename, e);
            }
        }

        LOGGER.debug("Successfully loaded {} out of {} professions", count, professionFiles.length);
    }

    private void loadWorkstations(String[] workstationFiles) {
        LOGGER.debug("Loading {} workstations from JAR...", workstationFiles.length);
        int count = 0;

        for (String filename : workstationFiles) {
            try {
                String path = "data/vwam/workstations/" + filename + ".json";
                InputStream stream = getClass().getClassLoader().getResourceAsStream(path);

                if (stream != null) {
                    loadWorkstationFromStream(stream, filename);
                    stream.close();
                    count++;
                } else {
                    LOGGER.warn("File not found in JAR: {}", path);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load workstation: {}", filename, e);
            }
        }

        LOGGER.debug("Successfully loaded {} out of {} workstations", count, workstationFiles.length);
    }

    private void loadVillageConfigurations(String[] villageFiles) {
        LOGGER.debug("Loading {} village configs from JAR...", villageFiles.length);
        int count = 0;

        for (String filename : villageFiles) {
            try {
                String path = "data/vwam/villages/" + filename + ".json";
                InputStream stream = getClass().getClassLoader().getResourceAsStream(path);

                if (stream != null) {
                    loadVillageConfigurationFromStream(stream, filename);
                    stream.close();
                    count++;
                } else {
                    LOGGER.warn("File not found in JAR: {}", path);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load village config: {}", filename, e);
            }
        }

        LOGGER.debug("Successfully loaded {} out of {} village configs", count, villageFiles.length);
    }

    private void loadProfessionFromStream(InputStream stream, String filename) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {

            JsonElement element = JsonParser.parseReader(reader);
            if (element.isJsonObject()) {
                JsonObject json = element.getAsJsonObject();
                ResourceLocation professionId = ResourceLocation.fromNamespaceAndPath("vwam", filename);

                CustomProfession profession = CustomProfession.fromJson(professionId, json);
                if (profession.isEnabled()) {
                    professions.put(professionId, profession);

                    // Extract trades from profession JSON (new unified format)
                    if (json.has("trades")) {
                        Map<Integer, ProfessionTrade> tradesByLevel = new HashMap<>();
                        
                        // Parse all trades and find the maximum level
                        ProfessionTrade allTrades = ProfessionTrade.fromJson(professionId, 1, json);
                        int maxLevel = 1;
                        for (ProfessionTrade.Trade t : allTrades.getTrades()) {
                            if (t.level > maxLevel) {
                                maxLevel = t.level;
                            }
                        }
                        
                        // For each level, create a ProfessionTrade containing trades up to that level
                        JsonArray tradesArray = json.getAsJsonArray("trades");
                        for (int level = 1; level <= maxLevel; level++) {
                            // Filter trades to only include those available at or below this level
                            com.google.gson.JsonArray filteredTrades = new com.google.gson.JsonArray();
                            for (int i = 0; i < tradesArray.size(); i++) {
                                com.google.gson.JsonObject tradeObj = tradesArray.get(i).getAsJsonObject();
                                int tradeLevel = tradeObj.has("level") ? tradeObj.get("level").getAsInt() : 1;
                                if (tradeLevel <= level) {
                                    filteredTrades.add(tradeObj);
                                }
                            }
                            
                            // Create a modified JSON object with filtered trades
                            com.google.gson.JsonObject levelJson = new com.google.gson.JsonObject();
                            for (String key : json.keySet()) {
                                if (!key.equals("trades")) {
                                    levelJson.add(key, json.get(key));
                                }
                            }
                            levelJson.add("trades", filteredTrades);
                            
                            // Create ProfessionTrade for this level
                            ProfessionTrade trade = ProfessionTrade.fromJson(professionId, level, levelJson);
                            tradesByLevel.put(level, trade);
                        }
                        
                        professionTrades.put(professionId, tradesByLevel);

                        int totalTrades = json.getAsJsonArray("trades").size();
                        int buyCount = (int) java.util.Arrays.stream(allTrades.getTrades()).filter(t -> t.canBuyFromVillager()).count();
                        int sellCount = (int) java.util.Arrays.stream(allTrades.getTrades()).filter(t -> t.canSellToVillager()).count();
                        LOGGER.debug("  ✓ Loaded profession: {} (levels 1-{}, {} buy, {} sell trades)", professionId, maxLevel, buyCount, sellCount);
                    } else if (json.has("buy_trades") || json.has("sell_trades")) {
                        // Fallback for old format (backward compatibility)
                        LOGGER.warn("  ! Profession {} uses old format (buy_trades/sell_trades), please migrate", professionId);
                        Map<Integer, ProfessionTrade> tradesByLevel = new HashMap<>();
                        ProfessionTrade trade = ProfessionTrade.fromJson(professionId, 1, json);
                        // For old format, only provide level 1 trades
                        tradesByLevel.put(1, trade);
                        professionTrades.put(professionId, tradesByLevel);
                    } else {
                        LOGGER.debug("  ✓ Loaded profession: {} (no trades)", professionId);
                    }
                }
            }
        }
    }

    private void loadWorkstationFromStream(InputStream stream, String filename) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {

            JsonElement element = JsonParser.parseReader(reader);
            if (element.isJsonObject()) {
                JsonObject json = element.getAsJsonObject();
                ResourceLocation workstationId = ResourceLocation.fromNamespaceAndPath("vwam", filename);

                CustomWorkstation workstation = CustomWorkstation.fromJson(workstationId, json);
                workstations.put(workstationId, workstation);
                LOGGER.debug("  ✓ Loaded workstation: {} -> {}", workstationId, workstation.getBlockId());
            }
        }
    }

    private void loadVillageConfigurationFromStream(InputStream stream, String filename) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {

            JsonElement element = JsonParser.parseReader(reader);
            if (element.isJsonObject()) {
                JsonObject json = element.getAsJsonObject();
                ResourceLocation villageId = ResourceLocation.fromNamespaceAndPath("vwam", filename);

                VillageConfiguration config = VillageConfiguration.fromJson(villageId, json);
                villages.put(villageId, config);
                LOGGER.debug("  ✓ Loaded village configuration: {}", villageId);
            }
        }
    }

    // Getters for professions
    public Optional<CustomProfession> getProfession(ResourceLocation id) {
        return Optional.ofNullable(professions.get(id));
    }

    public CustomProfession getProfessionOrThrow(ResourceLocation id) {
        return professions.get(id);
    }

    public Collection<CustomProfession> getAllProfessions() {
        return Collections.unmodifiableCollection(professions.values());
    }

    // Getters for workstations
    public Optional<CustomWorkstation> getWorkstation(ResourceLocation id) {
        return Optional.ofNullable(workstations.get(id));
    }

    public CustomWorkstation getWorkstationOrThrow(ResourceLocation id) {
        return workstations.get(id);
    }

    public Collection<CustomWorkstation> getAllWorkstations() {
        return Collections.unmodifiableCollection(workstations.values());
    }

    // Getters for profession trades
    public Optional<ProfessionTrade> getProfessionTrade(ResourceLocation professionId, int level) {
        Map<Integer, ProfessionTrade> trades = professionTrades.get(professionId);
        if (trades == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(trades.get(level));
    }

    public Map<Integer, ProfessionTrade> getAllProfessionTrades(ResourceLocation professionId) {
        Map<Integer, ProfessionTrade> trades = professionTrades.get(professionId);
        if (trades == null) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(trades);
    }

    // Getters for village configurations
    public Optional<VillageConfiguration> getVillageConfiguration(ResourceLocation villageId) {
        return Optional.ofNullable(villages.get(villageId));
    }

    public VillageConfiguration getVillageConfigurationOrThrow(ResourceLocation villageId) {
        return villages.get(villageId);
    }

    public Collection<VillageConfiguration> getAllVillageConfigurations() {
        return Collections.unmodifiableCollection(villages.values());
    }

    /**
     * Register a village configuration at runtime (for dynamically created villages)
     */
    public void registerVillageConfiguration(VillageConfiguration config) {
        villages.put(config.getVillageId(), config);
    }

    /**
     * Load the list of profession names from the professions registry JSON file. This allows users to define custom professions without recompiling the mod.
     */
    private String[] loadProfessionNamesFromRegistry() {
        try {
            String path = "data/vwam/professions.json";
            InputStream stream = getClass().getClassLoader().getResourceAsStream(path);

            if (stream == null) {
                LOGGER.warn("Profession registry not found at {}, using empty list", path);
                return new String[0];
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    JsonObject json = element.getAsJsonObject();
                    if (json.has("professions")) {
                        JsonArray profArray = json.getAsJsonArray("professions");
                        String[] professions = new String[profArray.size()];
                        for (int i = 0; i < profArray.size(); i++) {
                            professions[i] = profArray.get(i).getAsString();
                        }
                        LOGGER.debug("Loaded profession registry with {} professions", professions.length);
                        return professions;
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load profession registry", e);
        }
        return new String[0];
    }

    /**
     * Load villager experience configuration from default.json
     */
    private void loadVillagerExperienceConfig() {
        LOGGER.debug("Loading villager experience configuration...");
        try {
            String path = "data/vwam/villager_experience/default.json";
            InputStream stream = getClass().getClassLoader().getResourceAsStream(path);

            if (stream == null) {
                LOGGER.warn("Villager experience config not found at {}, using defaults", path);
                return;
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    JsonObject json = element.getAsJsonObject();
                    VillagerExperienceConfig config = VillagerExperienceConfig.fromJson(json);
                    RegistryHandler.setVillagerExperienceConfig(config);
                    LOGGER.debug("Successfully loaded villager experience config: {}", config);
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load villager experience config", e);
        }
    }

    private void loadNamingConfigs() {
        villagerNameConfig = loadVillagerNameConfig();
        villageNamePartsConfig = loadVillageNamePartsConfig();
    }

    private VillagerNameConfig loadVillagerNameConfig() {
        String path = "data/vwam/names/villager_names.json";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.debug("Villager names config not found at {}, using defaults", path);
                return VillagerNameConfig.defaultConfig();
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    return VillagerNameConfig.fromJson(element.getAsJsonObject());
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load villager names config", e);
        }
        return VillagerNameConfig.defaultConfig();
    }

    private VillageNamePartsConfig loadVillageNamePartsConfig() {
        String path = "data/vwam/names/village_name_parts.json";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.debug("Village name parts config not found at {}, using defaults", path);
                return VillageNamePartsConfig.defaultConfig();
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    return VillageNamePartsConfig.fromJson(element.getAsJsonObject());
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load village name parts config", e);
        }
        return VillageNamePartsConfig.defaultConfig();
    }

    private void loadVillageEntityConfig() {
        String path = "data/vwam/village_entities/default.json";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.debug("Village entity config not found at {}, using defaults", path);
                villageEntityConfig = VillageEntityConfig.defaultConfig();
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    villageEntityConfig = VillageEntityConfig.fromJson(element.getAsJsonObject());
                    return;
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load village entity config", e);
        }
        villageEntityConfig = VillageEntityConfig.defaultConfig();
    }

    private void loadWorkshopSpaceConfig() {
        String path = "data/vwam/workshop_space/default.json";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.debug("Workshop space config not found at {}, using defaults", path);
                workshopSpaceConfig = WorkshopSpaceConfig.defaultConfig();
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    workshopSpaceConfig = WorkshopSpaceConfig.fromJson(element.getAsJsonObject());
                    return;
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load workshop space config", e);
        }
        workshopSpaceConfig = WorkshopSpaceConfig.defaultConfig();
    }

    private void loadReputationTriggerConfig() {
        String path = "data/vwam/reputation/triggers.json";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.debug("Reputation trigger config not found at {}, using defaults", path);
                reputationTriggerConfig = tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig.defaultConfig();
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    reputationTriggerConfig = tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig.fromJson(element.getAsJsonObject());
                    return;
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load reputation trigger config", e);
        }
        reputationTriggerConfig = tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig.defaultConfig();
    }

    private void loadGlobalVillagerScheduleConfig() {
        String path = "data/vwam/schedules/global.json";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.debug("Global schedule config not found at {}, using defaults", path);
                globalVillagerScheduleConfig = GlobalVillagerScheduleConfig.defaults();
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    globalVillagerScheduleConfig = GlobalVillagerScheduleConfig.fromJson(element.getAsJsonObject());
                    return;
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load global villager schedule config", e);
        }
        globalVillagerScheduleConfig = GlobalVillagerScheduleConfig.defaults();
    }

    private void loadProfessionWorkScheduleConfig() {
        String path = "data/vwam/schedules/profession_work.json";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.debug("Profession work schedule config not found at {}, using defaults", path);
                professionWorkScheduleConfig = ProfessionWorkScheduleConfig.defaults();
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    professionWorkScheduleConfig = ProfessionWorkScheduleConfig.fromJson(element.getAsJsonObject());
                    return;
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load profession work schedule config", e);
        }
        professionWorkScheduleConfig = ProfessionWorkScheduleConfig.defaults();
    }

    private void loadProfessionProductionRulesConfig() {
        String path = "data/vwam/schedules/profession_production_rules.json";
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.debug("Profession production rules config not found at {}, using defaults", path);
                professionProductionRulesConfig = ProfessionProductionRulesConfig.defaults();
                return;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (element.isJsonObject()) {
                    professionProductionRulesConfig = ProfessionProductionRulesConfig.fromJson(element.getAsJsonObject());
                    return;
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load profession production rules config", e);
        }
        professionProductionRulesConfig = ProfessionProductionRulesConfig.defaults();
    }

    public VillagerNameConfig getVillagerNameConfig() {
        return villagerNameConfig;
    }

    public VillageNamePartsConfig getVillageNamePartsConfig() {
        return villageNamePartsConfig;
    }

    public VillageEntityConfig getVillageEntityConfig() {
        return villageEntityConfig;
    }

    public WorkshopSpaceConfig getWorkshopSpaceConfig() {
        return workshopSpaceConfig;
    }

    public tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig getReputationTriggerConfig() {
        return reputationTriggerConfig;
    }

    public GlobalVillagerScheduleConfig getGlobalVillagerScheduleConfig() {
        return globalVillagerScheduleConfig;
    }

    public ProfessionWorkScheduleConfig getProfessionWorkScheduleConfig() {
        return professionWorkScheduleConfig;
    }

    public ProfessionProductionRulesConfig getProfessionProductionRulesConfig() {
        return professionProductionRulesConfig;
    }

    /**
     * Get the item registry
     */
    public ItemRegistry getItemRegistry() {
        return itemRegistry;
    }

    public void clear() {
        professions.clear();
        workstations.clear();
        professionTrades.clear();
        villages.clear();
        itemRegistry.clear();
        villagerNameConfig = VillagerNameConfig.defaultConfig();
        villageNamePartsConfig = VillageNamePartsConfig.defaultConfig();
        villageEntityConfig = VillageEntityConfig.defaultConfig();
        workshopSpaceConfig = WorkshopSpaceConfig.defaultConfig();
        reputationTriggerConfig = tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig.defaultConfig();
        globalVillagerScheduleConfig = GlobalVillagerScheduleConfig.defaults();
        professionWorkScheduleConfig = ProfessionWorkScheduleConfig.defaults();
        professionProductionRulesConfig = ProfessionProductionRulesConfig.defaults();
    }
}
