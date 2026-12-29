package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class VillageNamePartsConfig {
    public static class NameParts {
        public final List<String> prefixes;
        public final List<String> cores;
        public final List<String> suffixes;

        public NameParts(List<String> prefixes, List<String> cores, List<String> suffixes) {
            this.prefixes = prefixes;
            this.cores = cores;
            this.suffixes = suffixes;
        }
    }

    private final NameParts defaults;
    private final Map<String, NameParts> biomeParts;
    private final Map<String, NameParts> featureParts;

    public VillageNamePartsConfig(NameParts defaults, Map<String, NameParts> biomeParts, Map<String, NameParts> featureParts) {
        this.defaults = defaults;
        this.biomeParts = biomeParts;
        this.featureParts = featureParts;
    }

    public static VillageNamePartsConfig defaultConfig() {
        NameParts defaults = new NameParts(
                List.of("New", "Old", "North", "South", "East", "West", "Great"),
                List.of("Oak", "Stone", "Willow", "Maple", "Sun", "Moon", "River"),
                List.of("ton", "vale", "ford", "stead", "field", "brook")
        );
        return new VillageNamePartsConfig(defaults, new HashMap<>(), new HashMap<>());
    }

    public static VillageNamePartsConfig fromJson(JsonObject json) {
        NameParts defaults = parseNameParts(json.has(DataKeys.VillageNamePartsFile.DEFAULT) && json.get(DataKeys.VillageNamePartsFile.DEFAULT).isJsonObject()
                ? json.getAsJsonObject(DataKeys.VillageNamePartsFile.DEFAULT)
                : new JsonObject(), defaultConfig().defaults);

        Map<String, NameParts> biomes = parsePartsMap(json.getAsJsonObject(DataKeys.VillageNamePartsFile.BIOME_PARTS), defaults);
        Map<String, NameParts> features = parsePartsMap(json.getAsJsonObject(DataKeys.VillageNamePartsFile.FEATURE_PARTS), defaults);

        return new VillageNamePartsConfig(defaults, biomes, features);
    }

    private static Map<String, NameParts> parsePartsMap(JsonObject obj, NameParts fallback) {
        Map<String, NameParts> out = new HashMap<>();
        if (obj == null) {
            return out;
        }

        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (entry.getValue().isJsonObject()) {
                out.put(entry.getKey().toLowerCase(), parseNameParts(entry.getValue().getAsJsonObject(), fallback));
            }
        }
        return out;
    }

    private static NameParts parseNameParts(JsonObject obj, NameParts fallback) {
        List<String> prefixes = readList(obj, DataKeys.VillageNamePartsFile.PREFIXES, fallback.prefixes);
        List<String> cores = readList(obj, DataKeys.VillageNamePartsFile.CORES, fallback.cores);
        List<String> suffixes = readList(obj, DataKeys.VillageNamePartsFile.SUFFIXES, fallback.suffixes);
        return new NameParts(prefixes, cores, suffixes);
    }

    private static List<String> readList(JsonObject obj, String key, List<String> fallback) {
        if (obj == null || !obj.has(key) || !obj.get(key).isJsonArray()) {
            return new ArrayList<>(fallback);
        }

        JsonArray arr = obj.getAsJsonArray(key);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < arr.size(); i++) {
            out.add(arr.get(i).getAsString());
        }
        return out.isEmpty() ? new ArrayList<>(fallback) : out;
    }

    public NameParts defaults() {
        return defaults;
    }

    public Map<String, NameParts> biomeParts() {
        return biomeParts;
    }

    public Map<String, NameParts> featureParts() {
        return featureParts;
    }
}
