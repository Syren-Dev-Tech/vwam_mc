package tech.syren_dev.mod.vwam.events;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.village.VillageLocationRegistry;
import tech.syren_dev.mod.vwam.village.VillageManager;
import tech.syren_dev.mod.vwam.village.VillageSavedData;

/**
 * Periodically syncs runtime village stockpiles into persistent SavedData (.dat).
 */
public class VillagePersistenceEventHandler {
    private static final int SYNC_INTERVAL_TICKS = 200;
    private static final int BOOTSTRAP_WINDOW_TICKS = 24000; // 1 in-game day
    private static int tickCounter = 0;
    private static long startupTick = -1;

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        if (tickCounter < SYNC_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        ServerLevel overworld = event.getServer().getLevel(Level.OVERWORLD);
        if (overworld == null) {
            return;
        }

        VillageSavedData data = VillageSavedData.get(overworld);

        if (startupTick < 0) {
            startupTick = event.getServer().getTickCount();
        }
        if (!data.isBootstrapComplete() && event.getServer().getTickCount() - startupTick >= BOOTSTRAP_WINDOW_TICKS) {
            data.setBootstrapComplete(true);
        }

        VillageLocationRegistry registry = VillageLocationRegistry.getInstance();
        event.getServer().getPlayerList().getPlayers().forEach(player -> {
            if (player.level() instanceof ServerLevel playerLevel && playerLevel.dimension() == Level.OVERWORLD) {
                registry.discoverVillageAt(playerLevel, player.blockPosition());
            }
        });

        VillageManager manager = RegistryHandler.getVillageManager();

        for (VillageManager.Village village : manager.getAllVillages()) {
            ResourceLocation key = village.getVillageId();
            String villagePath = key.getPath();

            VillageSavedData.StoredVillage stored = data.getStoredVillage(villagePath);
            if (stored == null) {
                stored = data.getOrCreateVillage(villagePath, village.getDisplayName(), net.minecraft.core.BlockPos.ZERO);
            }

            data.setStockpile(villagePath, village.getStockpile().getAllItems());
        }
    }
}
