package tech.syren_dev.mod.vwam.network;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads XML layouts from server datapacks and sends them to clients.
 */
public final class UILayoutSyncManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:UILayoutSyncManager");

    private UILayoutSyncManager() {
    }

    public static Map<ResourceLocation, String> loadLayouts(ResourceManager resourceManager) {
        Map<ResourceLocation, String> layouts = new HashMap<>();
        if (resourceManager == null) {
            return layouts;
        }

        Map<ResourceLocation, Resource> resources = resourceManager.listResources("ui", path -> path.getPath().endsWith(".xml"));
        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            ResourceLocation fileId = entry.getKey();
            String path = fileId.getPath();
            if (!path.endsWith(".xml")) {
                continue;
            }

            ResourceLocation layoutId = ResourceLocation.fromNamespaceAndPath(fileId.getNamespace(), path.substring(0, path.length() - 4));
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8))) {
                StringBuilder xml = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    xml.append(line).append('\n');
                }
                layouts.put(layoutId, xml.toString());
            } catch (IOException e) {
                LOGGER.warn("Failed reading UI layout {}", fileId, e);
            }
        }

        return layouts;
    }

    public static void syncToPlayer(ServerPlayer player) {
        Map<ResourceLocation, String> layouts = loadLayouts(player.server.getResourceManager());
        player.connection.send(new SyncUILayoutsPacket(layouts));
        LOGGER.debug("Synced {} UI layouts to {}", layouts.size(), player.getName().getString());
    }
}
