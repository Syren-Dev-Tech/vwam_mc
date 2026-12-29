package tech.syren_dev.mod.vwam.data;

import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonObject;

/**
 * Represents a workshop definition that specifies requirements for villager workstations. Includes validation rules, quality metrics, and production rates.
 */
public class CustomWorkshopDefinition {
    private final ResourceLocation id;
    private final ResourceLocation primaryBlock;
    private final String displayName;

    // Validation requirements
    private final int supportWorkstationCount; // Required # of support workstations
    private final int storageRequirement; // Required # of storage blocks
    private final int maxDistanceToSupport; // Max distance to support workstations
    private final int maxDistanceToStorage; // Max distance to storage
    private final int minLightLevel; // Minimum light level required
    private final int clearRadiusRequired; // Radius of clear space needed
    private final int maxNearbyWorkstations; // Max identical workstations nearby

    // Quality/production configuration
    private final boolean trackQuality; // Whether to track workshop quality
    private final ProductionConfig[] qualityTiers; // Quality tier definitions

    // Beauty/trade discount configuration
    private final boolean trackBeauty; // Whether to track beauty score
    private final DecorationConfig[] decorations; // Decoration types and their values

    public CustomWorkshopDefinition(ResourceLocation id, ResourceLocation primaryBlock, String displayName, ValidationConfig validation, QualityConfig quality, BeautyConfig beauty) {
        this.id = id;
        this.primaryBlock = primaryBlock;
        this.displayName = displayName;
        this.supportWorkstationCount = validation.supportWorkstationCount;
        this.storageRequirement = validation.storageRequirement;
        this.maxDistanceToSupport = validation.maxDistanceToSupport;
        this.maxDistanceToStorage = validation.maxDistanceToStorage;
        this.minLightLevel = validation.minLightLevel;
        this.clearRadiusRequired = validation.clearRadiusRequired;
        this.maxNearbyWorkstations = validation.maxNearbyWorkstations;
        this.trackQuality = quality.trackQuality;
        this.qualityTiers = quality.qualityTiers;
        this.trackBeauty = beauty.trackBeauty;
        this.decorations = beauty.decorations;
    }

    public static CustomWorkshopDefinition fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation primaryBlock = ResourceLocation.parse(json.get(DataKeys.WorkshopDefinitionFile.PRIMARY_BLOCK).getAsString());
        String displayName = json.has(DataKeys.WorkshopDefinitionFile.DISPLAY_NAME) ? json.get(DataKeys.WorkshopDefinitionFile.DISPLAY_NAME).getAsString() : id.getPath();

        int supportCount = json.has(DataKeys.WorkshopDefinitionFile.SUPPORT_WORKSTATION_COUNT) ? json.get(DataKeys.WorkshopDefinitionFile.SUPPORT_WORKSTATION_COUNT).getAsInt() : 3;
        int storageReq = json.has(DataKeys.WorkshopDefinitionFile.STORAGE_REQUIREMENT) ? json.get(DataKeys.WorkshopDefinitionFile.STORAGE_REQUIREMENT).getAsInt() : 1;
        int maxSupport = json.has(DataKeys.WorkshopDefinitionFile.MAX_DISTANCE_TO_SUPPORT) ? json.get(DataKeys.WorkshopDefinitionFile.MAX_DISTANCE_TO_SUPPORT).getAsInt() : 9;
        int maxStorage = json.has(DataKeys.WorkshopDefinitionFile.MAX_DISTANCE_TO_STORAGE) ? json.get(DataKeys.WorkshopDefinitionFile.MAX_DISTANCE_TO_STORAGE).getAsInt() : 9;
        int minLight = json.has(DataKeys.WorkshopDefinitionFile.MIN_LIGHT_LEVEL) ? json.get(DataKeys.WorkshopDefinitionFile.MIN_LIGHT_LEVEL).getAsInt() : 9;
        int clearRadius = json.has(DataKeys.WorkshopDefinitionFile.CLEAR_RADIUS_REQUIRED) ? json.get(DataKeys.WorkshopDefinitionFile.CLEAR_RADIUS_REQUIRED).getAsInt() : 1;
        int maxNearby = json.has(DataKeys.WorkshopDefinitionFile.MAX_NEARBY_WORKSTATIONS) ? json.get(DataKeys.WorkshopDefinitionFile.MAX_NEARBY_WORKSTATIONS).getAsInt() : 1;

        boolean trackQuality = json.has(DataKeys.WorkshopDefinitionFile.TRACK_QUALITY) && json.get(DataKeys.WorkshopDefinitionFile.TRACK_QUALITY).getAsBoolean();
        ProductionConfig[] qualityTiers = parseQualityTiers(json);

        boolean trackBeauty = json.has(DataKeys.WorkshopDefinitionFile.TRACK_BEAUTY) && json.get(DataKeys.WorkshopDefinitionFile.TRACK_BEAUTY).getAsBoolean();
        DecorationConfig[] decorations = parseDecorations(json);

        ValidationConfig validation = new ValidationConfig(supportCount, storageReq, maxSupport, maxStorage, minLight, clearRadius, maxNearby);
        QualityConfig quality = new QualityConfig(trackQuality, qualityTiers);
        BeautyConfig beauty = new BeautyConfig(trackBeauty, decorations);

