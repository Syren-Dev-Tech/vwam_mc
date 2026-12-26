package tech.syren_dev.mod.vwam.services;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import static org.junit.Assert.*;

public class ServiceConfigurationTest {
    @Test public void everyPlannedProfessionHasExecutableServicesAndCorrectCooldowns() throws Exception {
        Map<String, Map<String, Integer>> expected = Map.of(
            "armorer", Map.of("armor_repair", 24), "fletcher", Map.of("bow_repair", 24),
            "toolsmith", Map.of("tool_repair", 24), "weaponsmith", Map.of("weapon_repair", 24),
            "cleric", Map.of("healing", 12, "remove_effects", 24),
            "fisherman", Map.of("fishing", 48), "librarian", Map.of("book_exchange", 72));
        for (var entry : expected.entrySet()) {
            try (var stream = getClass().getResourceAsStream("/data/vwam/professions/" + entry.getKey() + ".json")) {
                assertNotNull(stream);
                var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                var profession = ProfessionTrade.fromJson(ResourceLocation.fromNamespaceAndPath("vwam", entry.getKey()), 1, json);
                assertEquals(entry.getValue().size(), profession.getServices().length);
                for (var option : profession.getServices()) {
                    assertTrue(ServiceRegistry.getInstance().hasService(option.serviceType));
                    assertEquals(entry.getValue().get(option.serviceType).intValue(), option.cooldownHours);
                    ServiceConfiguration config = ServiceConfiguration.fromJson(option.customParams);
                    boolean free = entry.getKey().equals("cleric") || entry.getKey().equals("fisherman");
                    for (int level = 1; level <= 5; level++) {
                        if (free) assertEquals(0, config.calculatePrice(level));
                        else assertTrue(config.calculatePrice(level) > 0);
                    }
                }
            }
        }
        assertFalse(ServiceRegistry.getInstance().hasService("enchanting"));
    }

    @Test public void customParametersSurviveParsing() {
        var json = JsonParser.parseString("{\"type\":\"tool_repair\",\"params\":{\"repair_amount\":75}}").getAsJsonObject();
        assertEquals(75, ServiceConfiguration.fromJson(json).getCustomParamInt("repair_amount", 50));
    }
}
