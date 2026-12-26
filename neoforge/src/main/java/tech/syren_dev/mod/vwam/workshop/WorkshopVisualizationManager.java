package tech.syren_dev.mod.vwam.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Emits temporary particle markers for workshop debug visualization.
 */
public class WorkshopVisualizationManager {
    private static final List<Marker> MARKERS = new ArrayList<>();

    private record Marker(net.minecraft.resources.ResourceKey<Level> dimension, BlockPos pos, int remainingTicks) {}

    public static void markLowLightBlocks(ServerLevel level, List<BlockPos> positions, int durationTicks) {
        if (positions == null || positions.isEmpty() || durationTicks <= 0) {
            return;
        }
        for (BlockPos pos : positions) {
            MARKERS.add(new Marker(level.dimension(), pos.immutable(), durationTicks));
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (MARKERS.isEmpty()) {
            return;
        }

        Iterator<Marker> it = MARKERS.iterator();
        List<Marker> next = new ArrayList<>();

        while (it.hasNext()) {
            Marker marker = it.next();
            ServerLevel level = event.getServer().getLevel(marker.dimension());
            if (level != null) {
                level.sendParticles(
                        new DustParticleOptions(new Vector3f(1.0f, 0.0f, 0.0f), 1.2f),
                        marker.pos().getX() + 0.5D,
                        marker.pos().getY() + 1.05D,
                        marker.pos().getZ() + 0.5D,
                        6,
                        0.20D,
                        0.15D,
                        0.20D,
                        0.0D
                );
            }

            int remaining = marker.remainingTicks() - 1;
            if (remaining > 0) {
                next.add(new Marker(marker.dimension(), marker.pos(), remaining));
            }
            it.remove();
        }

        MARKERS.addAll(next);
    }
}
