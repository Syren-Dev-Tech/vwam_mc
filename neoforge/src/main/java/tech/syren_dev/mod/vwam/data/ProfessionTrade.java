package tech.syren_dev.mod.vwam.data;

import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import java.util.*;

/**
 * Represents a trade configuration for a specific profession. Defines what items a villager can buy/sell and at what rates.
 *
 * Uses optional reputation fields to determine trade direction: - reputation_sell defined → player can SELL to villager - reputation_buy defined → player can BUY from villager
 */
public class ProfessionTrade {
    private final ResourceLocation professionId;
    private final int level;

    private final Trade[] trades; // All trades (buy and sell combined)
    private final ServiceOption[] services;

    public ProfessionTrade(ResourceLocation professionId, int level, Trade[] trades, ServiceOption[] services) {
        this.professionId = professionId;
        this.level = level;
        this.trades = trades;
        this.services = services;
    }

    public static ProfessionTrade fromJson(ResourceLocation professionId, int level, JsonObject json) {
        Trade[] trades;

        // Support both new format (optional fields) and old format (buy_trades/sell_trades)
        if (json.has(DataKeys.ProfessionFile.TRADES)) {
            trades = parseTrades(json.getAsJsonArray(DataKeys.ProfessionFile.TRADES));
        } else {
            // Convert old format to new format
            trades = parseTradesFromOldFormat(json);
        }

        ServiceOption[] services = parseServiceOptions(json.getAsJsonArray(DataKeys.ProfessionFile.SERVICES));

        return new ProfessionTrade(professionId, level, trades, services);
    }

    private static Trade[] parseTrades(JsonArray array) {
        if (array == null)
            return new Trade[0];

        Trade[] tradeArray = new Trade[array.size()];
        for (int i = 0; i < array.size(); i++) {
            JsonObject obj = array.get(i).getAsJsonObject();
            String item = obj.get(DataKeys.Trade.ITEM).getAsString();
            String id = obj.has(DataKeys.Trade.ID) ? obj.get(DataKeys.Trade.ID).getAsString() : item;
            int count = obj.has(DataKeys.Trade.COUNT) ? obj.get(DataKeys.Trade.COUNT).getAsInt() : 1;
            Double reputationBuy = obj.has(DataKeys.Trade.REPUTATION_BUY) ? obj.get(DataKeys.Trade.REPUTATION_BUY).getAsDouble() : null;
            Double reputationSell = obj.has(DataKeys.Trade.REPUTATION_SELL) ? obj.get(DataKeys.Trade.REPUTATION_SELL).getAsDouble() : null;
            int tradeLevel = obj.has(DataKeys.Trade.LEVEL) ? obj.get(DataKeys.Trade.LEVEL).getAsInt() : 1;
            String outputType = obj.has(DataKeys.Trade.OUTPUT_TYPE) ? obj.get(DataKeys.Trade.OUTPUT_TYPE).getAsString() : null;
            String outputSpell = obj.has(DataKeys.Trade.OUTPUT_SPELL) ? obj.get(DataKeys.Trade.OUTPUT_SPELL).getAsString() : null;
            int outputSpellLevel = obj.has(DataKeys.Trade.OUTPUT_SPELL_LEVEL) ? Math.max(1, obj.get(DataKeys.Trade.OUTPUT_SPELL_LEVEL).getAsInt()) : 1;
            String outputClass = obj.has(DataKeys.Trade.OUTPUT_CLASS) ? obj.get(DataKeys.Trade.OUTPUT_CLASS).getAsString() : null;
            String outputMethod = obj.has(DataKeys.Trade.OUTPUT_METHOD) ? obj.get(DataKeys.Trade.OUTPUT_METHOD).getAsString() : null;
            String outputArgsJson = (obj.has(DataKeys.Trade.OUTPUT_ARGS) && obj.get(DataKeys.Trade.OUTPUT_ARGS).isJsonObject())
                    ? obj.getAsJsonObject(DataKeys.Trade.OUTPUT_ARGS).toString()
                    : null;

            tradeArray[i] = new Trade(id, item, count, reputationBuy, reputationSell, tradeLevel, outputType, outputSpell, outputSpellLevel, outputClass, outputMethod, outputArgsJson);
        }
        return tradeArray;
    }

