package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Registry for central item trading definitions. Each item can have a simple value or multiple variants for different states.
 *
 * Supports both backward-compatible simple definitions and new variant-based definitions.
 */
public class ItemRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsItems");

    private final Map<String, ItemDefinition> items = new HashMap<>();

    /**
     * Load items from the central items.json file
     */
    public void loadItems() {
        loadItems(null);
    }

    public void loadItems(ResourceManager resourceManager) {
        LOGGER.debug("Loading central item definitions...");

        try {
            String path = "data/vwam/items.json";
            InputStream stream = null;

            if (resourceManager != null) {
                var opt = resourceManager.getResource(ResourceLocation.fromNamespaceAndPath("vwam", "items.json"));
                if (opt.isPresent()) {
                    stream = opt.get().open();
                }
            }

            if (stream == null) {
                stream = getClass().getClassLoader().getResourceAsStream(path);
            }

            if (stream == null) {
                LOGGER.warn("Items registry not found at {}", path);
                return;
            }

            loadItemsFromStream(stream);
            stream.close();

            loadItemExtensions(resourceManager);

            LOGGER.debug("Successfully loaded {} items", items.size());
        } catch (Exception e) {
            LOGGER.error("Failed to load items", e);
        }
    }

    private void loadItemsFromStream(InputStream stream) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {

            JsonElement element = JsonParser.parseReader(reader);
            if (element.isJsonObject()) {
                JsonObject json = element.getAsJsonObject();

                if (json.has(DataKeys.ItemRegistryFile.ITEMS)) {
                    JsonObject itemsObj = json.getAsJsonObject(DataKeys.ItemRegistryFile.ITEMS);

                    for (String itemId : itemsObj.keySet()) {
                        JsonElement itemElement = itemsObj.get(itemId);
                        ItemDefinition itemDef = parseItemDefinition(itemId, itemElement);

                        if (itemDef != null) {
                            items.put(itemId, itemDef);
                        }
                    }

                    LOGGER.debug("  ✓ Loaded {} items from central registry", items.size());
                }
            }
        }
    }

    private void loadItemExtensions(ResourceManager resourceManager) {
        String indexPath = "data/vwam/items_extensions.json";
        try {
            InputStream indexStream = null;
            if (resourceManager != null) {
                var opt = resourceManager.getResource(ResourceLocation.fromNamespaceAndPath("vwam", "items_extensions.json"));
                if (opt.isPresent()) {
                    indexStream = opt.get().open();
                }
            }
            if (indexStream == null) {
                indexStream = getClass().getClassLoader().getResourceAsStream(indexPath);
            }
            if (indexStream == null) {
                return;
            }

            try (InputStream closeableIndex = indexStream;
                 BufferedReader reader = new BufferedReader(new InputStreamReader(closeableIndex, StandardCharsets.UTF_8))) {
                JsonElement element = JsonParser.parseReader(reader);
                if (!element.isJsonObject()) {
                    return;
                }

                JsonObject obj = element.getAsJsonObject();
                if (!obj.has(DataKeys.ItemExtensionsFile.EXTENSIONS) || !obj.get(DataKeys.ItemExtensionsFile.EXTENSIONS).isJsonArray()) {
                    return;
                }

                JsonArray extensions = obj.getAsJsonArray(DataKeys.ItemExtensionsFile.EXTENSIONS);
                for (JsonElement ext : extensions) {
                    if (!ext.isJsonPrimitive()) {
                        continue;
                    }
                    String extPath = ext.getAsString();
                    if (extPath.isBlank()) {
                        continue;
                    }

                    String fullPath = "data/vwam/" + extPath;
                    InputStream extStream = null;
                    if (resourceManager != null) {
                        var optExt = resourceManager.getResource(ResourceLocation.fromNamespaceAndPath("vwam", extPath));
                        if (optExt.isPresent()) {
                            extStream = optExt.get().open();
                        }
                    }
                    if (extStream == null) {
                        extStream = getClass().getClassLoader().getResourceAsStream(fullPath);
                    }
                    if (extStream == null) {
                        LOGGER.warn("Item extension file not found: {}", fullPath);
                        continue;
                    }

                    try (InputStream closeableExt = extStream) {
                        loadItemsFromStream(closeableExt);
                        LOGGER.debug("Loaded item extension: {}", fullPath);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load item extensions", e);
        }
    }

    /**
     * Parse an item definition from JSON.
     */
    private ItemDefinition parseItemDefinition(String itemId, JsonElement element) {
        try {
            if (element.isJsonObject()) {
                // Single definition (backward compatible)
                JsonObject obj = element.getAsJsonObject();
                double value = obj.has(DataKeys.ItemDefinition.VALUE) ? obj.get(DataKeys.ItemDefinition.VALUE).getAsDouble() : 1.0;

                // Check if it has variants
                if (obj.has(DataKeys.ItemDefinition.VARIANTS) && obj.get(DataKeys.ItemDefinition.VARIANTS).isJsonArray()) {
                    return parseVariantDefinition(itemId, obj);
                }

                return new ItemDefinition(itemId, value);

            } else if (element.isJsonArray()) {
                // Array of variants
                return parseVariantArray(itemId, element.getAsJsonArray());

            } else {
                LOGGER.warn("Invalid item definition format for {}", itemId);
                return null;
            }
        } catch (Exception e) {
            LOGGER.error("Error parsing item definition for {}", itemId, e);
            return null;
        }
    }

    /**
     * Parse a single item definition with a "variants" array
     */
    private ItemDefinition parseVariantDefinition(String itemId, JsonObject obj) {
        List<ItemDefinition.Variant> variants = new ArrayList<>();

        JsonArray variantArray = obj.getAsJsonArray(DataKeys.ItemDefinition.VARIANTS);
        for (int i = 0; i < variantArray.size(); i++) {
            JsonObject variantObj = variantArray.get(i).getAsJsonObject();
            variants.add(parseVariant(variantObj));
        }

        if (variants.isEmpty()) {
            // Fallback to simple definition
            double value = obj.has(DataKeys.ItemDefinition.VALUE) ? obj.get(DataKeys.ItemDefinition.VALUE).getAsDouble() : 1.0;
            return new ItemDefinition(itemId, value);
        }

        return new ItemDefinition(itemId, variants);
    }

    /**
     * Parse an array of variant definitions
     */
    private ItemDefinition parseVariantArray(String itemId, JsonArray array) {
        List<ItemDefinition.Variant> variants = new ArrayList<>();

        for (int i = 0; i < array.size(); i++) {
            if (array.get(i).isJsonObject()) {
                JsonObject variantObj = array.get(i).getAsJsonObject();
                variants.add(parseVariant(variantObj));
            }
        }

        if (variants.isEmpty()) {
            LOGGER.warn("No valid variants found for item {}", itemId);
            return new ItemDefinition(itemId, 1.0);
        }

        return new ItemDefinition(itemId, variants);
    }

    /**
     * Parse a single variant from JSON
     */
    private ItemDefinition.Variant parseVariant(JsonObject obj) {
        double value = obj.has(DataKeys.ItemDefinition.VALUE) ? obj.get(DataKeys.ItemDefinition.VALUE).getAsDouble() : 1.0;
        int priority = obj.has(DataKeys.ItemDefinition.PRIORITY) ? obj.get(DataKeys.ItemDefinition.PRIORITY).getAsInt() : 0;

        ItemMatcher matcher = null;
        if (obj.has(DataKeys.ItemDefinition.MATCH)) {
            JsonObject matchObj = obj.getAsJsonObject(DataKeys.ItemDefinition.MATCH);
            matcher = parseItemMatcher(matchObj);
        }

        return new ItemDefinition.Variant(value, matcher, priority);
    }

    /**
     * Parse item matching criteria from JSON
     */
    private ItemMatcher parseItemMatcher(JsonObject matchObj) {
        Map<String, Object> criteria = new HashMap<>();

        // Parse enchanted flag
        if (matchObj.has(DataKeys.ItemMatch.ENCHANTED)) {
            criteria.put(DataKeys.ItemMatch.ENCHANTED, matchObj.get(DataKeys.ItemMatch.ENCHANTED).getAsBoolean());
        }

        // Parse enchantments array
        if (matchObj.has(DataKeys.ItemMatch.ENCHANTMENTS)) {
            JsonElement enchElement = matchObj.get(DataKeys.ItemMatch.ENCHANTMENTS);
            List<String> enchantments = new ArrayList<>();

            if (enchElement.isJsonArray()) {
                for (JsonElement e : enchElement.getAsJsonArray()) {
                    enchantments.add(e.getAsString());
                }
            } else if (enchElement.isJsonPrimitive()) {
                enchantments.add(enchElement.getAsString());
            }

            criteria.put(DataKeys.ItemMatch.ENCHANTMENTS, enchantments);
        }

        // Parse custom name
        if (matchObj.has(DataKeys.ItemMatch.CUSTOM_NAME)) {
            JsonElement nameElement = matchObj.get(DataKeys.ItemMatch.CUSTOM_NAME);
            if (nameElement.isJsonPrimitive()) {
                if (nameElement.getAsJsonPrimitive().isBoolean()) {
                    criteria.put(DataKeys.ItemMatch.CUSTOM_NAME, nameElement.getAsBoolean());
                } else {
                    criteria.put(DataKeys.ItemMatch.CUSTOM_NAME, nameElement.getAsString());
                }
            }
        }

        // Parse lore
        if (matchObj.has(DataKeys.ItemMatch.LORE)) {
            JsonElement loreElement = matchObj.get(DataKeys.ItemMatch.LORE);
            List<String> lore = new ArrayList<>();

            if (loreElement.isJsonArray()) {
                for (JsonElement e : loreElement.getAsJsonArray()) {
                    lore.add(e.getAsString());
                }
            } else if (loreElement.isJsonPrimitive()) {
                lore.add(loreElement.getAsString());
            }

            criteria.put(DataKeys.ItemMatch.LORE, lore);
        }

        return ItemMatcher.fromJson(criteria);
    }

    /**
     * Get an item definition by its ID
     */
    public Optional<ItemDefinition> getItem(String itemId) {
        return Optional.ofNullable(items.get(itemId));
    }

    /**
     * Get all loaded items
     */
    public Collection<ItemDefinition> getAllItems() {
        return Collections.unmodifiableCollection(items.values());
    }

    /**
     * Check if an item is registered
     */
    public boolean hasItem(String itemId) {
        return items.containsKey(itemId);
    }

    /**
     * Get the number of registered items
     */
    public int getItemCount() {
        return items.size();
    }

    public void clear() {
        items.clear();
    }
}
