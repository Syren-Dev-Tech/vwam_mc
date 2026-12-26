package tech.syren_dev.mod.vwam.services;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import tech.syren_dev.mod.vwam.helpers.InventoryHelper;

/** The profession services described in the workshop plan. Called on the server only. */
public final class WorkshopService implements Service {
    private final String id;

    public WorkshopService(String id) { this.id = id; }
    @Override public String getId() { return id; }
    @Override public String getDisplayName(ServiceConfiguration config) { return id.replace('_', ' '); }
    @Override public String getDescription(ServiceConfiguration config) { return getDisplayName(config); }

    private boolean repairable(ItemStack stack) {
        return switch (id) {
            case "armor_repair" -> stack.getItem() instanceof ArmorItem;
            case "bow_repair" -> stack.is(Items.BOW) || stack.is(Items.CROSSBOW);
            case "tool_repair" -> stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES) || stack.is(ItemTags.AXES);
            case "weapon_repair" -> stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES);
            default -> false;
        };
    }

    @Override public String canExecute(Player player, Villager villager, ServiceConfiguration config) {
        ItemStack held = player.getMainHandItem();
        if (id.endsWith("_repair") && (!repairable(held) || !held.isDamaged()))
            return "Hold a damaged item appropriate for this profession";
        if (id.equals("healing") && player.getHealth() >= player.getMaxHealth()) return "You are already healthy";
        if (id.equals("remove_effects") && player.getActiveEffects().isEmpty()) return "You have no status effects";
        if (id.equals("book_exchange") && !held.is(Items.ENCHANTED_BOOK)) return "Hold an enchanted book";
        int price = config.calculatePrice(villager.getVillagerData().getLevel());
        if (price < 0 || InventoryHelper.countItemInInventory(player, "minecraft:emerald") < price)
            return "Not enough emeralds";
        return null;
    }

    @Override public String execute(Player player, Villager villager, ServiceConfiguration config) {
        String error = canExecute(player, villager, config);
        if (error != null) return error;
        int level = villager.getVillagerData().getLevel();
        ItemStack reward = ItemStack.EMPTY;
        if (id.equals("book_exchange")) {
            var enchantments = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).holders().toList();
            if (enchantments.isEmpty()) return "No enchantments available";
            var enchantment = enchantments.get(player.getRandom().nextInt(enchantments.size()));
            reward = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment,
                1 + player.getRandom().nextInt(enchantment.value().getMaxLevel())));
        } else if (id.equals("fishing")) {
            // A fishing trip can return empty-handed; the cooldown still applies.
            if (player.getRandom().nextBoolean()) {
                Item[] catches = {Items.COD_BUCKET, Items.SALMON_BUCKET, Items.PUFFERFISH_BUCKET,
                    Items.TROPICAL_FISH_BUCKET, Items.AXOLOTL_BUCKET};
                reward = new ItemStack(catches[player.getRandom().nextInt(catches.length)]);
            }
        }
        int price = config.calculatePrice(level);
        if (price > 0 && !InventoryHelper.removeItemFromInventory(player, "minecraft:emerald", price))
            return "Not enough emeralds";
        ItemStack held = player.getMainHandItem();
        if (id.endsWith("_repair")) {
            long amount = (long) Math.max(0, config.getCustomParamInt("repair_amount", 50)) * level;
            held.setDamageValue((int) Math.max(0L, held.getDamageValue() - amount));
        }
        else if (id.equals("healing")) player.heal(4.0F * level);
        else if (id.equals("remove_effects")) player.removeAllEffects();
        else if (id.equals("book_exchange")) held.shrink(1);
        if (!reward.isEmpty() && !player.getInventory().add(reward)) player.drop(reward, false);
        return null;
    }
}
