package tech.syren_dev.mod.vwam.village;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;

public final class VillageWorkEffects {
    private VillageWorkEffects() {}

    public static void playWorkComplete(Villager villager) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }

        level.sendParticles(
                ParticleTypes.HAPPY_VILLAGER,
                villager.getX(),
                villager.getY() + 1.0D,
                villager.getZ(),
                8,
                0.3D,
                0.3D,
                0.3D,
                0.0D
        );
    }

    public static void playAngry(Villager villager) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }

        level.sendParticles(
                ParticleTypes.ANGRY_VILLAGER,
                villager.getX(),
                villager.getY() + 1.0D,
                villager.getZ(),
                6,
                0.25D,
                0.25D,
                0.25D,
                0.0D
        );
    }
}
