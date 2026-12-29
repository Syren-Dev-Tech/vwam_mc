package tech.syren_dev.mod.vwam.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import static org.junit.Assert.*;

public class ProfessionTradeParsingTest {

    @Test
    public void parsesAdvancedTradeOutputFields() {
        JsonObject root = new JsonObject();
        JsonArray trades = new JsonArray();

        JsonObject t = new JsonObject();
        t.addProperty("id", "sell_scroll_magic_missile");
        t.addProperty("item", "irons_spellbooks:scroll");
        t.addProperty("reputation_sell", 0.1);
        t.addProperty("level", 2);
        t.addProperty("output_type", "reflect_static");
        t.addProperty("output_class", "tech.syren_dev.mod.vwam.integration.TradeOutputHandlers");
        t.addProperty("output_method", "applyIronsSpellbooksScroll");

        JsonObject args = new JsonObject();
        args.addProperty("spell_id", "irons_spellbooks:magic_missile");
        args.addProperty("level", 1);
        t.add("output_args", args);

        trades.add(t);
        root.add("trades", trades);

        ProfessionTrade parsed = ProfessionTrade.fromJson(ResourceLocation.fromNamespaceAndPath("vwam", "irons_priest"), 1, root);
        assertNotNull(parsed);
        assertEquals(1, parsed.getTrades().length);

        ProfessionTrade.Trade trade = parsed.getTrades()[0];
        assertEquals("sell_scroll_magic_missile", trade.id);
        assertEquals("irons_spellbooks:scroll", trade.item);
        assertEquals("reflect_static", trade.outputType);
        assertEquals("tech.syren_dev.mod.vwam.integration.TradeOutputHandlers", trade.outputClass);
        assertEquals("applyIronsSpellbooksScroll", trade.outputMethod);
        assertNotNull(trade.outputArgsJson);
        assertTrue(trade.outputArgsJson.contains("magic_missile"));
        assertTrue(trade.canSellToVillager());
        assertFalse(trade.canBuyFromVillager());
    }

    @Test
    public void keepsSeparateTradeIdsForSameItem() {
        JsonObject root = new JsonObject();
        JsonArray trades = new JsonArray();

        JsonObject buy = new JsonObject();
        buy.addProperty("id", "buy_scroll_generic");
        buy.addProperty("item", "irons_spellbooks:scroll");
        buy.addProperty("reputation_buy", 0.0);
        trades.add(buy);

        JsonObject sell = new JsonObject();
        sell.addProperty("id", "sell_scroll_heal");
        sell.addProperty("item", "irons_spellbooks:scroll");
        sell.addProperty("reputation_sell", 0.0);
        sell.addProperty("output_type", "reflect_static");
        trades.add(sell);

        root.add("trades", trades);

        ProfessionTrade parsed = ProfessionTrade.fromJson(ResourceLocation.fromNamespaceAndPath("vwam", "irons_priest"), 1, root);
        assertEquals(2, parsed.getTrades().length);
        assertEquals("buy_scroll_generic", parsed.getTrades()[0].id);
        assertEquals("sell_scroll_heal", parsed.getTrades()[1].id);
    }
}
