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
            Integer windowEnd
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
                new WorkAction("farmer_harvest_wheat", "harvest_crop", "minecraft:wheat", 2, 600, 1, 5, null, null)
        ));
        return new ProfessionWorkScheduleConfig(defs, map);
    }

    public static ProfessionWorkScheduleConfig fromJson(JsonObject json) {
        if (json == null) {
            return defaults();
        }

        List<WorkAction> defaultActions = parseActions(json.getAsJsonArray("default_actions"));
        Map<String, List<WorkAction>> byProfession = new HashMap<>();

        if (json.has("professions") && json.get("professions").isJsonObject()) {
            JsonObject obj = json.getAsJsonObject("professions");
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
            String id = obj.has("id") ? obj.get("id").getAsString() : "action_" + i;
            String type = obj.has("type") ? obj.get("type").getAsString() : "produce_item";
            String item = obj.has("item") ? obj.get("item").getAsString() : "minecraft:wheat";
            int amount = obj.has("amount") ? Math.max(1, obj.get("amount").getAsInt()) : 1;
            int interval = obj.has("interval_ticks") ? Math.max(1, obj.get("interval_ticks").getAsInt()) : 600;
            int minLevel = obj.has("min_level") ? Math.max(1, obj.get("min_level").getAsInt()) : 1;
            int maxLevel = obj.has("max_level") ? Math.max(minLevel, obj.get("max_level").getAsInt()) : 5;
            Integer start = obj.has("work_window_start") ? obj.get("work_window_start").getAsInt() : null;
            Integer end = obj.has("work_window_end") ? obj.get("work_window_end").getAsInt() : null;

            out.add(new WorkAction(id, type, item, amount, interval, minLevel, maxLevel, start, end));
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
