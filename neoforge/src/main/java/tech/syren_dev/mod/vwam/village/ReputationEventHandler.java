package tech.syren_dev.mod.vwam.village;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.village.reputation.ReputationTriggerRule;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-driven reputation trigger handler.
 *
 * Detectors emit hook IDs + context, and datapack rules define resulting reputation changes.
 */
public class ReputationEventHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("ReputationEventHandler");

    public static final String HOOK_VILLAGER_KILLED_BY_PLAYER = "villager_killed_by_player";
    public static final String HOOK_VILLAGER_FORCED_OUT_OF_BED = "villager_forced_out_of_bed";
    public static final String HOOK_VILLAGER_SLEEP_TRADE_ATTEMPT = "villager_sleep_trade_attempt";
    public static final String HOOK_RAID_VICTORY = "raid_victory";
    public static final String HOOK_TRADE_COMPLETED = "trade_completed"; // Optional in datapack, disabled by default

    @SubscribeEvent
    public void onVillagerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Villager villager)) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }

        onVillagerKilledByPlayer(villager, player);
    }

    @SubscribeEvent
    public void onBedInteract(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level) || level.isClientSide) {
            return;
        }

        BlockPos bedPos = event.getPos();
        if (!(level.getBlockState(bedPos).getBlock() instanceof BedBlock)) {
            return;
        }

        AABB search = new AABB(bedPos).inflate(2.0D, 1.0D, 2.0D);
        List<Villager> villagers = level.getEntitiesOfClass(Villager.class, search);
        for (Villager villager : villagers) {
            if (!villager.isSleeping()) {
                continue;
            }
            if (villager.getSleepingPos().isEmpty() || !villager.getSleepingPos().get().equals(bedPos)) {
                continue;
            }
            if (!VillageDetector.isPartOfVillage(villager)) {
                continue;
            }

            String villageId = VillageDetector.getVillageId(villager);
            if (villageId == null) {
                continue;
            }

            applyHookToVillage(player, villageId, HOOK_VILLAGER_FORCED_OUT_OF_BED, Map.of());
            VillageWorkEffects.playAngry(villager);
            LOGGER.debug("Detected villager forced out of bed: villager={}, player={}, village={}", villager.getId(), player.getName().getString(), villageId);
            break;
        }
    }

    @SubscribeEvent
    public void onMobEffectAdded(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getEffectInstance() == null || !event.getEffectInstance().is(MobEffects.HERO_OF_THE_VILLAGE)) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        String villageId = VillageDetector.getRegistry().discoverVillageAt(level, player.blockPosition());
        if (villageId == null) {
            LOGGER.debug("Hero of the Village detected for {}, but no village discovered near player", player.getName().getString());
            return;
        }

        int waves = detectRaidWaves(level, player.blockPosition());
        Map<String, Double> context = new HashMap<>();
        context.put("raid_waves", (double) Math.max(1, waves));

        applyHookToVillage(player, villageId, HOOK_RAID_VICTORY, context);
        HeroOfVillageTracker.getInstance().applyHeroBuff(player.getUUID(), ResourceLocation.fromNamespaceAndPath("vwam", villageId), level.getGameTime());

        LOGGER.debug("Detected raid victory for player {} in village {} (waves={})", player.getName().getString(), villageId, waves);
    }

    public static void onVillagerKilledByPlayer(Villager villager, ServerPlayer player) {
        if (!VillageDetector.isPartOfVillage(villager)) {
            LOGGER.debug("Player {} killed unaffiliated villager, no reputation change", player.getName().getString());
            return;
        }

        String villageId = VillageDetector.getVillageId(villager);
        if (villageId == null || villageId.isBlank()) {
            return;
        }

        applyHookToVillage(player, villageId, HOOK_VILLAGER_KILLED_BY_PLAYER, Map.of());
    }

    public static void onPlayerTrade(ServerPlayer player, Villager villager, ResourceLocation villageId, long gameTime) {
        // Trade reputation is now fully data-driven and disabled by default.
        applyHookToVillage(player, villageId.getPath(), HOOK_TRADE_COMPLETED, Map.of());
    }

    public static void onVillagerSleepTradeAttempt(ServerPlayer player, Villager villager) {
        if (!VillageDetector.isPartOfVillage(villager)) {
            return;
        }
        String villageId = VillageDetector.getVillageId(villager);
        if (villageId == null || villageId.isBlank()) {
            return;
        }

        applyHookToVillage(player, villageId, HOOK_VILLAGER_SLEEP_TRADE_ATTEMPT, Map.of());
        VillageWorkEffects.playAngry(villager);
    }

    public static void onPlayerRaidVictory(ServerPlayer player, ResourceLocation villageId, long gameTime) {
        Map<String, Double> context = new HashMap<>();
        context.put("raid_waves", 1.0);
        applyHookToVillage(player, villageId.getPath(), HOOK_RAID_VICTORY, context);
        HeroOfVillageTracker.getInstance().applyHeroBuff(player.getUUID(), villageId, gameTime);
    }

    private static void applyHookToVillage(ServerPlayer player, String villageIdPath, String hook, Map<String, Double> context) {
        if (villageIdPath == null || villageIdPath.isBlank()) {
            return;
        }

        ResourceLocation villageId = ResourceLocation.fromNamespaceAndPath("vwam", villageIdPath);
        VillageManager manager = RegistryHandler.getVillageManager();
        VillageManager.Village village = manager.getVillage(villageId).orElse(null);
        if (village == null) {
            LOGGER.debug("Skipping reputation hook '{}' - village {} not initialized", hook, villageIdPath);
            return;
        }

        var triggerConfig = RegistryHandler.getInstance().getReputationTriggerConfig();
        List<ReputationTriggerRule> rules = triggerConfig.getRulesForHook(hook);
        if (rules.isEmpty()) {
            LOGGER.debug("No reputation rules configured for hook '{}'", hook);
            return;
        }

        for (ReputationTriggerRule rule : rules) {
            if (!rule.enabled()) {
                continue;
            }

            float delta = rule.resolveChange(context);
            if (delta == 0.0f) {
                continue;
            }

            float before = village.getReputation().getReputation(player.getUUID());
            village.getReputation().addReputation(player.getUUID(), delta);
            float after = village.getReputation().getReputation(player.getUUID());

            LOGGER.debug("Applied reputation rule '{}' (hook='{}') for player {} in village {}: delta={}, before={}, after={}, context={}",
                    rule.id(), hook, player.getName().getString(), villageIdPath, delta, before, after, context);
        }
    }

    private static int detectRaidWaves(ServerLevel level, BlockPos pos) {
        try {
            Object raid = level.getRaidAt(pos);
            if (raid == null) {
                return 1;
            }

            for (String methodName : List.of("getGroupsSpawned", "getNumGroups", "getTotalRaidersAlive")) {
                try {
                    Method m = raid.getClass().getMethod(methodName);
                    Object value = m.invoke(raid);
                    if (value instanceof Integer i && i > 0) {
                        return i;
                    }
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            LOGGER.debug("Failed to detect raid wave count, defaulting to 1", e);
        }
        return 1;
    }

    public static boolean shouldVillagerFlee(Villager villager, ServerPlayer player) {
        if (!VillageDetector.isPartOfVillage(villager)) {
            return false;
        }

        String villageIdStr = VillageDetector.getVillageId(villager);
        ResourceLocation villageId = ResourceLocation.fromNamespaceAndPath("vwam", villageIdStr);

        VillageManager villageManager = RegistryHandler.getVillageManager();
        var villageOpt = villageManager.getVillage(villageId);

        if (villageOpt.isEmpty()) {
            return false;
        }

        VillageManager.Village village = villageOpt.get();
        VillageReputation reputation = village.getReputation();

        return reputation.shouldVillagerFlee(player.getUUID());
    }

    public static boolean shouldGolemAttack(ServerPlayer player, ResourceLocation villageId) {
        VillageManager villageManager = RegistryHandler.getVillageManager();
        var villageOpt = villageManager.getVillage(villageId);

        if (villageOpt.isEmpty()) {
            return false;
        }

        VillageManager.Village village = villageOpt.get();
        VillageReputation reputation = village.getReputation();

        return reputation.shouldGolemAttack(player.getUUID());
    }

    public static String getReputationInfo(ServerPlayer player, ResourceLocation villageId) {
        VillageManager villageManager = RegistryHandler.getVillageManager();
        var villageOpt = villageManager.getVillage(villageId);

        if (villageOpt.isEmpty()) {
            return "No village data";
        }

        VillageManager.Village village = villageOpt.get();
        VillageReputation reputation = village.getReputation();
        float rep = reputation.getReputation(player.getUUID());

        String status = "HOSTILE";
        if (reputation.isFriendly(player.getUUID())) {
            status = "FRIENDLY";
        } else if (rep >= -0.5f) {
            status = "NEUTRAL";
        }

        float discount = 1.0f - reputation.getTradeDiscountMultiplier(player.getUUID(), 0.1f);

        return String.format("Village: %s | Reputation: %.2f | Status: %s | Trade Discount: %.0f%%", villageId, rep, status, discount * 100);
    }
}
