package com.voidreclaimer.dyson;

import com.voidreclaimer.Config;
import com.voidreclaimer.earth.RuinedEarth;
import net.minecraft.world.level.Level;

/**
 * Mirrored light (the owner's answers of 2026-12-06, rows n1206d-swarm-earth and n1206f-swarm-earth-speed): the swarm's light
 * satellites brighten Ruined Earth's sun, so a Terraforming Spire charges, and a Greenhouse works, up to {@code dyson.earthLightBonus}
 * (+50%) faster at {@value DysonTiers#SWARM_FULL} light satellites, rising evenly from none. Only on Ruined Earth.
 */
public final class MirroredLight {
    private MirroredLight() {}

    /** 1 and up: how much faster a machine works with {@code light} satellites beaming and {@code bonusAtFull} at a full swarm. */
    public static double factor(long light, double bonusAtFull) {
        double share = Math.max(0, Math.min(light, DysonTiers.SWARM_FULL)) / (double) DysonTiers.SWARM_FULL;
        return 1.0 + Math.max(0.0, bonusAtFull) * share;
    }

    /** The factor at {@code level}: by the swarm's light satellites on Ruined Earth, 1 anywhere else. */
    public static double at(Level level) {
        if (!level.dimension().equals(RuinedEarth.DIMENSION)) {
            return 1.0;
        }
        return factor(DysonSphereData.of(level).lightSatellites(), Config.DYSON_EARTH_LIGHT_BONUS.get());
    }
}
