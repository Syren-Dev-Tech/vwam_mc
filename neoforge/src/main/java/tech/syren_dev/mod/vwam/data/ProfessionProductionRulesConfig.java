package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.*;

/**
 * Datapack-configurable production environment rules by profession.
 */
public class ProfessionProductionRulesConfig {

    public static class WaterRequirement {
        public final int sizeX;
        public final int sizeZ;
        public final int depth;
        public final int minWaterBlocks;

        public WaterRequirement(int sizeX, int sizeZ, int depth, int minWaterBlocks) {
            this.sizeX = sizeX;
            this.sizeZ = sizeZ;
            this.depth = depth;
            this.minWaterBlocks = minWaterBlocks;
        }
    }

    public static class Rule {
        public final String expectedWorkstation;
        public final int scanRadius;

        public final Set<String> cropBlocks;
        public final int minNearbyCrops;

        public final Map<String, Integer> requiredEntities;
        public final WaterRequirement waterRequirement;

        // Per-output overrides/requirements
        public final Map<String, String> outputRequiredEntity;
        public final Map<String, String> outputSeedItem;

        public Rule(
                String expectedWorkstation,
                int scanRadius,
                Set<String> cropBlocks,
                int minNearbyCrops,
                Map<String, Integer> requiredEntities,
                WaterRequirement waterRequirement,
                Map<String, String> outputRequiredEntity,
                Map<String, String> outputSeedItem
        ) {
            this.expectedWorkstation = expectedWorkstation;
            this.scanRadius = scanRadius;
            this.cropBlocks = cropBlocks;
            this.minNearbyCrops = minNearbyCrops;
            this.requiredEntities = requiredEntities;
            this.waterRequirement = waterRequirement;
            this.outputRequiredEntity = outputRequiredEntity;
            this.outputSeedItem = outputSeedItem;
        }
    }

    private final Map<String, Rule> byProfession;

    public ProfessionProductionRulesConfig(Map<String, Rule> byProfession) {
        this.byProfession = byProfession;
    }

    public static ProfessionProductionRulesConfig defaults() {
        Map<String, Rule> map = new HashMap<>();

        map.put("minecraft:farmer", new Rule(
                "minecraft:composter",
                16,
                Set.of("minecraft:wheat", "minecraft:carrots", "minecraft:potatoes", "minecraft:beetroots"),
                8,
                Map.of(),
                null,
                Map.of(),
                Map.of(
                        "minecraft:wheat", "minecraft:wheat_seeds",
                        "minecraft:carrots", "minecraft:carrot",
                        "minecraft:potatoes", "minecraft:potato",
                        "minecraft:beetroot", "minecraft:beetroot_seeds"
                )
        ));

        map.put("minecraft:butcher", new Rule(
                "minecraft:smoker",
                16,
                Set.of(),
                0,
                Map.of(),
                null,
                Map.of(
                        "minecraft:beef", "minecraft:cow",
                        "minecraft:porkchop", "minecraft:pig",
                        "minecraft:chicken", "minecraft:chicken",
                        "minecraft:mutton", "minecraft:sheep",
                        "minecraft:rabbit", "minecraft:rabbit"
                ),
                Map.of()
        ));

        map.put("minecraft:fisherman", new Rule(
                "minecraft:barrel",
                16,
                Set.of(),
                0,
                Map.of(),
                new WaterRequirement(5, 5, 3, 25),
                Map.of(),
                Map.of()
        ));

        return new ProfessionProductionRulesConfig(map);
    }

