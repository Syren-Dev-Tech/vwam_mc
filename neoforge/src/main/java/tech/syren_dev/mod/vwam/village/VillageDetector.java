package tech.syren_dev.mod.vwam.village;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Village detection wrapper for backward compatibility.
 */
public class VillageDetector {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsVillageDetector");

    public static void detectAndTagVillager(Villager villager, ServerLevel level) {
        VillageLocationRegistry registry = VillageLocationRegistry.getInstance();
        registry.detectAndTagVillager(villager, level);
    }

    public static String getVillageId(Villager villager) {
        VillageLocationRegistry registry = VillageLocationRegistry.getInstance();
        String villageId = registry.getVillageId(villager);
        return villageId != null && !villageId.isEmpty() ? villageId : null;
    }

    public static String getVillageName(Villager villager) {
        VillageLocationRegistry registry = VillageLocationRegistry.getInstance();
        String villageName = registry.getVillageName(villager);
        return villageName != null && !villageName.isEmpty() ? villageName : "Unknown Village";
    }

    public static boolean isPartOfVillage(Villager villager) {
        VillageLocationRegistry registry = VillageLocationRegistry.getInstance();
        return registry.isPartOfVillage(villager);
    }

    public static void setVillageName(ServerLevel level, String villageId, String displayName) {
        VillageLocationRegistry registry = VillageLocationRegistry.getInstance();
        registry.setVillageName(level, villageId, displayName);
        LOGGER.debug("Village {} renamed to: {}", villageId, displayName);
    }

    public static VillageLocationRegistry getRegistry() {
        return VillageLocationRegistry.getInstance();
    }
}
