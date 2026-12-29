package tech.syren_dev.mod.vwam.village;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import tech.syren_dev.mod.vwam.data.RegistryHandler;

public final class VillageEntityRules {
    private VillageEntityRules() {}

    public static boolean isVillageVillager(Entity entity) {
        var cfg = RegistryHandler.getInstance().getVillageEntityConfig();
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (id == null) {
            return false;
        }
        if (cfg != null && cfg.isAllowed(id)) {
            return true;
        }
        if (RegistryHandler.getInstance().getMerchantIntegrationConfig().get(id.toString()) != null) {
            return true;
        }

        // Generic merchant compatibility: entities exposing getOffers() are considered merchant-capable.
        try {
            entity.getClass().getMethod("getOffers");
            return true;
        } catch (Exception ignored) {
        }

        return false;
    }
}
