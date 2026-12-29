package tech.syren_dev.mod.vwam.network;

import tech.syren_dev.mod.vwam.ui.TradeExecutor;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import tech.syren_dev.mod.vwam.data.VillageConfiguration;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.village.VillageManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.villager.MerchantProgressionManager;

/**
 * Packet sent from client to server when player clicks buy/sell button on trade screen.
 * Server executes the trade and sends feedback to client.
 */
public class ExecuteTradePacket implements CustomPacketPayload {
    private static final Logger LOGGER = LoggerFactory.getLogger("VillagerWorkshopsNetwork");
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("vwam", "execute_trade");

    public final int villagerEntityId;
    public final String tradeItem;
    public final boolean isBuyTrade; // true = buy from villager, false = sell to villager
    public final ResourceLocation villageId;
    public final ResourceLocation professionId;

    public ExecuteTradePacket(int villagerEntityId, String tradeItem, boolean isBuyTrade, ResourceLocation villageId, ResourceLocation professionId) {
        this.villagerEntityId = villagerEntityId;
        this.tradeItem = tradeItem;
        this.isBuyTrade = isBuyTrade;
        this.villageId = villageId;
        this.professionId = professionId;
    }

    public static void encode(ExecuteTradePacket packet, FriendlyByteBuf buf) {
        buf.writeInt(packet.villagerEntityId);
        buf.writeUtf(packet.tradeItem);
        buf.writeBoolean(packet.isBuyTrade);
        buf.writeResourceLocation(packet.villageId);
        buf.writeResourceLocation(packet.professionId);
    }

    public static ExecuteTradePacket decode(FriendlyByteBuf buf) {
        int villagerEntityId = buf.readInt();
        String tradeItem = buf.readUtf();
        boolean isBuyTrade = buf.readBoolean();
        ResourceLocation villageId = buf.readResourceLocation();
        ResourceLocation professionId = buf.readResourceLocation();
        return new ExecuteTradePacket(villagerEntityId, tradeItem, isBuyTrade, villageId, professionId);
    }

    @Override
    public net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<ExecuteTradePacket> type() {
        return new net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<ExecuteTradePacket>(ID);
    }

    public static void handle(ExecuteTradePacket packet, IPayloadContext context) {
        LOGGER.info("[PACKET] ExecuteTradePacket.handle() called");
        context.enqueueWork(() -> {
            LOGGER.info("[PACKET] Executing enqueued trade work for {} trade of item {}", packet.isBuyTrade ? "BUY" : "SELL", packet.tradeItem);
            Object player = context.player();
            if (!(player instanceof ServerPlayer serverPlayer)) {
                LOGGER.warn("ExecuteTrade packet received with invalid player type");
                return;
            }

            ServerLevel serverLevel = serverPlayer.serverLevel();
            if (serverLevel == null) {
                LOGGER.warn("Player {} has no server level!", serverPlayer.getName().getString());
                return;
            }

            // Get the merchant entity from the world
            Entity entity = serverLevel.getEntity(packet.villagerEntityId);
            if (!(entity instanceof LivingEntity merchant)) {
                LOGGER.warn("Entity {} is not a living merchant or was unloaded!", packet.villagerEntityId);
                return;
            }

            if (!serverPlayer.isAlive() || !merchant.isAlive() || serverPlayer.distanceToSqr(merchant) > 64
                    || !serverPlayer.hasLineOfSight(merchant)) {
                return;
            }

            if (merchant instanceof Villager villager) {
                String boundVillage = tech.syren_dev.mod.vwam.village.VillageDetector.getVillageId(villager);
                if (boundVillage == null
                    || !ResourceLocation.fromNamespaceAndPath("vwam", boundVillage).equals(packet.villageId)
                    || !tech.syren_dev.mod.vwam.villager.VillagerRoutineManager.getInstance()
                        .getRoutineStatus(villager).canTrade()) {
                    return;
                }
            }

            LOGGER.info("Server received ExecuteTrade packet: {} trade for {} from villager {} in village {}",
                    packet.isBuyTrade ? "BUY" : "SELL", packet.tradeItem, packet.villagerEntityId, packet.villageId);

            // Get profession trades and village config
            String professionIdStr = merchant.getPersistentData().getString("CustomProfession");
            ResourceLocation professionId = professionIdStr.isEmpty() ? packet.professionId : ResourceLocation.parse(professionIdStr);
            int villagerLevel = MerchantProgressionManager.getLevel(merchant);

            ProfessionTrade professionTrade = RegistryHandler.getInstance().getProfessionTrade(professionId, villagerLevel).orElse(null);
            if (professionTrade == null) {
                LOGGER.warn("No trades found for profession {} level {}", professionId, villagerLevel);
                return;
            }

            VillageConfiguration villageConfig = RegistryHandler.getInstance().getVillageConfiguration(packet.villageId).orElse(null);
            if (villageConfig == null) {
                LOGGER.warn("No configuration found for village {}", packet.villageId);
                return;
            }

            if (!tech.syren_dev.mod.vwam.village.ReputationEffects.canPlayerTrade(serverPlayer, packet.villageId)) {
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("§cYour reputation is too low to trade here.§r"), true);
                return;
            }

            // Find the trade in the profession
            ProfessionTrade.Trade trade = null;
            for (ProfessionTrade.Trade t : professionTrade.getTrades()) {
                boolean idMatch = t.id != null && t.id.equals(packet.tradeItem);
                boolean legacyMatch = t.item.equals(packet.tradeItem);
                if (idMatch || legacyMatch) {
                    if (packet.isBuyTrade && t.canBuyFromVillager()) {
                        trade = t;
                        break;
                    } else if (!packet.isBuyTrade && t.canSellToVillager()) {
                        trade = t;
                        break;
                    }
                }
            }

            if (trade == null) {
                LOGGER.warn("Trade not found for item {} ({} trade)", packet.tradeItem, packet.isBuyTrade ? "buy" : "sell");
                return;
            }

            VillageManager villageManager = RegistryHandler.getVillageManager();

            // Execute the trade
            String error;
            if (packet.isBuyTrade) {
                error = TradeExecutor.executeBuyTrade(serverPlayer, merchant, trade, villageManager, villageConfig, packet.villageId);
            } else {
                error = TradeExecutor.executeSellTrade(serverPlayer, merchant, trade, villageManager, villageConfig, packet.villageId);
            }

            if (error != null) {
                LOGGER.warn("Trade failed: {}", error);
                // Send error message to player - could use action bar or chat
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal(error), true);
            } else {
                LOGGER.info("Trade executed successfully for {}",  serverPlayer.getName().getString());
                // Send success message
                String successMsg = String.format("§aTraded with %s", merchant.getName().getString());
                serverPlayer.displayClientMessage(net.minecraft.network.chat.Component.literal(successMsg), true);
            }
            LOGGER.info("[PACKET] Work complete, returning");
        });
    }
}
