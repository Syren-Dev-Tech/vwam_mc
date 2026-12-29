package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

/**
 * Represents a custom villager profession defined via data pack.
 */
public class CustomProfession {
    private final ResourceLocation id;
    private final ResourceLocation workstationBlock;
    private final String displayName;
    private final int level;
    private final boolean enabled;

    public CustomProfession(ResourceLocation id, ResourceLocation workstationBlock, String displayName, int level, boolean enabled) {
        this.id = id;
        this.workstationBlock = workstationBlock;
        this.displayName = displayName;
        this.level = level;
        this.enabled = enabled;
    }

    /**
     * Deserialize from JSON object
     */
    public static CustomProfession fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation workstationBlock = ResourceLocation.parse(json.get(DataKeys.ProfessionFile.WORKSTATION_BLOCK).getAsString());
        String displayName = json.has(DataKeys.ProfessionFile.DISPLAY_NAME) ? json.get(DataKeys.ProfessionFile.DISPLAY_NAME).getAsString() : id.getPath();
        int level = json.has(DataKeys.ProfessionFile.LEVEL) ? json.get(DataKeys.ProfessionFile.LEVEL).getAsInt() : 1;
        boolean enabled = !json.has(DataKeys.ProfessionFile.ENABLED) || json.get(DataKeys.ProfessionFile.ENABLED).getAsBoolean();

        return new CustomProfession(id, workstationBlock, displayName, level, enabled);
    }

    public ResourceLocation getId() {
        return id;
    }

    public ResourceLocation getWorkstationBlock() {
        return workstationBlock;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getLevel() {
        return level;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
