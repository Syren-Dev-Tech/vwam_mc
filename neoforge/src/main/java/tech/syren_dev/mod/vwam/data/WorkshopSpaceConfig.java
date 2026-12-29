package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.HashSet;
import java.util.Set;

public class WorkshopSpaceConfig {
    private final Set<String> bypassBlocks;

    public WorkshopSpaceConfig(Set<String> bypassBlocks) {
        this.bypassBlocks = bypassBlocks;
    }

    public static WorkshopSpaceConfig defaultConfig() {
        Set<String> ids = new HashSet<>();
        ids.add("minecraft:wheat");
        ids.add("minecraft:carrots");
        ids.add("minecraft:potatoes");
        ids.add("minecraft:beetroots");
        ids.add("minecraft:torch");
        ids.add("minecraft:wall_torch");
        ids.add("minecraft:soul_torch");
        ids.add("minecraft:soul_wall_torch");
        ids.add("minecraft:redstone_torch");
        ids.add("minecraft:redstone_wall_torch");
        return new WorkshopSpaceConfig(ids);
    }

    public static WorkshopSpaceConfig fromJson(JsonObject json) {
        Set<String> ids = new HashSet<>();
        if (json.has(DataKeys.WorkshopSpaceFile.FREE_SPACE_BYPASS_BLOCKS) && json.get(DataKeys.WorkshopSpaceFile.FREE_SPACE_BYPASS_BLOCKS).isJsonArray()) {
            JsonArray arr = json.getAsJsonArray(DataKeys.WorkshopSpaceFile.FREE_SPACE_BYPASS_BLOCKS);
            for (int i = 0; i < arr.size(); i++) {
                try {
                    ids.add(ResourceLocation.parse(arr.get(i).getAsString()).toString());
                } catch (Exception ignored) {
                    // Ignored
                }
            }
        }

        if (ids.isEmpty()) {
            return defaultConfig();
        }
        return new WorkshopSpaceConfig(ids);
    }

    public boolean isBypassBlock(Block block) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        return id != null && bypassBlocks.contains(id.toString());
    }

    public Set<String> getBypassBlocks() {
        return Set.copyOf(bypassBlocks);
    }
}
