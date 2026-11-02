package com.voidreclaimer.earth;

import com.voidreclaimer.Config;
import net.minecraft.world.level.Level;

/**
 * Earth's air: thin over a ruined planet, and thicker with every sector restored. {@code SablePressureMixin} sets this under
 * Sable's air pressure, which is the one number balloons, propellers and thrusters all read, so terraforming lifts airships
 * with no code of theirs. The planet's own map decides it, so a client and the server agree with nothing sent.
 */
public final class EarthAir {
    private EarthAir() {}

    /** How much of its full pressure {@code level}'s air has, 0 to 1. Anywhere but Earth it has it all. */
    public static double share(Level level) {
        if (!level.dimension().equals(RuinedEarth.DIMENSION)) {
            return 1.0;
        }
        return EarthAtmosphere.airShare(SectorMap.of(level).fraction(), Config.EARTH_THIN_AIR.get());
    }
}
