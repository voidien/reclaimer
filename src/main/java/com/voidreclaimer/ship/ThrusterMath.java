package com.voidreclaimer.ship;

/** Config-free thruster math, so it can be unit-tested. */
public final class ThrusterMath {
    public static final int MAX_SIGNAL = 15;

    private ThrusterMath() {}

    /** Redstone signal to throttle, 0 to 1. */
    public static double throttle(int signal) {
        return Math.max(0, Math.min(MAX_SIGNAL, signal)) / (double) MAX_SIGNAL;
    }

    /** Force of a Chemical Thruster: its base force, scaled by the fuel, the throttle and how well the shaft spins (capped at 1). */
    public static double chemicalForce(double baseForce, double fuelThrust, double throttle, double spin) {
        return baseForce * fuelThrust * throttle * Math.min(1.0, Math.max(0.0, spin));
    }

    /**
     * What an Ion Thruster draws and pushes this tick: the throttle and the {@code air} share it keeps ({@link #airShare}) set both,
     * so air makes it weaker, not wasteful (the owner, 2026-11-16, {@code n1116i-ion-draw}), and a buffer that cannot cover the draw
     * gives a proportional push instead of none.
     */
    public static IonDraw ionDraw(double baseForce, int fePerTick, double throttle, int stored, double air) {
        double share = Math.max(0.0, Math.min(1.0, air));
        int wanted = (int) Math.ceil(fePerTick * Math.max(0.0, Math.min(1.0, throttle)) * share - 1e-9);
        if (wanted <= 0 || stored <= 0) {
            return new IonDraw(0.0, 0);
        }
        int used = Math.min(stored, wanted);
        return new IonDraw(baseForce * share * throttle * used / (double) wanted, used);
    }

    /** The force to push with and the Forge Energy that cost. */
    public record IonDraw(double force, int energy) {}

    /**
     * How much of its force a thruster that air weakens keeps at Sable's air {@code pressure} (0 in space, 1 in full air): all of it
     * in vacuum, {@code inFullAir} of it in full air or thicker, and in a straight line between, so thin air weakens it less.
     */
    public static double airShare(double pressure, double inFullAir) {
        double air = pressure > 0.0 ? Math.min(1.0, pressure) : 0.0; // NaN reads as space
        double full = Math.max(0.0, Math.min(1.0, inFullAir));
        return 1.0 - (1.0 - full) * air;
    }

    /** mB burned this tick: the fuel's rate, scaled the same way, so a thruster that pushes less burns less. */
    public static double burn(double fuelBurn, double throttle, double spin) {
        return fuelBurn * throttle * Math.min(1.0, Math.max(0.0, spin));
    }
}
