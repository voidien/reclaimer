package com.voidreclaimer.helper;

import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/**
 * When a low drone goes to charge, and where. Pure, so it can be unit tested. A trip sits on top of a drone's job rather than inside it: the job
 * keeps its phase and its cargo and takes up where it left off.
 */
public final class HomeTrip {
    /** A place to charge: where it is, and how near a drone must come. */
    public record Home(Vec3 at, double reach) {
        public boolean reachedFrom(Vec3 from) {
            return from.distanceTo(at) <= reach;
        }
    }

    private HomeTrip() {}

    /** Whether a drone with {@code battery} should be at home, given whether it already is on its way. A trip ends higher than it starts, or it would turn back at once. */
    public static boolean wanted(float battery, boolean onTrip, float below, float full) {
        return battery < (onTrip ? full : below);
    }

    /** The nearer of two places to charge. */
    public static Optional<Home> nearer(Vec3 from, Optional<Home> one, Optional<Home> other) {
        if (one.isEmpty() || other.isEmpty()) {
            return one.isPresent() ? one : other;
        }
        return from.distanceToSqr(one.get().at()) <= from.distanceToSqr(other.get().at()) ? one : other;
    }
}
