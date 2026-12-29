package tech.syren_dev.mod.vwam.village;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Village detection and persistence registry.
 *
 * Uses structure-location centers as village anchors and groups nearby anchors into
 * a single logical village using a configurable merge radius.
 */
public class VillageLocationRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillageLocationRegistry");
    private static final long SLOW_OPERATION_WARN_MS = 100L;

    // NBT keys on villagers
    private static final String VILLAGE_ID_NBT = "VillageId";
    private static final String VILLAGE_NAME_NBT = "VillageName";
    private static final String VWAM_EVALUATED_NBT = "VWAM_VillageEvaluated";
    private static final String VWAM_NATIVE_CANDIDATE_NBT = "VWAM_VillageNativeCandidate";
    private static final String VWAM_ORIGINAL_VILLAGER_NBT = "VWAM_VillageOriginal";

    // Singleton instance
    private static final VillageLocationRegistry INSTANCE = new VillageLocationRegistry();

    private VillageLocationRegistry() {
    }

    public static VillageLocationRegistry getInstance() {
        return INSTANCE;
    }

    /**
     * Discover/register a village around a position using structure locate center + merge radius.
     *
     * @return village id if discovered, null otherwise
     */
    public String discoverVillageAt(ServerLevel level, BlockPos position) {
        VillageSavedData data = VillageSavedData.get(level);
        int villageRadius = getVillageRadius();
        LOGGER.debug("Discover village request at {} (radius={})", position, villageRadius);

        BlockPos locatedCenter = findNearestVillageStructureCenter(level, position, villageRadius);
        if (locatedCenter == null) {
            LOGGER.debug("No nearby village structure center found for {}", position);
            return null;
        }

        String villageId = resolveOrCreateVillageForCenter(level, data, locatedCenter, villageRadius);
        ensureVillageRuntimeInitialized(level, villageId);
        LOGGER.debug("Discover village resolved center {} -> id {}", locatedCenter, villageId);
        return villageId;
    }

    /**
     * Detect and tag a villager with persistent village information.
     *
     * Existing villagers with tags are kept and persisted. New villagers are associated
     * with the nearest located village center within detection radius.
     */
    public void detectAndTagVillager(Villager villager, ServerLevel level) {
        CompoundTag tag = villager.getPersistentData();
        VillageSavedData data = VillageSavedData.get(level);

        // If already tagged, just ensure persistence contains this villager membership.
        if (tag.contains(VILLAGE_ID_NBT)) {
            String existingVillageId = tag.getString(VILLAGE_ID_NBT);
            String existingVillageName = tag.getString(VILLAGE_NAME_NBT);
            LOGGER.debug("Villager {} already has village association {} ({})", villager.getId(), existingVillageId, existingVillageName);
            if (!existingVillageId.isEmpty()) {
                if (data.getStoredVillage(existingVillageId) == null) {
                    String existingName = existingVillageName;
                    if (existingName == null || existingName.isEmpty()) {
                        existingName = generateFallbackVillageName(villager.blockPosition());
                    }
                    LOGGER.debug("Village {} missing from saved data, recreating with name '{}'", existingVillageId, existingName);
                    data.getOrCreateVillage(existingVillageId, existingName, villager.blockPosition());
                }
                data.addVillagerMember(existingVillageId, villager.getUUID());
                ensureVillageRuntimeInitialized(level, existingVillageId);
            }
            return;
        }

        // Avoid re-processing unknown villagers forever.
        if (tag.getBoolean(VWAM_EVALUATED_NBT)) {
            return;
        }

        boolean bootstrap = !data.isBootstrapComplete();

        BlockPos villagerPos = villager.blockPosition();
        int villageRadius = getVillageRadius();

        // First, try to attach to an already-known logical village center (important for reloads,
        // including unemployed villagers that may not have been tagged yet).
        String nearestKnownVillage = findNearestKnownVillageId(data, villagerPos, villageRadius);
        if (nearestKnownVillage != null) {
            LOGGER.debug("Villager {} near known village {}, assigning without structure locate", villager.getId(), nearestKnownVillage);
            if (!assignVillagerToKnownVillage(villager, level, nearestKnownVillage, bootstrap)) {
                tag.putBoolean(VWAM_EVALUATED_NBT, true);
            }
            return;
        }

        if (!bootstrap && !tag.getBoolean(VWAM_NATIVE_CANDIDATE_NBT)) {
            tag.putBoolean(VWAM_EVALUATED_NBT, true);
            return;
        }

        BlockPos locatedCenter = findNearestVillageStructureCenter(level, villagerPos, villageRadius);

        if (locatedCenter == null) {
            tag.putBoolean(VWAM_EVALUATED_NBT, true);
            return;
        }

        String villageId = resolveOrCreateVillageForCenter(level, data, locatedCenter, villageRadius);
        if (!assignVillagerToKnownVillage(villager, level, villageId, bootstrap)) {
            tag.putBoolean(VWAM_EVALUATED_NBT, true);
        }
    }

    private BlockPos findNearestVillageStructureCenter(ServerLevel level, BlockPos pos, int villageRadius) {
        // Search radius in chunks. Add 1 to avoid truncation edge misses.
        int chunkSearchRadius = Math.max(1, (villageRadius / 16) + 1);

        LOGGER.debug("Locating nearest village structure from {} with chunk radius {}", pos, chunkSearchRadius);
        long startNs = System.nanoTime();
        BlockPos center = level.findNearestMapStructure(StructureTags.VILLAGE, pos, chunkSearchRadius, false);
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        if (elapsedMs > SLOW_OPERATION_WARN_MS) {
            LOGGER.warn("Slow village locate operation: {} ms at {} (chunkRadius={})", elapsedMs, pos, chunkSearchRadius);
        }
        if (center == null) {
            LOGGER.debug("findNearestMapStructure returned null for {}", pos);
            return null;
        }
        if (center.distSqr(pos) > (double) villageRadius * villageRadius) {
            LOGGER.debug("Located center {} is outside radius {} from {}", center, villageRadius, pos);
            return null;
        }

        return center;
    }

    /**
     * Resolve an existing logical village for this center, or create one.
     * If multiple villages are within merge radius, they are merged into one logical village.
     */
    private String resolveOrCreateVillageForCenter(ServerLevel level, VillageSavedData data, BlockPos center, int mergeRadius) {
        List<VillageSavedData.StoredVillage> nearby = findVillagesNearCenter(data, center, mergeRadius);

        if (nearby.isEmpty()) {
            String villageId = data.createVillageId();
            String villageName = NamingService.generateVillageName(level, center, generateFallbackVillageName(center));
            data.getOrCreateVillage(villageId, villageName, center);
            data.setDirty();
            LOGGER.debug("Created village {} named '{}' at center {}", villageId, villageName, center);
            return villageId;
        }

        VillageSavedData.StoredVillage primary = nearby.get(0);
        if (!primary.centers.contains(center)) {
            primary.centers.add(center);
            LOGGER.debug("Added additional center {} to village {}", center, primary.villageId);
        }

        // Merge other nearby villages into primary
        for (int i = 1; i < nearby.size(); i++) {
            VillageSavedData.StoredVillage merge = nearby.get(i);

            for (BlockPos c : merge.centers) {
                if (!primary.centers.contains(c)) {
                    primary.centers.add(c);
                }
            }

            primary.memberVillagers.addAll(merge.memberVillagers);

            for (Map.Entry<String, Integer> entry : merge.stockpile.entrySet()) {
                primary.stockpile.merge(entry.getKey(), entry.getValue(), Integer::sum);
            }

            data.removeVillage(merge.villageId);
            LOGGER.debug("Merged village {} into {}", merge.villageId, primary.villageId);
        }

        data.putVillage(primary);
        return primary.villageId;
    }

    private String findNearestKnownVillageId(VillageSavedData data, BlockPos pos, int radius) {
        double radiusSqr = (double) radius * radius;
        String bestVillageId = null;
        double bestDist = Double.MAX_VALUE;

        for (VillageSavedData.StoredVillage village : data.getAllVillages().values().stream().map(v -> data.getStoredVillage(v.villageId)).toList()) {
            if (village == null) {
                continue;
            }
            for (BlockPos center : village.centers) {
                double d = center.distSqr(pos);
                if (d <= radiusSqr && d < bestDist) {
                    bestDist = d;
                    bestVillageId = village.villageId;
                }
            }
        }

        return bestVillageId;
    }

    private List<VillageSavedData.StoredVillage> findVillagesNearCenter(VillageSavedData data, BlockPos center, int mergeRadius) {
        List<VillageSavedData.StoredVillage> nearby = new ArrayList<>();
        double mergeRadiusSqr = (double) mergeRadius * mergeRadius;

        for (VillageLocationRegistry.VillageData view : data.getAllVillages().values()) {
            VillageSavedData.StoredVillage stored = data.getStoredVillage(view.villageId);
            if (stored == null) {
                continue;
            }

            boolean within = false;
            for (BlockPos existingCenter : stored.centers) {
                if (existingCenter.distSqr(center) <= mergeRadiusSqr) {
                    within = true;
                    break;
                }
            }

            if (within) {
                nearby.add(stored);
            }
        }

        return nearby;
    }

    private String generateFallbackVillageName(BlockPos pos) {
        String regionName;
        if (pos.getX() >= 0 && pos.getZ() >= 0) {
            regionName = "Northeastern";
        } else if (pos.getX() < 0 && pos.getZ() >= 0) {
            regionName = "Northwestern";
        } else if (pos.getX() >= 0) {
            regionName = "Southeastern";
        } else {
            regionName = "Southwestern";
        }

        int nameIndex = Math.abs((pos.getX() + pos.getZ()) % 100);
        return regionName + " Village " + nameIndex;
    }

    public boolean assignVillagerToKnownVillage(Villager villager, ServerLevel level, String villageId, boolean markOriginal) {
        if (villageId == null || villageId.isEmpty()) {
            return false;
        }

        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.StoredVillage storedVillage = data.getStoredVillage(villageId);
        if (storedVillage == null) {
            return false;
        }

        tagVillagerWithVillage(villager, storedVillage.villageId, storedVillage.displayName);
        LOGGER.debug("Applying village tags to villager {} -> {} ({})", villager.getId(), storedVillage.villageId, storedVillage.displayName);
        if (markOriginal) {
            villager.getPersistentData().putBoolean(VWAM_ORIGINAL_VILLAGER_NBT, true);
        }
        data.addVillagerMember(storedVillage.villageId, villager.getUUID());
        ensureVillageRuntimeInitialized(level, storedVillage.villageId);

        LOGGER.debug("Tagged villager {} with village {} ({})", villager.getId(), storedVillage.villageId, storedVillage.displayName);
        return true;
    }

    private void tagVillagerWithVillage(Villager villager, String villageId, String displayName) {
        tagEntityWithVillage(villager, villageId, displayName);
    }

    public boolean assignEntityToKnownVillage(Entity entity, ServerLevel level, String villageId, boolean markOriginal) {
        if (villageId == null || villageId.isEmpty()) {
            return false;
        }

        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.StoredVillage storedVillage = data.getStoredVillage(villageId);
        if (storedVillage == null) {
            return false;
        }

        tagEntityWithVillage(entity, storedVillage.villageId, storedVillage.displayName);
        if (markOriginal) {
            entity.getPersistentData().putBoolean(VWAM_ORIGINAL_VILLAGER_NBT, true);
        }
        data.addVillagerMember(storedVillage.villageId, entity.getUUID());
        ensureVillageRuntimeInitialized(level, storedVillage.villageId);

        LOGGER.debug("Tagged entity {} ({}) with village {} ({})", entity.getId(), entity.getType(), storedVillage.villageId, storedVillage.displayName);
        return true;
    }

    public void tagEntityWithVillage(Entity entity, String villageId, String displayName) {
        CompoundTag tag = entity.getPersistentData();
        tag.putString(VILLAGE_ID_NBT, villageId);
        tag.putString(VILLAGE_NAME_NBT, displayName);
        tag.putBoolean(VWAM_EVALUATED_NBT, true);
    }

    private int getVillageRadius() {
        ResourceLocation defaultVillage = ResourceLocation.fromNamespaceAndPath("vwam", "default");
        VillageConfiguration config = RegistryHandler.getInstance().getVillageConfiguration(defaultVillage).orElse(null);
        return config != null ? config.getVillageDetectionRadius() : 160;
    }

    private void ensureVillageRuntimeInitialized(ServerLevel level, String villageId) {
        var villageManager = RegistryHandler.getVillageManager();
        ResourceLocation villageKey = ResourceLocation.fromNamespaceAndPath("vwam", villageId);

        if (villageManager.getVillage(villageKey).isPresent()) {
            LOGGER.debug("Runtime village {} already initialized", villageId);
            return;
        }

        VillageSavedData data = VillageSavedData.get(level);
        VillageSavedData.StoredVillage storedVillage = data.getStoredVillage(villageId);
        if (storedVillage == null) {
            return;
        }

        VillageConfiguration base = RegistryHandler.getInstance()
                .getVillageConfiguration(ResourceLocation.fromNamespaceAndPath("vwam", "default"))
                .orElse(new VillageConfiguration(
                        ResourceLocation.fromNamespaceAndPath("vwam", "default"),
                        "Default Village",
                        64,
                        0.25f,
                        0.75f,
                        1.5f,
                        0.5f,
                        0.0f,
                        1.0f,
                        -1.0f,
                        0.05f,
                        -0.5f,
                        0.5f,
                        0.1f,
                        2.0f,
                        24,
                        160,
                        true,
                        true
                ));

        VillageConfiguration runtimeConfig = new VillageConfiguration(
                villageKey,
                storedVillage.displayName,
                base.getBaseStockAmount(),
                base.getDemandThreshold(),
                base.getSurplusThreshold(),
                base.getDemandPriceMultiplier(),
                base.getSurplusPriceMultiplier(),
                base.getInitialReputation(),
                base.getMaxReputation(),
                base.getMinReputation(),
                base.getTradeReputationGain(),
                base.getHostileThreshold(),
                base.getFriendlyThreshold(),
                base.getTradeDiscountPerStep(),
                base.getHeroBuffMultiplier(),
                base.getHeroBuffDurationHours(),
                base.getVillageDetectionRadius(),
                base.isRandomVillagerNamesEnabled(),
                base.isRandomVillageNamesEnabled()
        );

        RegistryHandler.getInstance().registerVillageConfiguration(runtimeConfig);
        var village = villageManager.registerVillage(runtimeConfig);
        LOGGER.debug("Registered runtime village {} named '{}'", villageId, runtimeConfig.getDisplayName());

        int restoredItems = 0;
        for (Map.Entry<String, Integer> entry : storedVillage.stockpile.entrySet()) {
            if (entry.getValue() > 0) {
                village.getStockpile().addItems(entry.getKey(), entry.getValue());
                restoredItems++;
            }
        }

        LOGGER.debug("Initialized runtime village {} from saved data (centers={}, members={}, stockEntries={})", villageId, storedVillage.centers.size(), storedVillage.memberVillagers.size(), restoredItems);
    }

    public String getVillageId(Villager villager) {
        return getVillageId((Entity) villager);
    }

    public String getVillageId(Entity entity) {
        String id = entity.getPersistentData().getString(VILLAGE_ID_NBT);
        return id != null && !id.isEmpty() ? id : null;
    }

    public String getVillageName(Villager villager) {
        return getVillageName((Entity) villager);
    }

    public String getVillageName(Entity entity) {
        String villageName = entity.getPersistentData().getString(VILLAGE_NAME_NBT);
        return villageName != null && !villageName.isEmpty() ? villageName : "Unknown Village";
    }

    public boolean isPartOfVillage(Villager villager) {
        return isPartOfVillage((Entity) villager);
    }

    public boolean isPartOfVillage(Entity entity) {
        return entity.getPersistentData().contains(VILLAGE_ID_NBT);
    }

    public void setVillageName(ServerLevel level, String villageId, String displayName) {
        VillageSavedData data = VillageSavedData.get(level);
        data.setVillageName(villageId, displayName);
    }

    public Map<String, VillageData> getAllVillages(ServerLevel level) {
        return new HashMap<>(VillageSavedData.get(level).getAllVillages());
    }

    public Map<String, VillageData> getAllVillages() {
        return new HashMap<>();
    }

    public VillageData getVillageData(ServerLevel level, String villageId) {
        return VillageSavedData.get(level).getVillageData(villageId);
    }

    public VillageData getVillageData(String villageId) {
        return null;
    }

    public void clear(ServerLevel level) {
        // Debug helper; only clears persisted registry map by replacing villages with empty map.
        VillageSavedData data = VillageSavedData.get(level);
        for (String id : new ArrayList<>(data.getAllVillages().keySet())) {
            data.removeVillage(id);
        }
        data.setDirty();
        LOGGER.debug("Cleared village registry for level {}", level.dimension().location());
    }

    /**
     * Inner class to store village information
     */
    public static class VillageData {
        public final String villageId;
        public String displayName; // Can be updated
        public final BlockPos centerLocation; // Primary location
        public final List<BlockPos> secondaryLocations; // Other detected locations

        public VillageData(String villageId, String displayName, BlockPos centerLocation) {
            this.villageId = villageId;
            this.displayName = displayName;
            this.centerLocation = centerLocation;
            this.secondaryLocations = new ArrayList<>();
        }

        public void addSecondaryLocation(BlockPos pos) {
            if (!secondaryLocations.contains(pos)) {
                secondaryLocations.add(pos);
            }
        }

        public double getDistanceFromCenter(BlockPos pos) {
            return Math.sqrt(pos.distSqr(centerLocation));
        }

        @Override
        public String toString() {
            return displayName + " (" + villageId + ") at " + centerLocation;
        }
    }
}
