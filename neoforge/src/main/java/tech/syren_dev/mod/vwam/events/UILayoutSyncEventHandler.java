package tech.syren_dev.mod.vwam.events;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.minecraft.server.level.ServerPlayer;
import tech.syren_dev.mod.vwam.network.UILayoutSyncManager;

public class UILayoutSyncEventHandler {
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            UILayoutSyncManager.syncToPlayer(serverPlayer);
        }
    }
}
