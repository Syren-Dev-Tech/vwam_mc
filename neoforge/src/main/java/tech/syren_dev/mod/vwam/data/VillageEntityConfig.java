package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.Set;

public class VillageEntityConfig {
    private final Set<String> villagerEntityIds;

    public VillageEntityConfig(Set<String> villagerEntityIds) {
        this.villagerEntityIds = villagerEntityIds;
    }

    public static VillageEntityConfig defaultConfig() {
        Set<String> ids = new HashSet<>();
        ids.add("minecraft:villager");
        return new VillageEntityConfig(ids);
    }

    public static VillageEntityConfig fromJson(JsonObject json) {
        Set<String> ids = new HashSet<>();
        if (json.has(DataKeys.VillageEntitiesFile.VILLAGER_ENTITIES) && json.get(DataKeys.VillageEntitiesFile.VILLAGER_ENTITIES).isJsonArray()) {
            JsonArray arr = json.getAsJsonArray(DataKeys.VillageEntitiesFile.VILLAGER_ENTITIES);
            for (int i = 0; i < arr.size(); i++) {
                try {
                    ResourceLocation id = ResourceLocation.parse(arr.get(i).getAsString());
                    ids.add(id.toString());
                } catch (Exception ignored) {
                }
            }
        }

        if (ids.isEmpty()) {
            return defaultConfig();
        }
        return new VillageEntityConfig(ids);
    }

    public boolean isAllowed(ResourceLocation entityId) {
        return villagerEntityIds.contains(entityId.toString());
    }

    public Set<String> getVillagerEntityIds() {
        return Set.copyOf(villagerEntityIds);
    }
}
