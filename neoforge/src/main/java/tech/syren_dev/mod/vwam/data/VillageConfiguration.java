package tech.syren_dev.mod.vwam.data;

import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonObject;

/**
 * Represents a village configuration for managing stockpiles, reputation, and economics.
 */
public class VillageConfiguration {
    private final ResourceLocation villageId;
    private final String displayName;

    // Stockpile configuration
    private final int baseStockAmount;           // Default amount per item type
    private final float demandThreshold;         // Below this %, prices increase
    private final float surplusThreshold;        // Above this %, prices decrease
    private final float demandPriceMultiplier;   // How much price increases
    private final float surplusPriceMultiplier;  // How much price decreases

    // Reputation configuration
    private final float initialReputation;       // Starting rep for new players
    private final float maxReputation;           // Maximum possible reputation
    private final float minReputation;           // Minimum possible reputation
    private final float tradeReputationGain;     // Reputation gained per trade
    private final float hostileThreshold;        // Below this, villagers flee
    private final float friendlyThreshold;       // Above this, trade discounts apply
    private final float tradeDiscountPerStep;    // Discount per 0.1 reputation above friendly

    // Production configuration
    private final float heroBuffMultiplier;      // Production boost from "hero of village"
    private final int heroBuffDurationHours;     // How long hero buff lasts

    // Village detection configuration
    private final int villageDetectionRadius;    // Radius used for village center association/merging

    // Naming configuration
    private final boolean randomVillagerNamesEnabled;
    private final boolean randomVillageNamesEnabled;

    public VillageConfiguration(
            ResourceLocation villageId,
            String displayName,
            int baseStockAmount,
            float demandThreshold,
            float surplusThreshold,
            float demandPriceMultiplier,
            float surplusPriceMultiplier,
            float initialReputation,
            float maxReputation,
            float minReputation,
            float tradeReputationGain,
            float hostileThreshold,
            float friendlyThreshold,
            float tradeDiscountPerStep,
            float heroBuffMultiplier,
            int heroBuffDurationHours,
            int villageDetectionRadius,
            boolean randomVillagerNamesEnabled,
            boolean randomVillageNamesEnabled
    ) {
        this.villageId = villageId;
        this.displayName = displayName;
        this.baseStockAmount = baseStockAmount;
        this.demandThreshold = demandThreshold;
        this.surplusThreshold = surplusThreshold;
        this.demandPriceMultiplier = demandPriceMultiplier;
        this.surplusPriceMultiplier = surplusPriceMultiplier;
        this.initialReputation = initialReputation;
        this.maxReputation = maxReputation;
        this.minReputation = minReputation;
        this.tradeReputationGain = tradeReputationGain;
        this.hostileThreshold = hostileThreshold;
        this.friendlyThreshold = friendlyThreshold;
        this.tradeDiscountPerStep = tradeDiscountPerStep;
        this.heroBuffMultiplier = heroBuffMultiplier;
        this.heroBuffDurationHours = heroBuffDurationHours;
        this.villageDetectionRadius = villageDetectionRadius;
        this.randomVillagerNamesEnabled = randomVillagerNamesEnabled;
        this.randomVillageNamesEnabled = randomVillageNamesEnabled;
    }

