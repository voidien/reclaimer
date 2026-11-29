package com.voidreclaimer.space;

/**
 * What an orbit round a black hole counts as (black holes Phase 5), as pure rules over the orbit {@link OrbitMath#elements} gives:
 * whether it is "in orbit" (the owner's answer of 2026-11-08: bound, slower than escape speed, with its closest pass outside the inner
 * band, where hull blocks break; {@code docs/design/plans.md}, "Black holes and the Matter Extractor"), and which of a black hole's bands
 * a distance lies in. Nothing in the game reads these yet: Phase 5's standing of a vessel and Phase 6's Matter Extractor will.
 */
public final class OrbitRules {
    private OrbitRules() {
    }

    /**
     * The bands of a black hole, out from its middle: inside its edge, the inner band (hull blocks break), the working band (a Matter
     * Extractor works, more the closer), the rest of its pull's reach, and beyond it. A fixed set: they are the bands a black hole kind's
     * data names ({@code inner_band}, {@code working_band}, {@code reach}), in the order its codec holds them to.
     */
    public enum Band {
        INSIDE, INNER, WORKING, OUTER, BEYOND
    }

    /**
     * The verdict on an orbit round one black hole.
     *
     * @param orbits           in orbit: bound, with its closest pass outside the inner band
     * @param bound            slower than escape speed, so it comes round again rather than making one curving pass and leaving
     * @param dipsInner        its closest pass lies on or inside the inner band, so it breaks hull blocks every pass
     * @param leavesReach      its farthest pass lies beyond the pull's reach, or it is not bound: the inverse-square orbit its elements
     *                         describe is not the path it flies, since the pull stops at the reach
     * @param periapsisMargin  how far its closest pass lies outside the inner band, in blocks; under 0 inside it
     */
    public record Verdict(boolean orbits, boolean bound, boolean dipsInner, boolean leavesReach, double periapsisMargin) {
    }

    /**
     * Why a vessel judged out of orbit left it ({@link com.voidreclaimer.api.event.ShipLeftOrbitEvent}, black holes Phase 5): its closest
     * pass {@code periapsis} under the black hole's {@code edge} first, then not bound, then a closest pass in the inner band, else its
     * farthest pass past the reach.
     */
    public static com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason leftReason(double periapsis, double edge, Verdict verdict) {
        if (periapsis < edge) {
            return com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.INNER_BAND;
        }
        if (!verdict.bound()) {
            return com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.UNBOUND;
        }
        if (verdict.dipsInner()) {
            return com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.INNER_BAND;
        }
        return com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.LEAVES_REACH;
    }

    /** The verdict on {@code orbit}, round a black hole whose inner band reaches {@code innerBand} blocks and whose pull reaches {@code reach}. */
    public static Verdict judge(OrbitMath.Elements orbit, double innerBand, double reach) {
        boolean bound = orbit.bound();
        boolean dips = !(orbit.periapsis() > innerBand);
        boolean leaves = !bound || !(orbit.apoapsis() <= reach);
        return new Verdict(bound && !dips, bound, dips, leaves, orbit.periapsis() - innerBand);
    }

    /**
     * The band {@code distance} blocks from a black hole's middle lies in, its edge {@code edge} blocks out and its bands reaching
     * {@code innerBand}, {@code workingBand} and {@code reach}: each band holds its outer side, as the pull holds its reach.
     */
    public static Band band(double distance, double edge, double innerBand, double workingBand, double reach) {
        if (distance < edge) {
            return Band.INSIDE;
        }
        if (distance <= innerBand) {
            return Band.INNER;
        }
        if (distance <= workingBand) {
            return Band.WORKING;
        }
        return distance <= reach ? Band.OUTER : Band.BEYOND;
    }
}
