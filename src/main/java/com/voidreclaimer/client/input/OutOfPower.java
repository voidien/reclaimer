package com.voidreclaimer.client.input;

/**
 * Whether to tell a pilot who holds a push that the vessel's thrusters have run dry: with flat batteries a ship only crawls on what its solar
 * panels give, and the Helm's energy row waits for the HUD Link, so without a word the pilot takes the keys for broken (play finding of
 * 12-23e). Told once a press, after {@link #WAIT} ticks of pushing on empty. Pure: one step a tick.
 *
 * @param empty ticks pushed on empty so far in this press
 * @param told whether this press has been told of
 */
record OutOfPower(int empty, boolean told) {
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

    /**
     * What the thrusters are out of: "energy", "fuel", or "both" for a vessel that carries both kinds; null while any kind it carries has
     * some left, since those thrusters still push, or while it carries none.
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
