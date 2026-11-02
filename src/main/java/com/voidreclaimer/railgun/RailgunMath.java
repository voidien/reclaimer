package com.voidreclaimer.railgun;

/** A railgun's numbers, free of the game so they can be tested alone. */
public final class RailgunMath {
    private static final int TICKS_PER_SECOND = 20;

    private RailgunMath() {}

    /** How many ticks a crate takes over {@code distance} blocks at {@code speed} blocks a second: never no time at all. */
    public static int flightTicks(double distance, double speed) {
        return Math.max(1, (int) Math.ceil(distance / speed * TICKS_PER_SECOND));
    }
}
