package com.voidreclaimer.flight;

import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * What the hull of a ship that stops takes off a body aboard it, added up into one crash. A client sees a ship that stops dead slow down over two
 * or three ticks, as Sable blends its poses from one snapshot to the next, so the body on its wall is stopped a part at a time: judged by the
 * tick, one crash would be told as two, or as none if no part is over the line by itself. Any other hit is judged as it comes. Pure.
 */
final class HullStop {
    /** The most ticks a stop is added up over: longer is a ship that brakes. */
    static final int MOST_TICKS = 5;
    /** Taken off in a tick, too little to count: rounding, and what a body at rest on a hull loses. Blocks a tick, squared. */
    private static final double NOTHING = 1.0E-6;

    @Nullable
    private Vec3 sum;
    private int ticks;
    private int last;

    /**
     * The speed to judge as a crash after tick {@code now}, in which the body lost {@code took} of what it brought into a hit; {@code slowing} says
     * the hull it flies with is slower than it was. {@link Vec3#ZERO} while a stop is still being added up.
     */
    Vec3 tick(int now, Vec3 took, boolean slowing) {
        if (sum != null && now - last > 1) {
            sum = null;
        }
        boolean something = took.lengthSqr() > NOTHING;
        if (sum == null) {
            if (!slowing || !something) {
                return took;
            }
            sum = Vec3.ZERO;
            ticks = 0;
        }
        sum = sum.add(took);
        ticks++;
        last = now;
        if (something && ticks < MOST_TICKS) {
            return Vec3.ZERO;
        }
        Vec3 all = sum;
        sum = null;
        return all;
    }
}
