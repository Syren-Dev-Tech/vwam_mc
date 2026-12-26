package tech.syren_dev.mod.vwam.village;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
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
        BlockPos locatedCenter = findNearestVillageStructureCenter(level, position, villageRadius);
        if (locatedCenter == null) {
            return null;
        }

        String villageId = resolveOrCreateVillageForCenter(data, locatedCenter, villageRadius);
        ensureVillageRuntimeInitialized(level, villageId);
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
            if (!existingVillageId.isEmpty()) {
                if (data.getStoredVillage(existingVillageId) == null) {
                    String existingName = tag.getString(VILLAGE_NAME_NBT);
                    if (existingName == null || existingName.isEmpty()) {
                        existingName = generateVillageName(villager.blockPosition());
                    }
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
        if (!bootstrap && !tag.getBoolean(VWAM_NATIVE_CANDIDATE_NBT)) {
            tag.putBoolean(VWAM_EVALUATED_NBT, true);
            return;
        }

        BlockPos villagerPos = villager.blockPosition();
        int villageRadius = getVillageRadius();
        BlockPos locatedCenter = findNearestVillageStructureCenter(level, villagerPos, villageRadius);

        if (locatedCenter == null) {
            tag.putBoolean(VWAM_EVALUATED_NBT, true);
            return;
        }

        String villageId = resolveOrCreateVillageForCenter(data, locatedCenter, villageRadius);
        VillageSavedData.StoredVillage storedVillage = data.getStoredVillage(villageId);

        if (storedVillage == null) {
            tag.putBoolean(VWAM_EVALUATED_NBT, true);
            return;
        }

        tagVillagerWithVillage(villager, storedVillage.villageId, storedVillage.displayName);
        if (bootstrap) {
            tag.putBoolean(VWAM_ORIGINAL_VILLAGER_NBT, true);
        }
        data.addVillagerMember(storedVillage.villageId, villager.getUUID());
        ensureVillageRuntimeInitialized(level, storedVillage.villageId);

        LOGGER.debug("Tagged villager {} with village {} ({})", villager.getId(), storedVillage.villageId, storedVillage.displayName);
    }

    private BlockPos findNearestVillageStructureCenter(ServerLevel level, BlockPos pos, int villageRadius) {
        // Search radius in chunks. Add 1 to avoid truncation edge misses.
        int chunkSearchRadius = Math.max(1, (villageRadius / 16) + 1);

        BlockPos center = level.findNearestMapStructure(StructureTags.VILLAGE, pos, chunkSearchRadius, false);
        if (center == null) {
            return null;
        }
        if (center.distSqr(pos) > (double) villageRadius * villageRadius) {
            return null;
        }

        return center;
    }

    /**
     * Resolve an existing logical village for this center, or create one.
     * If multiple villages are within merge radius, they are merged into one logical village.
     */
    private String resolveOrCreateVillageForCenter(VillageSavedData data, BlockPos center, int mergeRadius) {
        List<VillageSavedData.StoredVillage> nearby = findVillagesNearCenter(data, center, mergeRadius);

        if (nearby.isEmpty()) {
            String villageId = data.createVillageId();
            String villageName = generateVillageName(center);
            data.getOrCreateVillage(villageId, villageName, center);
            data.setDirty();
            return villageId;
        }

        VillageSavedData.StoredVillage primary = nearby.get(0);
        if (!primary.centers.contains(center)) {
            primary.centers.add(center);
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

    private String generateVillageName(BlockPos pos) {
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

    private void tagVillagerWithVillage(Villager villager, String villageId, String displayName) {
        CompoundTag tag = villager.getPersistentData();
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
                        160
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
                base.getVillageDetectionRadius()
        );

        RegistryHandler.getInstance().registerVillageConfiguration(runtimeConfig);
        var village = villageManager.registerVillage(runtimeConfig);

        for (Map.Entry<String, Integer> entry : storedVillage.stockpile.entrySet()) {
            if (entry.getValue() > 0) {
                village.getStockpile().addItems(entry.getKey(), entry.getValue());
            }
        }

        LOGGER.debug("Initialized runtime village {} from saved data", villageId);
    }

    public String getVillageId(Villager villager) {
        String id = villager.getPersistentData().getString(VILLAGE_ID_NBT);
        return id != null && !id.isEmpty() ? id : null;
    }

    public String getVillageName(Villager villager) {
        String villageName = villager.getPersistentData().getString(VILLAGE_NAME_NBT);
        return villageName != null && !villageName.isEmpty() ? villageName : "Unknown Village";
    }

    public boolean isPartOfVillage(Villager villager) {
        return villager.getPersistentData().contains(VILLAGE_ID_NBT);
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
