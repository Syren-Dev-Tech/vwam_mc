package tech.syren_dev.mod.vwam.ui;

import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.network.CloseVillagerTradeScreenPacket;
import tech.syren_dev.lib.slml.CustomScreen;
import tech.syren_dev.lib.slml.builder.UIBuilder;
import tech.syren_dev.lib.slml.elements.ButtonElement;
import tech.syren_dev.lib.slml.elements.base.UIElement;
import tech.syren_dev.mod.vwam.village.VillageManager;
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
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:VillagerInteractionDialog");

    private final Player player;
    private final Villager villager;
    private final int villagerEntityId;
    private final ProfessionTrade professionTrade;
    private final VillageManager villageManager;
    private final VillageConfiguration villageConfig;
    private final ResourceLocation villageId;
    private final boolean interactionLocked;

    public VillagerInteractionDialog(Player player, Villager villager, ProfessionTrade professionTrade, VillageManager villageManager, VillageConfiguration villageConfig, ResourceLocation villageId) {
        this(player, villager, professionTrade, villageManager, villageConfig, villageId, "What do you want?", false);
    }

    public VillagerInteractionDialog(Player player, Villager villager, ProfessionTrade professionTrade, VillageManager villageManager, VillageConfiguration villageConfig, ResourceLocation villageId, String statusMessage, boolean interactionLocked) {
        super(player, "vwam", "villager_interaction_dialog");
        this.player = player;
        this.villager = villager;
        this.villagerEntityId = villager.getId();
        this.professionTrade = professionTrade;
        this.villageManager = villageManager;
        this.villageConfig = villageConfig;
        this.villageId = villageId;
        this.interactionLocked = interactionLocked;

        // Set up display information
        String villagerName = villager.hasCustomName() ? villager.getCustomName().getString() : "Villager";
        this.definePlaceholder("villager_name", villagerName);

        String profName = villager.getVillagerData().getProfession().toString().replace("minecraft:", "").replace("_", " ");
        if (!profName.isEmpty()) {
            profName = profName.substring(0, 1).toUpperCase() + profName.substring(1);
        }
        this.definePlaceholder("profession", profName);

        // Get profession level and format it
        int professionLevel = professionTrade != null ? professionTrade.getLevel() : villager.getVillagerData().getLevel();
        String levelName = getProfessionLevelName(professionLevel);
        this.definePlaceholder("profession_level", levelName);
        this.definePlaceholder("greeting_text", statusMessage == null || statusMessage.isBlank() ? "What do you want?" : statusMessage);
        this.definePlaceholder("trade_disabled", interactionLocked ? "true" : "false");
        this.definePlaceholder("services_disabled", interactionLocked ? "true" : "false");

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
    protected void init() {
        super.init();
        // CustomScreen has now loaded the elements. Rebind on every init/resize.
        if (getUIBuilder() != null)
            setupButtonHandlers(getUIBuilder());
    }

    private void setupButtonHandlers(UIBuilder uiBuilder) {
        try {
            LOGGER.debug("Setting up button handlers for interaction dialog");

            // Trade button handler
            UIElement tradeButtonElement = uiBuilder.getElementById("trade_button");
            if (tradeButtonElement instanceof ButtonElement tradeButton) {
                if (!interactionLocked) {
                    tradeButton.setOnClickCallback(() -> {
                        LOGGER.debug("Trade button clicked for villager {}", villagerEntityId);
                        openTradeScreen();
                    });
                }
                LOGGER.debug("Successfully set up Trade button handler");
            } else {
                LOGGER.warn("Trade button element not found or not a ButtonElement");
            }

            // Services button handler
            UIElement servicesButtonElement = uiBuilder.getElementById("services_button");
            if (servicesButtonElement instanceof ButtonElement servicesButton) {
                if (!interactionLocked) {
                    servicesButton.setOnClickCallback(() -> {
                        LOGGER.debug("Services button clicked for villager {}", villagerEntityId);
                        openServicesScreen();
                    });
                }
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
            // Open even for an empty profession; the services screen displays its empty state.
            VillagerServicesScreen servicesScreen = createServicesScreen();
            this.minecraft.setScreen(servicesScreen);
            LOGGER.debug("Opened services screen for villager {}", villagerEntityId);
        } catch (Exception e) {
            LOGGER.error("Error opening services screen", e);
        }
    }

    protected VillagerServicesScreen createServicesScreen() {
        return new VillagerServicesScreen(this.player, this.villager, this.professionTrade, this.villageManager, this.villageConfig, this.villageId);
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
        return RegistryHandler.getVillagerLevelRanksConfig().getRankName(level);
    }
}
