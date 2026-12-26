package tech.syren_dev.mod.vwam.services;

import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

/** Stored on the providing villager, independently for each player and service. */
final class ServiceCooldowns {
    private ServiceCooldowns() {}

    private static String key(UUID player, String service) {
        return "VWAM_Service_" + service + "_" + player;
    }

    static boolean isCoolingDown(CompoundTag data, UUID player, String service, long now) {
        return data.getLong(key(player, service)) > now;
    }

    static void start(CompoundTag data, UUID player, String service, long now, int hours) {
        // A Minecraft day is 24,000 ticks, not 24 real-world hours.
        data.putLong(key(player, service), now + Math.max(0L, hours) * 1000L);
    }
}