    /**
     * Convert old format (buy_trades/sell_trades) to new format (trades array with optional fields)
     */
    private static Trade[] parseTradesFromOldFormat(JsonObject json) {
        List<Trade> tradeList = new ArrayList<>();

        // Parse buy_trades (villager buys from player - player sells)
        if (json.has(DataKeys.ProfessionFile.BUY_TRADES)) {
            JsonArray buyArray = json.getAsJsonArray(DataKeys.ProfessionFile.BUY_TRADES);
            for (int i = 0; i < buyArray.size(); i++) {
                JsonObject obj = buyArray.get(i).getAsJsonObject();
                String item = obj.get(DataKeys.Trade.ITEM).getAsString();
                double minReputation = obj.has(DataKeys.Trade.MIN_REPUTATION) ? obj.get(DataKeys.Trade.MIN_REPUTATION).getAsDouble() : 0.0;

                // reputation_sell = player needs this to sell to villager
                Trade trade = new Trade(item, item, 1, null, minReputation, 1, null, null, 1, null, null, null);
                tradeList.add(trade);
            }
        }

        // Parse sell_trades (villager sells to player - player buys)
        if (json.has(DataKeys.ProfessionFile.SELL_TRADES)) {
            JsonArray sellArray = json.getAsJsonArray(DataKeys.ProfessionFile.SELL_TRADES);
            for (int i = 0; i < sellArray.size(); i++) {
                JsonObject obj = sellArray.get(i).getAsJsonObject();
                String item = obj.get(DataKeys.Trade.ITEM).getAsString();
                double minReputation = obj.has(DataKeys.Trade.MIN_REPUTATION) ? obj.get(DataKeys.Trade.MIN_REPUTATION).getAsDouble() : 0.0;

                // reputation_buy = player needs this to buy from villager
                Trade trade = new Trade(item, item, 1, minReputation, null, 1, null, null, 1, null, null, null);
                tradeList.add(trade);
            }
        }

        return tradeList.toArray(new Trade[0]);
    }

    private static ServiceOption[] parseServiceOptions(JsonArray array) {
        if (array == null)
            return new ServiceOption[0];

        ServiceOption[] options = new ServiceOption[array.size()];
        for (int i = 0; i < array.size(); i++) {
            JsonObject obj = array.get(i).getAsJsonObject();
            String serviceType = obj.get(DataKeys.Service.TYPE).getAsString();
            int price = obj.has(DataKeys.Service.PRICE) ? obj.get(DataKeys.Service.PRICE).getAsInt() : 1;
            int cooldownHours = obj.has(DataKeys.Service.COOLDOWN_HOURS) ? obj.get(DataKeys.Service.COOLDOWN_HOURS).getAsInt() : 0;
            double minReputation = obj.has(DataKeys.Service.MIN_REPUTATION) ? obj.get(DataKeys.Service.MIN_REPUTATION).getAsDouble() : 0.0;
            int minLevel = obj.has(DataKeys.Service.MIN_LEVEL) ? obj.get(DataKeys.Service.MIN_LEVEL).getAsInt() : 1;
            int maxLevel = obj.has(DataKeys.Service.MAX_LEVEL) ? obj.get(DataKeys.Service.MAX_LEVEL).getAsInt() : 5;
            
            options[i] = new ServiceOption(serviceType, price, cooldownHours, minReputation, minLevel, maxLevel, obj);
        }
        return options;
    }

    // Getters
    public ResourceLocation getProfessionId() {
        return professionId;
    }

    public int getLevel() {
        return level;
    }

    public Trade[] getTrades() {
        return trades;
    }

    /**
     * Get all trades where player can BUY from villager (reputation_buy is defined)
     */
    public Trade[] getBuyTrades() {
        return Arrays.stream(trades).filter(Trade::canBuyFromVillager).toArray(Trade[]::new);
    }

    /**
     * Get all trades where player can SELL to villager (reputation_sell is defined)
     */
    public Trade[] getSellTrades() {
        return Arrays.stream(trades).filter(Trade::canSellToVillager).toArray(Trade[]::new);
    }

    public ServiceOption[] getServices() {
        return services;
    }

