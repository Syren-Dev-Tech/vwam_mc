package tech.syren_dev.mod.vwam.ui;

import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.network.CloseVillagerTradeScreenPacket;
import tech.syren_dev.lib.slml.CustomScreen;
import tech.syren_dev.lib.slml.builder.UIBuilder;
import tech.syren_dev.lib.slml.elements.ButtonElement;
import tech.syren_dev.lib.slml.elements.base.UIElement;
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
 * Screen displaying available services for a villager. Services are profession-specific and loaded from the profession JSON.
 */
public class VillagerServicesScreen extends CustomScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:VillagerServicesScreen");

    private final java.util.Set<UIElement> wiredButtons = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private final Player player;
    private final Villager villager;
    private final int villagerEntityId;
    private final ProfessionTrade professionTrade;
    private final VillageManager villageManager;
    private final VillageConfiguration villageConfig;
    private final ResourceLocation villageId;

    public VillagerServicesScreen(Player player, Villager villager, ProfessionTrade professionTrade, VillageManager villageManager, VillageConfiguration villageConfig, ResourceLocation villageId) {
        super(player, "vwam", "villager_services_screen");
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

        // Get villager level
        int villagerLevel = villager.getVillagerData().getLevel();
        String levelName = getProfessionLevelName(villagerLevel);
        this.definePlaceholder("profession_level", levelName);

        // Get reputation
        String reputationLevel = "Unknown";
        if (player != null && player.getUUID() != null && villageManager != null && villageId != null) {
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

        this.definePlaceholder("status_message", "Available Services");

        // Set up initialization and close callbacks
        this.setOnInitCallback((UIBuilder uiBuilder) -> {
            populateServices(uiBuilder);
            return true;
        });

        this.setOnCloseCallback((Minecraft mc) -> {
            CloseVillagerTradeScreenPacket packet = new CloseVillagerTradeScreenPacket(villagerEntityId);
            this.minecraft.getConnection().send(packet);
            LOGGER.debug("Closed services screen for villager {}", villagerEntityId);
            return true;
        });
    }

    @Override
    protected void init() {
        super.init();
        if (getUIBuilder() != null) setupBackButton(getUIBuilder());
    }

    @Override
    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (getUIBuilder() == null || professionTrade == null) return;
        UIElement root = getUIBuilder().getElementById("services_container");
        java.util.List<ButtonElement> buttons = new java.util.ArrayList<>();
        collectServiceButtons(root, buttons);
        for (int i = 0; i < Math.min(buttons.size(), professionTrade.getServices().length); i++) {
            ButtonElement button = buttons.get(i);
            if (!wiredButtons.add(button)) continue;
            String service = professionTrade.getServices()[i].serviceType;
            button.setOnClickCallback(() -> {
                if (minecraft.getConnection() != null) minecraft.getConnection().send(
                    new tech.syren_dev.mod.vwam.network.ExecuteServicePacket(villagerEntityId, service));
            });
        }
    }

    private void collectServiceButtons(UIElement element, java.util.List<ButtonElement> buttons) {
        if (element instanceof ButtonElement button && "use_service_btn".equals(button.getId())) buttons.add(button);
        if (element instanceof tech.syren_dev.lib.slml.elements.PartElement part)
            for (UIElement child : part.getChildren()) collectServiceButtons(child, buttons);
    }

    /**
     * Populate the services list by loading services from the profession
     */
    private void populateServices(UIBuilder uiBuilder) {
        try {
            LOGGER.debug("Populating services for villager {}...", villagerEntityId);
            // Always declare the runtime datasource, including the empty/error paths.
            uiBuilder.setDataSource("available_services", new JsonArray());

            if (professionTrade == null || professionTrade.getServices() == null) {
                LOGGER.warn("No services available for villager {}", villagerEntityId);
                this.definePlaceholder("status_message", "No services available");
                return;
            }

            ProfessionTrade.ServiceOption[] services = professionTrade.getServices();

            if (services.length == 0) {
                LOGGER.debug("Villager {} has no services", villagerEntityId);
                this.definePlaceholder("status_message", "No services available");
                return;
            }

            LOGGER.debug("Generating {} services from profession data", services.length);

            // Generate services JSON for datasource
            JsonArray servicesArray = generateServicesJson(services);

            // Try to set the datasource
            trySetDatasource(uiBuilder, servicesArray);

            LOGGER.debug("Successfully populated {} services", servicesArray.size());

        } catch (Exception e) {
            LOGGER.error("Error populating services", e);
            this.definePlaceholder("status_message", "Error loading services");
        }
    }

    /**
     * Set up the back button to return to the interaction dialog
     */
    private void setupBackButton(UIBuilder uiBuilder) {
        try {
            UIElement backButtonElement = uiBuilder.getElementById("back_button");
            if (backButtonElement instanceof ButtonElement backButton) {
                backButton.setOnClickCallback(this::goBackToDialog);
                LOGGER.debug("Successfully set up back button handler");
            } else {
                LOGGER.warn("Back button element not found or not a ButtonElement");
            }
        } catch (Exception e) {
            LOGGER.error("Error setting up back button", e);
        }
    }

    /**
     * Go back to the interaction dialog
     */
    private void goBackToDialog() {
        try {
            VillagerInteractionDialog dialog = new VillagerInteractionDialog(this.player, this.villager, this.professionTrade, this.villageManager, this.villageConfig, this.villageId);
            this.minecraft.setScreen(dialog);
            LOGGER.debug("Returned to interaction dialog from services screen");
        } catch (Exception e) {
            LOGGER.error("Error returning to interaction dialog", e);
        }
    }


    private JsonArray generateServicesJson(ProfessionTrade.ServiceOption[] services) {
        JsonArray servicesArray = new JsonArray();

        for (ProfessionTrade.ServiceOption service : services) {
            JsonObject serviceObj = new JsonObject();

            // Basic service info
            serviceObj.addProperty("service_type", service.serviceType);
            serviceObj.addProperty("cooldown_hours", service.cooldownHours);
            serviceObj.addProperty("min_reputation", String.format("%.1f", service.minReputation));

            // Format display text
            String serviceDisplay = formatServiceType(service.serviceType);
            serviceObj.addProperty("service_display", serviceDisplay);

            // Cooldown text
            String cooldownText;
            if (service.cooldownHours == 0) {
                cooldownText = "No cooldown";
            } else if (service.cooldownHours == 1) {
                cooldownText = "1 hour cooldown";
            } else if (service.cooldownHours < 24) {
                cooldownText = service.cooldownHours + " hour cooldown";
            } else {
                int days = service.cooldownHours / 24;
                cooldownText = days + " day" + (days > 1 ? "s" : "") + " cooldown";
            }
            serviceObj.addProperty("cooldown_text", cooldownText);

            // Cost/benefit description based on service type
            String description = getServiceDescription(service.serviceType);
            serviceObj.addProperty("service_description", description);

            // Additional fields for compatibility
            serviceObj.addProperty("price", new tech.syren_dev.mod.vwam.services.ServiceConfiguration(
                service.serviceType, service.basePrice, service.minReputation, service.cooldownHours,
                service.minLevel, service.maxLevel).calculatePrice(villager.getVillagerData().getLevel()));
            serviceObj.addProperty("available", villager.getVillagerData().getLevel() >= service.minLevel);

            servicesArray.add(serviceObj);
        }

        return servicesArray;
    }

    /**
     * Attempt to set the datasource dynamically using UIBuilder
     */
    private void trySetDatasource(UIBuilder uiBuilder, JsonArray servicesData) {
        if (uiBuilder == null) {
            LOGGER.warn("UIBuilder is null, cannot set datasource");
            return;
        }

        try {
            java.lang.reflect.Method setDataSourceMethod = uiBuilder.getClass().getMethod("setDataSource", String.class, Object.class);
            setDataSourceMethod.invoke(uiBuilder, "available_services", servicesData);
            LOGGER.debug("Successfully set services datasource");
            return;
        } catch (Exception e) {
            LOGGER.debug("setDataSource method failed: {}", e.getMessage());
        }

        try {
            java.lang.reflect.Method updateDataSourceMethod = uiBuilder.getClass().getMethod("updateDataSource", String.class, Object.class);
            updateDataSourceMethod.invoke(uiBuilder, "available_services", servicesData);
            LOGGER.debug("Successfully set services datasource using updateDataSource");
            return;
        } catch (Exception e) {
            LOGGER.debug("updateDataSource method failed: {}", e.getMessage());
        }

        try {
            java.lang.reflect.Method setDataMethod = uiBuilder.getClass().getMethod("setData", String.class, Object.class);
            setDataMethod.invoke(uiBuilder, "available_services", servicesData);
            LOGGER.debug("Successfully set services datasource using setData");
            return;
        } catch (Exception e) {
            LOGGER.debug("setData method failed: {}", e.getMessage());
        }

        LOGGER.warn("Could not find a suitable method to set services datasource dynamically");
    }

    /**
     * Format service type for display (e.g., "tool_repair" -> "Tool Repair")
     */
    private String formatServiceType(String serviceType) {
        String[] words = serviceType.replace("_", " ").split(" ");
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            if (i > 0)
                result.append(" ");
            result.append(words[i].substring(0, 1).toUpperCase()).append(words[i].substring(1));
        }
        return result.toString();
    }

    /**
     * Get a description for the service based on type
     */
    private String getServiceDescription(String serviceType) {
        return switch (serviceType.toLowerCase()) {
            case "tool_repair" -> "Repair a damaged tool held in your main hand";
            case "armor_repair" -> "Repair damaged armor held in your main hand";
            case "weapon_repair" -> "Repair a sword or axe held in your main hand";
            case "bow_repair" -> "Repair a bow or crossbow held in your main hand";
            case "book_exchange" -> "Exchange a held enchanted book for a random enchanted book";
            case "fishing" -> "Go fishing for a chance of a fish or axolotl bucket";
            case "remove_effects" -> "Remove all status effects";
            case "healing" -> "Restore health based on villager level";
            case "blessing" -> "Bestow beneficial status effects";
            case "crafting" -> "Craft special items";
            case "teleport" -> "Teleport to safe locations";
            case "storage" -> "Access shared village storage";
            default -> "Service: " + formatServiceType(serviceType);
        };
    }

    /**
     * Get profession level name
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
}
