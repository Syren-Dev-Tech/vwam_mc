package com.github.syren_dev_tech.vwam.ui;

import com.github.syren_dev_tech.vwam.data.VillageConfiguration;
import com.github.syren_dev_tech.vwam.data.ProfessionTrade;
import com.github.syren_dev_tech.vwam.network.CloseVillagerTradeScreenPacket;
import com.github.syren_dev_tech.slml.CustomScreen;
import com.github.syren_dev_tech.slml.builder.UIBuilder;
import com.github.syren_dev_tech.slml.builder.ButtonElement;
import com.github.syren_dev_tech.slml.builder.UIElement;
import com.github.syren_dev_tech.vwam.village.VillageManager;
import com.github.syren_dev_tech.vwam.village.VillageReputation;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Initial interaction dialog shown when player right-clicks a villager. Presents three options: Trade, Services, or Nevermind.
 */
public class VillagerInteractionDialog extends CustomScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsUI");

    private final Player player;
    private final Villager villager;
    private final int villagerEntityId;
    private final ProfessionTrade professionTrade;
    private final VillageManager villageManager;
    private final VillageConfiguration villageConfig;
    private final ResourceLocation villageId;
    private boolean buttonsInitialized = false;  // Track if button handlers have been set up

    public VillagerInteractionDialog(Player player, Villager villager, ProfessionTrade professionTrade, VillageManager villageManager, VillageConfiguration villageConfig, ResourceLocation villageId) {
        super(player, "vwam", "villager_interaction_dialog");
        this.player = player;
        this.villager = villager;
        this.villagerEntityId = villager.getId();
        this.professionTrade = professionTrade;
        this.villageManager = villageManager;
        this.villageConfig = villageConfig;
        this.villageId = villageId;

        // Set up display information
        String villagerName = villager.hasCustomName() ? villager.getCustomName().getString() : "Villager";
        this.definePlaceholder("villager_name", villagerName);

        String profName = villager.getVillagerData().getProfession().toString().replace("minecraft:", "").replace("_", " ");
        if (!profName.isEmpty()) {
            profName = profName.substring(0, 1).toUpperCase() + profName.substring(1);
        }
        this.definePlaceholder("profession", profName);

        // Get profession level and format it
        int professionLevel = professionTrade.getLevel();
        String levelName = getProfessionLevelName(professionLevel);
        this.definePlaceholder("profession_level", levelName);

        // Set up initialization callback - only for datasource injection, NOT button setup
        this.setOnInitCallback((UIBuilder uiBuilder) -> {
            // Datasource injection happens here if needed
            return true;
        });

        // Handle dialog close
        this.setOnCloseCallback((Minecraft mc) -> {
            CloseVillagerTradeScreenPacket packet = new CloseVillagerTradeScreenPacket(villagerEntityId);
            this.minecraft.getConnection().send(packet);
            LOGGER.debug("Closed villager interaction dialog for villager {}", villagerEntityId);
            return true;
        });
    }


    @Override
    public void render(net.minecraft.client.gui.GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Set up button handlers on first render (after layout is fully loaded)
        if (!buttonsInitialized && getUIBuilder() != null) {
            LOGGER.debug("Initializing button handlers on first render");
            setupButtonHandlers(getUIBuilder());
            buttonsInitialized = true;
        }
        
        // Call parent render
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }
    private void setupButtonHandlers(UIBuilder uiBuilder) {
        try {
            LOGGER.debug("Setting up button handlers for interaction dialog");

            // Trade button handler
            UIElement tradeButtonElement = uiBuilder.getElementById("trade_button");
            if (tradeButtonElement instanceof ButtonElement tradeButton) {
                tradeButton.setOnClickCallback(() -> {
                    LOGGER.debug("Trade button clicked for villager {}", villagerEntityId);
                    openTradeScreen();
                });
                LOGGER.debug("Successfully set up Trade button handler");
            } else {
                LOGGER.warn("Trade button element not found or not a ButtonElement");
            }

            // Services button handler
            UIElement servicesButtonElement = uiBuilder.getElementById("services_button");
            if (servicesButtonElement instanceof ButtonElement servicesButton) {
                servicesButton.setOnClickCallback(() -> {
                    LOGGER.debug("Services button clicked for villager {}", villagerEntityId);
                    openServicesScreen();
                });
                LOGGER.debug("Successfully set up Services button handler");
            } else {
                LOGGER.warn("Services button element not found or not a ButtonElement");
            }

            // Nevermind button handler
            UIElement nevermindButtonElement = uiBuilder.getElementById("nevermind_button");
            if (nevermindButtonElement instanceof ButtonElement nevermindButton) {
                nevermindButton.setOnClickCallback(() -> {
                    LOGGER.debug("Nevermind button clicked for villager {}", villagerEntityId);
                    closeScreen();
                });
                LOGGER.debug("Successfully set up Nevermind button handler");
            } else {
                LOGGER.warn("Nevermind button element not found or not a ButtonElement");
            }

            LOGGER.debug("Button handlers setup complete");
        } catch (Exception e) {
            LOGGER.error("Error setting up button handlers", e);
        }
    }

    /**
     * Open the trade screen
     */
    private void openTradeScreen() {
        try {
            LOGGER.info("Opening trade screen for villager {}...", villagerEntityId);
            LOGGER.info("  Player: {}", this.player);
            LOGGER.info("  Villager: {}", this.villager);
            LOGGER.info("  Profession trade: {}", this.professionTrade);
            
            VillagerTradeScreen tradeScreen = new VillagerTradeScreen(this.player, this.villager, this.professionTrade, this.villageManager, this.villageConfig, this.villageId);
            LOGGER.info("Trade screen created successfully");
            
            this.minecraft.setScreen(tradeScreen);
            LOGGER.info("Opened trade screen for villager {}", villagerEntityId);
        } catch (Exception e) {
            LOGGER.error("Error opening trade screen", e);
            e.printStackTrace();
        }
    }

    /**
     * Open the services screen
     */
    private void openServicesScreen() {
        try {
            if (professionTrade == null || professionTrade.getServices() == null || professionTrade.getServices().length == 0) {
                LOGGER.warn("Villager {} has no services available", villagerEntityId);
                return;
            }

            VillagerServicesScreen servicesScreen = new VillagerServicesScreen(this.player, this.villager, this.professionTrade, this.villageManager, this.villageConfig, this.villageId);
            this.minecraft.setScreen(servicesScreen);
            LOGGER.debug("Opened services screen for villager {}", villagerEntityId);
        } catch (Exception e) {
            LOGGER.error("Error opening services screen", e);
        }
    }

    /**
     * Close the dialog
     */
    private void closeScreen() {
        this.onClose();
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
}
