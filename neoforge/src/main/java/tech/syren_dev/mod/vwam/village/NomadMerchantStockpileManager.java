package tech.syren_dev.mod.vwam.village;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;

import java.util.HashMap;
import java.util.Map;

/**
 * Stores per-entity stockpiles for nomadic merchants directly on entity persistent NBT.
 */
public final class NomadMerchantStockpileManager {
    public static final ResourceLocation NOMAD_VILLAGE_ID = ResourceLocation.fromNamespaceAndPath("vwam", "nomad");
    public static final String NOMAD_VILLAGE_KEY = "nomad";
    public static final String NOMAD_VILLAGE_NAME = "Nomad Caravan";

    private static final String TAG_STOCKPILE = "VWAM_NomadStockpile";

    private NomadMerchantStockpileManager() {}

    public static boolean isNomadVillage(ResourceLocation villageId) {
        return villageId != null && NOMAD_VILLAGE_ID.equals(villageId);
    }

    public static void initializeIfEmpty(LivingEntity merchant, ProfessionTrade professionTrade, int baseAmount) {
        CompoundTag tag = merchant.getPersistentData();
        if (tag.contains(TAG_STOCKPILE, net.minecraft.nbt.Tag.TAG_COMPOUND) && !tag.getCompound(TAG_STOCKPILE).getAllKeys().isEmpty()) {
            return;
        }

        CompoundTag stock = new CompoundTag();
        if (professionTrade != null) {
            for (ProfessionTrade.Trade trade : professionTrade.getTrades()) {
                if (trade.canBuyFromVillager()) {
                    stock.putInt(trade.item, Math.max(0, baseAmount));
                } else if (trade.canSellToVillager() && !stock.contains(trade.item)) {
                    stock.putInt(trade.item, 0);
                }
            }
        }
        tag.put(TAG_STOCKPILE, stock);
    }

    public static int getQuantity(LivingEntity merchant, String itemId) {
        CompoundTag stock = getStockTag(merchant);
        return stock.getInt(itemId);
    }

    public static void addItems(LivingEntity merchant, String itemId, int quantity) {
        if (quantity <= 0) {
            return;
        }
        CompoundTag stock = getStockTag(merchant);
        int current = stock.getInt(itemId);
        stock.putInt(itemId, current + quantity);
    }

    public static boolean removeItems(LivingEntity merchant, String itemId, int quantity) {
        if (quantity <= 0) {
            return true;
        }
        CompoundTag stock = getStockTag(merchant);
        int current = stock.getInt(itemId);
        if (current < quantity) {
            return false;
        }
        stock.putInt(itemId, current - quantity);
        return true;
    }

    public static Map<String, Integer> getAllItems(LivingEntity merchant) {
        CompoundTag stock = getStockTag(merchant);
        Map<String, Integer> out = new HashMap<>();
        for (String key : stock.getAllKeys()) {
            out.put(key, stock.getInt(key));
        }
        return out;
    }

    private static CompoundTag getStockTag(LivingEntity merchant) {
        CompoundTag root = merchant.getPersistentData();
        if (!root.contains(TAG_STOCKPILE, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            root.put(TAG_STOCKPILE, new CompoundTag());
        }
        return root.getCompound(TAG_STOCKPILE);
    }
}
