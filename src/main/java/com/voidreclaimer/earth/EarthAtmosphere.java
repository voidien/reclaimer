package com.voidreclaimer.earth;

/**
 * How much of the ruined atmosphere is left, pure. Smog is the sky's fog ({@link SkyLook#blend}); Acid Drizzle falls
 * everywhere but over restored ground, thinner with every sector restored.
 */
public final class EarthAtmosphere {
    private EarthAtmosphere() {}

    /** Acid Drizzle at the column (x, z), 0 to 1: none in a restored sector, otherwise what the planet has left. */
    public static float drizzle(SectorMap map, int x, int z) {
        return map.isRestored(Sectors.at(x, z)) ? 0f : 1f - map.fraction();
    }

    /** How much of its full pressure the air has, given how much of the planet is restored: {@code thin} over a ruined one, all of it over a healed one. */
    public static double airShare(float restored, double thin) {
        return thin + (1.0 - thin) * restored;
    }

    /**
     * The share of its speed a vessel is given back after a physics step of {@code seconds} on Earth, so that Earth's drag holds it back only
     * as much as the air has of its full pressure, {@code share} (the owner's answer of 2026-11-14, i041). Sable's drag ({@code universal_drag},
     * {@code drag} a second) takes that share of a vessel's speed each second whatever the air (measured: 9% a second at 0.09, at mass 10 and
     * 138 alike), so the give-back is what thin air would not have taken: 1 in full air, more than 1 in thin, and 1 with no drag. Pure.
     */
    public static double dragGiveBack(double drag, double share, double seconds) {
        if (!(drag > 0.0) || !(seconds > 0.0) || Double.isInfinite(drag) || Double.isInfinite(seconds) || Double.isNaN(share)) {
            return 1.0;
        }
        double thin = 1.0 - Math.max(0.0, Math.min(1.0, share));
        return Math.exp(drag * thin * seconds);
    }

    /** Rocks a second in the debris belt, given how much of the planet is restored and the config's rate over a ruined one. */
    public static float beltRocks(float restored, double perSecond, double floor) {
        return (float) Math.max(0.0, Math.max(floor, 1.0 - restored) * perSecond);
    }

    /** Condition one second outdoors takes from each section, given the config's rate per minute. */
    public static float wearPerSecond(float strength, double perMinute) {
        return (float) (strength * perMinute / 60.0);
    }

    /** Drops to draw in one client tick, at most {@code max}; a strength above 0 always draws one. */
    public static int drops(float strength, int max) {
        return strength <= 0f ? 0 : Math.max(1, Math.round(strength * max));
    }
}
