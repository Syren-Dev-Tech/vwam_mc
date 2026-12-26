package tech.syren_dev.mod.vwam.services;

import net.minecraft.nbt.CompoundTag;
import org.junit.Test;
import java.util.UUID;
import static org.junit.Assert.*;

public class ServiceCooldownsTest {
    @Test public void firstUseAndExactExpiryAreAvailable() {
        var data = new CompoundTag();
        UUID player = UUID.randomUUID();
        assertFalse(ServiceCooldowns.isCoolingDown(data, player, "healing", 0));
        ServiceCooldowns.start(data, player, "healing", 100, 12);
        assertTrue(ServiceCooldowns.isCoolingDown(data, player, "healing", 12099));
        assertFalse(ServiceCooldowns.isCoolingDown(data, player, "healing", 12100));
    }

    @Test public void cooldownIsPersistentAndIsolatedByPlayerAndService() {
        var data = new CompoundTag();
        UUID player = UUID.randomUUID();
        ServiceCooldowns.start(data, player, "book_exchange", 0, 72);
        CompoundTag saved = data.copy();
        assertTrue(ServiceCooldowns.isCoolingDown(saved, player, "book_exchange", 71999));
        assertFalse(ServiceCooldowns.isCoolingDown(saved, player, "book_exchange", 72000));
        assertFalse(ServiceCooldowns.isCoolingDown(saved, UUID.randomUUID(), "book_exchange", 1));
        assertFalse(ServiceCooldowns.isCoolingDown(saved, player, "healing", 1));
    }

    @Test public void nonPositiveCooldownCannotBlockFutureUse() {
        var data = new CompoundTag();
        UUID player = UUID.randomUUID();
        for (int hours : new int[] {0, -1}) {
            ServiceCooldowns.start(data, player, "healing", 20, hours);
            assertFalse(ServiceCooldowns.isCoolingDown(data, player, "healing", 20));
        }
    }
}
