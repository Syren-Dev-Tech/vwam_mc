package tech.syren_dev.mod.vwam.villager;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.data.VillagerExperienceConfig;

/**
 * Unified progression helper for all trade-capable entities.
 *
 * - Villagers use {@link VillagerExperienceManager} - Non-villagers use persistent entity NBT
 */
public final class MerchantProgressionManager {
    private static final String NBT_XP = "VWAM_MerchantXP";
    private static final String NBT_LEVEL = "VWAM_MerchantLevel";

    private MerchantProgressionManager() {}

    public static int getLevel(LivingEntity merchant) {
        if (merchant instanceof Villager villager) {
            return Math.max(1, new VillagerExperienceManager(villager).getLevel());
        }

        CompoundTag tag = merchant.getPersistentData();
        int level = tag.getInt(NBT_LEVEL);
        if (level <= 0) {
            level = 1;
            tag.putInt(NBT_LEVEL, level);
        }
        return level;
    }

    public static int addTradeExperience(LivingEntity merchant, long amount) {
        if (amount <= 0) {
            return 0;
        }

        if (merchant instanceof Villager villager) {
            return new VillagerExperienceManager(villager).addExperience(amount);
        }

        CompoundTag tag = merchant.getPersistentData();
        VillagerExperienceConfig cfg = RegistryHandler.getVillagerExperienceConfig();

        int maxLevel = Math.max(1, cfg.getMaxLevel());
        int level = Math.max(1, tag.getInt(NBT_LEVEL));
        long xp = Math.max(0L, tag.getLong(NBT_XP)) + amount;
        int before = level;

        while (level < maxLevel) {
            long xpForNext = calculateXPForLevel(level + 1, cfg);
            if (xp >= xpForNext) {
                xp -= xpForNext;
                level++;
            } else {
                break;
            }
        }

        tag.putInt(NBT_LEVEL, level);
        tag.putLong(NBT_XP, xp);
        return level - before;
    }

    private static long calculateXPForLevel(int level, VillagerExperienceConfig cfg) {
        if (level <= 1) {
            return 0;
        }
        double xpRequired = Math.max(1, cfg.getBaseXP()) * Math.pow(Math.max(1.0, cfg.getExponent()), (double) level - 2);
        return Math.round(xpRequired);
    }
}
