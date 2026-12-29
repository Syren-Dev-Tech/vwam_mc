package tech.syren_dev.mod.vwam.data;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Matches ItemStacks against configured criteria.
 *
 * Implementation note: - Uses stable ItemStack APIs where available (isEnchanted, hasCustomHoverName). - Uses component string matching for enchantment/lore payloads to stay version-tolerant.
 */
public class ItemMatcher {

    private boolean matchEnchanted;
    private final Set<String> requiredEnchantments;
    private boolean hasCustomName;
    private String requiredCustomNameContains;
    private final Set<String> requiredLore;

    private ItemMatcher() {
        this.matchEnchanted = false;
        this.requiredEnchantments = new HashSet<>();
        this.hasCustomName = false;
        this.requiredCustomNameContains = null;
        this.requiredLore = new HashSet<>();
    }

    /**
     * Create a builder for ItemMatcher
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Create a matcher from JSON criteria
     */
    public static ItemMatcher fromJson(Map<String, Object> criteria) {
        ItemMatcher matcher = new ItemMatcher();

        if (criteria == null || criteria.isEmpty()) {
            return matcher; // Match anything
        }

        applyEnchantedCriterion(matcher, criteria);
        applyStringListCriterion(matcher.requiredEnchantments, criteria, DataKeys.ItemMatch.ENCHANTMENTS);
        applyCustomNameCriterion(matcher, criteria);
        applyStringListCriterion(matcher.requiredLore, criteria, DataKeys.ItemMatch.LORE);

        return matcher;
    }

    private static void applyEnchantedCriterion(ItemMatcher matcher, Map<String, Object> criteria) {
        if (criteria.containsKey(DataKeys.ItemMatch.ENCHANTED)) {
            matcher.matchEnchanted = Boolean.TRUE.equals(criteria.get(DataKeys.ItemMatch.ENCHANTED));
        }
    }

    private static void applyStringListCriterion(Set<String> values, Map<String, Object> criteria, String key) {
        Object criterion = criteria.get(key);
        if (criterion instanceof List<?> list) {
            for (Object value : list) {
                values.add(value.toString().toLowerCase(Locale.ROOT));
            }
        }
    }

    private static void applyCustomNameCriterion(ItemMatcher matcher, Map<String, Object> criteria) {
        if (!criteria.containsKey(DataKeys.ItemMatch.CUSTOM_NAME) || criteria.get(DataKeys.ItemMatch.CUSTOM_NAME) == null) {
            return;
        }

        Object customName = criteria.get(DataKeys.ItemMatch.CUSTOM_NAME);
        if (customName instanceof Boolean flag) {
            matcher.hasCustomName = flag;
        } else {
            matcher.hasCustomName = true;
            matcher.requiredCustomNameContains = customName.toString().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Check if an ItemStack matches all criteria in this matcher.
     */
    public boolean matches(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return false;
        }

        return matchesEnchantmentCriteria(itemStack) && matchesCustomNameCriteria(itemStack) && matchesLoreCriteria(itemStack);
    }

    private boolean matchesEnchantmentCriteria(ItemStack itemStack) {
        if (matchEnchanted && !itemStack.isEnchanted()) {
            return false;
        }

        return requiredEnchantments.isEmpty() || containsAll(getEnchantmentPayload(itemStack), requiredEnchantments);
    }

    private boolean matchesCustomNameCriteria(ItemStack itemStack) {
        if (hasCustomName && !itemStack.has(DataComponents.CUSTOM_NAME)) {
            return false;
        }

        if (requiredCustomNameContains == null || requiredCustomNameContains.isBlank()) {
            return true;
        }

        Component hover = itemStack.getHoverName();
        String name = hover == null ? "" : hover.getString().toLowerCase(Locale.ROOT);
        return name.contains(requiredCustomNameContains);
    }

    private boolean matchesLoreCriteria(ItemStack itemStack) {
        return requiredLore.isEmpty() || containsAll(getLorePayload(itemStack), requiredLore);
    }

    private static boolean containsAll(String payload, Set<String> requiredValues) {
        for (String required : requiredValues) {
            if (!payload.contains(required)) {
                return false;
            }
        }
        return true;
    }

    private static String getEnchantmentPayload(ItemStack stack) {
        StringBuilder sb = new StringBuilder();
        Object ench = stack.get(DataComponents.ENCHANTMENTS);
        if (ench != null) {
            sb.append(ench.toString().toLowerCase(Locale.ROOT));
        }
        Object stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored != null) {
            sb.append('|').append(stored.toString().toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }

    private static String getLorePayload(ItemStack stack) {
        Object lore = stack.get(DataComponents.LORE);
        return lore == null ? "" : lore.toString().toLowerCase(Locale.ROOT);
    }

    /**
     * Check if this matcher has any criteria (vs empty matcher that matches anything)
     */
    public boolean hasCriteria() {
        return matchEnchanted || !requiredEnchantments.isEmpty() || hasCustomName || (requiredCustomNameContains != null && !requiredCustomNameContains.isBlank()) || !requiredLore.isEmpty();
    }

    /**
     * Builder for ItemMatcher
     */
    public static class Builder {
        private final ItemMatcher matcher = new ItemMatcher();

        public Builder requireEnchanted() {
            matcher.matchEnchanted = true;
            return this;
        }

        public Builder requireEnchantment(String enchantmentName) {
            matcher.requiredEnchantments.add(enchantmentName.toLowerCase());
            return this;
        }

        public Builder requireEnchantments(String... enchantmentNames) {
            for (String name : enchantmentNames) {
                matcher.requiredEnchantments.add(name.toLowerCase());
            }
            return this;
        }

        public Builder requireCustomName() {
            matcher.hasCustomName = true;
            return this;
        }

        public Builder requireCustomNameContains(String text) {
            matcher.hasCustomName = true;
            matcher.requiredCustomNameContains = text == null ? null : text.toLowerCase(Locale.ROOT);
            return this;
        }

        public Builder requireLore(String loreLine) {
            matcher.requiredLore.add(loreLine.toLowerCase());
            return this;
        }

        public Builder requireLore(String... loreLines) {
            for (String line : loreLines) {
                matcher.requiredLore.add(line.toLowerCase());
            }
            return this;
        }

        public ItemMatcher build() {
            return matcher;
        }
    }
}
