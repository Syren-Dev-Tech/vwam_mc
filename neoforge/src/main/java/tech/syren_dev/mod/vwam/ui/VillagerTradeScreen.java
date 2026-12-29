package tech.syren_dev.mod.vwam.ui;

import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.DataKeys.OutputArgs;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.network.CloseVillagerTradeScreenPacket;
import tech.syren_dev.lib.slml.CustomScreen;
import tech.syren_dev.lib.slml.builder.UIBuilder;
import tech.syren_dev.lib.slml.elements.base.BaseUIElement;
import tech.syren_dev.lib.slml.elements.base.UIElement;
import tech.syren_dev.lib.slml.elements.PartElement;
import tech.syren_dev.lib.slml.elements.ButtonElement;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.village.VillageReputation;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Custom villager trade screen using XML layout definitions. Loads layout from XML resources and dynamically populates trades.
 *
 * IMPORTANT: This screen loads the layout from villager_trade_screen.xml, NOT from hardcoded values. The XML file is the source of truth for UI structure. Trades are dynamically generated from the profession JSON file for the villager's profession.
 */
public class VillagerTradeScreen extends CustomScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:VillagerTradeScreen");

    private final LivingEntity villager;
    private final int villagerEntityId;
    private final ProfessionTrade professionTrade;
    private final ResourceLocation villageId;
    private final String statusMessage;
    private boolean buttonsInitialized = false;
    private int renderFrameCount = 0;

    public VillagerTradeScreen(Player player, LivingEntity villager, ProfessionTrade professionTrade, VillageManager villageManager, VillageConfiguration villageConfig, ResourceLocation villageId) {
        this(player, villager, professionTrade, villageManager, villageConfig, villageId, "Ready to trade");
    }

    public VillagerTradeScreen(Player player, LivingEntity villager, ProfessionTrade professionTrade, VillageManager villageManager, VillageConfiguration villageConfig, ResourceLocation villageId, String statusMessage) {
        super(player, "vwam", "villager_trade_screen");
        this.villager = villager;
        this.villagerEntityId = villager.getId();
        this.professionTrade = professionTrade;
        this.villageId = villageId;
        this.statusMessage = statusMessage == null || statusMessage.isBlank() ? "Ready to trade" : statusMessage;

        this.setOnCloseCallback((Minecraft mc) -> {
            CloseVillagerTradeScreenPacket packet = new CloseVillagerTradeScreenPacket(villagerEntityId);
            this.minecraft.getConnection().send(packet);
            LOGGER.debug("Sent close packet for villager {}", villagerEntityId);
            return true;
        });
        this.setOnInitCallback((UIBuilder uiBuilder) -> {
            populateTrades(uiBuilder);
            return true;
        });

        String villageName = villageConfig.getDisplayName();
        this.definePlaceholder("village_name", villageName);
        this.definePlaceholder("resident_text", "Resident of " + villageName);

        String profName = getProfessionDisplayName();
        this.definePlaceholder("profession_normal", profName);
        this.definePlaceholder("profession", capitalizeFirstLetter(profName));
        this.definePlaceholder("villager_name", getVillagerName(villager));
        this.definePlaceholder("reputation", getReputationLevel(player, villageManager));
        this.definePlaceholder("village_emeralds", String.valueOf(getVillageEmeraldCount(villageManager)));
        this.definePlaceholder("player_emeralds", String.valueOf(getPlayerEmeraldCount(player)));
        this.definePlaceholder("status_message", this.statusMessage);
    }

    private String capitalizeFirstLetter(String text) {
        if (text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1);
    }

    private String getVillagerName(LivingEntity villager) {
        return villager.hasCustomName() ? villager.getCustomName().getString() : "Villager";
    }

    private String getReputationLevel(Player player, VillageManager villageManager) {
        if (player == null || player.getUUID() == null) {
            return "Unknown";
        }

        VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
        if (village == null) {
            return "Unknown";
        }

        VillageReputation reputation = village.getReputation();
        return reputation == null ? "Unknown" : getReputationLevel(reputation.getReputation(player.getUUID()));
    }

    private int getVillageEmeraldCount(VillageManager villageManager) {
        VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
        if (village == null || village.getStockpile() == null) {
            return 0;
        }
        return village.getStockpile().getQuantity("minecraft:emerald");
    }

    private int getPlayerEmeraldCount(Player player) {
        if (player == null || player.getInventory() == null) {
            return 0;
        }

        int emeraldCount = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem().toString().contains("emerald")) {
                emeraldCount += player.getInventory().getItem(i).getCount();
            }
        }
        return emeraldCount;
    }

    /**
     * Populate the trade sections by loading trades from the profession JSON and converting them to UI-friendly format.
     *
     * This dynamically generates a datasource with profession-specific trades, where each trade includes: - canBuy: whether the player can buy this item from the villager - canSell: whether the player can sell this item to the villager - Buy/Sell buttons are disabled based on these flags
     */
    private void populateTrades(UIBuilder uiBuilder) {
        try {
            LOGGER.debug("=== POPULATING TRADES ===");
            LOGGER.debug("populateTrades() called with UIBuilder: {}", uiBuilder != null);
            LOGGER.debug("Populating profession-specific trades...");

            if (professionTrade == null) {
                LOGGER.warn("No profession trade data available");
                return;
            }

            // Log villager profession information
            String professionName = getProfessionDisplayName();
            if (!professionName.isEmpty()) {
                professionName = professionName.substring(0, 1).toUpperCase() + professionName.substring(1);
            }

            int professionLevel = professionTrade.getLevel();
            String levelName = getProfessionLevelName(professionLevel);

            LOGGER.debug("Profession: {}, Level: {} ({})", professionName, professionLevel, levelName);

            // Generate trades JSON from profession trades
            JsonArray tradesArray = generateTradesFromProfession();

            LOGGER.debug("Generated {} unique trades from profession data", tradesArray.size());
            for (int i = 0; i < tradesArray.size(); i++) {
                JsonObject trade = tradesArray.get(i).getAsJsonObject();
                LOGGER.debug("  Trade {}: {} - Buy:{}, Sell:{}", i + 1, trade.get("trade_output").getAsString(), trade.get("can_buy").getAsBoolean(), trade.get("can_sell").getAsBoolean());
            }

            // Set the datasource dynamically using UIBuilder's new setDataSource method
            LOGGER.debug("Setting datasource 'available_trades' with {} items...", tradesArray.size());
            uiBuilder.setDataSource("available_trades", tradesArray);
            LOGGER.debug("Successfully injected {} trades into UIBuilder datasource", tradesArray.size());
            LOGGER.debug("=== END TRADES ===");

        } catch (Exception e) {
            LOGGER.error("Error populating trades", e);
        }
    }

    private JsonArray generateTradesFromProfession() {
        LOGGER.debug("generateTradesFromProfession() called");
        JsonArray trades = new JsonArray();

        if (professionTrade == null || professionTrade.getTrades() == null) {
            LOGGER.warn("No trades available in profession");
            return trades;
        }

        ProfessionTrade.Trade[] professionTrades = professionTrade.getTrades();
        LOGGER.info("Profession has {} total trades", professionTrades.length);

        java.util.Map<String, AggregatedTrade> aggregated = aggregateTrades(professionTrades);
        for (AggregatedTrade aggregatedTrade : aggregated.values()) {
            trades.add(createTradeJson(aggregatedTrade));
        }

        return trades;
    }

    private java.util.Map<String, AggregatedTrade> aggregateTrades(ProfessionTrade.Trade[] professionTrades) {
        java.util.Map<String, AggregatedTrade> aggregated = new java.util.LinkedHashMap<>();

        for (ProfessionTrade.Trade trade : professionTrades) {
            AggregatedTrade aggregatedTrade = getOrCreateAggregatedTrade(aggregated, trade);
            addTradeDirections(aggregatedTrade, trade);
        }

        return aggregated;
    }

    private AggregatedTrade getOrCreateAggregatedTrade(java.util.Map<String, AggregatedTrade> aggregated, ProfessionTrade.Trade trade) {
        String displayName = getTradeDisplayName(trade);
        String mergeKey = trade.item + "|" + displayName + "|" + trade.count + "|" + trade.level;
        AggregatedTrade aggregatedTrade = aggregated.get(mergeKey);

        if (aggregatedTrade == null) {
            aggregatedTrade = new AggregatedTrade(displayName, trade.item, trade.count, trade.level);
            aggregated.put(mergeKey, aggregatedTrade);
        }

        return aggregatedTrade;
    }

    private void addTradeDirections(AggregatedTrade aggregatedTrade, ProfessionTrade.Trade trade) {
        if (trade.canBuyFromVillager() && aggregatedTrade.buyTradeId == null) {
            aggregatedTrade.buyTradeId = trade.id;
            aggregatedTrade.buyRep = trade.getBuyReputation();
        }
        if (trade.canSellToVillager() && aggregatedTrade.sellTradeId == null) {
            aggregatedTrade.sellTradeId = trade.id;
            aggregatedTrade.sellRep = trade.getSellReputation();
        }
    }

    private JsonObject createTradeJson(AggregatedTrade aggregatedTrade) {
        JsonObject tradeObj = new JsonObject();
        boolean canBuy = aggregatedTrade.buyTradeId != null;
        boolean canSell = aggregatedTrade.sellTradeId != null;

        addTradeProperties(tradeObj, aggregatedTrade, canBuy, canSell);
        tradeObj.addProperty("item_count_per_emerald", tech.syren_dev.mod.vwam.trading.TradeCalculations.getItemCountPerEmerald(aggregatedTrade.itemId));

        return tradeObj;
    }

    private void addTradeProperties(JsonObject tradeObj, AggregatedTrade aggregatedTrade, boolean canBuy, boolean canSell) {
        tradeObj.addProperty("trade_output", aggregatedTrade.itemId);
        tradeObj.addProperty("trade_label", aggregatedTrade.displayName);
        tradeObj.addProperty("buy_trade_id", canBuy ? aggregatedTrade.buyTradeId : "");
        tradeObj.addProperty("sell_trade_id", canSell ? aggregatedTrade.sellTradeId : "");
        tradeObj.addProperty("trade_output_qty", aggregatedTrade.count);
        tradeObj.addProperty("trade_level", aggregatedTrade.level);
        tradeObj.addProperty("trade_emerald_value", 1);
        tradeObj.addProperty("can_buy", canBuy);
        tradeObj.addProperty("can_sell", canSell);
        tradeObj.addProperty("buy_disabled", canBuy ? "false" : "true");
        tradeObj.addProperty("sell_disabled", canSell ? "false" : "true");
        tradeObj.addProperty("trade_type", getTradeType(canBuy, canSell));
        tradeObj.addProperty("trade_reputation_to_buy", getReputationText(canBuy, aggregatedTrade.buyRep));
        tradeObj.addProperty("trade_reputation_to_sell", getReputationText(canSell, aggregatedTrade.sellRep));
        tradeObj.addProperty("trade_input", aggregatedTrade.itemId);
        tradeObj.addProperty("trade_input_qty", aggregatedTrade.count);
        tradeObj.addProperty("trade_cost", aggregatedTrade.count + " " + aggregatedTrade.itemId);
        tradeObj.addProperty("trade_reputation", "0");
        tradeObj.addProperty("item_rarity_color", "#CCCCCC");
        tradeObj.addProperty("stockpile_count", "0");
    }

    private String getTradeType(boolean canBuy, boolean canSell) {
        if (canBuy && canSell) {
            return "Buys & Sells";
        }
        if (canBuy) {
            return "Sells";
        }
        if (canSell) {
            return "Buys";
        }
        return "No Trade";
    }

    private String getReputationText(boolean available, Double reputation) {
        if (available && reputation != null) {
            return String.format("%.1f", reputation);
        }
        return "N/A";
    }

    private static class AggregatedTrade {
        final String displayName;
        final String itemId;
        final int count;
        final int level;
        String buyTradeId;
        String sellTradeId;
        Double buyRep;
        Double sellRep;

        private AggregatedTrade(String displayName, String itemId, int count, int level) {
            this.displayName = displayName;
            this.itemId = itemId;
            this.count = count;
            this.level = level;
        }
    }

    private String getTradeDisplayName(ProfessionTrade.Trade trade) {
        if (trade.outputSpell != null && !trade.outputSpell.isBlank()) {
            return trade.outputSpell;
        }
        if (trade.outputArgsJson != null && !trade.outputArgsJson.isBlank()) {
            try {
                var parsed = JsonParser.parseString(trade.outputArgsJson);
                if (parsed.isJsonObject()) {
                    var obj = parsed.getAsJsonObject();
                    if (obj.has(OutputArgs.SPELL_ID)) {
                        return obj.get(OutputArgs.SPELL_ID).getAsString();
                    }
                }
            } catch (Exception ignored) {
                // Ignored
            }
        }
        return trade.item;
    }

    /**
     * Get profession level name from level number (1-5)
     */
    private String getProfessionLevelName(int level) {
        return RegistryHandler.getVillagerLevelRanksConfig().getRankName(level);
    }

    private String getProfessionDisplayName() {
        if (villager instanceof Villager baseVillager) {
            return baseVillager.getVillagerData().getProfession().toString().replace("minecraft:", "").replace("_", " ");
        }
        if (professionTrade != null && professionTrade.getProfessionId() != null) {
            String path = professionTrade.getProfessionId().getPath();
            int slash = path.lastIndexOf('/');
            return (slash >= 0 ? path.substring(slash + 1) : path).replace('_', ' ');
        }
        return "merchant";
    }

    /**
     * Get reputation level name
     */
    private String getReputationLevel(float reputation) {
        if (reputation >= 0.75f)
            return "Trusted";
        if (reputation >= 0.25f)
            return "Friendly";
        if (reputation >= -0.25f)
            return "Neutral";
        if (reputation >= -0.75f)
            return "Suspicious";
        return "Hostile";
    }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Set up trade button callbacks after a few frames to ensure layout is fully loaded
        if (!buttonsInitialized && getUIBuilder() != null) {
            renderFrameCount++;
            if (renderFrameCount >= 3) {
                LOGGER.debug("Initializing trade buttons after {} frames", renderFrameCount);
                setupTradeButtons(getUIBuilder());
                buttonsInitialized = true;
            }
        }

        // Call parent render
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    /**
     * Set up trade button callbacks after layout is loaded. This dynamically finds buy/sell buttons in each trade item and wires them to execute trades.
     */
    private void setupTradeButtons(UIBuilder uiBuilder) {
        try {
            LOGGER.debug("Setting up trade buttons for villager {}", villagerEntityId);

            // Get the trades grid container which holds all the repeated trade items
            UIElement tradesGridElem = uiBuilder.getElementById("trades_grid");
            if (tradesGridElem == null) {
                LOGGER.warn("trades_grid element not found in UIBuilder");
                return;
            }

            // Handle both ContainerElement and ContainerBase (or any ContainerElement subclass)
            java.util.List<UIElement> tradeItems = new java.util.ArrayList<>();
            if (tradesGridElem instanceof PartElement tradesGrid) {
                tradeItems.addAll(tradesGrid.getChildren());
            } else {
                LOGGER.warn("trades_grid is not a ContainerElement, it's a: {}", tradesGridElem.getClass().getSimpleName());
                // Try to get children anyway if it's a container type
                try {
                    var method = tradesGridElem.getClass().getMethod("getChildren");
                    @SuppressWarnings("unchecked")
                    java.util.List<UIElement> children = (java.util.List<UIElement>) method.invoke(tradesGridElem);
                    tradeItems.addAll(children);
                } catch (Exception e) {
                    LOGGER.warn("Could not get children from trades_grid: {}", e.getMessage());
                    return;
                }
            }

            // Get the trades array to match buttons with trade data
            java.util.List<JsonObject> tradesList = new java.util.ArrayList<>();
            JsonArray tradesArray = uiBuilder.getDatasource("available_trades");
            if (tradesArray != null) {
                for (int i = 0; i < tradesArray.size(); i++) {
                    tradesList.add(tradesArray.get(i).getAsJsonObject());
                }
            }

            LOGGER.debug("Found {} trades in datasource, {} trade items in UI", tradesArray != null ? tradesArray.size() : 0, tradeItems.size());

            // Each child of trades_grid is a repeated trade item container
            int tradeIndex = 0;
            for (UIElement child : tradeItems) {
                if (child instanceof PartElement tradeItem && tradeIndex < tradesList.size()) {
                    JsonObject tradeData = tradesList.get(tradeIndex);
                    String tradeOutput = tradeData.get("trade_output").getAsString();
                    String tradeLabel = tradeData.has("trade_label") ? tradeData.get("trade_label").getAsString() : tradeOutput;
                    String buyTradeId = tradeData.has("buy_trade_id") ? tradeData.get("buy_trade_id").getAsString() : tradeOutput;
                    String sellTradeId = tradeData.has("sell_trade_id") ? tradeData.get("sell_trade_id").getAsString() : tradeOutput;
                    boolean canBuy = tradeData.get("can_buy").getAsBoolean();
                    boolean canSell = tradeData.get("can_sell").getAsBoolean();

                    LOGGER.debug("  Setting up buttons for trade item {}: {} (buy={}, sell={})", tradeIndex, tradeLabel, canBuy, canSell);

                    // Find buy button in this trade item
                    UIElement buyBtnElem = findElementInContainer(tradeItem, "buy_btn");
                    if (buyBtnElem instanceof ButtonElement buyBtn && canBuy) {
                        final String tradeKey = buyTradeId;
                        buyBtn.setOnClickCallback(() -> {
                            LOGGER.info("[BUTTON CLICK] Buy button clicked for {} from thread {}", tradeKey, Thread.currentThread().getName());
                            executeTrade(tradeKey, true);
                        });
                        LOGGER.debug("    Set up buy button callback for {}", tradeLabel);
                    }

                    // Find sell button in this trade item
                    UIElement sellBtnElem = findElementInContainer(tradeItem, "sell_btn");
                    if (sellBtnElem instanceof ButtonElement sellBtn && canSell) {
                        final String tradeKey = sellTradeId;
                        sellBtn.setOnClickCallback(() -> {
                            LOGGER.info("[BUTTON CLICK] Sell button clicked for {} from thread {}", tradeKey, Thread.currentThread().getName());
                            executeTrade(tradeKey, false);
                        });
                        LOGGER.debug("    Set up sell button callback for {}", tradeLabel);
                    }

                    tradeIndex++;
                }

                LOGGER.debug("Trade buttons setup complete");
            }
        } catch (Exception e) {
            LOGGER.error("Error setting up trade buttons", e);
        }
    }

    /**
     * Recursively search for an element by ID in a container and its children
     */
    private UIElement findElementInContainer(PartElement container, String id) {
        for (UIElement child : container.getChildren()) {
            if (child instanceof BaseUIElement base && id.equals(base.getId())) {
                return child;
            }
            if (child instanceof PartElement childContainer) {
                UIElement found = findElementInContainer(childContainer, id);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    /**
     * Execute a trade (send packet to server)
     */
    private void executeTrade(String itemName, boolean isBuy) {
        LOGGER.info("[TRADE EXECUTE] Executing {} trade for {} from thread {}", isBuy ? "buy" : "sell", itemName, Thread.currentThread().getName());
        tech.syren_dev.mod.vwam.network.ExecuteTradePacket packet = new tech.syren_dev.mod.vwam.network.ExecuteTradePacket(villagerEntityId, itemName, isBuy, villageId, professionTrade != null ? professionTrade.getProfessionId() : ResourceLocation.fromNamespaceAndPath("vwam", "farmer"));
        LOGGER.info("[TRADE EXECUTE] Sending packet for {} trade", isBuy ? "buy" : "sell");
        this.minecraft.getConnection().send(packet);
        LOGGER.info("[TRADE EXECUTE] Packet sent");
    }

}
