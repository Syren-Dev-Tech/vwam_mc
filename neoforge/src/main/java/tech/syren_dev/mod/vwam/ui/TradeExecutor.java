package tech.syren_dev.mod.vwam.ui;

import tech.syren_dev.mod.vwam.helpers.InventoryHelper;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.VillagerExperienceConfig;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.data.ItemRegistry;
import tech.syren_dev.mod.vwam.data.ItemDefinition;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.village.VillageReputation;
import tech.syren_dev.mod.vwam.village.VillageStockpile;
import tech.syren_dev.mod.vwam.village.NomadMerchantStockpileManager;
import tech.syren_dev.mod.vwam.villager.MerchantProgressionManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import tech.syren_dev.mod.vwam.data.DataKeys;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Executes trades between players and villagers. Handles price calculations, inventory management, and stockpile updates.
 *
 * Now uses ItemRegistry for centralized item pricing.
 */
public class TradeExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:TradeExecutor");

    /**
     * Execute a buy trade (player buys from villager with emeralds) Villager sells 1 emerald's worth of items to player
     *
     * @param player The player making the purchase
     * @param villager The villager selling
     * @param trade The trade to execute (sell trade)
     * @param village The village manager
     * @param villageConfig The village configuration
     * @param villageId The village ID
     * @return Error message if failed, null if successful
     */
    public static String executeBuyTrade(Player player, LivingEntity villager, ProfessionTrade.Trade trade, VillageManager village, VillageConfiguration villageConfig, ResourceLocation villageId) {
        VillageManager.Village vil = village.getVillage(villageId).orElse(null);
        if (vil == null) {
            return "Village not found";
        }

        VillageStockpile stockpile = vil.getStockpile();
        VillageReputation reputation = vil.getReputation();
        int villagerLevel = MerchantProgressionManager.getLevel(villager);
        boolean nomadInventory = NomadMerchantStockpileManager.isNomadVillage(villageId);

        if (!trade.canBuyFromVillager()) {
            return "§cThis villager doesn't sell this item";
        }
        if (villagerLevel < trade.level) {
            return String.format("§cThis villager needs to reach level %d (currently %d)", trade.level, villagerLevel);
        }

        if (player.getUUID() != null && reputation.getReputation(player.getUUID()) < trade.getBuyReputation()) {
            return "§cInsufficient reputation for this trade";
        }

        ItemRegistry itemRegistry = RegistryHandler.getInstance().getItemRegistry();
        ItemDefinition itemDef = itemRegistry.getItem(trade.item).orElse(null);
        if (itemDef == null || getItemFromId(trade.item) == Items.AIR) {
            return "§cTrade item not configured";
        }

        int quantityInt = itemDef.getQuantityPerEmerald();
        int emeraldsNeeded = 1;
        int playerEmeralds = InventoryHelper.countItemInInventory(player, "minecraft:emerald");
        if (playerEmeralds < emeraldsNeeded) {
            return String.format("§cNeed %d emeralds, only have %d", emeraldsNeeded, playerEmeralds);
        }
        if (!InventoryHelper.removeItemFromInventory(player, "minecraft:emerald", emeraldsNeeded)) {
            return "§cFailed to remove emeralds from inventory";
        }

        int available = nomadInventory ? NomadMerchantStockpileManager.getQuantity(villager, trade.item) : stockpile.getQuantity(trade.item);
        if (available < quantityInt) {
            InventoryHelper.addItemToInventory(player, new ItemStack(Items.EMERALD, emeraldsNeeded));
            return String.format("§cVillager doesn't have %d %s in stock", quantityInt, trade.item);
        }

        ItemStack itemsToGive = buildBuyTradeOutputStack(trade, quantityInt);
        if (itemsToGive.isEmpty()) {
            InventoryHelper.addItemToInventory(player, new ItemStack(Items.EMERALD, emeraldsNeeded));
            return "§cFailed to create trade output item";
        }
        if (!InventoryHelper.addItemToInventory(player, itemsToGive)) {
            InventoryHelper.addItemToInventory(player, new ItemStack(Items.EMERALD, emeraldsNeeded));
            return "§cInventory full!";
        }

        if (nomadInventory) {
            NomadMerchantStockpileManager.removeItems(villager, trade.item, quantityInt);
        } else {
            stockpile.removeItems(trade.item, quantityInt);
        }

        if (player.getUUID() != null) {
            reputation.addReputation(player.getUUID(), villageConfig.getTradeReputationGain());
        }

        VillagerExperienceConfig expConfig = RegistryHandler.getVillagerExperienceConfig();
        int levelsGained = MerchantProgressionManager.addTradeExperience(villager, expConfig.getXpPerTrade());
        if (levelsGained > 0) {
            LOGGER.info("Merchant {} leveled up {} levels from buy trade", villager.getId(), levelsGained);
        }

        LOGGER.debug("Buy trade executed: {} purchased {} x{} for {} emerald(s) from {}", player.getName().getString(), trade.item, quantityInt, emeraldsNeeded, villager.getId());
        return null;
    }

    /**
     * Execute a sell trade (player sells to villager) Player gives items, villager gives 1 emerald per standard unit
     *
     * @param player The player making the sale
     * @param villager The villager buying
     * @param trade The trade to execute (buy trade)
     * @param village The village manager
     * @param villageConfig The village configuration
     * @param villageId The village ID
     * @return Error message if failed, null if successful
     */
    public static String executeSellTrade(Player player, LivingEntity villager, ProfessionTrade.Trade trade, VillageManager village, VillageConfiguration villageConfig, ResourceLocation villageId) {
        VillageManager.Village vil = village.getVillage(villageId).orElse(null);
        if (vil == null) {
            return "Village not found";
        }

        VillageStockpile stockpile = vil.getStockpile();
        VillageReputation reputation = vil.getReputation();
        int villagerLevel = MerchantProgressionManager.getLevel(villager);
        boolean nomadInventory = NomadMerchantStockpileManager.isNomadVillage(villageId);

        if (!trade.canSellToVillager()) {
            return "§cThis villager doesn't buy this item";
        }
        if (villagerLevel < trade.level) {
            return String.format("§cThis villager needs to reach level %d (currently %d)", trade.level, villagerLevel);
        }
        if (player.getUUID() != null && reputation.getReputation(player.getUUID()) < trade.getSellReputation()) {
            return "§cInsufficient reputation for this trade";
        }

        ItemRegistry itemRegistry = RegistryHandler.getInstance().getItemRegistry();
        ItemDefinition itemDef = itemRegistry.getItem(trade.item).orElse(null);
        if (itemDef == null) {
            LOGGER.warn("Item {} not found in registry for trade with villager {}", trade.item, villager.getId());
            return "§cTrade item not configured";
        }

        int quantityInt = itemDef.getQuantityPerEmerald();
        int emeraldsOffered = 1;

        int playerItems = InventoryHelper.countItemInInventory(player, trade.item);
        if (playerItems < quantityInt) {
            return String.format("§cNeed %d %s, only have %d", quantityInt, trade.item, playerItems);
        }
        if (!InventoryHelper.removeItemFromInventory(player, trade.item, quantityInt)) {
            return "§cFailed to remove items from inventory";
        }

        ItemStack emeraldsToGive = new ItemStack(Items.EMERALD, emeraldsOffered);
        if (!InventoryHelper.addItemToInventory(player, emeraldsToGive)) {
            ItemStack itemStack = new ItemStack(getItemFromId(trade.item), quantityInt);
            InventoryHelper.addItemToInventory(player, itemStack);
            return "§cInventory full!";
        }

        if (nomadInventory) {
            NomadMerchantStockpileManager.addItems(villager, trade.item, quantityInt);
        } else {
            stockpile.addItems(trade.item, quantityInt);
        }

        if (player.getUUID() != null) {
            reputation.addReputation(player.getUUID(), villageConfig.getTradeReputationGain());
        }

        VillagerExperienceConfig expConfig = RegistryHandler.getVillagerExperienceConfig();
        int levelsGained = MerchantProgressionManager.addTradeExperience(villager, expConfig.getXpPerTrade());
        if (levelsGained > 0) {
            LOGGER.info("Merchant {} leveled up {} levels from sell trade", villager.getId(), levelsGained);
        }

        LOGGER.debug("Sell trade executed: {} sold {} x{} for {} emerald(s) to {}", player.getName().getString(), trade.item, quantityInt, emeraldsOffered, villager.getId());
        return null;
    }

    private static ItemStack buildBuyTradeOutputStack(ProfessionTrade.Trade trade, int quantityInt) {
        ItemStack base = new ItemStack(getItemFromId(trade.item), quantityInt);
        if (base.isEmpty()) {
            return ItemStack.EMPTY;
        }

        if (trade.outputType == null || trade.outputType.isBlank()) {
            return base;
        }

        if (DataKeys.OutputType.IRONS_SCROLL.equalsIgnoreCase(trade.outputType)) {
            if (trade.outputSpell == null || trade.outputSpell.isBlank()) {
                return base;
            }
            try {
                JsonObject args = new JsonObject();
                args.addProperty(DataKeys.OutputArgs.SPELL_ID, trade.outputSpell);
                args.addProperty(DataKeys.OutputArgs.LEVEL, Math.max(1, trade.outputSpellLevel));
                var cls = Class.forName("tech.syren_dev.mod.vwam.integration.TradeOutputHandlers");
                var method = cls.getMethod("applyIronsSpellbooksScroll", ItemStack.class, JsonObject.class);
                Object out = method.invoke(null, base, args);
                return out instanceof ItemStack stack ? stack : base;
            } catch (Exception e) {
                LOGGER.warn("Failed to build irons spellbook scroll output for trade {} spell {}", trade.id, trade.outputSpell, e);
                return base;
            }
        }

        if (DataKeys.OutputType.REFLECT_STATIC.equalsIgnoreCase(trade.outputType)) {
            if (trade.outputClass == null || trade.outputMethod == null) {
                return base;
            }
            try {
                JsonObject args = parseArgs(trade.outputArgsJson);
                Class<?> cls = Class.forName(trade.outputClass);

                try {
                    var method = cls.getMethod(trade.outputMethod, ItemStack.class, JsonObject.class);
                    Object out = method.invoke(null, base, args);
                    return out instanceof ItemStack stack ? stack : base;
                } catch (NoSuchMethodException ignored) {
                }

                try {
                    String spellId = args.has(DataKeys.OutputArgs.SPELL_ID) ? args.get(DataKeys.OutputArgs.SPELL_ID).getAsString() : "";
                    int level = args.has(DataKeys.OutputArgs.LEVEL) ? Math.max(1, args.get(DataKeys.OutputArgs.LEVEL).getAsInt()) : 1;
                    var method = cls.getMethod(trade.outputMethod, ItemStack.class, String.class, int.class);
                    Object out = method.invoke(null, base, spellId, level);
                    return out instanceof ItemStack stack ? stack : base;
                } catch (NoSuchMethodException ignored) {
                }

                try {
                    var method = cls.getMethod(trade.outputMethod, ItemStack.class);
                    Object out = method.invoke(null, base);
                    return out instanceof ItemStack stack ? stack : base;
                } catch (NoSuchMethodException ignored) {
                }

                LOGGER.warn("No compatible method signature found for {}.{}", trade.outputClass, trade.outputMethod);
                return base;
            } catch (Exception e) {
                LOGGER.warn("Failed to apply reflect_static output for trade {} using {}.{}", trade.id, trade.outputClass, trade.outputMethod, e);
                return base;
            }
        }

        if (DataKeys.OutputType.NBT_MERGE.equalsIgnoreCase(trade.outputType)) {
            try {
                JsonObject args = parseArgs(trade.outputArgsJson);
                if (!args.has(DataKeys.OutputArgs.SNBT)) {
                    return base;
                }
                CompoundTag parsed = TagParser.parseTag(args.get(DataKeys.OutputArgs.SNBT).getAsString());
                base.set(DataComponents.CUSTOM_DATA, CustomData.of(parsed));
                return base;
            } catch (Exception e) {
                LOGGER.warn("Failed to apply nbt_merge output for trade {}", trade.id, e);
                return base;
            }
        }

        return base;
    }

    private static JsonObject parseArgs(String json) {
        if (json == null || json.isBlank()) {
            return new JsonObject();
        }
        try {
            var parsed = JsonParser.parseString(json);
            if (parsed.isJsonObject()) {
                return parsed.getAsJsonObject();
            }
        } catch (Exception ignored) {
        }
        return new JsonObject();
    }

    /**
     * Get the display text for a trade (showing adjusted price based on supply/demand/reputation)
     *
     * @param trade The base trade
     * @param player The player making the trade
     * @param supplyDemandMult The supply/demand multiplier
     * @param repMult The reputation multiplier
     * @return Formatted trade display string
     */
    public static String getTradeDisplayText(ProfessionTrade.Trade trade, Player player, float supplyDemandMult, float repMult) {
        // Get item definition from registry
        ItemRegistry itemRegistry = RegistryHandler.getInstance().getItemRegistry();
        ItemDefinition itemDef = itemRegistry.getItem(trade.item).orElse(null);

        if (itemDef == null) {
            return "Unknown item";
        }

        int baseQuantity = itemDef.getQuantityPerEmerald();

        // Note: Reputation is a gate, not a price multiplier
        // Supply/demand multipliers disabled for now
        return String.format("%d x %s ← 1 emerald", baseQuantity, trade.item);
    }

    /**
     * Convert item ID string to actual item
     */
    private static net.minecraft.world.item.Item getItemFromId(String itemId) {
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        return id == null ? Items.AIR : net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
    }
}
