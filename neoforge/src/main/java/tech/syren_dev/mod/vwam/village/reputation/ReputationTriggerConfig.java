package tech.syren_dev.mod.vwam.village.reputation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.data.DataKeys;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-driven trigger mapping for village reputation changes.
 */
public class ReputationTriggerConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("ReputationTriggerConfig");

    private final Map<String, List<ReputationTriggerRule>> rulesByHook = new HashMap<>();

    public static ReputationTriggerConfig defaultConfig() {
        ReputationTriggerConfig cfg = new ReputationTriggerConfig();
        cfg.addRule(new ReputationTriggerRule("villager_killed_penalty", "villager_killed_by_player", -0.30f, 1.0f, null, true));
        cfg.addRule(new ReputationTriggerRule("villager_bed_forced_penalty", "villager_forced_out_of_bed", -0.10f, 1.0f, null, true));
        cfg.addRule(new ReputationTriggerRule("sleep_trade_attempt_penalty", "villager_sleep_trade_attempt", -0.03f, 1.0f, null, true));
        cfg.addRule(new ReputationTriggerRule("raid_victory_bonus", "raid_victory", 0.05f, 1.0f, "raid_waves", true));
        return cfg;
    }

    public static ReputationTriggerConfig fromJson(JsonObject root) {
        ReputationTriggerConfig cfg = new ReputationTriggerConfig();

        if (root == null || !root.has(DataKeys.ReputationTriggersFile.RULES) || !root.get(DataKeys.ReputationTriggersFile.RULES).isJsonArray()) {
            LOGGER.debug("No reputation trigger rules found, using defaults");
            return defaultConfig();
        }

        JsonArray rules = root.getAsJsonArray(DataKeys.ReputationTriggersFile.RULES);
        for (JsonElement element : rules) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();

            String id = obj.has(DataKeys.ReputationTriggersFile.ID) ? obj.get(DataKeys.ReputationTriggersFile.ID).getAsString() : "rule_" + cfg.rulesByHook.size();
            String hook = obj.has(DataKeys.ReputationTriggersFile.HOOK) ? obj.get(DataKeys.ReputationTriggersFile.HOOK).getAsString() : "";
            float change = obj.has(DataKeys.ReputationTriggersFile.REPUTATION_CHANGE) ? obj.get(DataKeys.ReputationTriggersFile.REPUTATION_CHANGE).getAsFloat() : 0.0f;
            float multiplier = obj.has(DataKeys.ReputationTriggersFile.MULTIPLIER) ? obj.get(DataKeys.ReputationTriggersFile.MULTIPLIER).getAsFloat() : 1.0f;
            String multiplierContext = obj.has(DataKeys.ReputationTriggersFile.MULTIPLIER_CONTEXT) ? obj.get(DataKeys.ReputationTriggersFile.MULTIPLIER_CONTEXT).getAsString() : null;
            boolean enabled = !obj.has(DataKeys.ReputationTriggersFile.ENABLED) || obj.get(DataKeys.ReputationTriggersFile.ENABLED).getAsBoolean();

            if (hook.isBlank()) {
                LOGGER.warn("Skipping reputation rule '{}' with empty hook", id);
                continue;
            }

            cfg.addRule(new ReputationTriggerRule(id, hook, change, multiplier, multiplierContext, enabled));
        }

        if (cfg.rulesByHook.isEmpty()) {
            return defaultConfig();
        }
        return cfg;
    }

    public void addRule(ReputationTriggerRule rule) {
        rulesByHook.computeIfAbsent(rule.hook(), k -> new ArrayList<>()).add(rule);
    }

    public List<ReputationTriggerRule> getRulesForHook(String hook) {
        return rulesByHook.getOrDefault(hook, List.of());
    }
}
