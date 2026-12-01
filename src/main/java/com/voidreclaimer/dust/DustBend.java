package com.voidreclaimer.dust;

import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * Dust clouds bend toward a black hole (black holes, the owner's 2026-11-08 tick): within a black hole's reach the dust field is read at a
 * point drawn out from it along the same ray, farther out the nearer the middle. So space near a hole shows a wider shell of the field
 * squeezed in: a cloud there is drawn toward the hole, stretched along the way in and narrowed across it, and dust lies thicker the nearer
 * the middle. At the reach and beyond nothing changes, and the change is smooth across it.
 *
 * <p>The field radius read for a distance {@code r} is {@code r + DRAW × reach × (1 − r/reach)²}: never less than {@code r}, and rising
 * with {@code r} at at least {@code 1 − 2 × DRAW} a block, so the bend never folds. The field's own points nearer the middle than
 * {@code DRAW × reach} are shown nowhere: the hole has drawn them in.
 *
 * <p>Pure and deterministic: the client (drag, sensor, scanner marks) and the server (dust gain, drag) bend alike for the same hole. The
 * constants are not configurable for the same reason as {@link DustField}'s.
 */
public final class DustBend {
    /** How far out the very middle reads the field, as a share of the reach: the most a point is drawn. Under half, so it never folds. */
    public static final double DRAW = 0.35;
    /** How much thicker the dust is at the middle, falling to nothing at the reach. */
    public static final double THICKEN = 0.5;

    /** A black hole as the bend sees it: its middle, and the reach of its pull, which the bend reaches too. */
    public record Hole(Vec3 centre, double reach) {}

    /** Where to find the hole that bends the dust at a point, if any. */
    @FunctionalInterface
    public interface Source {
        /** No black holes: the field as it always was. */
        Source NONE = at -> null;

        /** The black hole whose reach holds {@code at}, or null. */
        @Nullable
        Hole at(Vec3 at);

        /**
         * What {@link #at} answers by now: while two calls give equal states, it answers alike for every point, so what was worked out
         * from its answers may be kept (the scanner's cloud outlines). A source that answers as {@link #NONE} does may give {@code NONE}.
         * By default a new object each call, equal to no other, so nothing is kept; {@code NONE}'s own is itself.
         */
        default Object state() {
            return this == NONE ? NONE : new Object();
        }
    }

    private DustBend() {}

    /** The point the field is read at for {@code at}: {@code at} itself outside the reach. */
    public static Vec3 read(@Nullable Hole hole, Vec3 at) {
        if (hole == null || !(hole.reach() > 0.0)) {
            return at;
        }
        Vec3 off = at.subtract(hole.centre());
        double r = off.length();
        if (r >= hole.reach()) {
            return at;
        }
        double out = outward(r, hole.reach());
        if (r < 1.0E-9) {
            // The very middle reads a point straight up its shell: any direction is as good, and this one is the same on both sides.
            return hole.centre().add(0.0, out, 0.0);
        }
        return hole.centre().add(off.scale(out / r));
    }

    /**
     * Where the field's point {@code fieldPoint} is shown: the point whose {@link #read} it is. The field's points the hole has drawn in
     * (nearer its middle than {@code DRAW × reach}) are shown at the middle, so a scanner's mark of them shrinks into the hole.
     */
    public static Vec3 shown(@Nullable Hole hole, Vec3 fieldPoint) {
        if (hole == null || !(hole.reach() > 0.0)) {
            return fieldPoint;
        }
        Vec3 off = fieldPoint.subtract(hole.centre());
        double rf = off.length();
        if (rf >= hole.reach()) {
            return fieldPoint;
        }
        double r = inward(rf, hole.reach());
        return r <= 0.0 || rf < 1.0E-9 ? hole.centre() : hole.centre().add(off.scale(r / rf));
    }

    /** How many times thicker the dust is at {@code at}: 1 outside the reach, {@code 1 + THICKEN} at the middle. */
    public static double thicken(@Nullable Hole hole, Vec3 at) {
        if (hole == null || !(hole.reach() > 0.0)) {
            return 1.0;
        }
        double u = 1.0 - at.distanceTo(hole.centre()) / hole.reach();
        return u <= 0.0 ? 1.0 : 1.0 + THICKEN * u * u;
    }

    /** The field radius read at distance {@code r} from the middle, inside {@code reach}. */
    static double outward(double r, double reach) {
        double u = 1.0 - r / reach;
        return r + DRAW * reach * u * u;
    }

    /** The distance whose {@link #outward} is {@code rf}, or 0 for a radius the hole has drawn in. */
    static double inward(double rf, double reach) {
        if (rf <= DRAW * reach) {
            return 0.0;
        }
        // With u = 1 - r/reach: DRAW u² - u + (1 - rf/reach) = 0; the smaller root is the one in [0, 1].
        double c = 1.0 - rf / reach;
        double disc = Math.max(0.0, 1.0 - 4.0 * DRAW * c);
        double u = (1.0 - Math.sqrt(disc)) / (2.0 * DRAW);
        return Math.max(0.0, reach * (1.0 - u));
    }
}
