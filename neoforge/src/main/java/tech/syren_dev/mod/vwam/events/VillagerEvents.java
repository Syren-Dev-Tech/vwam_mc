package tech.syren_dev.mod.vwam.events;

import tech.syren_dev.mod.vwam.data.GlobalVillagerScheduleConfig;
import tech.syren_dev.mod.vwam.data.MerchantIntegrationConfig;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.network.OpenVillagerTradeScreenPacket;
import tech.syren_dev.mod.vwam.village.VillageDetector;
import tech.syren_dev.mod.vwam.village.VillageEntityRules;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.village.ReputationEffects;
import tech.syren_dev.mod.vwam.village.ReputationEventHandler;
import tech.syren_dev.mod.vwam.village.NamingService;
import tech.syren_dev.mod.vwam.village.VillageSavedData;
import tech.syren_dev.mod.vwam.village.NomadMerchantStockpileManager;
import tech.syren_dev.mod.vwam.workshop.WorkshopManager;
import tech.syren_dev.mod.vwam.workshop.WorkshopValidationResult;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineManager;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineStatus;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineEventHandler;
import tech.syren_dev.mod.vwam.villager.MerchantProgressionManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;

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
    private static final String VWAM_PENDING_ASSIGNMENT_NBT = "VWAM_PendingVillageAssignment";
    private static final String VWAM_ASSIGN_ATTEMPTS_NBT = "VWAM_VillageAssignAttempts";
    private static final String VWAM_ASSIGN_NEXT_TICK_NBT = "VWAM_VillageAssignNextTick";
    private static final String VWAM_WORKSTATION_X_NBT = "VWAM_WorkstationX";
    private static final String VWAM_WORKSTATION_Y_NBT = "VWAM_WorkstationY";
    private static final String VWAM_WORKSTATION_Z_NBT = "VWAM_WorkstationZ";

    private static final int ASSIGNMENTS_PER_TICK = 4;
    private static final int MAX_ASSIGN_ATTEMPTS = 40;
    private static final int ASSIGNMENT_RETRY_INTERVAL_TICKS = 20;
    private static final int DISCOVERY_ATTEMPT_INTERVAL = 5;
    private static final Deque<PendingVillager> PENDING_ASSIGNMENTS = new ArrayDeque<>();

    private record PendingVillager(ResourceKey<Level> dimension, UUID villagerUuid) {
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof LivingEntity living && !(living instanceof Villager) && VillageEntityRules.isVillageVillager(living)) {
            if (event.getLevel().isClientSide) {
                return;
            }
            CompoundTag tag = living.getPersistentData();

            // Do not queue non-villager entities for background village discovery.
            // This can create heavy structure-locate pressure during chunk bootstrap.
            // Village association for modded merchants is resolved lazily on interaction.
            tag.putBoolean(VWAM_PENDING_ASSIGNMENT_NBT, false);

            NamingService.assignRandomVillageEntityNameIfNeeded(living);

            if (!tag.contains(CUSTOM_PROFESSION_NBT, Tag.TAG_STRING)) {
                String entityId = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType()).toString();
                MerchantIntegrationConfig.MerchantProfile profile = RegistryHandler.getInstance().getMerchantIntegrationConfig().get(entityId);
                ResourceLocation configuredProfession = profile != null ? resolveConfiguredProfessionId(profile) : null;
                if (configuredProfession != null) {
                    tag.putString(CUSTOM_PROFESSION_NBT, configuredProfession.toString());
                    LOGGER.debug("Assigned configured merchant profession {} to entity {} ({}) on join", configuredProfession, living.getId(), entityId);
                }
            }

            // Do not scan for workstations here.
            // Non-villager modded merchants can spawn while surrounding chunks are still loading,
            // and eager workstation scans can stall chunk loading on the server thread.
            return;
        }

        if (event.getEntity() instanceof Villager villager && VillageEntityRules.isVillageVillager(villager)) {
            LOGGER.debug("Villager {} joined level", villager.getId());

            // Only process on server side
            if (event.getLevel().isClientSide) {
                return;
            }

            ServerLevel serverLevel = (ServerLevel) event.getLevel();

            CompoundTag tag = villager.getPersistentData();
            String existingVillage = tag.getString(VILLAGE_ID_NBT);
            String existingVillageName = tag.getString(VILLAGE_NAME_NBT);
            if (villager.hasCustomName()) {
                LOGGER.debug("Villager {} existing custom name detected: '{}'", villager.getId(), villager.getCustomName() != null ? villager.getCustomName().getString() : "<null>");
            }
            if (existingVillage != null && !existingVillage.isEmpty()) {
                LOGGER.debug("Villager {} existing village tag detected: {} ({})", villager.getId(), existingVillage, existingVillageName);
            }

            // Queue assignment instead of immediate structure-locate calls during chunkgen.
            if (!tag.getBoolean(VWAM_PENDING_ASSIGNMENT_NBT)) {
                tag.putBoolean(VWAM_PENDING_ASSIGNMENT_NBT, true);
                tag.putInt(VWAM_ASSIGN_ATTEMPTS_NBT, 0);
                tag.putLong(VWAM_ASSIGN_NEXT_TICK_NBT, serverLevel.getGameTime() + ASSIGNMENT_RETRY_INTERVAL_TICKS);
                PENDING_ASSIGNMENTS.addLast(new PendingVillager(serverLevel.dimension(), villager.getUUID()));
                LOGGER.debug("Villager {} queued for deferred village assignment (queue size={})", villager.getId(), PENDING_ASSIGNMENTS.size());
            }

            // Name assignment does not require village tag; it falls back to default village config toggle.
            NamingService.assignRandomVillagerNameIfNeeded(villager);

            // Check if this villager has a custom profession to apply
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
    public void onServerTick(ServerTickEvent.Post event) {
        int processed = 0;
        int loopBudget = PENDING_ASSIGNMENTS.size();

        while (processed < ASSIGNMENTS_PER_TICK && loopBudget-- > 0 && !PENDING_ASSIGNMENTS.isEmpty()) {
            PendingVillager pending = PENDING_ASSIGNMENTS.pollFirst();
            if (pending == null) {
                break;
            }

            ServerLevel level = event.getServer().getLevel(pending.dimension());
            if (level == null) {
                continue;
            }

            var entity = level.getEntity(pending.villagerUuid());
            if (!(entity instanceof LivingEntity living) || !living.isAlive() || !VillageEntityRules.isVillageVillager(living)) {
                continue;
            }

            CompoundTag tag = living.getPersistentData();
            if (!tag.getBoolean(VWAM_PENDING_ASSIGNMENT_NBT)) {
                continue;
            }

            long now = level.getGameTime();
            long nextAttemptTick = tag.getLong(VWAM_ASSIGN_NEXT_TICK_NBT);
            if (nextAttemptTick > now) {
                PENDING_ASSIGNMENTS.addLast(pending);
                continue;
            }

            if (!(living instanceof Villager)) {
                // Non-villager entities are treated as nomads by default to avoid expensive
                // structure-locate calls during chunk bootstrap.
                tag.putBoolean(VWAM_PENDING_ASSIGNMENT_NBT, false);
                assignNomadVillage(living);
                NamingService.assignRandomVillageEntityNameIfNeeded(living);
                processed++;
                continue;
            }

            int attempts = tag.getInt(VWAM_ASSIGN_ATTEMPTS_NBT) + 1;
            tag.putInt(VWAM_ASSIGN_ATTEMPTS_NBT, attempts);
            tag.putLong(VWAM_ASSIGN_NEXT_TICK_NBT, now + ASSIGNMENT_RETRY_INTERVAL_TICKS);

            try {
                var registry = VillageDetector.getRegistry();
                String discoveredVillage = null;

                if (attempts == 1 || attempts % DISCOVERY_ATTEMPT_INTERVAL == 0) {
                    long startNs = System.nanoTime();
                    discoveredVillage = registry.discoverVillageAt(level, living.blockPosition());
                    long discoverMs = (System.nanoTime() - startNs) / 1_000_000L;
                    LOGGER.debug("Entity {} ({}) discovery result={} ({} ms)", living.getId(), living.getType(), discoveredVillage, discoverMs);
                }

                if (discoveredVillage != null) {
                    Villager villager = (Villager) living;
                    boolean assigned = registry.assignVillagerToKnownVillage(villager, level, discoveredVillage, !VillageSavedData.get(level).isBootstrapComplete());
                    LOGGER.debug("Entity {} ({}) assignment to {} => {}", living.getId(), living.getType(), discoveredVillage, assigned);
                }
            } catch (Exception e) {
                LOGGER.error("Error assigning entity {} ({}) to village", living.getId(), living.getType(), e);
            }

            String villageId = VillageDetector.getRegistry().getVillageId(living);
            if (villageId != null) {
                tag.putBoolean(VWAM_PENDING_ASSIGNMENT_NBT, false);
                LOGGER.debug("Entity {} ({}) assigned to village: {}", living.getId(), living.getType(), villageId);
                NamingService.assignRandomVillageEntityNameIfNeeded(living);
            } else if (attempts < MAX_ASSIGN_ATTEMPTS) {
                PENDING_ASSIGNMENTS.addLast(pending);
                LOGGER.debug("Entity {} ({}) re-queued for assignment attempt {}/{} (queue size={})", living.getId(), living.getType(), attempts, MAX_ASSIGN_ATTEMPTS, PENDING_ASSIGNMENTS.size());
            } else {
                tag.putBoolean(VWAM_PENDING_ASSIGNMENT_NBT, false);
                assignNomadVillage(living);
                LOGGER.debug("Entity {} ({}) assignment attempts exhausted; assigned to nomad", living.getId(), living.getType());
            }

            processed++;
        }
    }

    @SubscribeEvent
    public void onVillagerFinalizeSpawn(FinalizeSpawnEvent event) {
        if (!(event.getEntity() instanceof Villager villager) || !VillageEntityRules.isVillageVillager(villager)) {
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
        if (!VillageEntityRules.isVillageVillager(parentA) || !VillageEntityRules.isVillageVillager(parentB) || !VillageEntityRules.isVillageVillager(child)) {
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

        NamingService.assignChildName(child, parentA, parentB);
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

        // Modded merchant compatibility (non-villager merchants)
        if (!(event.getTarget() instanceof Villager) && tryHandleModdedMerchantInteraction(event)) {
            return;
        }

        // Check if target is a villager
        if (!(event.getTarget() instanceof Villager villager)) {
            LOGGER.debug("EntityInteract target is not a Villager: {}", event.getTarget().getClass().getSimpleName());
            return;
        }

        if (!VillageEntityRules.isVillageVillager(villager)) {
            LOGGER.debug("EntityInteract target {} is not enabled as village villager type", villager.getType());
            return;
        }

        LOGGER.debug("Player {} clicked on villager {}", event.getEntity().getName().getString(), villager.getId());

        // Definitive creation/assignment path to ensure custom trading works even if queue is pending.
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            var registry = VillageDetector.getRegistry();
            long startNs = System.nanoTime();
            String discoveredVillage = registry.discoverVillageAt(serverLevel, villager.blockPosition());
            long discoverMs = (System.nanoTime() - startNs) / 1_000_000L;
            LOGGER.debug("Interact-time village discovery for villager {} => {} ({} ms)", villager.getId(), discoveredVillage, discoverMs);
            if (discoveredVillage != null) {
                boolean assigned = registry.assignVillagerToKnownVillage(villager, serverLevel, discoveredVillage, !VillageSavedData.get(serverLevel).isBootstrapComplete());
                LOGGER.debug("Interact-time assignment villager {} -> {} => {}", villager.getId(), discoveredVillage, assigned);
            }
        }

        // Villagers outside discovered villages are treated as nomads.
        if (!VillageDetector.isPartOfVillage(villager)) {
            assignNomadVillage(villager);
        }

        // Check villager routine status - can only trade if socialized
        if (!VillagerRoutineEventHandler.canVillagerTrade(villager)) {
            LOGGER.debug("Villager {} cannot trade - not socialized yet", villager.getId());
            // Soft gate for now; schedule gate below is strict.
        }

        String villageIdStr = VillageDetector.getVillageId(villager);
        String villageName = VillageDetector.getVillageName(villager);
        LOGGER.debug("Villager {} is part of village: {} ({})", villager.getId(), villageIdStr, villageName);

        // Only proceed if player is a ServerPlayer
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            LOGGER.warn("Interacting entity is not a ServerPlayer");
            return;
        }

        // Schedule-based interaction gate (strict).
        long dayTime = event.getLevel().getDayTime() % 24000L;
        GlobalVillagerScheduleConfig globalSchedule = RegistryHandler.getInstance().getGlobalVillagerScheduleConfig();
        if (globalSchedule.isSleepTime(dayTime)) {
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§eThis villager is trying to sleep.§r"), true);
            ReputationEventHandler.onVillagerSleepTradeAttempt(serverPlayer, villager);
            event.setCanceled(true);
            return;
        }
        if (!globalSchedule.isWorkTime(dayTime)) {
            String window = formatWorkWindow(globalSchedule.getWorkStart(), globalSchedule.getWorkEnd());
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§eCome back during working hours: " + window + "§r"), true);
            event.setCanceled(true);
            return;
        }

        // Trigger daily routine checks if this is first work attempt
        VillagerRoutineEventHandler.onVillagerFirstWorkAttempt(villager);

        // Convert village ID string to ResourceLocation
        ResourceLocation villageId = ResourceLocation.fromNamespaceAndPath("vwam", villageIdStr);

        // Compute interaction lock state. We still open VWAM dialog, but disable actions when locked.
        VillagerData villagerData = villager.getVillagerData();
        VillagerProfession vanillaProfession = villagerData.getProfession();
        boolean interactionLocked = false;
        String interactionStatus = "What do you want?";

        if (vanillaProfession == VillagerProfession.NONE) {
            LOGGER.debug("Player {} attempted to interact with unemployed villager {}", serverPlayer.getName().getString(), villager.getId());
            interactionLocked = true;
            interactionStatus = "This villager doesn't have a profession yet.";
        }

        if (!ReputationEffects.canPlayerTrade(serverPlayer, villageId)) {
            LOGGER.debug("Player {} cannot trade - reputation is too hostile with village {}", serverPlayer.getName().getString(), villageId);
            interactionLocked = true;
            interactionStatus = "Your reputation is too low for trading or services.";
        }

        LOGGER.debug("Player {} reputation with village {}: {}", serverPlayer.getName().getString(), villageId, ReputationEffects.getReputationStatus(serverPlayer, villageId));

        // Always suppress vanilla trading UI for this flow.
        event.setCanceled(true);

        try {
            // Get configuration and info
            int villagerLevel = MerchantProgressionManager.getLevel(villager);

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
                        160, // villageDetectionRadius
                        true, // enable random villager names
                        true // enable random village names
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
                // Map vanilla profession to our custom profession when possible.
                String professionName = mapVanillaProfessionToCustom(vanillaProfession);
                if (professionName == null) {
                    LOGGER.debug("Villager {} has unmappable profession {}", villager.getId(), vanillaProfession);
                    interactionLocked = true;
                    if ("What do you want?".equals(interactionStatus)) {
                        interactionStatus = "This villager doesn't have a tradeable profession.";
                    }
                } else {
                    professionId = ResourceLocation.fromNamespaceAndPath("vwam", professionName);
                    LOGGER.debug("Mapped vanilla profession {} to custom profession {} for villager {}", vanillaProfession, professionId, villager.getId());

                    // Write the profession to NBT so it persists for trade execution
                    tag.putString(CUSTOM_PROFESSION_NBT, professionId.toString());
                    LOGGER.debug("Saved custom profession {} to villager {} NBT", professionId, villager.getId());
                }
            }
            LOGGER.debug("Profession for villager {}: {}", villager.getId(), professionId);

            // Get or create village
            VillageManager villageManager = RegistryHandler.getVillageManager();
            LOGGER.debug("Got village manager");

            VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
            if (village == null) {
                LOGGER.debug("Village {} not found in manager, registering new village", villageId);
                village = villageManager.registerVillage(villageConfig);
                LOGGER.debug("Registered new village: {}", villageId);

                if (!NomadMerchantStockpileManager.isNomadVillage(villageId)) {
                    initializeVillageStockpile(village, villageConfig);
                }
            } else if (!NomadMerchantStockpileManager.isNomadVillage(villageId) && village.getStockpile().getAllItems().isEmpty()) {
                LOGGER.debug("Village {} has empty stockpile, initializing items", villageId);
                initializeVillageStockpile(village, villageConfig);
            }

            // Serialize stockpile to NBT
            CompoundTag stockpileData = new CompoundTag();
            if (NomadMerchantStockpileManager.isNomadVillage(villageId)) {
                ProfessionTrade professionTrade = RegistryHandler.getInstance().getProfessionTrade(professionId, villagerLevel).orElse(null);
                NomadMerchantStockpileManager.initializeIfEmpty(villager, professionTrade, villageConfig.getBaseStockAmount());
                java.util.Map<String, Integer> allItems = NomadMerchantStockpileManager.getAllItems(villager);
                for (java.util.Map.Entry<String, Integer> entry : allItems.entrySet()) {
                    stockpileData.putInt(entry.getKey(), entry.getValue());
                }
                LOGGER.debug("Nomad merchant {} stockpile has {} items", villager.getId(), allItems.size());
            } else {
                tech.syren_dev.mod.vwam.village.VillageStockpile stockpile = village.getStockpile();
                java.util.Map<String, Integer> allItems = stockpile.getAllItems();
                for (java.util.Map.Entry<String, Integer> entry : allItems.entrySet()) {
                    stockpileData.putInt(entry.getKey(), entry.getValue());
                }
                LOGGER.debug("Village {} stockpile has {} items", villageId, allItems.size());
            }

            ProfessionTrade professionTradeSnapshot = RegistryHandler.getInstance().getProfessionTrade(professionId, villagerLevel)
                    .orElse(new ProfessionTrade(professionId, villagerLevel, new ProfessionTrade.Trade[0], new ProfessionTrade.ServiceOption[0]));

            // Sync XML UI layouts first so client screens use server datapack definitions.
            tech.syren_dev.mod.vwam.network.UILayoutSyncManager.syncToPlayer(serverPlayer);

            // Send packet to open the trade screen on client
            LOGGER.debug("Opening trade menu for player {}", serverPlayer.getName().getString());
            OpenVillagerTradeScreenPacket packet = new OpenVillagerTradeScreenPacket(
                    villager.getId(),
                    villageId,
                    villageName,
                    villagerLevel,
                    professionId,
                    stockpileData,
                    interactionStatus,
                    interactionLocked,
                    OpenVillagerTradeScreenPacket.serializeProfessionTrade(professionTradeSnapshot));
            serverPlayer.connection.send(packet);
            LOGGER.debug("Successfully sent trade menu packet for villager {} (profession: {})", villager.getId(), professionId);

            // Freeze the villager in place so it doesn't wander during trading
            // Also prevents multiple players from trading with the same villager
            boolean frozeSuccessfully = FrozenVillagerTracker.freezeVillager(villager, serverPlayer);
            if (!frozeSuccessfully) {
                LOGGER.debug("Cannot open trade - villager {} is already being traded with by another player", villager.getId());
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a7cThis villager is currently trading with another player!\u00a7r"), true // Show above hotbar
                );
                event.setCanceled(true);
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
        if (vanillaProfession == VillagerProfession.MASON)
            return "mason";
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

    private boolean tryHandleModdedMerchantInteraction(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (!(event.getTarget() instanceof LivingEntity merchant)) {
            return false;
        }

        String entityId = BuiltInRegistries.ENTITY_TYPE.getKey(merchant.getType()).toString();
        MerchantIntegrationConfig.MerchantProfile profile = resolveMerchantProfile(merchant, entityId);
        if (profile == null) {
            LOGGER.debug("No merchant profile resolved for entity {}", entityId);
            return false;
        }

        ResourceLocation villageId = resolveMerchantVillage(event, merchant);

        long dayTime = event.getLevel().getDayTime() % 24000L;
        GlobalVillagerScheduleConfig globalSchedule = RegistryHandler.getInstance().getGlobalVillagerScheduleConfig();
        if (globalSchedule.isSleepTime(dayTime)) {
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§eThis villager is trying to sleep.§r"), true);
            event.setCanceled(true);
            return true;
        }
        if (!globalSchedule.isWorkTime(dayTime)) {
            String window = formatWorkWindow(globalSchedule.getWorkStart(), globalSchedule.getWorkEnd());
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§eCome back during working hours: " + window + "§r"), true);
            event.setCanceled(true);
            return true;
        }

        if (!ReputationEffects.canPlayerTrade(serverPlayer, villageId)) {
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§cThe villagers won't trade with you - your reputation is too low!§r"), true);
            event.setCanceled(true);
            return true;
        }

        int merchantLevel = MerchantProgressionManager.getLevel(merchant);
        ResourceLocation configuredProfessionId = resolveConfiguredProfessionId(profile);
        ResourceLocation activeProfessionId = configuredProfessionId;
        ProfessionTrade professionTrade;

        if (profile.useLiveOffers()) {
            MerchantOffers offers = extractMerchantOffers(merchant);
            if (offers == null || offers.isEmpty()) {
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§cThis merchant has no offers right now.§r"), true);
                event.setCanceled(true);
                return true;
            }
            if (activeProfessionId == null) {
                activeProfessionId = buildDynamicMerchantProfessionId(profile, merchant.getId());
            }
            professionTrade = buildTradeFromMerchantOffers(activeProfessionId, offers);
            RegistryHandler.getInstance().registerTransientProfessionTrade(activeProfessionId, professionTrade);
        } else {
            if (activeProfessionId == null) {
                LOGGER.warn("Merchant profile for {} has no profession_id and live offers disabled", entityId);
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§cMerchant profile is missing profession_id.§r"), true);
                event.setCanceled(true);
                return true;
            }
            professionTrade = RegistryHandler.getInstance().getProfessionTrade(activeProfessionId, merchantLevel).orElse(null);
            if (professionTrade == null) {
                LOGGER.warn("No profession trade found for configured merchant profession {}", activeProfessionId);
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§cMerchant trades are not defined.§r"), true);
                event.setCanceled(true);
                return true;
            }
        }

        if (activeProfessionId != null && !isWithinMerchantProfessionSchedule(activeProfessionId, dayTime)) {
            serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§eCome back during this merchant's schedule: " + getProfessionWorkWindowSummary(activeProfessionId) + "§r"), true);
            event.setCanceled(true);
            return true;
        }

        VillageConfiguration villageConfig = ensureVillageConfigExists(villageId, VillageDetector.getRegistry().getVillageName(merchant));
        VillageManager villageManager = RegistryHandler.getVillageManager();
        VillageManager.Village village = villageManager.getVillage(villageId).orElse(null);
        if (village == null) {
            village = villageManager.registerVillage(villageConfig);
        }
        if (!NomadMerchantStockpileManager.isNomadVillage(villageId) && village.getStockpile().getAllItems().isEmpty()) {
            initializeVillageStockpile(village, villageConfig);
        }

        merchant.getPersistentData().putString(CUSTOM_PROFESSION_NBT, activeProfessionId.toString());
        NamingService.assignRandomVillageEntityNameIfNeeded(merchant);

        CompoundTag stockpileData = new CompoundTag();
        if (NomadMerchantStockpileManager.isNomadVillage(villageId)) {
            NomadMerchantStockpileManager.initializeIfEmpty(merchant, professionTrade, villageConfig.getBaseStockAmount());
            for (var entry : NomadMerchantStockpileManager.getAllItems(merchant).entrySet()) {
                stockpileData.putInt(entry.getKey(), entry.getValue());
            }
        } else {
            for (var entry : village.getStockpile().getAllItems().entrySet()) {
                stockpileData.putInt(entry.getKey(), entry.getValue());
            }
        }

        tech.syren_dev.mod.vwam.network.UILayoutSyncManager.syncToPlayer(serverPlayer);
        OpenVillagerTradeScreenPacket packet = new OpenVillagerTradeScreenPacket(
                merchant.getId(),
                villageId,
                villageConfig.getDisplayName(),
                merchantLevel,
                activeProfessionId,
                stockpileData,
                buildMerchantStatusMessage(merchant, activeProfessionId),
                false,
                OpenVillagerTradeScreenPacket.serializeProfessionTrade(professionTrade));
        serverPlayer.connection.send(packet);
        event.setCanceled(true);
        return true;
    }

    private MerchantIntegrationConfig.MerchantProfile resolveMerchantProfile(LivingEntity merchant, String entityId) {
        MerchantIntegrationConfig.MerchantProfile configured = RegistryHandler.getInstance().getMerchantIntegrationConfig().get(entityId);
        if (configured != null) {
            return configured;
        }

        // Generic fallback: any entity exposing getOffers() is treated as a merchant profile.
        MerchantOffers offers = extractMerchantOffers(merchant);
        if (offers != null) {
            String defaultPrefix = "vwam:modded/" + entityId.replace(':', '_');
            return new MerchantIntegrationConfig.MerchantProfile(entityId, defaultPrefix, null, true);
        }

        return null;
    }

    private ResourceLocation resolveMerchantVillage(PlayerInteractEvent.EntityInteract event, LivingEntity merchant) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return NomadMerchantStockpileManager.NOMAD_VILLAGE_ID;
        }

        var registry = VillageDetector.getRegistry();
        String existing = registry.getVillageId(merchant);
        if (existing != null && !existing.isBlank()) {
            return ResourceLocation.fromNamespaceAndPath("vwam", existing);
        }

        String discovered = registry.discoverVillageAt(serverLevel, merchant.blockPosition());
        if (discovered != null && !discovered.isBlank()) {
            boolean assigned = registry.assignEntityToKnownVillage(merchant, serverLevel, discovered, true);
            LOGGER.debug("Interact-time merchant {} ({}) assignment to {} => {}", merchant.getId(), merchant.getType(), discovered, assigned);
            return ResourceLocation.fromNamespaceAndPath("vwam", discovered);
        }

        assignNomadVillage(merchant);
        return NomadMerchantStockpileManager.NOMAD_VILLAGE_ID;
    }

    private void assignNomadVillage(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel)) {
            return;
        }
        VillageDetector.getRegistry().tagEntityWithVillage(entity, NomadMerchantStockpileManager.NOMAD_VILLAGE_KEY, NomadMerchantStockpileManager.NOMAD_VILLAGE_NAME);
        ensureVillageConfigExists(NomadMerchantStockpileManager.NOMAD_VILLAGE_ID, NomadMerchantStockpileManager.NOMAD_VILLAGE_NAME);
    }

    private VillageConfiguration ensureVillageConfigExists(ResourceLocation villageId, String displayName) {
        VillageConfiguration villageConfig = RegistryHandler.getInstance().getVillageConfiguration(villageId).orElse(null);
        if (villageConfig != null) {
            return villageConfig;
        }

        String fallbackName = displayName != null && !displayName.isBlank() ? displayName : villageId.getPath().replace('_', ' ');
        villageConfig = new VillageConfiguration(villageId, fallbackName, 64, 0.25f, 0.75f, 1.5f, 0.5f, 0.0f, 1.0f, -1.0f, 0.05f, -0.5f, 0.5f, 0.1f, 2.0f, 24, 160, true, true);
        RegistryHandler.getInstance().registerVillageConfiguration(villageConfig);
        return villageConfig;
    }

    private ResourceLocation resolveConfiguredProfessionId(MerchantIntegrationConfig.MerchantProfile profile) {
        if (profile.professionId() == null || profile.professionId().isBlank()) {
            return null;
        }
        try {
            return ResourceLocation.parse(profile.professionId());
        } catch (Exception e) {
            LOGGER.warn("Invalid profession_id in merchant integration config: {}", profile.professionId());
            return null;
        }
    }

    private boolean hasValidWorkshopForProfession(LivingEntity merchant, ResourceLocation professionId) {
        var profession = RegistryHandler.getInstance().getProfession(professionId).orElse(null);
        if (profession == null) {
            return false;
        }

        Block workstationBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(profession.getWorkstationBlock());
        if (workstationBlock == null || workstationBlock == Blocks.AIR) {
            return false;
        }

        BlockPos workstationPos = getAssignedWorkstation(merchant);
        if (workstationPos == null || merchant.level().getBlockState(workstationPos).getBlock() != workstationBlock) {
            workstationPos = findNearestWorkstation(merchant.level(), merchant.blockPosition(), workstationBlock, 32);
            if (workstationPos != null) {
                setAssignedWorkstation(merchant, workstationPos);
            }
        }

        // For merchant trading, only require a valid workstation anchor block to exist.
        // Full workshop support/space validation is informational for this flow.
        if (workstationPos == null) {
            return false;
        }

        WorkshopValidationResult result = tech.syren_dev.mod.vwam.workshop.WorkshopValidator.validateWorkshop(merchant.level(), workstationPos, workstationBlock);
        if (!result.isValid()) {
            LOGGER.debug("Merchant {} workshop anchor found at {} but support validation failed: {}", merchant.getId(), workstationPos, result.getFailureReasons());
        }
        return true;
    }

    private void assignNearestWorkstationIfPossible(LivingEntity merchant, ResourceLocation professionId) {
        var profession = RegistryHandler.getInstance().getProfession(professionId).orElse(null);
        if (profession == null) {
            return;
        }
        Block workstationBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(profession.getWorkstationBlock());
        if (workstationBlock == null || workstationBlock == Blocks.AIR) {
            return;
        }
        BlockPos found = findNearestWorkstation(merchant.level(), merchant.blockPosition(), workstationBlock, 32);
        if (found != null) {
            setAssignedWorkstation(merchant, found);
            LOGGER.debug("Assigned workstation {} to merchant {} ({}) for profession {}", found, merchant.getId(), merchant.getType(), professionId);
        }
    }

    private void setAssignedWorkstation(LivingEntity merchant, BlockPos pos) {
        CompoundTag tag = merchant.getPersistentData();
        tag.putInt(VWAM_WORKSTATION_X_NBT, pos.getX());
        tag.putInt(VWAM_WORKSTATION_Y_NBT, pos.getY());
        tag.putInt(VWAM_WORKSTATION_Z_NBT, pos.getZ());
    }

    private BlockPos getAssignedWorkstation(LivingEntity merchant) {
        CompoundTag tag = merchant.getPersistentData();
        if (!tag.contains(VWAM_WORKSTATION_X_NBT, Tag.TAG_INT) || !tag.contains(VWAM_WORKSTATION_Y_NBT, Tag.TAG_INT) || !tag.contains(VWAM_WORKSTATION_Z_NBT, Tag.TAG_INT)) {
            return null;
        }
        return new BlockPos(tag.getInt(VWAM_WORKSTATION_X_NBT), tag.getInt(VWAM_WORKSTATION_Y_NBT), tag.getInt(VWAM_WORKSTATION_Z_NBT));
    }

    private BlockPos findNearestWorkstation(Level level, BlockPos center, Block workstationType, int searchRadius) {
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        int bestDist = Integer.MAX_VALUE;
        BlockPos bestPos = null;

        for (int dx = -searchRadius; dx <= searchRadius; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -searchRadius; dz <= searchRadius; dz++) {
                    mutable.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (level.getBlockState(mutable).getBlock() == workstationType) {
                        int dist = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                        if (dist < bestDist) {
                            bestDist = dist;
                            bestPos = mutable.immutable();
                        }
                    }
                }
            }
        }
        return bestPos;
    }

    private ResourceLocation buildDynamicMerchantProfessionId(MerchantIntegrationConfig.MerchantProfile profile, int entityRuntimeId) {
        String base = profile.profilePrefix();
        int sep = base.indexOf(':');
        if (sep <= 0 || sep == base.length() - 1) {
            return ResourceLocation.fromNamespaceAndPath("vwam", "modded/merchant_" + entityRuntimeId);
        }
        String namespace = base.substring(0, sep);
        String path = base.substring(sep + 1) + "_" + entityRuntimeId;
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    private MerchantOffers extractMerchantOffers(LivingEntity merchant) {
        try {
            var method = merchant.getClass().getMethod("getOffers");
            Object value = method.invoke(merchant);
            if (value instanceof MerchantOffers offers) {
                return offers;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private ProfessionTrade buildTradeFromMerchantOffers(ResourceLocation professionId, MerchantOffers offers) {
        java.util.Map<String, ProfessionTrade.Trade> mappedTrades = new java.util.LinkedHashMap<>();

        for (MerchantOffer offer : offers) {
            ItemStack baseCost = offer.getBaseCostA();
            ItemStack result = offer.getResult();
            if (baseCost.isEmpty() || result.isEmpty()) {
                continue;
            }

            String costId = BuiltInRegistries.ITEM.getKey(baseCost.getItem()).toString();
            String resultId = BuiltInRegistries.ITEM.getKey(result.getItem()).toString();

            if (baseCost.getItem() == Items.EMERALD && result.getItem() != Items.EMERALD) {
                mappedTrades.putIfAbsent("buy:" + resultId, new ProfessionTrade.Trade("buy:" + resultId, resultId, Math.max(1, result.getCount()), 0.0, null, 1, null, null, 1, null, null, null));
            }
            if (result.getItem() == Items.EMERALD && baseCost.getItem() != Items.EMERALD) {
                mappedTrades.putIfAbsent("sell:" + costId, new ProfessionTrade.Trade("sell:" + costId, costId, Math.max(1, baseCost.getCount()), null, 0.0, 1, null, null, 1, null, null, null));
            }
        }

        ProfessionTrade.Trade[] trades = mappedTrades.values().toArray(new ProfessionTrade.Trade[0]);
        return new ProfessionTrade(professionId, 1, trades, new ProfessionTrade.ServiceOption[0]);
    }

    private boolean isWithinMerchantProfessionSchedule(ResourceLocation professionId, long dayTime) {
        var cfg = RegistryHandler.getInstance().getProfessionWorkScheduleConfig();
        var actions = cfg.getActions(professionId.toString());
        if (actions == null || actions.isEmpty()) {
            return true;
        }

        boolean hasWindowedActions = false;
        for (var action : actions) {
            if (action.windowStart() != null && action.windowEnd() != null) {
                hasWindowedActions = true;
                if (action.inWindow(dayTime)) {
                    return true;
                }
            }
        }

        return !hasWindowedActions;
    }

    private String getProfessionWorkWindowSummary(ResourceLocation professionId) {
        var cfg = RegistryHandler.getInstance().getProfessionWorkScheduleConfig();
        var actions = cfg.getActions(professionId.toString());
        if (actions == null || actions.isEmpty()) {
            GlobalVillagerScheduleConfig global = RegistryHandler.getInstance().getGlobalVillagerScheduleConfig();
            return formatWorkWindow(global.getWorkStart(), global.getWorkEnd());
        }

        for (var action : actions) {
            if (action.windowStart() != null && action.windowEnd() != null) {
                return formatWorkWindow(action.windowStart(), action.windowEnd());
            }
        }

        GlobalVillagerScheduleConfig global = RegistryHandler.getInstance().getGlobalVillagerScheduleConfig();
        return formatWorkWindow(global.getWorkStart(), global.getWorkEnd());
    }

    private String buildMerchantStatusMessage(LivingEntity merchant, ResourceLocation professionId) {
        String schedule = getProfessionWorkWindowSummary(professionId);
        BlockPos ws = getAssignedWorkstation(merchant);
        String wsText = ws == null ? "unassigned" : ws.toShortString();
        String village = VillageDetector.getRegistry().getVillageName(merchant);
        return "Schedule: " + schedule + " | Workshop: " + wsText + " | Village: " + village;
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

    private static String formatWorkWindow(int startTick, int endTick) {
        return formatTickAsClock(startTick) + " - " + formatTickAsClock(endTick);
    }

    private static String formatTickAsClock(int tick) {
        int normalized = ((tick % 24000) + 24000) % 24000;
        int totalMinutes = (int) Math.floor((normalized / 1000.0) * 60.0);
        int hour24 = (6 + (totalMinutes / 60)) % 24;
        int minute = totalMinutes % 60;
        return String.format("%02d:%02d", hour24, minute);
    }

    /**
     * Get routine status for a villager (for debugging or UI)
     */
    public static VillagerRoutineStatus getRoutineStatus(Villager villager) {
        VillagerRoutineManager manager = VillagerRoutineManager.getInstance();
        return manager.getRoutineStatus(villager);
    }
}
