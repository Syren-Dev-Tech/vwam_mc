package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ProfessionWorkScheduleConfig {
    public record WorkAction(
            String id,
            String type,
            String item,
            int amount,
            int intervalTicks,
            int minLevel,
            int maxLevel,
            Integer windowStart,
            Integer windowEnd,
            int amountPerLevel,
            int intervalReductionTicksPerLevel,
            boolean applyWorkshopQuality,
            int minIntervalTicks
    ) {
        public boolean inWindow(long dayTime) {
            if (windowStart == null || windowEnd == null) {
                return true;
            }
            if (windowStart <= windowEnd) {
                return dayTime >= windowStart && dayTime < windowEnd;
            }
            return dayTime >= windowStart || dayTime < windowEnd;
        }

        public int effectiveAmount(int villagerLevel, float workshopQualityMultiplier) {
            int levelBonus = Math.max(0, villagerLevel - minLevel) * Math.max(0, amountPerLevel);
            float quality = applyWorkshopQuality ? Math.max(0.1f, workshopQualityMultiplier) : 1.0f;
            return Math.max(1, Math.round((amount + levelBonus) * quality));
        }

        public int effectiveIntervalTicks(int villagerLevel, float workshopQualityMultiplier) {
            int levelReduction = Math.max(0, villagerLevel - minLevel) * Math.max(0, intervalReductionTicksPerLevel);
            int base = Math.max(1, intervalTicks - levelReduction);

            if (!applyWorkshopQuality) {
                return Math.max(minIntervalTicks, base);
            }

            // Higher quality -> faster production (shorter interval).
            float quality = Math.max(0.1f, workshopQualityMultiplier);
            int qualityAdjusted = Math.max(1, Math.round(base / quality));
            return Math.max(minIntervalTicks, qualityAdjusted);
        }
    }

    private final List<WorkAction> defaultActions;
    private final Map<String, List<WorkAction>> byProfession;

    public ProfessionWorkScheduleConfig(List<WorkAction> defaultActions, Map<String, List<WorkAction>> byProfession) {
        this.defaultActions = defaultActions;
        this.byProfession = byProfession;
    }

    public static ProfessionWorkScheduleConfig defaults() {
        List<WorkAction> defs = List.of();
        Map<String, List<WorkAction>> map = new HashMap<>();
        map.put("minecraft:farmer", List.of(
                new WorkAction("farmer_harvest_wheat", "harvest_crop", "minecraft:wheat", 2, 600, 1, 5, null, null, 0, 0, true, 100)
        ));
        return new ProfessionWorkScheduleConfig(defs, map);
    }

    public static ProfessionWorkScheduleConfig fromJson(JsonObject json) {
        if (json == null) {
            return defaults();
        }

        List<WorkAction> defaultActions = parseActions(json.getAsJsonArray(DataKeys.ProfessionWorkScheduleFile.DEFAULT_ACTIONS));
        Map<String, List<WorkAction>> byProfession = new HashMap<>();

        if (json.has(DataKeys.ProfessionWorkScheduleFile.PROFESSIONS) && json.get(DataKeys.ProfessionWorkScheduleFile.PROFESSIONS).isJsonObject()) {
            JsonObject obj = json.getAsJsonObject(DataKeys.ProfessionWorkScheduleFile.PROFESSIONS);
            for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                if (e.getValue().isJsonArray()) {
                    byProfession.put(e.getKey(), parseActions(e.getValue().getAsJsonArray()));
                }
            }
        }

        if (byProfession.isEmpty() && defaultActions.isEmpty()) {
            return defaults();
        }

        return new ProfessionWorkScheduleConfig(defaultActions, byProfession);
    }

    private static List<WorkAction> parseActions(JsonArray arr) {
        List<WorkAction> out = new ArrayList<>();
        if (arr == null) {
            return out;
        }

        for (int i = 0; i < arr.size(); i++) {
            if (!arr.get(i).isJsonObject()) {
                continue;
            }
            JsonObject obj = arr.get(i).getAsJsonObject();
            String id = obj.has(DataKeys.ProfessionWorkScheduleFile.ID) ? obj.get(DataKeys.ProfessionWorkScheduleFile.ID).getAsString() : "action_" + i;
            String type = obj.has(DataKeys.ProfessionWorkScheduleFile.TYPE) ? obj.get(DataKeys.ProfessionWorkScheduleFile.TYPE).getAsString() : "produce_item";
            String item = obj.has(DataKeys.ProfessionWorkScheduleFile.ITEM) ? obj.get(DataKeys.ProfessionWorkScheduleFile.ITEM).getAsString() : "minecraft:wheat";
            int amount = obj.has(DataKeys.ProfessionWorkScheduleFile.AMOUNT) ? Math.max(1, obj.get(DataKeys.ProfessionWorkScheduleFile.AMOUNT).getAsInt()) : 1;
            int interval = obj.has(DataKeys.ProfessionWorkScheduleFile.INTERVAL_TICKS) ? Math.max(1, obj.get(DataKeys.ProfessionWorkScheduleFile.INTERVAL_TICKS).getAsInt()) : 600;
            int minLevel = obj.has(DataKeys.ProfessionWorkScheduleFile.MIN_LEVEL) ? Math.max(1, obj.get(DataKeys.ProfessionWorkScheduleFile.MIN_LEVEL).getAsInt()) : 1;
            int maxLevel = obj.has(DataKeys.ProfessionWorkScheduleFile.MAX_LEVEL) ? Math.max(minLevel, obj.get(DataKeys.ProfessionWorkScheduleFile.MAX_LEVEL).getAsInt()) : 5;
            Integer start = obj.has(DataKeys.ProfessionWorkScheduleFile.WORK_WINDOW_START) ? obj.get(DataKeys.ProfessionWorkScheduleFile.WORK_WINDOW_START).getAsInt() : null;
            Integer end = obj.has(DataKeys.ProfessionWorkScheduleFile.WORK_WINDOW_END) ? obj.get(DataKeys.ProfessionWorkScheduleFile.WORK_WINDOW_END).getAsInt() : null;
            int amountPerLevel = obj.has(DataKeys.ProfessionWorkScheduleFile.AMOUNT_PER_LEVEL) ? obj.get(DataKeys.ProfessionWorkScheduleFile.AMOUNT_PER_LEVEL).getAsInt() : 0;
            int intervalReductionPerLevel = obj.has(DataKeys.ProfessionWorkScheduleFile.INTERVAL_REDUCTION_TICKS_PER_LEVEL)
                ? Math.max(0, obj.get(DataKeys.ProfessionWorkScheduleFile.INTERVAL_REDUCTION_TICKS_PER_LEVEL).getAsInt())
                : 0;
            boolean applyWorkshopQuality = !obj.has(DataKeys.ProfessionWorkScheduleFile.APPLY_WORKSHOP_QUALITY)
                || obj.get(DataKeys.ProfessionWorkScheduleFile.APPLY_WORKSHOP_QUALITY).getAsBoolean();
            int minIntervalTicks = obj.has(DataKeys.ProfessionWorkScheduleFile.MIN_INTERVAL_TICKS)
                ? Math.max(1, obj.get(DataKeys.ProfessionWorkScheduleFile.MIN_INTERVAL_TICKS).getAsInt())
                : 20;

            out.add(new WorkAction(id, type, item, amount, interval, minLevel, maxLevel, start, end, amountPerLevel, intervalReductionPerLevel, applyWorkshopQuality, minIntervalTicks));
        }

        return out;
    }

    public List<WorkAction> getActions(String professionId) {
        List<WorkAction> actions = byProfession.get(professionId);
        if (actions == null || actions.isEmpty()) {
            return defaultActions;
        }
        return actions;
    }
}