        return new CustomWorkshopDefinition(id, primaryBlock, displayName, validation, quality, beauty);
    }

    private static ProductionConfig[] parseQualityTiers(JsonObject json) {
        if (!json.has(DataKeys.WorkshopDefinitionFile.QUALITY_TIERS))
            return new ProductionConfig[0];

        var array = json.getAsJsonArray(DataKeys.WorkshopDefinitionFile.QUALITY_TIERS);
        ProductionConfig[] tiers = new ProductionConfig[array.size()];

        for (int i = 0; i < array.size(); i++) {
            JsonObject tier = array.get(i).getAsJsonObject();
            tiers[i] = new ProductionConfig(tier.get(DataKeys.WorkshopDefinitionFile.QUALITY_LEVEL).getAsString(), tier.get(DataKeys.WorkshopDefinitionFile.MAX_AVG_DISTANCE).getAsInt(), tier.get(DataKeys.WorkshopDefinitionFile.PRODUCTION_MULTIPLIER).getAsFloat());
        }

        return tiers;
    }

    private static DecorationConfig[] parseDecorations(JsonObject json) {
        if (!json.has(DataKeys.WorkshopDefinitionFile.DECORATIONS))
            return new DecorationConfig[0];

        var array = json.getAsJsonArray(DataKeys.WorkshopDefinitionFile.DECORATIONS);
        DecorationConfig[] decorations = new DecorationConfig[array.size()];

        for (int i = 0; i < array.size(); i++) {
            JsonObject deco = array.get(i).getAsJsonObject();
            decorations[i] = new DecorationConfig(deco.get(DataKeys.WorkstationFile.BLOCK).getAsString(), deco.get(DataKeys.WorkshopDefinitionFile.BEAUTY_VALUE).getAsDouble());
        }

        return decorations;
    }

    // Getters
    public ResourceLocation getId() {
        return id;
    }

    public ResourceLocation getPrimaryBlock() {
        return primaryBlock;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getSupportWorkstationCount() {
        return supportWorkstationCount;
    }

    public int getStorageRequirement() {
        return storageRequirement;
    }

    public int getMaxDistanceToSupport() {
        return maxDistanceToSupport;
    }

    public int getMaxDistanceToStorage() {
        return maxDistanceToStorage;
    }

    public int getMinLightLevel() {
        return minLightLevel;
    }

    public int getClearRadiusRequired() {
        return clearRadiusRequired;
    }

    public int getMaxNearbyWorkstations() {
        return maxNearbyWorkstations;
    }

    public boolean isTrackQuality() {
        return trackQuality;
    }

    public ProductionConfig[] getQualityTiers() {
        return qualityTiers;
    }

    public boolean isTrackBeauty() {
        return trackBeauty;
    }

    public DecorationConfig[] getDecorations() {
        return decorations;
    }

    /**
     * Production tier configuration (Cramped, Tight, Normal, Roomy, Spacious)
     */
    public static class ProductionConfig {
        public final String qualityLevel;
        public final int maxAverageDistance;
        public final float productionMultiplier;

        public ProductionConfig(String qualityLevel, int maxAverageDistance, float productionMultiplier) {
            this.qualityLevel = qualityLevel;
            this.maxAverageDistance = maxAverageDistance;
            this.productionMultiplier = productionMultiplier;
        }
    }

    /**
     * Decoration configuration for beauty scoring
     */
    public static class DecorationConfig {
        public final String block;
        public final double beautyValue;

        public DecorationConfig(String block, double beautyValue) {
            this.block = block;
            this.beautyValue = beautyValue;
        }
    }

    /**
     * Validation requirements configuration.
     */
    public static class ValidationConfig {
        public final int supportWorkstationCount;
        public final int storageRequirement;
        public final int maxDistanceToSupport;
        public final int maxDistanceToStorage;
        public final int minLightLevel;
        public final int clearRadiusRequired;
        public final int maxNearbyWorkstations;

        public ValidationConfig(int supportWorkstationCount, int storageRequirement, int maxDistanceToSupport, int maxDistanceToStorage, int minLightLevel, int clearRadiusRequired, int maxNearbyWorkstations) {
            this.supportWorkstationCount = supportWorkstationCount;
            this.storageRequirement = storageRequirement;
            this.maxDistanceToSupport = maxDistanceToSupport;
            this.maxDistanceToStorage = maxDistanceToStorage;
            this.minLightLevel = minLightLevel;
            this.clearRadiusRequired = clearRadiusRequired;
            this.maxNearbyWorkstations = maxNearbyWorkstations;
        }
    }

    /**
     * Quality tracking and tiers configuration.
     */
    public static class QualityConfig {
        public final boolean trackQuality;
        public final ProductionConfig[] qualityTiers;

        public QualityConfig(boolean trackQuality, ProductionConfig[] qualityTiers) {
            this.trackQuality = trackQuality;
            this.qualityTiers = qualityTiers;
        }
    }

    /**
     * Beauty tracking and decoration scoring configuration.
     */
    public static class BeautyConfig {
        public final boolean trackBeauty;
        public final DecorationConfig[] decorations;

        public BeautyConfig(boolean trackBeauty, DecorationConfig[] decorations) {
            this.trackBeauty = trackBeauty;
            this.decorations = decorations;
        }
    }
}
