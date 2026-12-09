package com.voidreclaimer.energy;

import com.voidreclaimer.Config;

/** Energy tuning in per-tick units, decoupled from the config so the simulation can be unit tested. */
public record EnergyRules(
        float capacity,
        float idleDrainPerTick,
        float sunChargePerTick,
        float emergencyChargePerTick,
        float reserveFraction,
        float restartFraction) {
    private static final float TICKS_PER_SECOND = 20f;

    /** Config rates with the body's core capacity and solar multiplier, which a Solar Core raises with each {@code dysonTier}. */
    public static EnergyRules forBody(com.voidreclaimer.api.body.BodyStats body, int dysonTier) {
        return forBody(body, dysonTier, 0f);
    }

    /** The same, with {@code swarmSolar} (0.25 is +25%) the share the swarm past tier 2 adds to a Solar Core's charge. */
    public static EnergyRules forBody(com.voidreclaimer.api.body.BodyStats body, int dysonTier, float swarmSolar) {
        EnergyRules base = fromConfig();
        return new EnergyRules(body.energyCapacity(), base.idleDrainPerTick,
                base.sunChargePerTick * body.solarRate() * solarMultiplier(body.dysonSolar(), dysonTier, swarmSolar),
                base.emergencyChargePerTick, base.reserveFraction, base.restartFraction);
    }

    /**
     * What a body's solar rate is multiplied by: {@code dysonSolar} more for each Dyson tier, and then {@code swarmSolar} more on top for
     * the swarm past tier 2. Only a body whose cores take Dyson light ({@code dysonSolar} above 0, a Solar Core) gains either.
     */
    public static float solarMultiplier(float dysonSolar, int dysonTier, float swarmSolar) {
        float tiers = 1f + dysonSolar * dysonTier;
        return dysonSolar > 0f ? tiers * (1f + Math.max(swarmSolar, 0f)) : tiers;
    }

    public static EnergyRules fromConfig() {
        return new EnergyRules(
                Config.ENERGY_CAPACITY.get().floatValue(),
                Config.ENERGY_IDLE_DRAIN.get().floatValue() / TICKS_PER_SECOND,
                Config.ENERGY_SUN_CHARGE.get().floatValue() / TICKS_PER_SECOND,
                Config.ENERGY_EMERGENCY_CHARGE.get().floatValue() / TICKS_PER_SECOND,
                Config.ENERGY_RESERVE_FRACTION.get().floatValue(),
                Config.ENERGY_RESTART_FRACTION.get().floatValue());
    }
}
