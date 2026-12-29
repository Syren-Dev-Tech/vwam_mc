package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class MerchantIntegrationConfig {
    public record MerchantProfile(String entityId, String profilePrefix, String professionId, boolean useLiveOffers) {}

    private final Map<String, MerchantProfile> byEntity;

    public MerchantIntegrationConfig(Map<String, MerchantProfile> byEntity) {
        this.byEntity = byEntity;
    }

    public static MerchantIntegrationConfig defaults() {
        return new MerchantIntegrationConfig(new HashMap<>());
    }

    public static MerchantIntegrationConfig fromJson(JsonObject root) {
        if (root == null || !root.has(DataKeys.MerchantIntegrationsFile.MERCHANTS) || !root.get(DataKeys.MerchantIntegrationsFile.MERCHANTS).isJsonArray()) {
            return defaults();
        }

        Map<String, MerchantProfile> map = new HashMap<>();
        JsonArray merchants = root.getAsJsonArray(DataKeys.MerchantIntegrationsFile.MERCHANTS);
        for (JsonElement element : merchants) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();
            String entity = obj.has(DataKeys.MerchantIntegrationsFile.ENTITY) ? obj.get(DataKeys.MerchantIntegrationsFile.ENTITY).getAsString() : "";
            if (entity.isBlank()) {
                continue;
            }
            String prefix = obj.has(DataKeys.MerchantIntegrationsFile.PROFILE_PREFIX) ? obj.get(DataKeys.MerchantIntegrationsFile.PROFILE_PREFIX).getAsString() : "vwam:modded/" + entity.replace(':', '_');
            String professionId = obj.has(DataKeys.MerchantIntegrationsFile.PROFESSION_ID) ? obj.get(DataKeys.MerchantIntegrationsFile.PROFESSION_ID).getAsString() : null;
            boolean live = !obj.has(DataKeys.MerchantIntegrationsFile.USE_LIVE_OFFERS) || obj.get(DataKeys.MerchantIntegrationsFile.USE_LIVE_OFFERS).getAsBoolean();
            map.put(entity, new MerchantProfile(entity, prefix, professionId, live));
        }

        if (map.isEmpty()) {
            return defaults();
        }
        return new MerchantIntegrationConfig(map);
    }

    public MerchantProfile get(String entityId) {
        return byEntity.get(entityId);
    }

    public Map<String, MerchantProfile> asMap() {
        return Collections.unmodifiableMap(byEntity);
    }
}
