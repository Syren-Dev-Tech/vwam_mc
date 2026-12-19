package tech.syren_dev.mod.vwam.ui;

import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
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
import net.minecraft.client.Minecraft;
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

    private final Villager villager;
    private final int villagerEntityId;
    private final ProfessionTrade professionTrade;
    private final VillageManager villageManager;
    private final VillageConfiguration villageConfig;
    private final ResourceLocation villageId;
    private boolean buttonsInitialized = false;
    private int renderFrameCount = 0;

    public VillagerTradeScreen(Player player, Villager villager, ProfessionTrade professionTrade, VillageManager villageManager, VillageConfiguration villageConfig, ResourceLocation villageId) {
        super(player, "vwam", "villager_trade_screen");
        this.villager = villager;
        this.villagerEntityId = villager.getId();
        this.professionTrade = professionTrade;
        this.villageManager = villageManager;
        this.villageConfig = villageConfig;
        this.villageId = villageId;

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
        String residentText = "Resident of " + villageName;

        this.definePlaceholder("village_name", villageName);
        this.definePlaceholder("resident_text", residentText);

        String profName = villager.getVillagerData().getProfession().toString().replace("minecraft:", "").replace("_", " ");

        this.definePlaceholder("profession_normal", profName);

        if (!profName.isEmpty()) {
            profName = profName.substring(0, 1).toUpperCase() + profName.substring(1);
        }

        this.definePlaceholder("profession", profName);

        // Define villager_name: use custom name if available, otherwise default to "Villager"
        String villagerName = villager.hasCustomName() ? villager.getCustomName().getString() : "Villager";
        this.definePlaceholder("villager_name", villagerName);

        String reputationLevel = "Unknown";
        if (player != null && player.getUUID() != null) {
            VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
            if (village != null) {
                VillageReputation reputation = village.getReputation();
                if (reputation != null) {
                    float rep = reputation.getReputation(player.getUUID());
                    reputationLevel = getReputationLevel(rep);
                }
            }
        }

        this.definePlaceholder("reputation", reputationLevel);

        int villageEmeralds = 0;
        VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
        if (village != null && village.getStockpile() != null) {
            villageEmeralds = village.getStockpile().getQuantity("minecraft:emerald");
        }

        this.definePlaceholder("village_emeralds", String.valueOf(villageEmeralds));

        int playerEmeralds = 0;
        if (player != null && player.getInventory() != null) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (player.getInventory().getItem(i).getItem().toString().contains("emerald")) {
                    playerEmeralds += player.getInventory().getItem(i).getCount();
                }
            }
        }

        this.definePlaceholder("player_emeralds", String.valueOf(playerEmeralds));

        this.definePlaceholder("status_message", "Ready to trade");
    }

    /**
     * Populate the trade sections by loading trades from the profession JSON and converting them to UI-friendly format.
     *
     * This dynamically generates a datasource with profession-specific trades, where each trade includes: - canBuy: whether the player can buy this item from the villager - canSell: whether the player can sell this item to the villager - Buy/Sell buttons are disabled based on these flags
     */
    private void populateTrades(UIBuilder uiBuilder) {
        try {
            LOGGER.info("=== POPULATING TRADES ===");
            LOGGER.info("populateTrades() called with UIBuilder: {}", uiBuilder != null);
            LOGGER.debug("Populating profession-specific trades...");

            if (professionTrade == null) {
                LOGGER.warn("No profession trade data available");
                return;
            }

            // Log villager profession information
            String professionName = villager.getVillagerData().getProfession().toString().replace("minecraft:", "").replace("_", " ");
            if (!professionName.isEmpty()) {
                professionName = professionName.substring(0, 1).toUpperCase() + professionName.substring(1);
            }

            int professionLevel = professionTrade.getLevel();
            String levelName = getProfessionLevelName(professionLevel);

            LOGGER.info("Profession: {}, Level: {} ({})", professionName, professionLevel, levelName);

            // Generate trades JSON from profession trades
            JsonArray tradesArray = generateTradesFromProfession();

            LOGGER.info("Generated {} unique trades from profession data", tradesArray.size());
            for (int i = 0; i < tradesArray.size(); i++) {
                JsonObject trade = tradesArray.get(i).getAsJsonObject();
                LOGGER.info("  Trade {}: {} - Buy:{}, Sell:{}", i + 1, trade.get("trade_output").getAsString(), trade.get("can_buy").getAsBoolean(), trade.get("can_sell").getAsBoolean());
            }

            // Set the datasource dynamically using UIBuilder's new setDataSource method
            LOGGER.info("Setting datasource 'available_trades' with {} items...", tradesArray.size());
            uiBuilder.setDataSource("available_trades", tradesArray);
            LOGGER.info("Successfully injected {} trades into UIBuilder datasource", tradesArray.size());
            LOGGER.info("=== END TRADES ===");

        } catch (Exception e) {
            LOGGER.error("Error populating trades", e);
            e.printStackTrace();
        }
    }

    private JsonArray generateTradesFromProfession() {
        LOGGER.info("generateTradesFromProfession() called");
        JsonArray trades = new JsonArray();

        if (professionTrade == null || professionTrade.getTrades() == null) {
            LOGGER.warn("No trades available in profession");
            return trades;
        }

        LOGGER.info("Profession has {} total trades", professionTrade.getTrades().length);

        // Track unique items to avoid duplicates
        java.util.Set<String> processedItems = new java.util.HashSet<>();

        for (ProfessionTrade.Trade trade : professionTrade.getTrades()) {
            // Skip if we've already processed this item (take the first occurrence)
            if (processedItems.contains(trade.item)) {
                continue;
            }
            processedItems.add(trade.item);

            JsonObject tradeObj = new JsonObject();

            // Basic trade info
            tradeObj.addProperty("trade_output", trade.item);
            tradeObj.addProperty("trade_output_qty", trade.count);
            tradeObj.addProperty("trade_level", trade.level);
            tradeObj.addProperty("trade_emerald_value", 1);

            // Determine buy/sell availability
            boolean canBuy = trade.canBuyFromVillager();
            boolean canSell = trade.canSellToVillager();

            tradeObj.addProperty("can_buy", canBuy);
            tradeObj.addProperty("can_sell", canSell);

            // Add disabled states for buttons (string values for XML template)
            tradeObj.addProperty("buy_disabled", canBuy ? "false" : "true");
            tradeObj.addProperty("sell_disabled", canSell ? "false" : "true");

            // Set trade type based on what's available
            String tradeType;
            if (canBuy && canSell) {
                tradeType = "Buys & Sells";
            } else if (canBuy) {
                tradeType = "Sells";
            } else if (canSell) {
                tradeType = "Buys";
            } else {
                tradeType = "No Trade";
            }
            tradeObj.addProperty("trade_type", tradeType);

            // Reputation requirements
            if (canBuy) {
                tradeObj.addProperty("trade_reputation_to_buy", String.format("%.1f", trade.getBuyReputation()));
            } else {
                tradeObj.addProperty("trade_reputation_to_buy", "N/A");
            }

            if (canSell) {
                tradeObj.addProperty("trade_reputation_to_sell", String.format("%.1f", trade.getSellReputation()));
            } else {
                tradeObj.addProperty("trade_reputation_to_sell", "N/A");
            }

            // Additional fields for compatibility with trade_item.xml
            tradeObj.addProperty("trade_input", trade.item);
            tradeObj.addProperty("trade_input_qty", trade.count);
            tradeObj.addProperty("trade_cost", trade.count + " " + trade.item);
            tradeObj.addProperty("trade_reputation", "0");
            tradeObj.addProperty("item_rarity_color", "#CCCCCC");
            tradeObj.addProperty("stockpile_count", "0");

            // Calculate item count per emerald based on item value from items.json
            int itemCountPerEmerald = tech.syren_dev.mod.vwam.trading.TradeCalculations.getItemCountPerEmerald(trade.item);
            tradeObj.addProperty("item_count_per_emerald", itemCountPerEmerald);

            trades.add(tradeObj);
        }

        return trades;
    }

    /**
     * Get profession level name from level number (1-5)
     */
    private String getProfessionLevelName(int level) {
        return switch (level) {
            case 1 -> "Novice";
            case 2 -> "Apprentice";
            case 3 -> "Journeyman";
            case 4 -> "Expert";
            case 5 -> "Master";
            default -> "Unknown (Level " + level + ")";
        };
    }

    /**
     * Get the display name for a villager. Returns custom name if tagged, otherwise returns "Villager" as default.
     *
     * @return The villager's display name or "Villager" if unnamed
     */
    private String getVillagerDisplayName() {
        if (villager != null && villager.hasCustomName()) {
            return villager.getCustomName().getString();
        }
        return "Villager";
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
                if (!(child instanceof PartElement tradeItem)) {
                    continue;
                }

                if (tradeIndex >= tradesList.size()) {
                    break;
                }

                JsonObject tradeData = tradesList.get(tradeIndex);
                String tradeOutput = tradeData.get("trade_output").getAsString();
                boolean canBuy = tradeData.get("can_buy").getAsBoolean();
                boolean canSell = tradeData.get("can_sell").getAsBoolean();

                LOGGER.debug("  Setting up buttons for trade item {}: {} (buy={}, sell={})", tradeIndex, tradeOutput, canBuy, canSell);

                // Find buy button in this trade item
                UIElement buyBtnElem = findElementInContainer(tradeItem, "buy_btn");
                if (buyBtnElem instanceof ButtonElement buyBtn && canBuy) {
                    final String itemName = tradeOutput;
                    buyBtn.setOnClickCallback(() -> {
                        LOGGER.info("[BUTTON CLICK] Buy button clicked for {} from thread {}", itemName, Thread.currentThread().getName());
                        executeTrade(itemName, true);
                    });
                    LOGGER.debug("    Set up buy button callback for {}", tradeOutput);
                }

                // Find sell button in this trade item
                UIElement sellBtnElem = findElementInContainer(tradeItem, "sell_btn");
                if (sellBtnElem instanceof ButtonElement sellBtn && canSell) {
                    final String itemName = tradeOutput;
                    sellBtn.setOnClickCallback(() -> {
                        LOGGER.info("[BUTTON CLICK] Sell button clicked for {} from thread {}", itemName, Thread.currentThread().getName());
                        executeTrade(itemName, false);
                    });
                    LOGGER.debug("    Set up sell button callback for {}", tradeOutput);
                }

                tradeIndex++;
            }

            LOGGER.debug("Trade buttons setup complete");
        } catch (Exception e) {
            LOGGER.error("Error setting up trade buttons", e);
            e.printStackTrace();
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
        tech.syren_dev.mod.vwam.network.ExecuteTradePacket packet = new tech.syren_dev.mod.vwam.network.ExecuteTradePacket(villagerEntityId, itemName, isBuy, villageId);
        LOGGER.info("[TRADE EXECUTE] Sending packet for {} trade", isBuy ? "buy" : "sell");
        this.minecraft.getConnection().send(packet);
        LOGGER.info("[TRADE EXECUTE] Packet sent");
    }

}
