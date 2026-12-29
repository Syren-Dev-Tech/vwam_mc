package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import tech.syren_dev.mod.vwam.villager.RomanNumerals;

import java.util.ArrayList;
import java.util.List;

public class VillagerLevelRanksConfig {
    public static final int MIN_RANK_COUNT = 5;

    private static final List<String> DEFAULT_RANKS = List.of(
            "Novice",
            "Apprentice",
            "Journeyman",
            "Expert",
            "Master"
    );

    private final List<String> levelRanks;

    public VillagerLevelRanksConfig(List<String> levelRanks) {
        this.levelRanks = List.copyOf(levelRanks);
    }

    public static VillagerLevelRanksConfig defaultConfig() {
        return new VillagerLevelRanksConfig(DEFAULT_RANKS);
    }

    public static VillagerLevelRanksConfig fromJson(JsonElement root) {
        if (root == null || root.isJsonNull()) {
            return defaultConfig();
        }

        JsonArray ranksArray = null;
        if (root.isJsonArray()) {
            ranksArray = root.getAsJsonArray();
        } else if (root.isJsonObject()) {
            JsonObject obj = root.getAsJsonObject();
            if (obj.has(DataKeys.VillagerLevelRanksFile.LEVEL_RANKS) && obj.get(DataKeys.VillagerLevelRanksFile.LEVEL_RANKS).isJsonArray()) {
                ranksArray = obj.getAsJsonArray(DataKeys.VillagerLevelRanksFile.LEVEL_RANKS);
            }
        }

        if (ranksArray == null) {
            return defaultConfig();
        }

        List<String> ranks = new ArrayList<>();
        for (JsonElement element : ranksArray) {
            if (!element.isJsonPrimitive()) {
                continue;
            }
            String value = element.getAsString();
            if (!value.isBlank()) {
                ranks.add(value.trim());
            }
        }

        if (ranks.size() < MIN_RANK_COUNT) {
            return defaultConfig();
        }

        return new VillagerLevelRanksConfig(ranks);
    }

    public String getRankName(int level) {
        if (level <= 0) {
            return "Unknown (Level " + level + ")";
        }
        if (level <= levelRanks.size()) {
            return levelRanks.get(level - 1);
        }
        return "Tier " + RomanNumerals.toRoman(level);
    }

    public int getRankCount() {
        return levelRanks.size();
    }

    public List<String> getRanks() {
        return levelRanks;
    }
}
