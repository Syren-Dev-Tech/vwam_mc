package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class MerchantIntegrationConfig {
    public record MerchantProfile(String entityId, String profilePrefix, String professionId, boolean useLiveOffers) {
    }

    private final Map<String, MerchantProfile> byEntity;

    public MerchantIntegrationConfig(Map<String, MerchantProfile> byEntity) {
        this.byEntity = byEntity;
    }

    public static MerchantIntegrationConfig defaults() {
        return new MerchantIntegrationConfig(new HashMap<>());
    }

    public static MerchantIntegrationConfig fromJson(JsonObject root) {
        if (!isValidMerchantsArray(root)) {
            return defaults();
        }

        Map<String, MerchantProfile> map = new HashMap<>();
        JsonArray merchants = root.getAsJsonArray(DataKeys.MerchantIntegrationsFile.MERCHANTS);
        for (JsonElement element : merchants) {
            if (element.isJsonObject()) {
                MerchantProfile profile = parseMerchantProfile(element.getAsJsonObject());
                if (profile != null) {
                    map.put(profile.entityId(), profile);
                }
            }
        }

        return map.isEmpty() ? defaults() : new MerchantIntegrationConfig(map);
    }

    private static boolean isValidMerchantsArray(JsonObject root) {
        return root != null && root.has(DataKeys.MerchantIntegrationsFile.MERCHANTS) && root.get(DataKeys.MerchantIntegrationsFile.MERCHANTS).isJsonArray();
    }

    private static MerchantProfile parseMerchantProfile(JsonObject obj) {
        String entity = getStringOrDefault(obj, DataKeys.MerchantIntegrationsFile.ENTITY, "");
        if (entity.isBlank()) {
            return null;
        }

        String prefix = getStringOrDefault(obj, DataKeys.MerchantIntegrationsFile.PROFILE_PREFIX, "vwam:modded/" + entity.replace(':', '_'));
        String professionId = getStringOrDefault(obj, DataKeys.MerchantIntegrationsFile.PROFESSION_ID, null);
        boolean live = !obj.has(DataKeys.MerchantIntegrationsFile.USE_LIVE_OFFERS) || obj.get(DataKeys.MerchantIntegrationsFile.USE_LIVE_OFFERS).getAsBoolean();

        return new MerchantProfile(entity, prefix, professionId, live);
    }

    private static String getStringOrDefault(JsonObject obj, String key, String defaultValue) {
        return obj.has(key) ? obj.get(key).getAsString() : defaultValue;
    }

    public MerchantProfile get(String entityId) {
        return byEntity.get(entityId);
    }

    public Map<String, MerchantProfile> asMap() {
        return Collections.unmodifiableMap(byEntity);
    }
}
