package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

/**
 * Represents a custom workstation defined via data pack.
 */
public class CustomWorkstation {
    private final ResourceLocation id;
    private final ResourceLocation blockId;
    private final String displayName;
    private final boolean isPointOfInterest;

    public CustomWorkstation(ResourceLocation id, ResourceLocation blockId, String displayName, boolean isPointOfInterest) {
        this.id = id;
        this.blockId = blockId;
        this.displayName = displayName;
        this.isPointOfInterest = isPointOfInterest;
    }

    /**
     * Deserialize from JSON object
     */
    public static CustomWorkstation fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation blockId = ResourceLocation.parse(json.get(DataKeys.WorkstationFile.BLOCK).getAsString());
        String displayName = json.has(DataKeys.WorkstationFile.DISPLAY_NAME) ? json.get(DataKeys.WorkstationFile.DISPLAY_NAME).getAsString() : id.getPath();
        boolean isPointOfInterest = !json.has(DataKeys.WorkstationFile.IS_POI) || json.get(DataKeys.WorkstationFile.IS_POI).getAsBoolean();

        return new CustomWorkstation(id, blockId, displayName, isPointOfInterest);
    }

    public ResourceLocation getId() {
        return id;
    }

    public ResourceLocation getBlockId() {
        return blockId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isPointOfInterest() {
        return isPointOfInterest;
    }
}
