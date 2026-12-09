package com.voidreclaimer.shield;

/**
 * How much of a Climate Shield pylon's stress the Dyson swarm carries (swarm-shield-power, the owner's answer n1206f-swarm-shield-share: "up
 * to a quarter"): Forge Energy fed into the pylon, from a Swarm Dish, stands in for part of the shaft's stress, so trusses still carry the
 * rest and the shell still matters. Config-free and pure, so it is unit-tested; {@link PylonBlockEntity} feeds it.
 */
public final class PylonSwarm {
    private PylonSwarm() {}

    /**
     * The share of the pylon's stress carried, from 0 to {@code most}: in proportion to the Forge Energy it took a tick, on average, against
     * {@code fullFe}, the FE a tick that carries all of {@code most}. None with no energy, a {@code fullFe} of 0 or less, or a {@code most} of 0.
     */
    public static double carried(double fePerTick, double fullFe, double most) {
        if (fePerTick <= 0 || fullFe <= 0 || most <= 0) {
            return 0;
        }
        return Math.min(1.0, most) * Math.min(1.0, fePerTick / fullFe);
    }

    /** The stress, in SU per RPM, a pylon of {@code base} asks of its shaft with {@code carried} of it carried by the swarm. */
    public static double stress(double base, double carried) {
        return base * (1.0 - Math.max(0.0, Math.min(1.0, carried)));
    }
}
