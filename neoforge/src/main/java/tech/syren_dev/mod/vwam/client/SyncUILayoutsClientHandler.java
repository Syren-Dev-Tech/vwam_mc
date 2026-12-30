package tech.syren_dev.mod.vwam.client;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.syren_dev.mod.vwam.network.SyncUILayoutsPacket;

public final class SyncUILayoutsClientHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:SyncUILayoutsClientHandler");

    private SyncUILayoutsClientHandler() {
    }

    public static void handle(SyncUILayoutsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            boolean applied = false;
            try {
                Class<?> registry = Class.forName("tech.syren_dev.lib.slml.builder.xml.RuntimeLayoutRegistry");
                var method = registry.getMethod("replaceAll", java.util.Map.class);
                method.invoke(null, packet.layouts);
                applied = true;
            } catch (Exception ignored) {
                // SLML runtime sync support not present in classpath.
            }

            if (applied) {
                boolean hasTrade = packet.layouts.containsKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vwam", "ui/villager_trade_screen"));
                LOGGER.debug("Applied synced UI layouts via SLML RuntimeLayoutRegistry: {} entries (has vwam:ui/villager_trade_screen={})", packet.layouts.size(), hasTrade);
            } else {
                LOGGER.warn("Received {} synced UI layouts, but SLML RuntimeLayoutRegistry is unavailable. Ensure your client is using the rebuilt local SLML artifact.", packet.layouts.size());
            }
        });
    }
}
