package com.voidreclaimer.machine;

import com.voidreclaimer.earth.SkyEra;

/**
 * What a Greenhouse makes in a second, config-free so it can be unit tested (oxygen, PR 2, 2026-11-19, the Oxygen Calls page as
 * recommended). It runs on sunlight alone: full in deep space's sun ({@link SolarOutput#share}, the Solar Panel's rule), less in
 * proportion in dimmer light, by how its top faces the sky aboard a ship, and on Ruined Earth by the sky era: dim while the planet is
 * ruined, full once it is restored. It uses water in proportion to the oxygen it makes, and makes nothing short of water.
 */
public final class GreenhouseRules {
    private GreenhouseRules() {}

    /** One second's work: the water it takes and the oxygen it gives, in millibuckets. */
    public record Second(int water, int oxygen) {
        public static final Second NONE = new Second(0, 0);
    }

    /**
     * The share of full output, 0 to 1: the sun's share at an effective sky light of {@code skyLight}, times how its top faces the sky
     * ({@code facing}, 0 to 1) and the planet's own share ({@code planet}, 1 in deep space, {@link #planet} on Earth).
     */
    public static float sun(int skyLight, float facing, float planet) {
        return SolarOutput.share(skyLight) * clamp(facing) * clamp(planet);
    }

    /** Ruined Earth's share by its sky era: {@code ruined} while no sector is restored, {@code healing} while some are, full at the end. */
    public static float planet(SkyEra era, double ruined, double healing) {
        return switch (era) {
            case RUINED -> clamp((float) ruined);
            case HEALING -> clamp((float) healing);
            case RESTORED -> 1f;
        };
    }

    /**
     * One second at {@code sun} (0 to 1): {@code oxygenRate} and {@code waterRate} mB in full sun, less in proportion, with
     * {@code waterHeld} mB of water and room for {@code oxygenSpace} mB of oxygen. Short of the second's water it makes nothing; short of
     * room it makes what fits, for that share of the water.
     */
    public static Second second(float sun, int oxygenRate, int waterRate, int waterHeld, int oxygenSpace) {
        int oxygen = Math.round(clamp(sun) * Math.max(0, oxygenRate));
        int water = Math.round(clamp(sun) * Math.max(0, waterRate));
        if (oxygen <= 0 || waterHeld < water || oxygenSpace <= 0) {
            return Second.NONE;
        }
        if (oxygenSpace < oxygen) {
            water = (int) Math.ceil(water * (double) oxygenSpace / oxygen);
            oxygen = oxygenSpace;
        }
        return new Second(water, oxygen);
    }

    private static float clamp(float share) {
        return Math.max(0f, Math.min(1f, share));
    }
}
