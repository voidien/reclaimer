package com.voidreclaimer.railgun;

import net.minecraft.world.phys.Vec3;

/** A railgun's numbers, free of the game so they can be tested alone. */
public final class RailgunMath {
    private static final int TICKS_PER_SECOND = 20;

    private RailgunMath() {}

    /** Whether a storm of {@code strength} knocks a crate this second, for a roll from 0 to 1. */
    public static boolean knocked(double roll, double chance, double strength) {
        return roll < chance * strength;
    }

    /** Where a crate is, {@code share} of the way from {@code from} to {@code to}. */
    public static Vec3 along(Vec3 from, Vec3 to, double share) {
        return from.lerp(to, Math.max(0.0, Math.min(1.0, share)));
    }

    /** How a knocked crate drifts: on along its way, at {@code onward} blocks a tick, and {@code aside} off to one side. */
    public static Vec3 drift(Vec3 from, Vec3 to, double onward, double aside, boolean left) {
        Vec3 way = to.subtract(from);
        if (way.lengthSqr() < 1.0E-6) {
            return Vec3.ZERO;
        }
        Vec3 forward = way.normalize();
        Vec3 side = Math.abs(forward.y) > 0.99 ? new Vec3(1.0, 0.0, 0.0) : forward.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        return forward.scale(onward).add(side.scale(left ? aside : -aside));
    }

    /** How many ticks a crate takes over {@code distance} blocks at {@code speed} blocks a second: never no time at all. */
    public static int flightTicks(double distance, double speed) {
        return Math.max(1, (int) Math.ceil(distance / speed * TICKS_PER_SECOND));
    }
}
