package tech.syren_dev.mod.vwam.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.village.VillageDetector;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Central manager for workshop validation and villager workshop bindings. Handles daily validation checks and maintains workshop state for all villagers.
 */
public class WorkshopManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsManager");

    // Map of villager UUID to their workshop state
    private final Map<UUID, WorkshopState> villagerWorkshops;

    public WorkshopManager() {
        this.villagerWorkshops = new HashMap<>();
    }

    /**
     * Get or create workshop state for a villager
     */
    public WorkshopState getWorkshopState(Villager villager) {
        UUID villagerUUID = villager.getUUID();
        return villagerWorkshops.computeIfAbsent(villagerUUID, key -> new WorkshopState(villager));
    }

    /**
     * Validate a villager's workshop on the given level This should be called once per day per villager
     */
    public WorkshopValidationResult validateVillagerWorkshop(Villager villager, Level level) {
        Block workstationBlock = getDefaultWorkstationForProfession(villager);

        if (workstationBlock == null || workstationBlock == Blocks.AIR) {
            return createInvalidResult(villager.blockPosition(), "No workstation type defined for profession");
        }

        BlockPos workstationPos = findNearestWorkstation(level, villager.blockPosition(), workstationBlock, 32);
        if (workstationPos == null) {
            return createInvalidResult(villager.blockPosition(), "No workstation found near villager (within 32 blocks)");
        }

        WorkshopValidationResult result = WorkshopValidator.validateWorkshop(level, workstationPos, workstationBlock);

        WorkshopState state = getWorkshopState(villager);
        state.setValidationResult(result);

        LOGGER.debug("Workshop validation run for {} -> valid={} workstationPos={} reasons={}",
                villagerContext(villager), result.isValid(), result.getWorkstationPos(), result.getFailureReasons());

        return result;
    }

    /**
     * Validate a villager's current workshop at their position This is called when the villager first tries to work each day
     */
    public WorkshopValidationResult validateCurrentWorkshop(Villager villager) {
        Level level = villager.level();
        if (level == null || level.isClientSide) {
            return null;
        }
        return validateVillagerWorkshop(villager, level);
    }

    /**
     * Quick validation check - only checks critical conditions Used for runtime checks without full validation
     */
    public boolean canVillagerWork(Villager villager) {
        WorkshopState state = getWorkshopState(villager);
        return state.canWorkToday();
    }

    /**
     * Get quality multiplier for a villager's workshop
     */
    public float getWorkshopQualityMultiplier(Villager villager) {
        WorkshopState state = getWorkshopState(villager);
        return state.getQualityMultiplier();
    }

    /**
     * Get beauty rating for a villager's workshop
     */
    public WorkshopValidationResult.WorkshopBeauty getWorkshopBeautyRating(Villager villager) {
        WorkshopState state = getWorkshopState(villager);
        return state.getBeautyRating();
    }

    /**
     * Get trade multiplier from workshop beauty
     */
    public float getWorkshopBeautyTradeMultiplier(Villager villager) {
        WorkshopState state = getWorkshopState(villager);
        return state.getBeautyTradeMultiplier();
    }

    /**
     * Reset workshop state when villager changes profession
     */
    public void resetVillagerWorkshop(Villager villager) {
        UUID villagerUUID = villager.getUUID();
        WorkshopState state = villagerWorkshops.get(villagerUUID);
        if (state != null) {
            state.reset();
            LOGGER.debug("Reset workshop state for villager {}", villagerUUID);
        }
    }

    /**
     * Clear all cached workshop states (for server shutdown, etc.)
     */
    public void clearAll() {
        villagerWorkshops.clear();
        LOGGER.debug("Cleared all workshop states");
    }

    /**
     * Get default workstation block for a villager's profession This is a simplified mapping - in production, would use profession registry
     */
    private Block getDefaultWorkstationForProfession(Villager villager) {
        VillagerProfession profession = villager.getVillagerData().getProfession();
        if (profession == null || profession == VillagerProfession.NONE) {
            return Blocks.AIR; // Unemployed/unknown: no workshop validation needed
        }

        net.minecraft.resources.ResourceLocation professionKey = net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession);
        if (professionKey != null) {
            String expected = RegistryHandler.getInstance().getProfessionProductionRulesConfig().getExpectedWorkstation(professionKey.toString());
            if (expected != null && !expected.isBlank()) {
                net.minecraft.resources.ResourceLocation blockId = net.minecraft.resources.ResourceLocation.tryParse(expected);
                if (blockId != null) {
                    net.minecraft.world.level.block.Block fromRule = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(blockId);
                    if (fromRule != null && fromRule != Blocks.AIR) {
                        return fromRule;
                    }
                }
            }
        }

        String professionName = profession.toString().toLowerCase();

        if (professionName.contains("farmer"))
            return Blocks.COMPOSTER;
        if (professionName.contains("librarian"))
            return Blocks.LECTERN;
        if (professionName.contains("cleric"))
            return Blocks.BREWING_STAND;
        if (professionName.contains("armorer"))
            return Blocks.BLAST_FURNACE;
        if (professionName.contains("toolsmith"))
            return Blocks.SMITHING_TABLE;
        if (professionName.contains("weaponsmith"))
            return Blocks.GRINDSTONE;
        if (professionName.contains("cartographer"))
            return Blocks.CARTOGRAPHY_TABLE;
        if (professionName.contains("fisherman"))
            return Blocks.BARREL;
        if (professionName.contains("shepherd"))
            return Blocks.LOOM;
        if (professionName.contains("fletcher"))
            return Blocks.FLETCHING_TABLE;
        if (professionName.contains("leatherworker"))
            return Blocks.CAULDRON;
        if (professionName.contains("butcher"))
            return Blocks.SMOKER;

        return Blocks.AIR; // Unknown profession mapping
    }

    /**
     * Find the nearest workstation of the given type near the villager
     */
    private BlockPos findNearestWorkstation(Level level, BlockPos villagerPos, Block workstationType, int searchRadius) {
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (int x = -searchRadius; x <= searchRadius; x++) {
            for (int y = -searchRadius; y <= searchRadius; y++) {
                for (int z = -searchRadius; z <= searchRadius; z++) {
                    BlockPos checkPos = villagerPos.offset(x, y, z);
                    Block block = level.getBlockState(checkPos).getBlock();

                    if (block == workstationType) {
                        double distance = Math.sqrt(villagerPos.distSqr(checkPos));
                        if (distance < nearestDistance) {
                            nearestDistance = distance;
                            nearest = checkPos;
                        }
                    }
                }
            }
        }

        return nearest;
    }

    /**
     * Create an invalid validation result with error message
     */
    private WorkshopValidationResult createInvalidResult(BlockPos pos, String reason) {
        java.util.List<String> reasons = new java.util.ArrayList<>();
        reasons.add(reason);
        return new WorkshopValidationResult(false, pos, reasons);
    }

    // Singleton instance
    private static WorkshopManager instance;

    public static WorkshopManager getInstance() {
        if (instance == null) {
            instance = new WorkshopManager();
        }
        return instance;
    }

    public static void setInstance(WorkshopManager manager) {
        instance = manager;
    }

    private static String villagerContext(Villager villager) {
        String name = villager.hasCustomName() && villager.getCustomName() != null
                ? villager.getCustomName().getString()
                : "Villager#" + villager.getId();
        String villageId = VillageDetector.getVillageId(villager);
        String villageName = VillageDetector.getVillageName(villager);
        if (villageId == null) {
            return name + "(id=" + villager.getId() + ", village=none)";
        }
        return name + "(id=" + villager.getId() + ", village=" + villageName + " [" + villageId + "])";
    }
}
