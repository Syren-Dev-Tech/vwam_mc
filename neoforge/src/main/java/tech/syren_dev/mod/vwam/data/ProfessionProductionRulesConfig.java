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
        if (root == null || !root.has("professions") || !root.get("professions").isJsonObject()) {
            return defaults();
        }

        Map<String, Rule> map = new HashMap<>();
        JsonObject professions = root.getAsJsonObject("professions");

        for (Map.Entry<String, JsonElement> entry : professions.entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            JsonObject obj = entry.getValue().getAsJsonObject();

            String expectedWorkstation = obj.has("expected_workstation") ? obj.get("expected_workstation").getAsString() : "";
            int scanRadius = obj.has("scan_radius") ? Math.max(1, obj.get("scan_radius").getAsInt()) : 16;

            Set<String> cropBlocks = new HashSet<>();
            int minNearbyCrops = obj.has("min_nearby_crops") ? Math.max(0, obj.get("min_nearby_crops").getAsInt()) : 0;
            if (obj.has("nearby_crop_blocks") && obj.get("nearby_crop_blocks").isJsonArray()) {
                obj.getAsJsonArray("nearby_crop_blocks").forEach(e -> cropBlocks.add(e.getAsString()));
            }

            Map<String, Integer> requiredEntities = new HashMap<>();
            if (obj.has("required_entities") && obj.get("required_entities").isJsonObject()) {
                JsonObject re = obj.getAsJsonObject("required_entities");
                for (String key : re.keySet()) {
                    requiredEntities.put(key, Math.max(1, re.get(key).getAsInt()));
                }
            }

            WaterRequirement water = null;
            if (obj.has("water_requirement") && obj.get("water_requirement").isJsonObject()) {
                JsonObject wr = obj.getAsJsonObject("water_requirement");
                water = new WaterRequirement(
                        wr.has("size_x") ? Math.max(1, wr.get("size_x").getAsInt()) : 5,
                        wr.has("size_z") ? Math.max(1, wr.get("size_z").getAsInt()) : 5,
                        wr.has("depth") ? Math.max(1, wr.get("depth").getAsInt()) : 3,
                        wr.has("min_water_blocks") ? Math.max(1, wr.get("min_water_blocks").getAsInt()) : 25
                );
            }

            Map<String, String> outputRequiredEntity = new HashMap<>();
            if (obj.has("output_required_entity") && obj.get("output_required_entity").isJsonObject()) {
                JsonObject ore = obj.getAsJsonObject("output_required_entity");
                for (String key : ore.keySet()) {
                    outputRequiredEntity.put(key, ore.get(key).getAsString());
                }
            }

            Map<String, String> outputSeedItem = new HashMap<>();
            if (obj.has("output_seed_item") && obj.get("output_seed_item").isJsonObject()) {
                JsonObject osi = obj.getAsJsonObject("output_seed_item");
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
