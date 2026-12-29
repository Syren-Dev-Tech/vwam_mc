package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class VillagerNameConfig {
    private final List<String> firstNames;
    private final List<String> lastNames;
    private final List<String> suffixes;
    private final float baseSuffixChance;
    private final float inheritedSuffixChance;

    public VillagerNameConfig(List<String> firstNames, List<String> lastNames, List<String> suffixes,
                              float baseSuffixChance, float inheritedSuffixChance) {
        this.firstNames = firstNames;
        this.lastNames = lastNames;
        this.suffixes = suffixes;
        this.baseSuffixChance = baseSuffixChance;
        this.inheritedSuffixChance = inheritedSuffixChance;
    }

    public static VillagerNameConfig defaultConfig() {
        return new VillagerNameConfig(
                List.of("John", "Mary", "Elena", "Thomas", "Ava", "Noah", "Iris", "Elias"),
                List.of("Miller", "Baker", "Smith", "Cooper", "Carter", "Fletcher", "Turner"),
                List.of("II", "III", "IV", "V"),
                0.10f,
                0.55f
        );
    }

    public static VillagerNameConfig fromJson(JsonObject json) {
        List<String> first = readStringArray(json, DataKeys.VillagerNamesFile.FIRST_NAMES, defaultConfig().firstNames);
        List<String> last = readStringArray(json, DataKeys.VillagerNamesFile.LAST_NAMES, defaultConfig().lastNames);
        List<String> suffixes = readStringArray(json, DataKeys.VillagerNamesFile.SUFFIXES, defaultConfig().suffixes);

        float base = json.has(DataKeys.VillagerNamesFile.BASE_SUFFIX_CHANCE) ? json.get(DataKeys.VillagerNamesFile.BASE_SUFFIX_CHANCE).getAsFloat() : 0.10f;
        float inherited = json.has(DataKeys.VillagerNamesFile.INHERITED_SUFFIX_CHANCE) ? json.get(DataKeys.VillagerNamesFile.INHERITED_SUFFIX_CHANCE).getAsFloat() : 0.55f;

        return new VillagerNameConfig(first, last, suffixes, base, inherited);
    }

    private static List<String> readStringArray(JsonObject json, String key, List<String> fallback) {
        if (!json.has(key) || !json.get(key).isJsonArray()) {
            return new ArrayList<>(fallback);
        }
        JsonArray arr = json.getAsJsonArray(key);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < arr.size(); i++) {
            out.add(arr.get(i).getAsString());
        }
        return out.isEmpty() ? new ArrayList<>(fallback) : out;
    }

    public String randomFirstName(Random random) {
        return firstNames.get(random.nextInt(firstNames.size()));
    }

    public String randomLastName(Random random) {
        return lastNames.get(random.nextInt(lastNames.size()));
    }

    public boolean rollBaseSuffix(Random random) {
        return random.nextFloat() < baseSuffixChance;
    }

    public boolean rollInheritedSuffix(Random random) {
        return random.nextFloat() < inheritedSuffixChance;
    }

    public List<String> getSuffixes() {
        return suffixes;
    }
}
