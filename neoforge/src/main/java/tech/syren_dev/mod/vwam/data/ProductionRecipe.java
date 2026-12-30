package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import tech.syren_dev.mod.vwam.village.VillageStockpile;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a production recipe for a villager profession.
 *
 * Builder-style mutators are used so callers can configure only what they need;
 * all other values fall back to sane defaults.
 */
public class ProductionRecipe {
    private static final int DEFAULT_MIN_LEVEL = 1;
    private static final int DEFAULT_OUTPUT_QUANTITY = 1;
    private static final float DEFAULT_BASE_PRODUCTION_HOURS = 1.0f;
    private static final int DEFAULT_PRIORITY = 0;
    private static final int DEFAULT_MAX_STOCK = 64;

    private ResourceLocation professionId;
    private String recipeId;
    private int minLevel = DEFAULT_MIN_LEVEL;

    private String outputItem;
    private int outputQuantity = DEFAULT_OUTPUT_QUANTITY;

    // true = requires ingredients, false = generation
    private boolean craftingRecipe = false;
    private float baseProductionHours = DEFAULT_BASE_PRODUCTION_HOURS;

    private Ingredient[] ingredients = new Ingredient[0];
    private int priority = DEFAULT_PRIORITY;
    private int maxStock = DEFAULT_MAX_STOCK;

    public ProductionRecipe() {
    }

    public ProductionRecipe(ResourceLocation professionId, String recipeId, String outputItem) {
        this.professionId = professionId;
        this.recipeId = recipeId;
        this.outputItem = outputItem;
    }

    public static ProductionRecipe fromJson(ResourceLocation professionId, JsonObject json) {
        String recipeId = json.get(DataKeys.ProductionRecipeFile.RECIPE_ID).getAsString();
        String outputItem = json.get(DataKeys.ProductionRecipeFile.OUTPUT_ITEM).getAsString();

        ProductionRecipe recipe = new ProductionRecipe(professionId, recipeId, outputItem)
            .setMinLevel(json.has(DataKeys.ProductionRecipeFile.MIN_LEVEL) ? json.get(DataKeys.ProductionRecipeFile.MIN_LEVEL).getAsInt() : DEFAULT_MIN_LEVEL)
            .setOutputQuantity(json.has(DataKeys.ProductionRecipeFile.OUTPUT_QUANTITY) ? json.get(DataKeys.ProductionRecipeFile.OUTPUT_QUANTITY).getAsInt() : DEFAULT_OUTPUT_QUANTITY)
            .setMaxStock(json.has(DataKeys.ProductionRecipeFile.MAX_STOCK) ? json.get(DataKeys.ProductionRecipeFile.MAX_STOCK).getAsInt() : DEFAULT_MAX_STOCK)
            .setPriority(json.has(DataKeys.ProductionRecipeFile.PRIORITY) ? json.get(DataKeys.ProductionRecipeFile.PRIORITY).getAsInt() : DEFAULT_PRIORITY);

        if (json.has(DataKeys.ProductionRecipeFile.BASE_PRODUCTION_HOURS)) {
            recipe.setBaseProductionHours(json.get(DataKeys.ProductionRecipeFile.BASE_PRODUCTION_HOURS).getAsFloat());
        } else if (json.has(DataKeys.ProductionRecipeFile.GENERATION_TIME_HOURS)) {
            recipe.setBaseProductionHours(json.get(DataKeys.ProductionRecipeFile.GENERATION_TIME_HOURS).getAsFloat());
        }

        if (json.has(DataKeys.ProductionRecipeFile.INGREDIENTS)) {
            recipe.setIngredients(parseIngredients(json.getAsJsonArray(DataKeys.ProductionRecipeFile.INGREDIENTS)));
        }

        return recipe;
    }

