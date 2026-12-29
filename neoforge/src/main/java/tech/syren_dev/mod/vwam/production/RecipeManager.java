package tech.syren_dev.mod.vwam.production;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * Manager for looking up and processing Minecraft recipes. Extracts ingredient requirements from recipes so villagers can check if they have the necessary materials to produce items.
 */
public class RecipeManager {
    private RecipeManager() {
        /* This utility class should not be instantiated */
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:RecipeManager");
    private static final Map<String, Map<String, Integer>> DEFAULT_RECIPES = createDefaultRecipes();

    /**
     * Get the ingredients required to craft an item
     *
     * This is a simplified version that looks up the recipe in the recipe registry and extracts the input ingredients.
     *
     * @param level The game level (for recipe access)
     * @param itemId The item to produce (e.g., "minecraft:wheat")
     * @return Map of itemId -> quantity, or empty map if no recipe found
     */
    public static Map<String, Integer> getRecipeIngredients(String itemId) {
        Map<String, Integer> ingredients = new HashMap<>();

        try {
            // Convert item ID to ResourceLocation
            ResourceLocation itemLocation = ResourceLocation.parse(itemId);

            // Get the item from registry
            Item item = BuiltInRegistries.ITEM.get(itemLocation);
            if (item == null || item == net.minecraft.world.item.Items.AIR) {
                LOGGER.debug("Item {} not found in registry", itemId);
                return ingredients;
            }

            // In a real implementation, you would:
            // 1. Query the recipe manager for recipes that produce this item
            // 2. Extract inputs from the recipe
            // 3. Convert each ingredient to an item ID and quantity

            // For now, fall back to a small built-in recipe set for common villager production outputs.
            Map<String, Integer> fallback = getDefaultRecipeIngredients(itemId);
            if (!fallback.isEmpty()) {
                ingredients.putAll(fallback);
            }
            LOGGER.debug("Retrieved recipe for {} (simplified implementation, {} ingredients)", itemId, ingredients.size());

        } catch (Exception e) {
            LOGGER.warn("Error retrieving recipe for item {}: {}", itemId, e.getMessage());
        }

        return ingredients;
    }

    /**
     * Get built-in fallback recipe ingredients for common outputs.
     */
    public static Map<String, Integer> getDefaultRecipeIngredients(String itemId) {
        Map<String, Integer> recipe = DEFAULT_RECIPES.get(itemId);
        if (recipe == null) {
            return new HashMap<>();
        }
        return new HashMap<>(recipe);
    }

    private static Map<String, Map<String, Integer>> createDefaultRecipes() {
        Map<String, Map<String, Integer>> recipes = new HashMap<>();

        Map<String, Integer> bread = new HashMap<>();
        bread.put("minecraft:wheat", 3);
        recipes.put("minecraft:bread", bread);

        Map<String, Integer> cake = new HashMap<>();
        cake.put("minecraft:wheat", 3);
        cake.put("minecraft:egg", 2);
        cake.put("minecraft:milk_bucket", 1);
        cake.put("minecraft:sugar", 2);
        recipes.put("minecraft:cake", cake);

        return recipes;
    }

    /**
     * Check if an item has a valid recipe
     */
    public static boolean hasRecipe(String itemId) {
        return !getRecipeIngredients(itemId).isEmpty();
    }

    /**
     * Get recipe information string for debugging
     */
    public static String getRecipeDebugString(String itemId, Map<String, Integer> ingredients) {
        StringBuilder sb = new StringBuilder("Recipe for " + itemId + " {\n");
        if (ingredients.isEmpty()) {
            sb.append("  (no recipe found)\n");
        } else {
            for (Map.Entry<String, Integer> ingredient : ingredients.entrySet()) {
                sb.append(String.format("  - %s: %d%n", ingredient.getKey(), ingredient.getValue()));
            }
        }
        sb.append("}");
        return sb.toString();
    }
}
