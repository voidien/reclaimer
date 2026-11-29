package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Phase 5's orbit rules ({@link OrbitRules}) round a medium black hole: edge 24, inner band 48 (2 r), working band 240, reach 480. */
class OrbitRulesTest {
    private static final double EDGE = 24.0;
    private static final double GM = OrbitMath.strength(EDGE);
    private static final double INNER = 2.0 * EDGE;
    private static final double WORKING = 10.0 * EDGE;
    private static final double REACH = 20.0 * EDGE;

    /** The orbit of something {@code distance} out going {@code speed} across the line to the middle, plus {@code inward} toward it. */
    private static OrbitMath.Elements at(double distance, double speed, double inward) {
        return OrbitMath.elements(GM, Vec3.ZERO, new Vec3(distance, 0.0, 0.0), new Vec3(-inward, 0.0, speed));
    }

    /** Something at {@code periapsis} going fast enough that its farthest pass is {@code apoapsis}: vis-viva at the closest pass. */
    private static OrbitMath.Elements ellipse(double periapsis, double apoapsis) {
        double a = (periapsis + apoapsis) / 2.0;
        return at(periapsis, Math.sqrt(GM * (2.0 / periapsis - 1.0 / a)), 0.0);
    }

    @Test
    void aCircleAtThreeEdgeRadiiIsInOrbit() {
        double r = 3.0 * EDGE;
        OrbitRules.Verdict verdict = OrbitRules.judge(at(r, OrbitMath.circularSpeed(GM, r), 0.0), INNER, REACH);
        assertTrue(verdict.orbits());
        assertTrue(verdict.bound());
        assertFalse(verdict.dipsInner());
        assertFalse(verdict.leavesReach());
        assertEquals(r - INNER, verdict.periapsisMargin(), 1.0e-6);
    }

    @Test
    void anEllipseWhoseClosestPassDipsIntoTheInnerBandIsNotInOrbit() {
        OrbitRules.Verdict verdict = OrbitRules.judge(ellipse(1.9 * EDGE, 6.0 * EDGE), INNER, REACH);
        assertTrue(verdict.bound());
        assertTrue(verdict.dipsInner());
        assertFalse(verdict.orbits());
        assertTrue(verdict.periapsisMargin() < 0.0);
    }

    @Test
    void aClosestPassExactlyOnTheInnerBandIsNotInOrbit() {
        // Outside means outside: on the band's line it already scrapes the band.
        OrbitMath.Elements near = ellipse(INNER, 6.0 * EDGE);
        OrbitMath.Elements onTheLine = new OrbitMath.Elements(near.distance(), near.speed(), near.radialSpeed(), near.circularSpeed(),
                near.escapeSpeed(), true, near.semiMajorAxis(), near.eccentricity(), INNER, near.apoapsis(), near.period());
        OrbitRules.Verdict verdict = OrbitRules.judge(onTheLine, INNER, REACH);
        assertTrue(verdict.dipsInner());
        assertFalse(verdict.orbits());
        OrbitRules.Verdict outside = OrbitRules.judge(ellipse(INNER + 0.01, 6.0 * EDGE), INNER, REACH);
        assertTrue(outside.orbits());
    }

    @Test
    void aSlingshotFasterThanEscapeIsNotInOrbit() {
        double r = 5.0 * EDGE;
        OrbitRules.Verdict verdict = OrbitRules.judge(at(r, OrbitMath.circularSpeed(GM, r) * Math.sqrt(2.0) * 1.05, 0.0), INNER, REACH);
        assertFalse(verdict.bound());
        assertFalse(verdict.orbits());
        assertTrue(verdict.leavesReach());
    }

    @Test
    void anEllipseReachingPastThePullIsBoundButLeavesTheReach() {
        OrbitRules.Verdict verdict = OrbitRules.judge(ellipse(3.0 * EDGE, 25.0 * EDGE), INNER, REACH);
        assertTrue(verdict.bound());
        assertTrue(verdict.leavesReach());
        // In orbit by the owner's line alone: whether leaving the reach disqualifies it is a question (n1129d-bh5-reach).
        assertTrue(verdict.orbits());
    }

    @Test
    void aStraightFallHasNoClosestPassOutsideTheBand() {
        OrbitRules.Verdict verdict = OrbitRules.judge(at(8.0 * EDGE, 0.0, 5.0), INNER, REACH);
        assertTrue(verdict.bound());
        assertTrue(verdict.dipsInner());
        assertEquals(-INNER, verdict.periapsisMargin(), 1.0e-6);
    }

    @Test
    void theBandsGoOutInOrderAndEachHoldsItsOuterSide() {
        assertEquals(OrbitRules.Band.INSIDE, OrbitRules.band(EDGE - 0.01, EDGE, INNER, WORKING, REACH));
        assertEquals(OrbitRules.Band.INNER, OrbitRules.band(EDGE, EDGE, INNER, WORKING, REACH));
        assertEquals(OrbitRules.Band.INNER, OrbitRules.band(INNER, EDGE, INNER, WORKING, REACH));
        assertEquals(OrbitRules.Band.WORKING, OrbitRules.band(INNER + 0.01, EDGE, INNER, WORKING, REACH));
        assertEquals(OrbitRules.Band.WORKING, OrbitRules.band(WORKING, EDGE, INNER, WORKING, REACH));
        assertEquals(OrbitRules.Band.OUTER, OrbitRules.band(WORKING + 0.01, EDGE, INNER, WORKING, REACH));
        assertEquals(OrbitRules.Band.OUTER, OrbitRules.band(REACH, EDGE, INNER, WORKING, REACH));
        assertEquals(OrbitRules.Band.BEYOND, OrbitRules.band(REACH + 0.01, EDGE, INNER, WORKING, REACH));
    }

    @Test
    void aKindsOwnInnerBandIsTheLine() {
        // A pack's kind with inner_band 2.5: a circle at 2.2 r is in orbit round the default kind, not round this one.
        double r = 2.2 * EDGE;
        OrbitMath.Elements circle = at(r, OrbitMath.circularSpeed(GM, r), 0.0);
        assertTrue(OrbitRules.judge(circle, INNER, REACH).orbits());
        assertFalse(OrbitRules.judge(circle, 2.5 * EDGE, REACH).orbits());
        assertEquals(OrbitRules.Band.INNER, OrbitRules.band(r, EDGE, 2.5 * EDGE, WORKING, REACH));
    }

    /** The reason a vessel's orbit is told as over: under the edge first, then not bound, then the inner band, else past the reach. */
    @Test
    void aLeftOrbitsReasonPutsTheEdgeFirstThenUnboundThenTheInnerBand() {
        var under = new OrbitRules.Verdict(false, false, true, false, -10);
        assertEquals(com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.INNER_BAND, OrbitRules.leftReason(20, 24, under),
                "a closest pass under the edge is the inner band's, though not bound");
        var flung = new OrbitRules.Verdict(false, false, true, false, -10);
        assertEquals(com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.UNBOUND, OrbitRules.leftReason(30, 24, flung),
                "outside the edge, not bound comes before dipping into the inner band");
        var dips = new OrbitRules.Verdict(false, true, true, false, -10);
        assertEquals(com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.INNER_BAND, OrbitRules.leftReason(30, 24, dips),
                "bound, its closest pass in the inner band");
        var far = new OrbitRules.Verdict(false, true, false, true, 10);
        assertEquals(com.voidreclaimer.api.event.ShipLeftOrbitEvent.Reason.LEAVES_REACH, OrbitRules.leftReason(60, 24, far),
                "bound and clear of the inner band, it left by its farthest pass");
    }
}
