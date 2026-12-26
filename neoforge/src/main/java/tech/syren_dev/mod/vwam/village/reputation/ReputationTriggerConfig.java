package tech.syren_dev.mod.vwam.village.reputation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

        if (root == null || !root.has("rules") || !root.get("rules").isJsonArray()) {
            LOGGER.debug("No reputation trigger rules found, using defaults");
            return defaultConfig();
        }

        JsonArray rules = root.getAsJsonArray("rules");
        for (JsonElement element : rules) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();

            String id = obj.has("id") ? obj.get("id").getAsString() : "rule_" + cfg.rulesByHook.size();
            String hook = obj.has("hook") ? obj.get("hook").getAsString() : "";
            float change = obj.has("reputation_change") ? obj.get("reputation_change").getAsFloat() : 0.0f;
            float multiplier = obj.has("multiplier") ? obj.get("multiplier").getAsFloat() : 1.0f;
            String multiplierContext = obj.has("multiplier_context") ? obj.get("multiplier_context").getAsString() : null;
            boolean enabled = !obj.has("enabled") || obj.get("enabled").getAsBoolean();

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
