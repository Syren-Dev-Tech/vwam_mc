package tech.syren_dev.mod.vwam.production;

import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.npc.Villager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.data.ProductionRecipe;
import tech.syren_dev.mod.vwam.village.VillageStockpile;

/**
 * Manages production for a single villager. Tracks production state, timings, and recipe execution.
 */
public class VillagerProducer {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsProduction");

    private final Villager villager;
    private final VillageStockpile stockpile;
    private final ProductionRecipe[] recipes;

    // Production state
    private int currentRecipeIndex = 0; // Current recipe in round-robin
    private long lastProductionTime = 0; // Last time production occurred
    private long nextProductionTime = 0; // When next production should occur
    private String currentRecipeId = ""; // ID of currently-executing recipe

    // NBT keys for persistence
    private static final String NBT_LAST_PRODUCTION = "LastProductionTime";
    private static final String NBT_CURRENT_RECIPE = "CurrentRecipeId";
    private static final String NBT_NEXT_PRODUCTION = "NextProductionTime";

    public VillagerProducer(Villager villager, VillageStockpile stockpile, ProductionRecipe[] recipes) {
        this.villager = villager;
        this.stockpile = stockpile;
        this.recipes = recipes;

        // Load state from NBT
        loadStateFromNBT();
    }

    /**
     * Attempt to produce items if enough time has passed
     *
     * @param currentTime The current wall-clock time in milliseconds
     * @param qualityMultiplier The workshop quality multiplier (affects production speed)
     * @return True if production occurred, false if still on cooldown or no recipe can execute
     */
    public boolean tryProduce(long currentTime, float qualityMultiplier) {
        if (currentTime < nextProductionTime) {
            return false;
        }

        int villagerLevel = Math.max(1, villager.getVillagerData().getLevel());

        // Try recipes in round-robin order
        for (int i = 0; i < recipes.length; i++) {
            int recipeIndex = (currentRecipeIndex + i) % recipes.length;
            ProductionRecipe recipe = recipes[recipeIndex];

            if (recipe.canProduce(stockpile, villagerLevel) && recipe.executeProd(stockpile)) {
                long productionMs = calculateProductionDelayMs(recipe, qualityMultiplier, villagerLevel);

                lastProductionTime = currentTime;
                nextProductionTime = currentTime + productionMs;
                currentRecipeId = recipe.getRecipeId();
                currentRecipeIndex = (recipeIndex + 1) % recipes.length;

                saveStateToNBT();

                LOGGER.debug("Villager {} produced {} (recipe: {}, next in {} ms)",
                    villager.getId(), recipe.getOutputItem(), recipe.getRecipeId(), productionMs);
                return true;
            }
        }

        // No recipes could execute; retry later.
        nextProductionTime = currentTime + 60_000L;
        return false;
    }

    /**
     * Schedules the next production attempt based on the currently selected recipe.
     */
    public void scheduleNextProduction(float qualityMultiplier) {
        int villagerLevel = Math.max(1, villager.getVillagerData().getLevel());
        if (recipes.length == 0) {
            nextProductionTime = System.currentTimeMillis() + 60_000L;
            return;
        }

        ProductionRecipe recipe = recipes[Math.floorMod(currentRecipeIndex, recipes.length)];
        nextProductionTime = System.currentTimeMillis() + calculateProductionDelayMs(recipe, qualityMultiplier, villagerLevel);
    }

    private long calculateProductionDelayMs(ProductionRecipe recipe, float qualityMultiplier, int villagerLevel) {
        float baseHours = Math.max(0.01f, recipe.getBaseProductionHours());
        float quality = Math.max(0.1f, qualityMultiplier);
        float levelSpeed = 1.0f + (Math.max(1, villagerLevel) - 1) * 0.1f; // +10% speed/level
        float effectiveHours = baseHours / (quality * levelSpeed);
        return Math.max(500L, (long) (effectiveHours * 3_600_000L));
    }

    /**
     * Get estimated time until next production (in hours)
     */
    public float getTimeUntilNextProduction() {
        long remaining = Math.max(0, nextProductionTime - System.currentTimeMillis());
        return remaining / 3_600_000.0f;
    }

    public String getCurrentRecipeId() {
        return currentRecipeId;
    }

    public ProductionRecipe getCurrentRecipe() {
        for (ProductionRecipe recipe : recipes) {
            if (recipe.getRecipeId().equals(currentRecipeId)) {
                return recipe;
            }
        }
        return null;
    }

    private void loadStateFromNBT() {
        if (villager.getPersistentData().contains(NBT_LAST_PRODUCTION, Tag.TAG_LONG)) {
            lastProductionTime = villager.getPersistentData().getLong(NBT_LAST_PRODUCTION);
        }

        if (villager.getPersistentData().contains(NBT_CURRENT_RECIPE, Tag.TAG_STRING)) {
            currentRecipeId = villager.getPersistentData().getString(NBT_CURRENT_RECIPE);
        }

        if (villager.getPersistentData().contains(NBT_NEXT_PRODUCTION, Tag.TAG_LONG)) {
            nextProductionTime = villager.getPersistentData().getLong(NBT_NEXT_PRODUCTION);
        }
    }

    private void saveStateToNBT() {
        villager.getPersistentData().putLong(NBT_LAST_PRODUCTION, lastProductionTime);
        villager.getPersistentData().putString(NBT_CURRENT_RECIPE, currentRecipeId);
        villager.getPersistentData().putLong(NBT_NEXT_PRODUCTION, nextProductionTime);
    }

    public void reset() {
        currentRecipeIndex = 0;
        lastProductionTime = 0;
        nextProductionTime = 0;
        currentRecipeId = "";
        villager.getPersistentData().remove(NBT_LAST_PRODUCTION);
        villager.getPersistentData().remove(NBT_CURRENT_RECIPE);
        villager.getPersistentData().remove(NBT_NEXT_PRODUCTION);
    }

    public Villager getVillager() {
        return villager;
    }

    public VillageStockpile getStockpile() {
        return stockpile;
    }

    public ProductionRecipe[] getRecipes() {
        return recipes;
    }
}
