package tech.syren_dev.mod.vwam.villager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.data.ProfessionProductionRulesConfig;
import tech.syren_dev.mod.vwam.data.ProfessionWorkScheduleConfig;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.workshop.WorkshopManager;

import java.util.Map;

public final class ProductionRequirementChecker {
    private static final Logger LOGGER = LoggerFactory.getLogger("ProductionRequirementChecker");

    private ProductionRequirementChecker() {}

    public static boolean canExecuteAction(
            Villager villager,
            VillageManager.Village village,
            ProfessionProductionRulesConfig.Rule rule,
            ProfessionWorkScheduleConfig.WorkAction action
    ) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return false;
        }

        BlockPos center = WorkshopManager.getInstance().getWorkshopState(villager).getWorkshopPosition();
        if (center == null) {
            center = villager.blockPosition();
        }

        if (!checkCrops(level, center, rule)) {
            return false;
        }

        if (!checkWater(level, center, rule)) {
            return false;
        }

        if (!checkRequiredEntities(level, center, rule.scanRadius, rule.requiredEntities)) {
            return false;
        }

        String requiredEntity = rule.outputRequiredEntity.get(action.item());
        if (requiredEntity != null && !checkRequiredEntities(level, center, rule.scanRadius, Map.of(requiredEntity, 1))) {
            return false;
        }

        return checkAndConsumeSeedRequirement(villager, village, rule, action);
    }

    private static boolean checkCrops(ServerLevel level, BlockPos center, ProfessionProductionRulesConfig.Rule rule) {
        if (rule.cropBlocks == null || rule.cropBlocks.isEmpty() || rule.minNearbyCrops <= 0) {
            return true;
        }

        int radius = Math.max(1, rule.scanRadius);
        int found = 0;

        for (int x = -radius; x <= radius; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos p = center.offset(x, y, z);
                    BlockState state = level.getBlockState(p);
                    Block b = state.getBlock();
                    ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
                    if (id != null && rule.cropBlocks.contains(id.toString())) {
                        found++;
                        if (found >= rule.minNearbyCrops) {
                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }

    private static boolean checkWater(ServerLevel level, BlockPos center, ProfessionProductionRulesConfig.Rule rule) {
        if (rule.waterRequirement == null) {
            return true;
        }

        int found = 0;
        int halfX = Math.max(1, rule.waterRequirement.sizeX) / 2;
        int halfZ = Math.max(1, rule.waterRequirement.sizeZ) / 2;
        int depth = Math.max(1, rule.waterRequirement.depth);

        for (int x = -halfX; x <= halfX; x++) {
            for (int z = -halfZ; z <= halfZ; z++) {
                for (int d = 0; d < depth; d++) {
                    BlockPos p = center.offset(x, -d, z);
                    if (level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) {
                        found++;
                    }
                }
            }
        }

        return found >= rule.waterRequirement.minWaterBlocks;
    }

    private static boolean checkRequiredEntities(ServerLevel level, BlockPos center, int radius, Map<String, Integer> required) {
        if (required == null || required.isEmpty()) {
            return true;
        }

        AABB box = new AABB(center).inflate(radius);

        for (Map.Entry<String, Integer> req : required.entrySet()) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(req.getKey()));
            if (type == null) {
                continue;
            }

            int count = level.getEntitiesOfClass(LivingEntity.class, box, e -> e.getType() == type && e.isAlive()).size();
            if (count < req.getValue()) {
                return false;
            }
        }

        return true;
    }

    private static boolean checkAndConsumeSeedRequirement(
            Villager villager,
            VillageManager.Village village,
            ProfessionProductionRulesConfig.Rule rule,
            ProfessionWorkScheduleConfig.WorkAction action
    ) {
        String seedItem = rule.outputSeedItem.get(action.item());
        if (seedItem == null) {
            return true;
        }

        int stock = village.getStockpile().getQuantity(seedItem);
        if (stock <= 0) {
            LOGGER.debug("{} cannot execute action '{}' for {} - missing seed {} in village stockpile",
                    villager.getId(), action.id(), action.item(), seedItem);
            return false;
        }

        village.getStockpile().removeItems(seedItem, 1);
        return true;
    }
}
