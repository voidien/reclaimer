package com.voidreclaimer.body.waker;

import com.voidreclaimer.api.body.WakerStats;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The numbers a Waker's charge goes by (pure). */
public final class WakerRules {
    private static final float TICKS_PER_SECOND = 20f;
    /** How long the boom takes to reach out, and to fold back. */
    static final double SWING_TICKS = 12.0;
    /** The coil's turn at full speed, in degrees a tick, and how long it takes to get there. */
    static final double SPIN = 36.0;
    /** Energy is spent in small floats: a charge that has just enough is not refused its last tick for their rounding. */
    private static final float ROUNDING = 1.0e-3f;

    private WakerRules() {}

    /** How many ticks a charge takes, at least one. */
    public static int ticks(WakerStats stats) {
        return Math.max(1, Math.round(stats.seconds() * TICKS_PER_SECOND));
    }

    /** What one tick of it costs. */
    public static float price(WakerStats stats) {
        return stats.energyPerSecond() / TICKS_PER_SECOND;
    }

    public static boolean affords(float energy, float price) {
        return energy + ROUNDING >= price;
    }

    /** How far {@code from} is from the nearest point of the block at {@code pos}, squared. */
    public static double distanceSqr(Vec3 from, BlockPos pos) {
        return from.distanceToSqr(Mth.clamp(from.x, pos.getX(), pos.getX() + 1.0), Mth.clamp(from.y, pos.getY(), pos.getY() + 1.0),
                Mth.clamp(from.z, pos.getZ(), pos.getZ() + 1.0));
    }

    /** How far the boom is out at {@code now}, 0 folded to 1 reaching: it goes back from wherever it was when the charge stopped. */
    public static double out(WakerCharge charge, double now) {
        if (!charge.any() || now < charge.from()) {
            return 0.0;
        }
        double at = smooth((Math.min(now, charge.ended() ? charge.until() : now) - charge.from()) / SWING_TICKS);
        return charge.ended() ? at * (1.0 - smooth((now - charge.until()) / SWING_TICKS)) : at;
    }

    /** How far the coil has turned at {@code now}, in degrees: it winds up with the boom, and down as that folds back. */
    public static double turned(WakerCharge charge, double now) {
        if (!charge.any() || now < charge.from()) {
            return 0.0;
        }
        double ran = Math.min(now, charge.ended() ? charge.until() : now) - charge.from();
        double up = Math.min(ran, SWING_TICKS);
        double angle = SPIN * (up * up / (2 * SWING_TICKS) + (ran - up));
        if (charge.ended()) {
            double down = Mth.clamp(now - charge.until(), 0.0, SWING_TICKS);
            angle += SPIN * up / SWING_TICKS * (down - down * down / (2 * SWING_TICKS));
        }
        return angle % 360.0;
    }

    /** How much of the charge is done at {@code now}, 0 to 100. */
    public static int percent(WakerCharge charge, long now) {
        return (int) Mth.clamp(100L * (now - charge.from()) / Math.max(1, charge.ticks()), 0L, 100L);
    }

    private static double smooth(double t) {
        double at = Mth.clamp(t, 0.0, 1.0);
        return at * at * (3.0 - 2.0 * at);
    }
}