    public static VillageConfiguration fromJson(ResourceLocation villageId, JsonObject json) {
        String displayName = json.has(DataKeys.VillageFile.DISPLAY_NAME) ? json.get(DataKeys.VillageFile.DISPLAY_NAME).getAsString() : villageId.getPath();

        // Stockpile config
        int baseStock = json.has(DataKeys.VillageFile.BASE_STOCK_AMOUNT) ? json.get(DataKeys.VillageFile.BASE_STOCK_AMOUNT).getAsInt() : 64;
        float demandThresh = json.has(DataKeys.VillageFile.DEMAND_THRESHOLD) ? json.get(DataKeys.VillageFile.DEMAND_THRESHOLD).getAsFloat() : 0.25f;
        float surplusThresh = json.has(DataKeys.VillageFile.SURPLUS_THRESHOLD) ? json.get(DataKeys.VillageFile.SURPLUS_THRESHOLD).getAsFloat() : 0.75f;
        float demandMult = json.has(DataKeys.VillageFile.DEMAND_PRICE_MULTIPLIER) ? json.get(DataKeys.VillageFile.DEMAND_PRICE_MULTIPLIER).getAsFloat() : 1.5f;
        float surplusMult = json.has(DataKeys.VillageFile.SURPLUS_PRICE_MULTIPLIER) ? json.get(DataKeys.VillageFile.SURPLUS_PRICE_MULTIPLIER).getAsFloat() : 0.5f;

        // Reputation config
        float initRep = json.has(DataKeys.VillageFile.INITIAL_REPUTATION) ? json.get(DataKeys.VillageFile.INITIAL_REPUTATION).getAsFloat() : 0.0f;
        float maxRep = json.has(DataKeys.VillageFile.MAX_REPUTATION) ? json.get(DataKeys.VillageFile.MAX_REPUTATION).getAsFloat() : 1.0f;
        float minRep = json.has(DataKeys.VillageFile.MIN_REPUTATION) ? json.get(DataKeys.VillageFile.MIN_REPUTATION).getAsFloat() : -1.0f;
        float tradeRepGain = json.has(DataKeys.VillageFile.TRADE_REPUTATION_GAIN) ? json.get(DataKeys.VillageFile.TRADE_REPUTATION_GAIN).getAsFloat() : 0.05f;
        float hostileThresh = json.has(DataKeys.VillageFile.HOSTILE_THRESHOLD) ? json.get(DataKeys.VillageFile.HOSTILE_THRESHOLD).getAsFloat() : -0.5f;
        float friendlyThresh = json.has(DataKeys.VillageFile.FRIENDLY_THRESHOLD) ? json.get(DataKeys.VillageFile.FRIENDLY_THRESHOLD).getAsFloat() : 0.5f;
        float discountPerStep = json.has(DataKeys.VillageFile.TRADE_DISCOUNT_PER_STEP) ? json.get(DataKeys.VillageFile.TRADE_DISCOUNT_PER_STEP).getAsFloat() : 0.1f;

        // Production config
        float heroMult = json.has(DataKeys.VillageFile.HERO_BUFF_MULTIPLIER) ? json.get(DataKeys.VillageFile.HERO_BUFF_MULTIPLIER).getAsFloat() : 2.0f;
        int heroDuration = json.has(DataKeys.VillageFile.HERO_BUFF_DURATION_HOURS) ? json.get(DataKeys.VillageFile.HERO_BUFF_DURATION_HOURS).getAsInt() : 24;

        // Detection config
        int villageDetectionRadius = json.has(DataKeys.VillageFile.VILLAGE_DETECTION_RADIUS)
                ? json.get(DataKeys.VillageFile.VILLAGE_DETECTION_RADIUS).getAsInt()
                : 160;

        boolean randomVillagerNamesEnabled = !json.has(DataKeys.VillageFile.ENABLE_RANDOM_VILLAGER_NAMES)
                || json.get(DataKeys.VillageFile.ENABLE_RANDOM_VILLAGER_NAMES).getAsBoolean();
        boolean randomVillageNamesEnabled = !json.has(DataKeys.VillageFile.ENABLE_RANDOM_VILLAGE_NAMES)
                || json.get(DataKeys.VillageFile.ENABLE_RANDOM_VILLAGE_NAMES).getAsBoolean();

        return new VillageConfiguration(
                villageId,
                displayName,
                baseStock,
                demandThresh,
                surplusThresh,
                demandMult,
                surplusMult,
                initRep,
                maxRep,
                minRep,
                tradeRepGain,
                hostileThresh,
                friendlyThresh,
                discountPerStep,
                heroMult,
                heroDuration,
                villageDetectionRadius,
                randomVillagerNamesEnabled,
                randomVillageNamesEnabled
        );
    }

    // Getters
    public ResourceLocation getVillageId() { return villageId; }
    public String getDisplayName() { return displayName; }
    public int getBaseStockAmount() { return baseStockAmount; }
    public float getDemandThreshold() { return demandThreshold; }
    public float getSurplusThreshold() { return surplusThreshold; }
    public float getDemandPriceMultiplier() { return demandPriceMultiplier; }
    public float getSurplusPriceMultiplier() { return surplusPriceMultiplier; }
    public float getInitialReputation() { return initialReputation; }
    public float getMaxReputation() { return maxReputation; }
    public float getMinReputation() { return minReputation; }
    public float getTradeReputationGain() { return tradeReputationGain; }
    public float getHostileThreshold() { return hostileThreshold; }
    public float getFriendlyThreshold() { return friendlyThreshold; }
    public float getTradeDiscountPerStep() { return tradeDiscountPerStep; }
    public float getHeroBuffMultiplier() { return heroBuffMultiplier; }
    public int getHeroBuffDurationHours() { return heroBuffDurationHours; }
    public int getVillageDetectionRadius() { return villageDetectionRadius; }
    public boolean isRandomVillagerNamesEnabled() { return randomVillagerNamesEnabled; }
    public boolean isRandomVillageNamesEnabled() { return randomVillageNamesEnabled; }
}