    /**
     * Represents a single trade. The presence of reputation_buy or reputation_sell determines whether this trade is available for buying/selling.
     *
     * reputation_sell defined (non-null) = player can SELL this item to villager reputation_buy defined (non-null) = player can BUY this item from villager
     */
    public static class Trade {
        public final String id; // unique trade ID within profession
        public final String item; // minecraft item ID
        public final int count; // count of item in trade per emerald
        public final Double reputationBuy; // reputation needed to BUY from villager (null if unavailable)
        public final Double reputationSell; // reputation needed to SELL to villager (null if unavailable)
        public final int level; // villager profession level
        public final String outputType; // optional specialized output provider
        public final String outputSpell; // optional spell id for output provider
        public final int outputSpellLevel;
        public final String outputClass;
        public final String outputMethod;
        public final String outputArgsJson;

        public Trade(String id, String item, int count, Double reputationBuy, Double reputationSell, int level, String outputType, String outputSpell, int outputSpellLevel, String outputClass, String outputMethod, String outputArgsJson) {
            this.id = id;
            this.item = item;
            this.count = count;
            this.reputationBuy = reputationBuy;
            this.reputationSell = reputationSell;
            this.level = level;
            this.outputType = outputType;
            this.outputSpell = outputSpell;
            this.outputSpellLevel = outputSpellLevel;
            this.outputClass = outputClass;
            this.outputMethod = outputMethod;
            this.outputArgsJson = outputArgsJson;
        }

        /**
         * Check if player can BUY this item from villager
         */
        public boolean canBuyFromVillager() {
            return reputationBuy != null;
        }

        /**
         * Check if player can SELL this item to villager
         */
        public boolean canSellToVillager() {
            return reputationSell != null;
        }

        /**
         * Get reputation requirement for buying (returns 0 if cannot buy)
         */
        public double getBuyReputation() {
            return reputationBuy != null ? reputationBuy : 0.0;
        }

        /**
         * Get reputation requirement for selling (returns 0 if cannot sell)
         */
        public double getSellReputation() {
            return reputationSell != null ? reputationSell : 0.0;
        }
    }

    /**
     * Represents a special service (repair, healing, enchanting, etc.)
     * 
     * Services are configurable actions villagers can provide with pricing and level-based scaling.
     */
    public static class ServiceOption {
        public final String serviceType;      // e.g., "tool_repair", "healing", "enchanting"
        public final int basePrice;           // Price in emeralds at minimum level
        public final int cooldownHours;       // Cooldown between uses
        public final double minReputation;    // Minimum reputation to use this service
        public final int minLevel;            // Minimum villager level to offer this service
        public final int maxLevel;            // Maximum villager level (for scaling)
        public final JsonObject customParams; // Service-specific configuration

        public ServiceOption(String serviceType, int basePrice, int cooldownHours, 
                           double minReputation, int minLevel, int maxLevel, JsonObject customParams) {
            this.serviceType = serviceType;
            this.basePrice = basePrice;
            this.cooldownHours = cooldownHours;
            this.minReputation = minReputation;
            this.minLevel = minLevel;
            this.maxLevel = maxLevel;
            this.customParams = customParams;
        }
        
        /**
         * Calculate the actual price based on villager level
         * Price scales linearly from basePrice at min level to basePrice * 1.5 at max level
         */
        public int calculatePrice(int villagerLevel) {
            if (villagerLevel <= minLevel) {
                return basePrice;
            }
            if (villagerLevel >= maxLevel) {
                return (int)(basePrice * 1.5);
            }
            
            // Linear interpolation
            int levelRange = maxLevel - minLevel;
            int priceIncrease = (int)(basePrice * 0.5);
            int levelDifference = villagerLevel - minLevel;
            
            return basePrice + (priceIncrease * levelDifference) / levelRange;
        }
        
        /**
         * Get a custom parameter
         */
        public Object getCustomParam(String key) {
            if (customParams == null || !customParams.has(DataKeys.Service.PARAMS)) {
                return null;
            }
            JsonObject params = customParams.getAsJsonObject(DataKeys.Service.PARAMS);
            if (!params.has(key)) {
                return null;
            }
            var element = params.get(key);
            if (element.isJsonPrimitive()) {
                var prim = element.getAsJsonPrimitive();
                if (prim.isNumber()) return prim.getAsNumber();
                if (prim.isBoolean()) return prim.getAsBoolean();
                if (prim.isString()) return prim.getAsString();
            }
            return null;
        }
    }
}
