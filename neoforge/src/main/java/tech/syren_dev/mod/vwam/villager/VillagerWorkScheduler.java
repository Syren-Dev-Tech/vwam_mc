package tech.syren_dev.mod.vwam.villager;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.data.GlobalVillagerScheduleConfig;
import tech.syren_dev.mod.vwam.data.ProfessionProductionRulesConfig;
import tech.syren_dev.mod.vwam.data.ProfessionWorkScheduleConfig;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.village.VillageDetector;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.village.VillageWorkEffects;
import tech.syren_dev.mod.vwam.workshop.WorkshopManager;

import java.util.List;

/**
 * Data-driven villager schedule executor.
 */
public class VillagerWorkScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkScheduler");
    private static final int TICK_INTERVAL = 20;
    private static int tickCounter = 0;

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        if (tickCounter < TICK_INTERVAL) {
            return;
        }
        tickCounter = 0;

        ServerLevel overworld = event.getServer().getLevel(Level.OVERWORLD);
        if (overworld == null) {
            return;
        }

        GlobalVillagerScheduleConfig global = RegistryHandler.getInstance().getGlobalVillagerScheduleConfig();
        ProfessionWorkScheduleConfig work = RegistryHandler.getInstance().getProfessionWorkScheduleConfig();
        ProfessionProductionRulesConfig productionRules = RegistryHandler.getInstance().getProfessionProductionRulesConfig();

        long dayTime = overworld.getDayTime() % 24000L;

        AABB worldBounds = new AABB(-30000000, -64, -30000000, 30000000, 320, 30000000);
        List<Villager> villagers = overworld.getEntitiesOfClass(Villager.class, worldBounds);

        for (Villager villager : villagers) {
            handleVillager(villager, global, work, productionRules, dayTime);
        }
    }

    private void handleVillager(Villager villager, GlobalVillagerScheduleConfig global, ProfessionWorkScheduleConfig workConfig, ProfessionProductionRulesConfig productionRules, long dayTime) {
        if (global.isSleepTime(dayTime) && villager.isSleeping()) {
            VillagerRoutineEventHandler.onVillagerSleep(villager);
            return;
        }

        if (global.isSocialTime(dayTime)) {
            VillagerRoutineEventHandler.onVillagerSocialize(villager);
        }

        if (!global.isWorkTime(dayTime)) {
            return;
        }

        VillagerRoutineEventHandler.onVillagerFirstWorkAttempt(villager);
        if (!WorkshopManager.getInstance().canVillagerWork(villager)) {
            return;
        }

        VillagerProfession profession = villager.getVillagerData().getProfession();
        if (profession == null || profession == VillagerProfession.NONE) {
            return;
        }

        if (!VillageDetector.isPartOfVillage(villager)) {
            return;
        }

        String villageIdPath = VillageDetector.getVillageId(villager);
        if (villageIdPath == null || villageIdPath.isBlank()) {
            return;
        }

        ResourceLocation villageId = ResourceLocation.fromNamespaceAndPath("vwam", villageIdPath);
        VillageManager manager = RegistryHandler.getVillageManager();
        VillageManager.Village village = manager.getVillage(villageId).orElse(null);
        if (village == null) {
            return;
        }

        ResourceLocation professionKey = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession);
        if (professionKey == null) {
            return;
        }

        String professionId = professionKey.toString();
        List<ProfessionWorkScheduleConfig.WorkAction> actions = workConfig.getActions(professionId);
        ProfessionProductionRulesConfig.Rule rule = productionRules.getRule(professionId);
        if (actions.isEmpty()) {
            return;
        }

        for (ProfessionWorkScheduleConfig.WorkAction action : actions) {
            if (!action.inWindow(dayTime)) {
                continue;
            }

            int level = villager.getVillagerData().getLevel();
            if (level < action.minLevel() || level > action.maxLevel()) {
                continue;
            }

            float workshopQuality = WorkshopManager.getInstance().getWorkshopQualityMultiplier(villager);
            int effectiveInterval = action.effectiveIntervalTicks(level, workshopQuality);
            int effectiveAmount = action.effectiveAmount(level, workshopQuality);

            String nbtKey = "VWAM_ScheduleLast_" + action.id();
            long now = villager.level().getGameTime();
            long last = villager.getPersistentData().getLong(nbtKey);
            if (now - last < effectiveInterval) {
                continue;
            }

            if (rule != null && !ProductionRequirementChecker.canExecuteAction(villager, village, rule, action)) {
                continue;
            }

            int oldStock = village.getStockpile().getQuantity(action.item());
            village.getStockpile().addItems(action.item(), effectiveAmount);
            int newStock = village.getStockpile().getQuantity(action.item());

            villager.getPersistentData().putLong(nbtKey, now);
            VillageWorkEffects.playWorkComplete(villager);

            String villagerName = villager.hasCustomName() && villager.getCustomName() != null ? villager.getCustomName().getString() : "Villager#" + villager.getId();
            LOGGER.debug("Schedule production: villager='{}' id={} action={} item={} amount={} interval={} quality={} village={} stock:{}->{}",
                    villagerName, villager.getId(), action.type(), action.item(), effectiveAmount, effectiveInterval, workshopQuality, villageIdPath, oldStock, newStock);

            // Execute at most one action per scheduler tick per villager.
            break;
        }
    }
}
