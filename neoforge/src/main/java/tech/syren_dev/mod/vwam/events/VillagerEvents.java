package tech.syren_dev.mod.vwam.events;

import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.network.OpenVillagerTradeScreenPacket;
import tech.syren_dev.mod.vwam.village.VillageDetector;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.village.ReputationEffects;
import tech.syren_dev.mod.vwam.workshop.WorkshopManager;
import tech.syren_dev.mod.vwam.workshop.WorkshopValidationResult;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineManager;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineStatus;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineEventHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Event handler for villager-related events, including village detection and trading.
 */
public class VillagerEvents {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsEvents");
    private static final String CUSTOM_PROFESSION_NBT = "CustomProfession";
    private static final String VILLAGE_ID_NBT = "VillageId";
    private static final String VILLAGE_NAME_NBT = "VillageName";
    private static final String VWAM_EVALUATED_NBT = "VWAM_VillageEvaluated";
    private static final String VWAM_NATIVE_CANDIDATE_NBT = "VWAM_VillageNativeCandidate";

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Villager villager) {
            LOGGER.debug("Villager {} joined level", villager.getId());

            // Only process on server side
            if (event.getLevel().isClientSide) {
                return;
            }

            ServerLevel serverLevel = (ServerLevel) event.getLevel();

            // Detect and tag villager with village ID
            VillageDetector.detectAndTagVillager(villager, serverLevel);

            // Log the village assignment
            String villageId = VillageDetector.getVillageId(villager);
            LOGGER.debug("Villager {} assigned to village: {}", villager.getId(), villageId);

            // Check if this villager has a custom profession to apply
            CompoundTag tag = villager.getPersistentData();
            if (tag.contains(CUSTOM_PROFESSION_NBT, Tag.TAG_STRING)) {
                String professionIdStr = tag.getString(CUSTOM_PROFESSION_NBT);
                LOGGER.debug("Villager {} has custom profession: {}", villager.getId(), professionIdStr);
                ResourceLocation professionId = ResourceLocation.parse(professionIdStr);
                applyCustomProfession(villager, professionId);
            }

            // Initialize workshop validation for this villager
            WorkshopManager workshopManager = WorkshopManager.getInstance();
            workshopManager.getWorkshopState(villager);
            LOGGER.debug("Initialized workshop state for villager {}", villager.getId());
        }
    }

    @SubscribeEvent
    public void onVillagerFinalizeSpawn(FinalizeSpawnEvent event) {
        if (!(event.getEntity() instanceof Villager villager)) {
            return;
        }

        // Mark naturally-created villagers as candidates for automatic village membership.
        // This excludes command-created and converted villagers by default.
        MobSpawnType spawnType = event.getSpawnType();
        if (spawnType != MobSpawnType.COMMAND && spawnType != MobSpawnType.CONVERSION) {
            villager.getPersistentData().putBoolean(VWAM_NATIVE_CANDIDATE_NBT, true);
        }
    }

    @SubscribeEvent
    public void onVillagerBabySpawn(BabyEntitySpawnEvent event) {
        if (!(event.getParentA() instanceof Villager parentA) || !(event.getParentB() instanceof Villager parentB)) {
            return;
        }
        if (!(event.getChild() instanceof Villager child)) {
            return;
        }

        if (!VillageDetector.isPartOfVillage(parentA) || !VillageDetector.isPartOfVillage(parentB)) {
            return;
        }

        String villageA = VillageDetector.getVillageId(parentA);
        String villageB = VillageDetector.getVillageId(parentB);
        if (villageA == null || !villageA.equals(villageB)) {
            return;
        }

        String villageName = VillageDetector.getVillageName(parentA);
        CompoundTag tag = child.getPersistentData();
        tag.putString(VILLAGE_ID_NBT, villageA);
        tag.putString(VILLAGE_NAME_NBT, villageName);
        tag.putBoolean(VWAM_EVALUATED_NBT, true);
        tag.putBoolean(VWAM_NATIVE_CANDIDATE_NBT, true);
    }

    /**
     * Handle player right-click interactions with villagers
     */
    @SubscribeEvent
    public void onPlayerInteractEntity(PlayerInteractEvent.EntityInteract event) {
        LOGGER.debug("Entity interact event fired - Target: {}", event.getTarget().getClass().getSimpleName());

        // Only handle on server side
        if (event.getLevel().isClientSide) {
            LOGGER.debug("EntityInteract on client side, ignoring");
            return;
        }

        // Check if target is a villager
        if (!(event.getTarget() instanceof Villager)) {
            LOGGER.debug("EntityInteract target is not a Villager: {}", event.getTarget().getClass().getSimpleName());
            return;
        }

        Villager villager = (Villager) event.getTarget();
        LOGGER.debug("Player {} clicked on villager {}", event.getEntity().getName().getString(), villager.getId());

        // Check if this villager is part of a village
        if (!VillageDetector.isPartOfVillage(villager)) {
            LOGGER.debug("Villager {} is not part of any village, allowing vanilla interaction", villager.getId());
            return;
        }

        // Check villager routine status - can only trade if socialized
        if (!VillagerRoutineEventHandler.canVillagerTrade(villager)) {
            LOGGER.debug("Villager {} cannot trade - not socialized yet", villager.getId());
            // Optionally prevent the trade interaction here
            // For now, we'll allow vanilla handling as a fallback
        }

        String villageIdStr = VillageDetector.getVillageId(villager);
        String villageName = VillageDetector.getVillageName(villager);
        LOGGER.debug("Villager {} is part of village: {} ({})", villager.getId(), villageIdStr, villageName);

        // Trigger daily routine checks if this is first work attempt
        VillagerRoutineEventHandler.onVillagerFirstWorkAttempt(villager);

        // Only proceed if player is a ServerPlayer
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            LOGGER.warn("Interacting entity is not a ServerPlayer");
            return;
        }

        // Convert village ID string to ResourceLocation
        ResourceLocation villageId = ResourceLocation.fromNamespaceAndPath("vwam", villageIdStr);

        // CHECK PROFESSION - villager must have a valid profession
        VillagerData villagerData = villager.getVillagerData();
        VillagerProfession vanillaProfession = villagerData.getProfession();
        if (vanillaProfession == VillagerProfession.NONE) {
            LOGGER.debug("Player {} attempted to trade with unemployed villager {}", serverPlayer.getName().getString(), villager.getId());
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§cThis villager doesn't have a profession yet!§r"), true // Show above hotbar
            );
            return; // Prevent trade interaction
        }

        // CHECK REPUTATION - player must not be too hostile
        if (!ReputationEffects.canPlayerTrade(serverPlayer, villageId)) {
            LOGGER.debug("Player {} cannot trade - reputation is too hostile with village {}", serverPlayer.getName().getString(), villageId);
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§cThe villagers won't trade with you - your reputation is too low!§r"), true // Show above hotbar
            );
            return; // Prevent trade interaction
        }

        // Show reputation info
        LOGGER.debug("Player {} reputation with village {}: {}", serverPlayer.getName().getString(), villageId, ReputationEffects.getReputationStatus(serverPlayer, villageId));

        try {
            // Get configuration and info
            int villagerLevel = villager.getVillagerData().getLevel();

            LOGGER.debug("Attempting to open trade menu for villager {} (level: {}, village: {})", villager.getId(), villagerLevel, villageId);

            // Get village configuration
            VillageConfiguration villageConfig = RegistryHandler.getInstance().getVillageConfiguration(villageId).orElse(null);

            if (villageConfig == null) {
                LOGGER.debug("No configuration found for village {}, using default config", villageId);
                // Create a default configuration for this village
                villageConfig = new VillageConfiguration(villageId, villageIdStr, 64, // baseStockAmount
                        0.25f, // demandThreshold
                        0.75f, // surplusThreshold
                        1.5f, // demandPriceMultiplier
                        0.5f, // surplusPriceMultiplier
                        0.0f, // initialReputation
                        1.0f, // maxReputation
                        -1.0f, // minReputation
                        0.05f, // tradeReputationGain
                        -0.5f, // hostileThreshold
                        0.5f, // friendlyThreshold
                        0.1f, // tradeDiscountPerStep
                        2.0f, // heroBuffMultiplier
                        24, // heroBuffDurationHours
                        160 // villageDetectionRadius
                );
                // Register the configuration so it can be found when trades are executed
                RegistryHandler.getInstance().registerVillageConfiguration(villageConfig);
                LOGGER.debug("Registered new village configuration for {}", villageId);
            }
            LOGGER.debug("Using village configuration for {}", villageId);

            // Get profession ID - map vanilla profession to our custom one
            ResourceLocation professionId = ResourceLocation.fromNamespaceAndPath("vwam", "farmer"); // default fallback
            CompoundTag tag = villager.getPersistentData();

            // First check if villager has custom profession assigned
            if (tag.contains(CUSTOM_PROFESSION_NBT, Tag.TAG_STRING)) {
                String professionIdStr = tag.getString(CUSTOM_PROFESSION_NBT);
                professionId = ResourceLocation.parse(professionIdStr);
                LOGGER.debug("Using custom profession for villager {}: {}", villager.getId(), professionId);
            } else {
                // Map vanilla profession to our custom profession (already verified not NONE above)
                String professionName = mapVanillaProfessionToCustom(vanillaProfession);
                if (professionName == null) {
                    LOGGER.debug("Player {} attempted to trade with villager {} that has unmappable profession {}", serverPlayer.getName().getString(), villager.getId(), vanillaProfession);
                    serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§cThis villager doesn't have a tradeable profession!§r"), true);
                    return;
                }
                professionId = ResourceLocation.fromNamespaceAndPath("vwam", professionName);
                LOGGER.debug("Mapped vanilla profession {} to custom profession {} for villager {}", vanillaProfession, professionId, villager.getId());
                
                // Write the profession to NBT so it persists for trade execution
                tag.putString(CUSTOM_PROFESSION_NBT, professionId.toString());
                LOGGER.debug("Saved custom profession {} to villager {} NBT", professionId, villager.getId());
            }
            LOGGER.debug("Profession for villager {}: {}", villager.getId(), professionId);

            // Get or create village
            VillageManager villageManager = RegistryHandler.getVillageManager();
            LOGGER.debug("Got village manager");

            VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
            if (village == null) {
                LOGGER.debug("Village {} not found in manager, registering new village", villageId);
                // Create a new village using config
                village = villageManager.registerVillage(villageConfig);
                LOGGER.debug("Registered new village: {}", villageId);

                // Initialize stockpile with all profession items at baseline amounts
                initializeVillageStockpile(village, villageConfig);
            } else {
                LOGGER.debug("Village {} found, checking if stockpile needs initialization", villageId);
                // Village exists - check if stockpile is empty and initialize if needed
                if (village.getStockpile().getAllItems().isEmpty()) {
                    LOGGER.debug("Village {} has empty stockpile, initializing items", villageId);
                    initializeVillageStockpile(village, villageConfig);
                }
            }

            // Serialize stockpile to NBT
            CompoundTag stockpileData = new CompoundTag();
            tech.syren_dev.mod.vwam.village.VillageStockpile stockpile = village.getStockpile();
            java.util.Map<String, Integer> allItems = stockpile.getAllItems();
            for (java.util.Map.Entry<String, Integer> entry : allItems.entrySet()) {
                stockpileData.putInt(entry.getKey(), entry.getValue());
            }
            LOGGER.debug("Village {} stockpile has {} items", villageId, allItems.size());

            // Send packet to open the trade screen on client
            LOGGER.debug("Opening trade menu for player {}", serverPlayer.getName().getString());
            OpenVillagerTradeScreenPacket packet = new OpenVillagerTradeScreenPacket(villager.getId(), villageId, villageName, villagerLevel, professionId, stockpileData);
            serverPlayer.connection.send(packet);
            LOGGER.debug("Successfully sent trade menu packet for villager {} (profession: {})", villager.getId(), professionId);

            // Freeze the villager in place so it doesn't wander during trading
            // Also prevents multiple players from trading with the same villager
            boolean frozeSuccessfully = FrozenVillagerTracker.freezeVillager(villager, serverPlayer);
            if (!frozeSuccessfully) {
                LOGGER.debug("Cannot open trade - villager {} is already being traded with by another player", villager.getId());
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a7cThis villager is currently trading with another player!\u00a7r"), true // Show above hotbar
                );
                return; // Prevent trade interaction
            }
            villager.setNoAi(true);
            LOGGER.debug("Froze villager {} AI for player {} to prevent wandering", villager.getId(), serverPlayer.getName().getString());

            // Prevent vanilla merchant screen from opening
            event.setCanceled(true);
            LOGGER.debug("Canceled vanilla merchant screen");

        } catch (Exception e) {
            LOGGER.error("Failed to open trade menu", e);
            e.printStackTrace();
        }
    }

    /**
     * Apply a custom profession to a villager
     */
    private void applyCustomProfession(Villager villager, ResourceLocation professionId) {
        tech.syren_dev.mod.vwam.data.CustomProfession customProfession = RegistryHandler.getInstance().getProfessionOrThrow(professionId);

        if (customProfession == null) {
            LOGGER.warn("Custom profession {} not found", professionId);
            return;
        }

        try {
            Block workstationBlock = getBlockFromRegistry(customProfession.getWorkstationBlock());
            if (workstationBlock == null || workstationBlock == Blocks.AIR) {
                LOGGER.warn("Workstation block not found for profession {}", professionId);
                return;
            }

            VillagerData data = villager.getVillagerData();
            CompoundTag tag = villager.getPersistentData();
            tag.putString(CUSTOM_PROFESSION_NBT, professionId.toString());
            tag.putString("ProfessionDisplayName", customProfession.getDisplayName());
            tag.putString("WorkstationBlock", customProfession.getWorkstationBlock().toString());

            VillagerData updatedData = new VillagerData(data.getType(), VillagerProfession.LIBRARIAN, data.getLevel());
            villager.setVillagerData(updatedData);

            LOGGER.debug("Applied custom profession {} to villager {}", professionId, villager.getId());
        } catch (Exception e) {
            LOGGER.error("Failed to apply custom profession", e);
        }
    }

    /**
     * Map vanilla VillagerProfession to our custom profession names
     */
    /**
     * Initialize a village's stockpile with all profession items at baseline amounts
     */
    private void initializeVillageStockpile(VillageManager.Village village, VillageConfiguration villageConfig) {
        LOGGER.debug("Initializing stockpile for village {}", village.getVillageId());

        tech.syren_dev.mod.vwam.village.VillageStockpile stockpile = village.getStockpile();
        int baseAmount = villageConfig.getBaseStockAmount();

        // Collect all unique items from all profession sell trades
        java.util.Set<String> itemsToInitialize = new java.util.HashSet<>();

        for (tech.syren_dev.mod.vwam.data.CustomProfession profession : RegistryHandler.getInstance().getAllProfessions()) {
            // Get all trade levels for this profession (for now just use level 1)
            java.util.Map<Integer, tech.syren_dev.mod.vwam.data.ProfessionTrade> allTrades = RegistryHandler.getInstance().getAllProfessionTrades(profession.getId());

            for (java.util.Map.Entry<Integer, tech.syren_dev.mod.vwam.data.ProfessionTrade> entry : allTrades.entrySet()) {
                tech.syren_dev.mod.vwam.data.ProfessionTrade trade = entry.getValue();

                // Add all sell trade items (what this profession produces)
                for (tech.syren_dev.mod.vwam.data.ProfessionTrade.Trade sellTrade : trade.getSellTrades()) {
                    itemsToInitialize.add(sellTrade.item);
                }

                // Add all buy trade items (what this profession buys)
                for (tech.syren_dev.mod.vwam.data.ProfessionTrade.Trade buyTrade : trade.getBuyTrades()) {
                    itemsToInitialize.add(buyTrade.item);
                }
            }
        }

        // Initialize each item in the stockpile at baseline amount
        for (String itemId : itemsToInitialize) {
            stockpile.initializeItem(itemId, baseAmount);
        }

        LOGGER.debug("Village {} stockpile initialized with {} items at baseline amount {}", village.getVillageId(), itemsToInitialize.size(), baseAmount);
    }

    private String mapVanillaProfessionToCustom(VillagerProfession vanillaProfession) {
        if (vanillaProfession == VillagerProfession.FARMER)
            return "farmer";
        if (vanillaProfession == VillagerProfession.LIBRARIAN)
            return "librarian";
        if (vanillaProfession == VillagerProfession.ARMORER)
            return "armorer";
        if (vanillaProfession == VillagerProfession.BUTCHER)
            return "butcher";
        if (vanillaProfession == VillagerProfession.CARTOGRAPHER)
            return "cartographer";
        if (vanillaProfession == VillagerProfession.CLERIC)
            return "cleric";
        if (vanillaProfession == VillagerProfession.FISHERMAN)
            return "fisherman";
        if (vanillaProfession == VillagerProfession.FLETCHER)
            return "fletcher";
        if (vanillaProfession == VillagerProfession.SHEPHERD)
            return "shepherd";
        if (vanillaProfession == VillagerProfession.TOOLSMITH)
            return "toolsmith";
        if (vanillaProfession == VillagerProfession.WEAPONSMITH)
            return "weaponsmith";
        if (vanillaProfession == VillagerProfession.LEATHERWORKER)
            return "leatherworker";

        // For unknown professions, return null - do NOT default to farmer
        LOGGER.warn("Unknown profession: {} - cannot determine valid trade profile", vanillaProfession);
        return null;
    }

    private Block getBlockFromRegistry(ResourceLocation blockId) {
        return Blocks.AIR;
    }

    public static ResourceLocation getCustomProfessionId(Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        if (tag.contains(CUSTOM_PROFESSION_NBT, Tag.TAG_STRING)) {
            return ResourceLocation.parse(tag.getString(CUSTOM_PROFESSION_NBT));
        }
        return null;
    }

    public static String getCustomProfessionDisplayName(Villager villager) {
        CompoundTag tag = villager.getPersistentData();
        if (tag.contains("ProfessionDisplayName", Tag.TAG_STRING)) {
            return tag.getString("ProfessionDisplayName");
        }
        return "Unknown";
    }

    /**
     * Called periodically to check for villagers sleeping in beds
     */
    public void checkVillagerSleep(Villager villager) {
        if (villager.level() != null && !villager.level().isClientSide) {
            BlockPos pos = villager.blockPosition();
            if (villager.level().getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.BedBlock) {
                VillagerRoutineEventHandler.onVillagerSleep(villager);
            }
        }
    }

    /**
     * Get routine status for a villager (for debugging or UI)
     */
    public static VillagerRoutineStatus getRoutineStatus(Villager villager) {
        VillagerRoutineManager manager = VillagerRoutineManager.getInstance();
        return manager.getRoutineStatus(villager);
    }
}
