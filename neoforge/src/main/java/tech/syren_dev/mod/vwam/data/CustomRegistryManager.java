package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import tech.syren_dev.mod.vwam.data.ProfessionTrade.Trade;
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
    private final Map<String, MerchantIntegrationConfig.MerchantProfile> derivedMerchantProfiles = new HashMap<>();
    private final ItemRegistry itemRegistry = new ItemRegistry();
    private VillagerNameConfig villagerNameConfig = VillagerNameConfig.defaultConfig();
    private VillageNamePartsConfig villageNamePartsConfig = VillageNamePartsConfig.defaultConfig();
    private VillageEntityConfig villageEntityConfig = VillageEntityConfig.defaultConfig();
    private WorkshopSpaceConfig workshopSpaceConfig = WorkshopSpaceConfig.defaultConfig();
    private tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig reputationTriggerConfig = tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig.defaultConfig();
    private GlobalVillagerScheduleConfig globalVillagerScheduleConfig = GlobalVillagerScheduleConfig.defaults();
    private ProfessionWorkScheduleConfig professionWorkScheduleConfig = ProfessionWorkScheduleConfig.defaults();
    private ProfessionProductionRulesConfig professionProductionRulesConfig = ProfessionProductionRulesConfig.defaults();
    private MerchantIntegrationConfig merchantIntegrationConfig = MerchantIntegrationConfig.defaults();
    private VillagerLevelRanksConfig villagerLevelRanksConfig = VillagerLevelRanksConfig.defaultConfig();

    public void loadDataPacks(ResourceManager resourceManager) {
        LOGGER.debug("Loading custom villager professions, workstations, trades, and village configurations...");

        try {
            // Load items first (needed for profession trade lookups)
            itemRegistry.loadItems(resourceManager);

            // Load profession names from registry + discovered datapack profession files
            String[] professionFiles = loadProfessionNamesFromRegistry(resourceManager);
            String[] workstationFiles = professionFiles; // Legacy workstation files match profession filenames
            String[] villageFiles = {"default", "nomad"};

            derivedMerchantProfiles.clear();
            loadProfessions(professionFiles, resourceManager);
            loadWorkstations(workstationFiles, resourceManager);
            loadVillageConfigurations(villageFiles, resourceManager);
            loadVillagerExperienceConfig(resourceManager); // Load experience configuration
            loadVillagerLevelRanksConfig(resourceManager);
            validateExperienceAndLevelRanksConfig();
            loadNamingConfigs();
            loadVillageEntityConfig();
            loadWorkshopSpaceConfig(resourceManager);
            loadReputationTriggerConfig();
            loadGlobalVillagerScheduleConfig();
            loadProfessionWorkScheduleConfig();
            loadProfessionProductionRulesConfig();
            loadMerchantIntegrationConfig(resourceManager);

            LOGGER.debug("Loaded {} items, {} professions, {} workstations, {} profession trade sets, {} village configs", itemRegistry.getItemCount(), professions.size(), workstations.size(), professionTrades.size(), villages.size());
        } catch (Exception e) {
            LOGGER.error("Error loading data", e);
        }
    }

    private void loadProfessions(String[] professionFiles, ResourceManager resourceManager) {
        LOGGER.debug("Loading {} professions from JAR...", professionFiles.length);
        int count = 0;

        for (String filename : professionFiles) {
            try {
                InputStream stream = null;
                if (resourceManager != null) {
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", "professions/" + filename + ".json");
                    var opt = resourceManager.getResource(id);
                    if (opt.isPresent()) {
                        stream = opt.get().open();
                    }
                }
                if (stream == null) {
                    String path = "data/vwam/professions/" + filename + ".json";
                    stream = getClass().getClassLoader().getResourceAsStream(path);
                }

                if (stream != null) {
                    loadProfessionFromStream(stream, filename);
                    stream.close();
                    count++;
                } else {
                    LOGGER.warn("Profession file not found: {}", filename);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load profession: {}", filename, e);
            }
        }

        LOGGER.debug("Successfully loaded {} out of {} professions", count, professionFiles.length);
    }

    private void loadWorkstations(String[] workstationFiles, ResourceManager resourceManager) {
        LOGGER.debug("Loading {} workstations from JAR...", workstationFiles.length);
        int count = 0;

        for (String filename : workstationFiles) {
            try {
                InputStream stream = null;
                if (resourceManager != null) {
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", "workstations/" + filename + ".json");
                    var opt = resourceManager.getResource(id);
                    if (opt.isPresent()) {
                        stream = opt.get().open();
                    }
                }
                if (stream == null) {
                    String path = "data/vwam/workstations/" + filename + ".json";
                    stream = getClass().getClassLoader().getResourceAsStream(path);
                }

                if (stream != null) {
                    loadWorkstationFromStream(stream, filename);
                    stream.close();
                    count++;
                } else {
                    LOGGER.debug("No explicit workstation file for {}, using workstation data from profession file", filename);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load workstation: {}", filename, e);
            }
        }

        LOGGER.debug("Successfully loaded {} out of {} workstations", count, workstationFiles.length);
    }

    private void loadVillageConfigurations(String[] villageFiles, ResourceManager resourceManager) {
        LOGGER.debug("Loading {} village configs from JAR...", villageFiles.length);
        int count = 0;

        for (String filename : villageFiles) {
            try {
                InputStream stream = null;
                if (resourceManager != null) {
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", "villages/" + filename + ".json");
                    var opt = resourceManager.getResource(id);
                    if (opt.isPresent()) {
                        stream = opt.get().open();
                    }
                }
                if (stream == null) {
                    String path = "data/vwam/villages/" + filename + ".json";
                    stream = getClass().getClassLoader().getResourceAsStream(path);
                }

                if (stream != null) {
                    loadVillageConfigurationFromStream(stream, filename);
                    stream.close();
                    count++;
                } else {
                    LOGGER.warn("Village config file not found: {}", filename);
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
            if (!element.isJsonObject()) {
                return;
            }

            JsonObject json = element.getAsJsonObject();
            ResourceLocation professionId = ResourceLocation.fromNamespaceAndPath("vwam", filename);
            CustomProfession profession = CustomProfession.fromJson(professionId, json);
            if (!profession.isEnabled()) {
                return;
            }

            professions.put(professionId, profession);
            registerWorkstationFromProfession(professionId, profession, json);
            registerMerchantIntegrationFromProfession(professionId, json);
            loadProfessionTrades(professionId, json);
        }
    }

    private void registerWorkstationFromProfession(ResourceLocation professionId, CustomProfession profession, JsonObject json) {
        String defaultDisplayName = profession.getDisplayName() + " Workstation";
        String displayName = defaultDisplayName;
        boolean isPoi = true;

        if (json.has(DataKeys.ProfessionFile.WORKSTATION) && json.get(DataKeys.ProfessionFile.WORKSTATION).isJsonObject()) {
            JsonObject workstationJson = json.getAsJsonObject(DataKeys.ProfessionFile.WORKSTATION);
            if (workstationJson.has(DataKeys.ProfessionWorkstationFile.DISPLAY_NAME)) {
                displayName = workstationJson.get(DataKeys.ProfessionWorkstationFile.DISPLAY_NAME).getAsString();
            }
            if (workstationJson.has(DataKeys.ProfessionWorkstationFile.IS_POI)) {
                isPoi = workstationJson.get(DataKeys.ProfessionWorkstationFile.IS_POI).getAsBoolean();
            }
        }

        CustomWorkstation workstation = new CustomWorkstation(professionId, profession.getWorkstationBlock(), displayName, isPoi);
        workstations.put(professionId, workstation);
    }

    private void registerMerchantIntegrationFromProfession(ResourceLocation professionId, JsonObject json) {
        if (!json.has(DataKeys.ProfessionFile.MERCHANT) || !json.get(DataKeys.ProfessionFile.MERCHANT).isJsonObject()) {
            return;
        }

        JsonObject merchant = json.getAsJsonObject(DataKeys.ProfessionFile.MERCHANT);
        if (!merchant.has(DataKeys.ProfessionMerchantFile.ENTITY)) {
            return;
        }

        String entity = merchant.get(DataKeys.ProfessionMerchantFile.ENTITY).getAsString();
        if (entity == null || entity.isBlank()) {
            return;
        }

        String defaultPrefix = "vwam:modded/" + professionId.getPath();
        String profilePrefix = merchant.has(DataKeys.ProfessionMerchantFile.PROFILE_PREFIX)
            ? merchant.get(DataKeys.ProfessionMerchantFile.PROFILE_PREFIX).getAsString()
            : defaultPrefix;

        String professionIdValue = merchant.has(DataKeys.ProfessionMerchantFile.PROFESSION_ID)
            ? merchant.get(DataKeys.ProfessionMerchantFile.PROFESSION_ID).getAsString()
            : professionId.toString();

        boolean useLiveOffers = merchant.has(DataKeys.ProfessionMerchantFile.USE_LIVE_OFFERS)
            && merchant.get(DataKeys.ProfessionMerchantFile.USE_LIVE_OFFERS).getAsBoolean();

        derivedMerchantProfiles.put(entity, new MerchantIntegrationConfig.MerchantProfile(entity, profilePrefix, professionIdValue, useLiveOffers));
    }

    private void loadProfessionTrades(ResourceLocation professionId, JsonObject json) {
        if (json.has(DataKeys.ProfessionFile.TRADES)) {
            loadUnifiedProfessionTrades(professionId, json);
        } else if (json.has(DataKeys.ProfessionFile.BUY_TRADES) || json.has(DataKeys.ProfessionFile.SELL_TRADES)) {
            LOGGER.warn("  ! Profession {} uses old format (buy_trades/sell_trades), please migrate", professionId);
            Map<Integer, ProfessionTrade> tradesByLevel = new HashMap<>();
            tradesByLevel.put(1, ProfessionTrade.fromJson(professionId, 1, json));
            professionTrades.put(professionId, tradesByLevel);
        } else {
            LOGGER.debug("  ✓ Loaded profession: {} (no trades)", professionId);
        }
    }

    private void loadUnifiedProfessionTrades(ResourceLocation professionId, JsonObject json) {
        ProfessionTrade allTrades = ProfessionTrade.fromJson(professionId, 1, json);
        int maxLevel = findMaximumTradeLevel(allTrades);
        JsonArray tradesArray = json.getAsJsonArray(DataKeys.ProfessionFile.TRADES);
        Map<Integer, ProfessionTrade> tradesByLevel = new HashMap<>();

        for (int level = 1; level <= maxLevel; level++) {
            JsonObject levelJson = copyProfessionJsonWithoutTrades(json);
            levelJson.add(DataKeys.ProfessionFile.TRADES, filterTradesAtLevel(tradesArray, level));
            tradesByLevel.put(level, ProfessionTrade.fromJson(professionId, level, levelJson));
        }

        professionTrades.put(professionId, tradesByLevel);
        logProfessionTradeSummary(professionId, allTrades, maxLevel);
    }

    private int findMaximumTradeLevel(ProfessionTrade allTrades) {
        int maxLevel = 1;
        for (ProfessionTrade.Trade trade : allTrades.getTrades()) {
            if (trade.level > maxLevel) {
                maxLevel = trade.level;
            }
        }
        return maxLevel;
    }

    private JsonArray filterTradesAtLevel(JsonArray tradesArray, int level) {
        JsonArray filteredTrades = new JsonArray();
        for (int i = 0; i < tradesArray.size(); i++) {
            JsonObject tradeObject = tradesArray.get(i).getAsJsonObject();
            int tradeLevel = tradeObject.has(DataKeys.Trade.LEVEL) ? tradeObject.get(DataKeys.Trade.LEVEL).getAsInt() : 1;
            if (tradeLevel <= level) {
                filteredTrades.add(tradeObject);
            }
        }
        return filteredTrades;
    }

    private JsonObject copyProfessionJsonWithoutTrades(JsonObject json) {
        JsonObject levelJson = new JsonObject();
        for (String key : json.keySet()) {
            if (!key.equals(DataKeys.ProfessionFile.TRADES)) {
                levelJson.add(key, json.get(key));
            }
        }
        return levelJson;
    }

    private void logProfessionTradeSummary(ResourceLocation professionId, ProfessionTrade allTrades, int maxLevel) {
        int buyCount = (int) Arrays.stream(allTrades.getTrades()).filter(Trade::canBuyFromVillager).count();
        int sellCount = (int) Arrays.stream(allTrades.getTrades()).filter(Trade::canSellToVillager).count();
        LOGGER.debug("  ✓ Loaded profession: {} (levels 1-{}, {} buy, {} sell trades)", professionId, maxLevel, buyCount, sellCount);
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
        ProfessionTrade direct = trades.get(level);
        if (direct != null) {
            return Optional.of(direct);
        }
        // Fallback to level 1 for dynamically-registered merchants.
        return Optional.ofNullable(trades.get(1));
    }

    public void registerTransientProfessionTrade(ResourceLocation professionId, ProfessionTrade trade) {
        Map<Integer, ProfessionTrade> byLevel = professionTrades.computeIfAbsent(professionId, k -> new HashMap<>());
        byLevel.put(trade.getLevel(), trade);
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
    private String[] loadProfessionNamesFromRegistry(ResourceManager resourceManager) {
        try {
            Set<String> merged = new LinkedHashSet<>();

            loadBundledProfessions(merged);
            loadDatapackProfessions(resourceManager, merged);

            LOGGER.debug("Loaded profession registry with {} professions", merged.size());
            return merged.toArray(new String[0]);
        } catch (Exception e) {
            LOGGER.error("Failed to load profession registry", e);
        }
        return new String[0];
    }

    private void loadBundledProfessions(Set<String> professions) {
        String path = "data/vwam/professions.json";
        InputStream stream = getClass().getClassLoader().getResourceAsStream(path);
        if (stream == null) {
            return;
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            addProfessions(JsonParser.parseReader(reader), professions);
        } catch (Exception e) {
            LOGGER.error("Failed to load bundled profession registry", e);
        }
    }

    private void loadDatapackProfessions(ResourceManager resourceManager, Set<String> professions) {
        if (resourceManager == null) {
            return;
        }

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", "professions.json");
        var resource = resourceManager.getResource(id);
        if (resource.isPresent()) {
            try (InputStream stream = resource.get().open(); BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                addProfessions(JsonParser.parseReader(reader), professions);
            } catch (Exception e) {
                LOGGER.error("Failed to load datapack profession registry", e);
            }
        }

        try {
            Map<ResourceLocation, net.minecraft.server.packs.resources.Resource> discovered = resourceManager.listResources("professions", path -> path.getNamespace().equals("vwam") && path.getPath().endsWith(".json"));
            for (ResourceLocation resourceId : discovered.keySet()) {
                String path = resourceId.getPath();
                if (!path.startsWith("professions/") || path.length() <= "professions/".length()) {
                    continue;
                }
                String filename = path.substring("professions/".length(), path.length() - ".json".length());
                if (!filename.contains("/")) {
                    professions.add(filename);
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to discover profession files from datapacks", e);
        }
    }

    private void addProfessions(JsonElement element, Set<String> professions) {
        if (!element.isJsonObject()) {
            return;
        }

        JsonObject json = element.getAsJsonObject();
        if (!json.has(DataKeys.ProfessionRegistryFile.PROFESSIONS)) {
            return;
        }

        JsonArray professionArray = json.getAsJsonArray(DataKeys.ProfessionRegistryFile.PROFESSIONS);
        for (JsonElement profession : professionArray) {
            professions.add(profession.getAsString());
        }
    }

    /**
     * Load villager experience configuration from default.json
     */
    private void loadVillagerExperienceConfig(ResourceManager resourceManager) {
        LOGGER.debug("Loading villager experience configuration...");
        try {
            InputStream stream = null;
            if (resourceManager != null) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", "villager_experience/default.json");
                var opt = resourceManager.getResource(id);
                if (opt.isPresent()) {
                    stream = opt.get().open();
                }
            }

            String path = "data/vwam/villager_experience/default.json";
            if (stream == null) {
                stream = getClass().getClassLoader().getResourceAsStream(path);
            }

            if (stream == null) {
                LOGGER.warn("Villager experience config not found at {}, using defaults", path);
                return;
            }

            try (InputStream closeable = stream; BufferedReader reader = new BufferedReader(new InputStreamReader(closeable, StandardCharsets.UTF_8))) {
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

    private void loadVillagerLevelRanksConfig(ResourceManager resourceManager) {
        String path = "data/vwam/villager_levels/default.json";

        try {
            InputStream stream = null;
            if (resourceManager != null) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", "villager_levels/default.json");
                var opt = resourceManager.getResource(id);
                if (opt.isPresent()) {
                    stream = opt.get().open();
                }
            }
            if (stream == null) {
                stream = getClass().getClassLoader().getResourceAsStream(path);
            }

            if (stream == null) {
                LOGGER.debug("Villager level ranks config not found at {}, using defaults", path);
                villagerLevelRanksConfig = VillagerLevelRanksConfig.defaultConfig();
                RegistryHandler.setVillagerLevelRanksConfig(villagerLevelRanksConfig);
                return;
            }

            try (InputStream closeable = stream; BufferedReader reader = new BufferedReader(new InputStreamReader(closeable, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                VillagerLevelRanksConfig loaded = VillagerLevelRanksConfig.fromJson(element);
                if (loaded.getRankCount() < VillagerLevelRanksConfig.MIN_RANK_COUNT) {
                    LOGGER.warn("Villager level ranks requires at least {} entries, using defaults", VillagerLevelRanksConfig.MIN_RANK_COUNT);
                    loaded = VillagerLevelRanksConfig.defaultConfig();
                }
                villagerLevelRanksConfig = loaded;
                RegistryHandler.setVillagerLevelRanksConfig(villagerLevelRanksConfig);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load villager level ranks config", e);
            villagerLevelRanksConfig = VillagerLevelRanksConfig.defaultConfig();
            RegistryHandler.setVillagerLevelRanksConfig(villagerLevelRanksConfig);
        }
    }

    private void validateExperienceAndLevelRanksConfig() {
        VillagerExperienceConfig exp = RegistryHandler.getVillagerExperienceConfig();
        int rankCount = villagerLevelRanksConfig.getRankCount();
        if (rankCount > exp.getMaxLevel()) {
            VillagerExperienceConfig adjusted = new VillagerExperienceConfig(rankCount, exp.getBaseXP(), exp.getExponent(), exp.getXpPerTrade());
            RegistryHandler.setVillagerExperienceConfig(adjusted);
            LOGGER.warn("Villager level ranks define {} tiers but max_level is {}. Adjusting max_level to {}.", rankCount, exp.getMaxLevel(), rankCount);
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

    private void loadWorkshopSpaceConfig(ResourceManager resourceManager) {
        if (resourceManager != null) {
            try {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", "workshop_space/default.json");
                var opt = resourceManager.getResource(id);
                if (opt.isPresent()) {
                    try (InputStream stream = opt.get().open(); BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        JsonElement element = JsonParser.parseReader(reader);
                        if (element.isJsonObject()) {
                            workshopSpaceConfig = WorkshopSpaceConfig.fromJson(element.getAsJsonObject());
                            return;
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load workshop space config from datapacks", e);
            }
        }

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

    private void loadMerchantIntegrationConfig(ResourceManager resourceManager) {
        MerchantIntegrationConfig loaded = MerchantIntegrationConfig.defaults();
        boolean loadedFromDatapack = false;

        // Datapack first (so external packs can define integrations without code changes)
        if (resourceManager != null) {
            try {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vwam", "merchant_integrations/default.json");
                var opt = resourceManager.getResource(id);
                if (opt.isPresent()) {
                    loadedFromDatapack = true;
                    try (InputStream stream = opt.get().open(); BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        JsonElement element = JsonParser.parseReader(reader);
                        if (element.isJsonObject()) {
                            loaded = MerchantIntegrationConfig.fromJson(element.getAsJsonObject());
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load merchant integration config from datapacks", e);
            }
        }

        if (!loadedFromDatapack) {
            String path = "data/vwam/merchant_integrations/default.json";
            try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        JsonElement element = JsonParser.parseReader(reader);
                        if (element.isJsonObject()) {
                            loaded = MerchantIntegrationConfig.fromJson(element.getAsJsonObject());
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load merchant integration config", e);
            }
        }

        if (derivedMerchantProfiles.isEmpty()) {
            merchantIntegrationConfig = loaded;
            return;
        }

        Map<String, MerchantIntegrationConfig.MerchantProfile> merged = new HashMap<>(derivedMerchantProfiles);
        merged.putAll(loaded.asMap()); // explicit merchant_integrations entries override derived ones
        merchantIntegrationConfig = new MerchantIntegrationConfig(merged);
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

    public MerchantIntegrationConfig getMerchantIntegrationConfig() {
        return merchantIntegrationConfig;
    }

    public VillagerLevelRanksConfig getVillagerLevelRanksConfig() {
        return villagerLevelRanksConfig;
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
        derivedMerchantProfiles.clear();
        itemRegistry.clear();
        villagerNameConfig = VillagerNameConfig.defaultConfig();
        villageNamePartsConfig = VillageNamePartsConfig.defaultConfig();
        villageEntityConfig = VillageEntityConfig.defaultConfig();
        workshopSpaceConfig = WorkshopSpaceConfig.defaultConfig();
        reputationTriggerConfig = tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerConfig.defaultConfig();
        globalVillagerScheduleConfig = GlobalVillagerScheduleConfig.defaults();
        professionWorkScheduleConfig = ProfessionWorkScheduleConfig.defaults();
        professionProductionRulesConfig = ProfessionProductionRulesConfig.defaults();
        merchantIntegrationConfig = MerchantIntegrationConfig.defaults();
        villagerLevelRanksConfig = VillagerLevelRanksConfig.defaultConfig();
        RegistryHandler.setVillagerExperienceConfig(new VillagerExperienceConfig());
        RegistryHandler.setVillagerLevelRanksConfig(villagerLevelRanksConfig);
    }
}