    private static Ingredient[] parseIngredients(JsonArray array) {
        if (array == null || array.size() == 0) {
            return new Ingredient[0];
        }

        List<Ingredient> out = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            JsonObject obj = array.get(i).getAsJsonObject();
            String item = obj.get(DataKeys.ProductionRecipeFile.ITEM).getAsString();
            int quantity = obj.get(DataKeys.ProductionRecipeFile.QUANTITY).getAsInt();
            out.add(new Ingredient(item, quantity));
        }
        return out.toArray(new Ingredient[0]);
    }

    // --------- Builder-style setters ---------

    public ProductionRecipe setProfessionId(ResourceLocation professionId) {
        this.professionId = professionId;
        return this;
    }

    public ProductionRecipe setRecipeId(String recipeId) {
        this.recipeId = recipeId;
        return this;
    }

    public ProductionRecipe setMinLevel(int minLevel) {
        this.minLevel = Math.max(1, minLevel);
        return this;
    }

    public ProductionRecipe setOutputItem(String outputItem) {
        this.outputItem = outputItem;
        return this;
    }

    public ProductionRecipe setOutputQuantity(int outputQuantity) {
        this.outputQuantity = Math.max(1, outputQuantity);
        return this;
    }

    public ProductionRecipe setBaseProductionHours(float baseProductionHours) {
        this.baseProductionHours = Math.max(0.01f, baseProductionHours);
        return this;
    }

    public ProductionRecipe setIngredients(Ingredient[] ingredients) {
        this.ingredients = ingredients != null ? ingredients : new Ingredient[0];
        this.craftingRecipe = this.ingredients.length > 0;
        return this;
    }

    public ProductionRecipe setPriority(int priority) {
        this.priority = priority;
        return this;
    }

    public ProductionRecipe setMaxStock(int maxStock) {
        this.maxStock = Math.max(0, maxStock);
        return this;
    }

    // --------- Getters ---------

    public ResourceLocation getProfessionId() {
        return professionId;
    }

    public String getRecipeId() {
        return recipeId;
    }

    public int getMinLevel() {
        return minLevel;
    }

    public String getOutputItem() {
        return outputItem;
    }

    public int getOutputQuantity() {
        return outputQuantity;
    }

    public float getBaseProductionHours() {
        return baseProductionHours;
    }

    // Backward-compatible alias used by older code.
    public float getBaseProductionTime() {
        return getBaseProductionHours();
    }

    public Ingredient[] getIngredients() {
        return ingredients;
    }

    public int getPriority() {
        return priority;
    }

    public int getMaxStock() {
        return maxStock;
    }

    public boolean isCraftingRecipe() {
        return craftingRecipe;
    }

    public boolean isGenerationRecipe() {
        return !craftingRecipe;
    }

    public boolean requiresIngredients() {
        return craftingRecipe;
    }

    /**
     * Check if this recipe can produce given the current stockpile state.
     */
    public boolean canProduce(VillageStockpile stockpile, int villagerLevel) {
        if (villagerLevel < minLevel) {
            return false;
        }

        int currentStock = stockpile.getQuantity(outputItem);
        if (currentStock >= maxStock) {
            return false;
        }

        if (requiresIngredients()) {
            for (Ingredient ingredient : ingredients) {
                int available = stockpile.getQuantity(ingredient.item);
                if (available < ingredient.quantity) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Execute production: consume ingredients and add output to stockpile.
     */
    public boolean executeProd(VillageStockpile stockpile) {
        int currentStock = stockpile.getQuantity(outputItem);
        if (currentStock >= maxStock) {
            return false;
        }

        if (requiresIngredients()) {
            for (Ingredient ingredient : ingredients) {
                if (!stockpile.removeItems(ingredient.item, ingredient.quantity)) {
                    return false;
                }
            }
        }

        stockpile.addItems(outputItem, outputQuantity);
        return true;
    }

    /**
     * Represents an ingredient needed for production.
     */
    public static class Ingredient {
        public final String item;
        public final int quantity;

        public Ingredient(String item, int quantity) {
            this.item = item;
            this.quantity = Math.max(1, quantity);
        }
    }
}
