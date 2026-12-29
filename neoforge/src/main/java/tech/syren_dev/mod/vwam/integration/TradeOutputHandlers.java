package tech.syren_dev.mod.vwam.integration;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import tech.syren_dev.mod.vwam.data.DataKeys;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TradeOutputHandlers {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:TradeOutputHandlers");

    private TradeOutputHandlers() {}

    public static ItemStack applyIronsSpellbooksScroll(ItemStack stack, JsonObject args) {
        if (stack == null || stack.isEmpty() || args == null) {
            return stack;
        }

        String spellId = args.has(DataKeys.OutputArgs.SPELL_ID) ? args.get(DataKeys.OutputArgs.SPELL_ID).getAsString() : "";
        int level = args.has(DataKeys.OutputArgs.LEVEL) ? Math.max(1, args.get(DataKeys.OutputArgs.LEVEL).getAsInt()) : 1;
        if (spellId.isBlank()) {
            return stack;
        }

        try {
            Class<?> spellRegistryClass = Class.forName("io.redspace.ironsspellbooks.registries.SpellRegistry");
            Class<?> scrollContainerClass = Class.forName("io.redspace.ironsspellbooks.item.spell_containers.ScrollContainer");
            Class<?> abstractSpellClass = Class.forName("io.redspace.ironsspellbooks.spells.AbstractSpell");

            var getSpell = spellRegistryClass.getMethod("getSpell", ResourceLocation.class);
            Object spell = getSpell.invoke(null, ResourceLocation.parse(spellId));
            if (spell == null || !abstractSpellClass.isInstance(spell)) {
                return stack;
            }

            var set = scrollContainerClass.getMethod("set", ItemStack.class, abstractSpellClass, int.class);
            set.invoke(null, stack, spell, level);
            return stack;
        } catch (Exception e) {
            LOGGER.warn("Failed applying Iron's Spellbooks scroll output for spell {}", spellId, e);
            return stack;
        }
    }
}