    public static ProfessionProductionRulesConfig fromJson(JsonObject root) {
        if (root == null || !root.has(DataKeys.ProfessionProductionRulesFile.PROFESSIONS) || !root.get(DataKeys.ProfessionProductionRulesFile.PROFESSIONS).isJsonObject()) {
            return defaults();
        }

        Map<String, Rule> map = new HashMap<>();
        JsonObject professions = root.getAsJsonObject(DataKeys.ProfessionProductionRulesFile.PROFESSIONS);

        for (Map.Entry<String, JsonElement> entry : professions.entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            JsonObject obj = entry.getValue().getAsJsonObject();

            String expectedWorkstation = obj.has(DataKeys.ProfessionProductionRulesFile.EXPECTED_WORKSTATION) ? obj.get(DataKeys.ProfessionProductionRulesFile.EXPECTED_WORKSTATION).getAsString() : "";
            int scanRadius = obj.has(DataKeys.ProfessionProductionRulesFile.SCAN_RADIUS) ? Math.max(1, obj.get(DataKeys.ProfessionProductionRulesFile.SCAN_RADIUS).getAsInt()) : 16;

            Set<String> cropBlocks = new HashSet<>();
            int minNearbyCrops = obj.has(DataKeys.ProfessionProductionRulesFile.MIN_NEARBY_CROPS) ? Math.max(0, obj.get(DataKeys.ProfessionProductionRulesFile.MIN_NEARBY_CROPS).getAsInt()) : 0;
            if (obj.has(DataKeys.ProfessionProductionRulesFile.NEARBY_CROP_BLOCKS) && obj.get(DataKeys.ProfessionProductionRulesFile.NEARBY_CROP_BLOCKS).isJsonArray()) {
                obj.getAsJsonArray(DataKeys.ProfessionProductionRulesFile.NEARBY_CROP_BLOCKS).forEach(e -> cropBlocks.add(e.getAsString()));
            }

            Map<String, Integer> requiredEntities = new HashMap<>();
            if (obj.has(DataKeys.ProfessionProductionRulesFile.REQUIRED_ENTITIES) && obj.get(DataKeys.ProfessionProductionRulesFile.REQUIRED_ENTITIES).isJsonObject()) {
                JsonObject re = obj.getAsJsonObject(DataKeys.ProfessionProductionRulesFile.REQUIRED_ENTITIES);
                for (String key : re.keySet()) {
                    requiredEntities.put(key, Math.max(1, re.get(key).getAsInt()));
                }
            }

            WaterRequirement water = null;
            if (obj.has(DataKeys.ProfessionProductionRulesFile.WATER_REQUIREMENT) && obj.get(DataKeys.ProfessionProductionRulesFile.WATER_REQUIREMENT).isJsonObject()) {
                JsonObject wr = obj.getAsJsonObject(DataKeys.ProfessionProductionRulesFile.WATER_REQUIREMENT);
                water = new WaterRequirement(
                        wr.has(DataKeys.ProfessionProductionRulesFile.SIZE_X) ? Math.max(1, wr.get(DataKeys.ProfessionProductionRulesFile.SIZE_X).getAsInt()) : 5,
                        wr.has(DataKeys.ProfessionProductionRulesFile.SIZE_Z) ? Math.max(1, wr.get(DataKeys.ProfessionProductionRulesFile.SIZE_Z).getAsInt()) : 5,
                        wr.has(DataKeys.ProfessionProductionRulesFile.DEPTH) ? Math.max(1, wr.get(DataKeys.ProfessionProductionRulesFile.DEPTH).getAsInt()) : 3,
                        wr.has(DataKeys.ProfessionProductionRulesFile.MIN_WATER_BLOCKS) ? Math.max(1, wr.get(DataKeys.ProfessionProductionRulesFile.MIN_WATER_BLOCKS).getAsInt()) : 25
                );
            }

            Map<String, String> outputRequiredEntity = new HashMap<>();
            if (obj.has(DataKeys.ProfessionProductionRulesFile.OUTPUT_REQUIRED_ENTITY) && obj.get(DataKeys.ProfessionProductionRulesFile.OUTPUT_REQUIRED_ENTITY).isJsonObject()) {
                JsonObject ore = obj.getAsJsonObject(DataKeys.ProfessionProductionRulesFile.OUTPUT_REQUIRED_ENTITY);
                for (String key : ore.keySet()) {
                    outputRequiredEntity.put(key, ore.get(key).getAsString());
                }
            }

            Map<String, String> outputSeedItem = new HashMap<>();
            if (obj.has(DataKeys.ProfessionProductionRulesFile.OUTPUT_SEED_ITEM) && obj.get(DataKeys.ProfessionProductionRulesFile.OUTPUT_SEED_ITEM).isJsonObject()) {
                JsonObject osi = obj.getAsJsonObject(DataKeys.ProfessionProductionRulesFile.OUTPUT_SEED_ITEM);
                for (String key : osi.keySet()) {
                    outputSeedItem.put(key, osi.get(key).getAsString());
                }
            }

            map.put(entry.getKey(), new Rule(
                    expectedWorkstation,
                    scanRadius,
                    cropBlocks,
                    minNearbyCrops,
                    requiredEntities,
                    water,
                    outputRequiredEntity,
                    outputSeedItem
            ));
        }

        if (map.isEmpty()) {
            return defaults();
        }
        return new ProfessionProductionRulesConfig(map);
    }

    public Rule getRule(String professionId) {
        return byProfession.get(professionId);
    }

    public String getExpectedWorkstation(String professionId) {
        Rule rule = byProfession.get(professionId);
        return rule != null ? rule.expectedWorkstation : "";
    }
}
