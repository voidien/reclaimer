package com.voidreclaimer.ship;

/**
 * Whether to tell a pilot who holds a push that the vessel's thrusters have run dry: with flat batteries a ship only crawls on what its solar
 * panels give, and the Helm's energy row waits for the HUD Link, so without a word the pilot takes the keys for broken (play finding of
 * 12-23e). Told once a press, after {@link #WAIT} ticks of pushing on empty. Pure: one step a tick.
 *
 * @param empty ticks pushed on empty so far in this press
 * @param told whether this press has been told of
 */
public record OutOfPower(int empty, boolean told) {
    /** Ticks on empty before the pilot is told: a tank that a tick's supply fills and a tick's push drains is no news at once. */
    static final int WAIT = 10;
    /** At or under this share of what the thrusters hold they are empty: fed less than they burn, their tanks stand at about nothing. */
    static final double EMPTY_SHARE = 0.02;
    /** No key held. */
    static final OutOfPower IDLE = new OutOfPower(0, false);

    /** The next tick's state, from whether the pilot asks for a push and whether the thrusters are empty ({@link #dry}). */
    OutOfPower next(boolean pushing, boolean dry) {
        if (!pushing) {
            return IDLE;
        }
        int now = dry ? Math.min(empty + 1, WAIT) : 0;
        return new OutOfPower(now, told || now >= WAIT);
    }

    /** How much of a push has to be along the way asked for a thruster to count toward it: a diagonal counts the engines of both its ways. */
    private static final double ALONG = 0.5;

    /**
     * What {@code thrusters} that push the way the pilot asks ({@code way}, in the ship frame) are out of, as {@link #dry(double, double, double,
     * double)} says. The others do not count: the jets that only turn the ship stay charged while the main engines run dry.
     */
    @javax.annotation.Nullable
    static String dry(java.util.List<ThrusterLike> thrusters, org.joml.Vector3dc way) {
        if (way.lengthSquared() == 0.0) {
            return null;
        }
        org.joml.Vector3d unit = new org.joml.Vector3d(way).normalize();
        double energy = 0, energyCapacity = 0, fuel = 0, fuelCapacity = 0;
        for (ThrusterLike t : thrusters) {
            if (Ships.unit(t.pushDirection()).dot(unit) > ALONG) {
                PropulsionThrusters.Held held = HelmBlockEntity.held(t);
                energy += held.energy();
                energyCapacity += held.energyCapacity();
                fuel += held.fuel();
                fuelCapacity += held.fuelCapacity();
            }
        }
        return dry(energy, energyCapacity, fuel, fuelCapacity);
    }

    /**
     * What the thrusters that push the way asked are out of: "energy", "fuel", or "both" for a vessel with both kinds that way; null while
     * either has some left, since those still push, or with none that way.
     */
    @javax.annotation.Nullable
    static String dry(double energy, double energyCapacity, double fuel, double fuelCapacity) {
        boolean electric = energyCapacity > 0;
        boolean burning = fuelCapacity > 0;
        if (!electric && !burning || electric && energy > energyCapacity * EMPTY_SHARE || burning && fuel > fuelCapacity * EMPTY_SHARE) {
            return null;
        }
        return electric && burning ? "both" : electric ? "energy" : "fuel";
    }
}
