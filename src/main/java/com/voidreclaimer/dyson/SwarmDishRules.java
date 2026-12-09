package com.voidreclaimer.dyson;

/**
 * The Swarm Dish's power, config-free (the owner's answers of 2026-12-06, rows n1206d-swarm-power and n1206f-swarm-dish-power): the
 * swarm beams {@code perSatellite} Forge Energy a tick for each light satellite at Dyson tier 1, half as much again for each tier above
 * (2, 3, 4.5 and 6.75 at tiers 1 to 4 with the default 2), shared evenly among the loaded dishes that see the sun. 51 satellites at
 * tier 2 give 153 FE a tick; 500 at tier 4 about 3,400.
 */
public final class SwarmDishRules {
    /** How much more each tier above the first beams per satellite. */
    public static final double PER_TIER = 1.5;

    private SwarmDishRules() {}

    /** Forge Energy a tick one light satellite beams at {@code tier}: none at tier 0. */
    public static double perSatellite(int tier, double perSatelliteAtTierOne) {
        if (tier <= 0 || perSatelliteAtTierOne <= 0) {
            return 0;
        }
        return perSatelliteAtTierOne * Math.pow(PER_TIER, Math.min(tier, DysonTiers.MAX_TIER) - 1);
    }

    /** Forge Energy a tick the whole swarm beams down, for every dish together, capped at what an int holds. */
    public static long swarmPower(long lightSatellites, int tier, double perSatelliteAtTierOne) {
        double power = Math.max(0, lightSatellites) * perSatellite(tier, perSatelliteAtTierOne);
        return (long) Math.min(Integer.MAX_VALUE, Math.floor(power));
    }

    /** One dish's even share of {@code power} among {@code dishes} that see the sun; none when it is not one of them. */
    public static int share(long power, int dishes) {
        return dishes <= 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, power / dishes);
    }

    /** {@code stored} after a tick that made {@code made}, never past {@code capacity}. */
    public static int charge(int stored, int made, int capacity) {
        return (int) Math.max(0, Math.min((long) capacity, (long) stored + Math.max(0, made)));
    }
}
