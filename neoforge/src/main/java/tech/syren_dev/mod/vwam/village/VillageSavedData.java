package tech.syren_dev.mod.vwam.village;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent storage for discovered villages and their stockpiles.
 * Written to world data as a .dat file through Minecraft SavedData.
 */
public class VillageSavedData extends SavedData {
    private static final String DATA_NAME = "vwam_villages";
    private static final Logger LOGGER = LoggerFactory.getLogger("VillageSavedData");

    private static final String TAG_NEXT_ID = "NextVillageId";
    private static final String TAG_VILLAGES = "Villages";
    private static final String TAG_BOOTSTRAP_COMPLETE = "BootstrapComplete";

    private static final String TAG_ID = "Id";
    private static final String TAG_NAME = "Name";
    private static final String TAG_CENTERS = "Centers";
    private static final String TAG_CENTER_X = "X";
    private static final String TAG_CENTER_Y = "Y";
    private static final String TAG_CENTER_Z = "Z";
    private static final String TAG_MEMBERS = "Members";
    private static final String TAG_STOCKPILE = "Stockpile";

    private int nextVillageId = 1;
    private boolean bootstrapComplete = false;
    private final Map<String, StoredVillage> villages = new HashMap<>();

    public static VillageSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(VillageSavedData::new, VillageSavedData::load),
                DATA_NAME
        );
    }

    public static VillageSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        VillageSavedData data = new VillageSavedData();
        data.nextVillageId = Math.max(1, tag.getInt(TAG_NEXT_ID));
        data.bootstrapComplete = tag.getBoolean(TAG_BOOTSTRAP_COMPLETE);

        ListTag villagesTag = tag.getList(TAG_VILLAGES, Tag.TAG_COMPOUND);
        for (int i = 0; i < villagesTag.size(); i++) {
            CompoundTag villageTag = villagesTag.getCompound(i);
            StoredVillage village = StoredVillage.fromTag(villageTag);
            if (village != null) {
                data.villages.put(village.villageId, village);
            }
        }

        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt(TAG_NEXT_ID, nextVillageId);
        tag.putBoolean(TAG_BOOTSTRAP_COMPLETE, bootstrapComplete);

        ListTag villagesTag = new ListTag();
        for (StoredVillage village : villages.values()) {
            villagesTag.add(village.toTag());
        }
        tag.put(TAG_VILLAGES, villagesTag);

        return tag;
    }

    public boolean isBootstrapComplete() {
        return bootstrapComplete;
    }

    public void setBootstrapComplete(boolean bootstrapComplete) {
        if (this.bootstrapComplete != bootstrapComplete) {
            this.bootstrapComplete = bootstrapComplete;
            setDirty();
        }
    }

    public Map<String, VillageLocationRegistry.VillageData> getAllVillages() {
        Map<String, VillageLocationRegistry.VillageData> out = new HashMap<>();
        for (StoredVillage village : villages.values()) {
            out.put(village.villageId, village.toView());
        }
        return out;
    }

    public VillageLocationRegistry.VillageData getVillageData(String villageId) {
        StoredVillage village = villages.get(villageId);
        return village != null ? village.toView() : null;
    }

    public String createVillageId() {
        return "village_" + (nextVillageId++);
    }

    public StoredVillage getStoredVillage(String villageId) {
        return villages.get(villageId);
    }

    public StoredVillage getOrCreateVillage(String villageId, String displayName, BlockPos center) {
        StoredVillage existing = villages.get(villageId);
        if (existing != null) {
            return existing;
        }

        StoredVillage created = new StoredVillage(villageId, displayName, center);
        villages.put(villageId, created);
        setDirty();
        LOGGER.debug("Created saved village {} named '{}' at {}", villageId, displayName, center);
        return created;
    }

    public void putVillage(StoredVillage village) {
        villages.put(village.villageId, village);
        setDirty();
    }

    public void removeVillage(String villageId) {
        if (villages.remove(villageId) != null) {
            setDirty();
        }
    }

    public void addCenter(String villageId, BlockPos center) {
        StoredVillage village = villages.get(villageId);
        if (village == null) {
            return;
        }

        if (!village.centers.contains(center)) {
            village.centers.add(center);
            setDirty();
        }
    }

    public void addVillagerMember(String villageId, UUID villagerId) {
        StoredVillage village = villages.get(villageId);
        if (village == null) {
            return;
        }

        if (village.memberVillagers.add(villagerId)) {
            setDirty();
            LOGGER.debug("Associated villager {} with village {}", villagerId, villageId);
        }
    }

    public String getVillageIdForVillager(UUID villagerId) {
        for (StoredVillage village : villages.values()) {
            if (village.memberVillagers.contains(villagerId)) {
                return village.villageId;
            }
        }
        return null;
    }

    public void setVillageName(String villageId, String displayName) {
        StoredVillage village = villages.get(villageId);
        if (village != null && !village.displayName.equals(displayName)) {
            LOGGER.debug("Renaming village {} from '{}' to '{}'", villageId, village.displayName, displayName);
            village.displayName = displayName;
            setDirty();
        }
    }

    public void setStockpile(String villageId, Map<String, Integer> stockpile) {
        StoredVillage village = villages.get(villageId);
        if (village == null) {
            return;
        }

        if (!village.stockpile.equals(stockpile)) {
            village.stockpile.clear();
            village.stockpile.putAll(stockpile);
            setDirty();
            LOGGER.debug("Updated saved stockpile for village {} (entries={})", villageId, stockpile.size());
        }
    }

    public static class StoredVillage {
        public final String villageId;
        public String displayName;
        public final List<BlockPos> centers = new ArrayList<>();
        public final Set<UUID> memberVillagers = new HashSet<>();
        public final Map<String, Integer> stockpile = new HashMap<>();

        public StoredVillage(String villageId, String displayName, BlockPos center) {
            this.villageId = villageId;
            this.displayName = displayName;
            this.centers.add(center);
        }

        public VillageLocationRegistry.VillageData toView() {
            BlockPos primary = centers.isEmpty() ? BlockPos.ZERO : centers.get(0);
            VillageLocationRegistry.VillageData data = new VillageLocationRegistry.VillageData(villageId, displayName, primary);
            for (int i = 1; i < centers.size(); i++) {
                data.addSecondaryLocation(centers.get(i));
            }
            return data;
        }

        public CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString(TAG_ID, villageId);
            tag.putString(TAG_NAME, displayName);

            ListTag centersTag = new ListTag();
            for (BlockPos center : centers) {
                CompoundTag c = new CompoundTag();
                c.putInt(TAG_CENTER_X, center.getX());
                c.putInt(TAG_CENTER_Y, center.getY());
                c.putInt(TAG_CENTER_Z, center.getZ());
                centersTag.add(c);
            }
            tag.put(TAG_CENTERS, centersTag);

            ListTag membersTag = new ListTag();
            for (UUID member : memberVillagers) {
                membersTag.add(StringTag.valueOf(member.toString()));
            }
            tag.put(TAG_MEMBERS, membersTag);

            CompoundTag stockTag = new CompoundTag();
            for (Map.Entry<String, Integer> entry : stockpile.entrySet()) {
                stockTag.putInt(entry.getKey(), entry.getValue());
            }
            tag.put(TAG_STOCKPILE, stockTag);

            return tag;
        }

        public static StoredVillage fromTag(CompoundTag tag) {
            if (!tag.contains(TAG_ID, Tag.TAG_STRING)) {
                return null;
            }

            String id = tag.getString(TAG_ID);
            String name = tag.contains(TAG_NAME, Tag.TAG_STRING) ? tag.getString(TAG_NAME) : id;
            StoredVillage village = new StoredVillage(id, name, BlockPos.ZERO);
            village.centers.clear();

            ListTag centersTag = tag.getList(TAG_CENTERS, Tag.TAG_COMPOUND);
            for (int i = 0; i < centersTag.size(); i++) {
                CompoundTag c = centersTag.getCompound(i);
                village.centers.add(new BlockPos(c.getInt(TAG_CENTER_X), c.getInt(TAG_CENTER_Y), c.getInt(TAG_CENTER_Z)));
            }

            if (village.centers.isEmpty()) {
                village.centers.add(BlockPos.ZERO);
            }

            ListTag membersTag = tag.getList(TAG_MEMBERS, Tag.TAG_STRING);
            for (int i = 0; i < membersTag.size(); i++) {
                String uuid = membersTag.getString(i);
                try {
                    village.memberVillagers.add(UUID.fromString(uuid));
                } catch (IllegalArgumentException ignored) {
                }
            }

            if (tag.contains(TAG_STOCKPILE, Tag.TAG_COMPOUND)) {
                CompoundTag stockTag = tag.getCompound(TAG_STOCKPILE);
                for (String key : stockTag.getAllKeys()) {
                    village.stockpile.put(key, stockTag.getInt(key));
                }
            }

            return village;
        }
    }
}
