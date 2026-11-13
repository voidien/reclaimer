package com.voidreclaimer.flight;

import com.voidreclaimer.body.CrashRules;

/**
 * How much G-force harms a body (G-force, step 3), as a share of its health under its plating, and where that harm goes. Pure, so it is
 * unit tested. The owner's answers (docs/design/plans.md, "G-force"): over the held limit, or a reading over the instant limit, the frame
 * wears first, then the other sections at random, then health.
 */
public final class GForceHarm {
    /** The least health a hurt takes, in points: smaller harm is gathered until it comes to this, as a hurt every tick would be lost to vanilla's half second of grace. */
    public static final float LEAST_HURT = 1.0f;
    /** Vanilla's grace after a hurt, in ticks: a hurt no bigger than the last is lost while more than this is left. */
    public static final int GRACE_FROM = 10;
    private static final double TICKS_PER_SECOND = 20.0;

    private GForceHarm() {}

    /**
     * One tick's harm from a held {@code load} over the held {@code limit}: {@code perSecond} each second at twice the limit, in step with
     * how far over it is ({@link GForce#over}), so a load 10% over takes a tenth of it. Nothing at or under the limit, or with a limit or
     * a rate of 0 or less.
     */
    public static double held(double load, double limit, double perSecond) {
        return perSecond > 0.0 ? GForce.over(load, limit) * perSecond / TICKS_PER_SECOND : 0.0;
    }

    /**
     * The harm of one tick's {@code reading} over the instant {@code limit}: the crash curve ({@link CrashRules#healthShare}) in g, growing
     * with the square of how far over the limit it is, to {@code atTop} at a stop from the body's top speed, {@code top} in g
     * ({@link GForce#impact} of it). Nothing at or under the limit, with a limit of 0 or less, or for a reading that is not a number.
     */
    public static double instant(double reading, double limit, double top, double atTop) {
        if (!(limit > 0.0) || !(reading > limit) || !Double.isFinite(reading) || !(atTop > 0.0)) {
            return 0.0;
        }
        return CrashRules.healthShare(reading, Double.isFinite(top) ? top : limit, limit, atTop);
    }

    /**
     * Where {@code harm} goes: into each section's {@code rooms} in turn as wear, the frame's first and then the rest in the order the
     * caller chose at random, and what none has room for into health. A room is how much wear a section can still take; a share of
     * health spared costs it {@code wearPerHarm} of wear, so at 0 nothing is worn and it all goes to health. Returns
     * {@code rooms.length + 1} values: the wear for each section, then the share of health. Nothing for harm of 0 or less, or that is
     * not a number.
     */
    public static double[] spread(double harm, double[] rooms, double wearPerHarm) {
        double[] out = new double[rooms.length + 1];
        if (!(harm > 0.0) || Double.isInfinite(harm)) {
            return out;
        }
        double left = harm;
        for (int i = 0; i < rooms.length && left > 0.0 && wearPerHarm > 0.0 && Double.isFinite(wearPerHarm); i++) {
            double spared = Math.min(left, Math.max(0.0, rooms[i]) / wearPerHarm);
            out[i] = spared * wearPerHarm;
            left -= spared;
        }
        out[rooms.length] = left;
        return out;
    }

    /**
     * The hurt that {@code owed} harm comes to now, in health points: {@code owed} of {@code health}, once that is at least
     * {@link #LEAST_HURT} and vanilla's grace after the last hurt ({@code invulnerableTime} ticks left) would not swallow it; else 0, and
     * the harm stays owed. Never more than a float holds.
     */
    public static float due(double owed, double health, int invulnerableTime) {
        double damage = owed * health;
        if (!(damage >= LEAST_HURT) || invulnerableTime > GRACE_FROM) {
            return 0f;
        }
        return (float) Math.min(damage, Float.MAX_VALUE);
    }
}
