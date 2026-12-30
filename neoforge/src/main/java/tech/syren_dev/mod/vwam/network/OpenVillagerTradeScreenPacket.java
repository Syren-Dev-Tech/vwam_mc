package tech.syren_dev.mod.vwam.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import tech.syren_dev.mod.vwam.data.DataKeys;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;

/**
 * Packet sent from server to client to open the villager interaction dialog Includes profession, trades, village name, and village stockpile data
 */
public class OpenVillagerTradeScreenPacket implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("vwam", "open_villager_trade_screen");

    public final int villagerEntityId;
    public final ResourceLocation villageId;
    public final String villageName; // Human-friendly village name
    public final int villagerLevel;
    public final ResourceLocation professionId;
    public final CompoundTag stockpileData; // Item -> quantity mapping
    public final String statusMessage;
    public final boolean interactionLocked;
    public final String professionTradeJson;

    public OpenVillagerTradeScreenPacket(int villagerEntityId, ResourceLocation villageId, String villageName, int villagerLevel, ResourceLocation professionId, CompoundTag stockpileData, String statusMessage) {
        this(villagerEntityId, villageId, villageName, villagerLevel, professionId, stockpileData, statusMessage, false, "");
    }

    public OpenVillagerTradeScreenPacket(int villagerEntityId, ResourceLocation villageId, String villageName, int villagerLevel, ResourceLocation professionId, CompoundTag stockpileData, String statusMessage, boolean interactionLocked) {
        this(villagerEntityId, villageId, villageName, villagerLevel, professionId, stockpileData, statusMessage, interactionLocked, "");
    }

    public OpenVillagerTradeScreenPacket(int villagerEntityId, ResourceLocation villageId, String villageName, int villagerLevel, ResourceLocation professionId, CompoundTag stockpileData, String statusMessage, boolean interactionLocked, String professionTradeJson) {
        this.villagerEntityId = villagerEntityId;
        this.villageId = villageId;
        this.villageName = villageName;
        this.villagerLevel = villagerLevel;
        this.professionId = professionId;
        this.stockpileData = stockpileData;
        this.statusMessage = statusMessage;
        this.interactionLocked = interactionLocked;
        this.professionTradeJson = professionTradeJson == null ? "" : professionTradeJson;
    }

    public static void encode(OpenVillagerTradeScreenPacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.villagerEntityId);
        buf.writeResourceLocation(packet.villageId);
        buf.writeUtf(packet.villageName);
        buf.writeInt(packet.villagerLevel);
        buf.writeResourceLocation(packet.professionId);
        buf.writeNbt(packet.stockpileData);
        buf.writeUtf(packet.statusMessage);
        buf.writeBoolean(packet.interactionLocked);
        buf.writeUtf(packet.professionTradeJson, 1_000_000);
    }

    public static OpenVillagerTradeScreenPacket decode(FriendlyByteBuf buf) {
        int villagerEntityId = buf.readInt();
        ResourceLocation villageId = buf.readResourceLocation();
        String villageName = buf.readUtf(32767);
        int villagerLevel = buf.readInt();
        ResourceLocation professionId = buf.readResourceLocation();
        CompoundTag stockpileData = buf.readNbt();
        String statusMessage = buf.readUtf(32767);
        boolean interactionLocked = buf.readBoolean();
        String professionTradeJson = buf.readUtf(1_000_000);

        return new OpenVillagerTradeScreenPacket(villagerEntityId, villageId, villageName, villagerLevel, professionId, stockpileData, statusMessage, interactionLocked, professionTradeJson);
    }

    @Override
    public net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<OpenVillagerTradeScreenPacket> type() {
        return new net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<OpenVillagerTradeScreenPacket>(ID);
    }

    public Optional<ProfessionTrade> parseProfessionTrade() {
        if (professionTradeJson == null || professionTradeJson.isBlank()) {
            return Optional.empty();
        }

        try {
            JsonObject json = JsonParser.parseString(professionTradeJson).getAsJsonObject();
            return Optional.of(ProfessionTrade.fromJson(professionId, villagerLevel, json));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    public static String serializeProfessionTrade(ProfessionTrade professionTrade) {
        if (professionTrade == null) {
            return "";
        }

        JsonObject root = new JsonObject();
        JsonArray trades = new JsonArray();
        for (ProfessionTrade.Trade trade : professionTrade.getTrades()) {
            JsonObject obj = new JsonObject();
            obj.addProperty(DataKeys.Trade.ID, trade.id);
            obj.addProperty(DataKeys.Trade.ITEM, trade.item);
            obj.addProperty(DataKeys.Trade.COUNT, trade.count);
            obj.addProperty(DataKeys.Trade.LEVEL, trade.level);
            if (trade.reputationBuy != null) {
                obj.addProperty(DataKeys.Trade.REPUTATION_BUY, trade.reputationBuy);
            }
            if (trade.reputationSell != null) {
                obj.addProperty(DataKeys.Trade.REPUTATION_SELL, trade.reputationSell);
            }
            if (trade.outputType != null && !trade.outputType.isBlank()) {
                obj.addProperty(DataKeys.Trade.OUTPUT_TYPE, trade.outputType);
            }
            if (trade.outputSpell != null && !trade.outputSpell.isBlank()) {
                obj.addProperty(DataKeys.Trade.OUTPUT_SPELL, trade.outputSpell);
            }
            if (trade.outputSpellLevel > 0) {
                obj.addProperty(DataKeys.Trade.OUTPUT_SPELL_LEVEL, trade.outputSpellLevel);
            }
            if (trade.outputClass != null && !trade.outputClass.isBlank()) {
                obj.addProperty(DataKeys.Trade.OUTPUT_CLASS, trade.outputClass);
            }
            if (trade.outputMethod != null && !trade.outputMethod.isBlank()) {
                obj.addProperty(DataKeys.Trade.OUTPUT_METHOD, trade.outputMethod);
            }
            if (trade.outputArgsJson != null && !trade.outputArgsJson.isBlank()) {
                try {
                    obj.add(DataKeys.Trade.OUTPUT_ARGS, JsonParser.parseString(trade.outputArgsJson).getAsJsonObject());
                } catch (Exception ignored) {
                    // ignore malformed args payloads in transport serialization
                }
            }
            trades.add(obj);
        }
        root.add(DataKeys.ProfessionFile.TRADES, trades);

        JsonArray services = new JsonArray();
        for (ProfessionTrade.ServiceOption service : professionTrade.getServices()) {
            JsonObject obj = new JsonObject();
            obj.addProperty(DataKeys.Service.TYPE, service.serviceType);
            obj.addProperty(DataKeys.Service.PRICE, service.basePrice);
            obj.addProperty(DataKeys.Service.COOLDOWN_HOURS, service.cooldownHours);
            obj.addProperty(DataKeys.Service.MIN_REPUTATION, service.minReputation);
            obj.addProperty(DataKeys.Service.MIN_LEVEL, service.minLevel);
            obj.addProperty(DataKeys.Service.MAX_LEVEL, service.maxLevel);
            if (service.customParams != null && service.customParams.has(DataKeys.Service.PARAMS)) {
                obj.add(DataKeys.Service.PARAMS, service.customParams.get(DataKeys.Service.PARAMS));
            }
            services.add(obj);
        }
        root.add(DataKeys.ProfessionFile.SERVICES, services);

        return root.toString();
    }
}
