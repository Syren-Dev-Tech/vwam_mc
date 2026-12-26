package tech.syren_dev.mod.vwam.villager;

import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.village.VillageDetector;
import tech.syren_dev.mod.vwam.workshop.WorkshopManager;
import tech.syren_dev.mod.vwam.workshop.WorkshopValidationResult;

/**
 * Event handler for villager routine mechanics Detects sleep, social gathering, and validates workshops
 */
public class VillagerRoutineEventHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerRoutineEvents");

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        // Trigger daily reset check and routine updates
        VillagerRoutineManager manager = VillagerRoutineManager.getInstance();
        manager.onServerTick(event.getServer().getTickCount());
    }

    /**
     * Called when a villager enters a bed Detects via block position checks in villager AI Note: This is called from VillagerEvents when we detect sleep
     */
    public static void onVillagerSleep(Villager villager) {
        VillagerRoutineManager manager = VillagerRoutineManager.getInstance();
        VillagerRoutineStatus status = manager.getRoutineStatus(villager);
        status.setRested();
        LOGGER.trace("{} detected sleeping in bed (workshop check reset)", villagerContext(villager));
    }

    /**
     * Called when a villager participates in social gathering Note: Vanilla villagers naturally do this at certain times For our system, we hook into when they gather and interact
     */
    public static void onVillagerSocialize(Villager villager) {
        VillagerRoutineManager manager = VillagerRoutineManager.getInstance();
        VillagerRoutineStatus status = manager.getRoutineStatus(villager);
        status.setSocialized();
        LOGGER.trace("{} participated in social gathering", villagerContext(villager));
    }

    /**
     * Called when a villager attempts to work for the first time in the day Validates their workshop and sets their "able to work" status
     */
    public static void onVillagerFirstWorkAttempt(Villager villager) {
        VillagerRoutineManager manager = VillagerRoutineManager.getInstance();
        VillagerRoutineStatus status = manager.getRoutineStatus(villager);

        // Validate once until sleep resets the check flag
        if (status.hasCheckedWorkshopToday()) {
            return;
        }

        if (villager.getVillagerData().getProfession() == null || villager.getVillagerData().getProfession() == VillagerProfession.NONE) {
            status.markWorkshopChecked();
            status.setAbleToWork(false);
            return;
        }

        LOGGER.debug("{} attempting workshop validation", villagerContext(villager));

        // Get workshop manager and validate
        WorkshopManager workshopManager = WorkshopManager.getInstance();
        WorkshopValidationResult validationResult = workshopManager.validateCurrentWorkshop(villager);
        status.markWorkshopChecked();

        if (validationResult != null && validationResult.isValid()) {
            status.setAbleToWork(true);
            LOGGER.debug("{} workshop valid - quality: {}, beauty: {}", villagerContext(villager), validationResult.getQuality(), validationResult.getBeautyScore());
        } else {
            status.setAbleToWork(false);
            String reason = validationResult != null ? String.join(", ", validationResult.getFailureReasons()) : "Unknown reason";
            LOGGER.debug("{} workshop invalid: {}", villagerContext(villager), reason);
        }
    }

    /**
     * Called when a player attempts to interact with a villager for trading Checks if villager can trade based on routine status
     */
    public static boolean canVillagerTrade(Villager villager) {
        VillagerRoutineManager manager = VillagerRoutineManager.getInstance();
        VillagerRoutineStatus status = manager.getRoutineStatus(villager);

        boolean canTrade = status.canTrade();
        if (!canTrade) {
            LOGGER.debug("{} cannot trade - status: {}", villagerContext(villager), status.getStatusString());
        }
        return canTrade;
    }

    /**
     * Called when checking if a villager can produce items
     */
    public static boolean canVillagerProduce(Villager villager) {
        VillagerRoutineManager manager = VillagerRoutineManager.getInstance();
        VillagerRoutineStatus status = manager.getRoutineStatus(villager);

        boolean canProduce = status.canProduce();
        if (!canProduce) {
            LOGGER.debug("{} cannot produce - status: {}", villagerContext(villager), status.getStatusString());
        }
        return canProduce;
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
