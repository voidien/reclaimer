package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class OrbitMathTest {
    @Test
    void aDroneJustEscapesAtThreeEdgeRadii() {
        double gm = OrbitMath.strength(8);
        assertEquals(6912, gm, 1e-9);
        assertEquals(OrbitMath.ESCAPE_THRUST, gm / (24.0 * 24.0), 1e-9, "the pull at 3 r is not a Drone's thrust");
    }

    @Test
    void aBodyWithTwiceADronesThrustCanGoInToAboutTwoAndATenthEdgeRadii() {
        double gm = OrbitMath.strength(8);
        assertEquals(24, OrbitMath.noReturn(gm, OrbitMath.ESCAPE_THRUST), 1e-9, "a starter Drone's point of no return is 3 r");
        assertEquals(2.121, OrbitMath.noReturn(gm, 2 * OrbitMath.ESCAPE_THRUST) / 8, 1e-3);
        double point = OrbitMath.noReturn(gm, 30);
        assertEquals(30, gm / (point * point), 1e-9, "at the point the pull is as strong as the thrust");
        assertEquals(Double.POSITIVE_INFINITY, OrbitMath.noReturn(gm, 0), "a body with no thrust gets away from nowhere");
    }

    @Test
    void theInnerBandDeepensEvenlyFromItsOuterSideToTheEdge() {
        assertEquals(0.0, OrbitMath.depth(48, 24, 48), 1e-9, "the band's outer side is not in it");
        assertEquals(0.0, OrbitMath.depth(100, 24, 48), 1e-9, "beyond the band is not in it");
        assertEquals(0.5, OrbitMath.depth(36, 24, 48), 1e-9, "halfway in is half as deep");
        assertEquals(0.25, OrbitMath.depth(42, 24, 48), 1e-9);
        assertEquals(1.0, OrbitMath.depth(24, 24, 48), 1e-9, "the edge is as deep as it gets");
        assertEquals(1.0, OrbitMath.depth(3, 24, 48), 1e-9, "inside the edge is as deep as the edge");
        assertEquals(1.0, OrbitMath.depth(20, 24, 24), 1e-9, "a band no wider than the edge is all edge");
        assertEquals(0.0, OrbitMath.depth(30, 24, 24), 1e-9, "and nothing beyond it");
    }

    @Test
    void theCircularSpeedBalancesThePull() {
        double gm = OrbitMath.strength(8);
        double v = OrbitMath.circularSpeed(gm, 60);
        assertEquals(10.733, v, 1e-3);
        assertEquals(v * v / 60, gm / 3600, 1e-9);
    }

    @Test
    void thePullPointsInAndFallsWithTheSquare() {
        Vec3 near = OrbitMath.pull(Vec3.ZERO, new Vec3(10, 0, 0), 1000, 100, 1);
        Vec3 far = OrbitMath.pull(Vec3.ZERO, new Vec3(20, 0, 0), 1000, 100, 1);
        assertEquals(-10, near.x, 1e-9);
        assertEquals(near.x / 4, far.x, 1e-9);
        assertEquals(0, near.y, 1e-12);
    }

    @Test
    void nothingPullsBeyondTheReachOrAtTheCentre() {
        assertEquals(Vec3.ZERO, OrbitMath.pull(Vec3.ZERO, new Vec3(101, 0, 0), 1000, 100, 1));
        assertEquals(Vec3.ZERO, OrbitMath.pull(Vec3.ZERO, Vec3.ZERO, 1000, 100, 1));
    }

    @Test
    void aCircleIsItsOwnSemiMajorAxisAndTakesThirtyFiveSecondsSixtyOut() {
        double gm = OrbitMath.strength(8);
        double a = OrbitMath.semiMajorAxis(gm, 60, OrbitMath.circularSpeed(gm, 60));
        assertEquals(60, a, 1e-9);
        assertEquals(2 * Math.PI * 60 / OrbitMath.circularSpeed(gm, 60), OrbitMath.lapSeconds(gm, a), 1e-9);
        assertEquals(35.12, OrbitMath.lapSeconds(gm, a), 0.01);
    }

    @Test
    void anEllipsesAxisIsHalfItsClosestAndFarthestPasses() {
        double gm = OrbitMath.strength(8);
        double speed = Math.sqrt(gm * (2 / 30.0 - 1 / 45.0));
        assertEquals(45, OrbitMath.semiMajorAxis(gm, 30, speed), 1e-9);
    }

    @Test
    void escapeSpeedOrMoreIsNotBound() {
        double gm = OrbitMath.strength(8);
        double escape = Math.sqrt(2 * gm / 60);
        assertEquals(Double.POSITIVE_INFINITY, OrbitMath.semiMajorAxis(gm, 60, escape));
        assertEquals(Double.POSITIVE_INFINITY, OrbitMath.lapSeconds(gm, OrbitMath.semiMajorAxis(gm, 60, escape * 1.1)));
    }

    @Test
    void aCircleIsRoundAndItsClosestAndFarthestPassesAreItsDistance() {
        double gm = OrbitMath.strength(8);
        double v = OrbitMath.circularSpeed(gm, 60);
        // The middle is anywhere and the vessel is east of it, going north: the maths is the same whatever the axes.
        OrbitMath.Elements e = OrbitMath.elements(gm, new Vec3(100, 20, -40), new Vec3(160, 20, -40), new Vec3(0, 0, -v));
        assertTrue(e.bound());
        assertEquals(60, e.distance(), 1e-9);
        assertEquals(v, e.speed(), 1e-9);
        assertEquals(v, e.circularSpeed(), 1e-9);
        assertEquals(v * Math.sqrt(2), e.escapeSpeed(), 1e-9);
        assertEquals(0, e.radialSpeed(), 1e-9, "a circle goes neither in nor out");
        assertEquals(60, e.semiMajorAxis(), 1e-9);
        assertEquals(0, e.eccentricity(), 1e-6);
        assertEquals(60, e.periapsis(), 1e-6);
        assertEquals(60, e.apoapsis(), 1e-6);
        assertEquals(OrbitMath.lapSeconds(gm, 60), e.period(), 1e-9);
        assertEquals(35.12, e.period(), 0.01);
    }

    @Test
    void anEllipseFromItsClosestPassHasTheTwoPassesAndAnEccentricityOfAThird() {
        double gm = OrbitMath.strength(8);
        double speed = Math.sqrt(gm * (2 / 30.0 - 1 / 45.0));
        OrbitMath.Elements e = OrbitMath.elements(gm, Vec3.ZERO, new Vec3(30, 0, 0), new Vec3(0, 0, speed));
        assertTrue(e.bound());
        assertEquals(45, e.semiMajorAxis(), 1e-9);
        assertEquals(30, e.periapsis(), 1e-9);
        assertEquals(60, e.apoapsis(), 1e-9);
        assertEquals(1 / 3.0, e.eccentricity(), 1e-9);
        assertEquals(OrbitMath.lapSeconds(gm, 45), e.period(), 1e-9);
        assertEquals(0, e.radialSpeed(), 1e-9, "at its closest pass it goes neither in nor out");
    }

    @Test
    void theSameEllipseFromItsFarthestPassIsTheSameOrbit() {
        double gm = OrbitMath.strength(8);
        double speed = Math.sqrt(gm * (2 / 60.0 - 1 / 45.0));
        // Tilted: the pass is up and the speed is across, not along the axes the other test used.
        OrbitMath.Elements e = OrbitMath.elements(gm, new Vec3(5, 5, 5), new Vec3(5, 65, 5), new Vec3(-speed, 0, 0));
        assertEquals(45, e.semiMajorAxis(), 1e-9);
        assertEquals(30, e.periapsis(), 1e-9);
        assertEquals(60, e.apoapsis(), 1e-9);
        assertEquals(1 / 3.0, e.eccentricity(), 1e-9);
    }

    @Test
    void somethingFallingStraightInGoesToTheMiddleAndBackToWhereItStarted() {
        double gm = OrbitMath.strength(8);
        OrbitMath.Elements e = OrbitMath.elements(gm, Vec3.ZERO, new Vec3(50, 0, 0), Vec3.ZERO);
        assertTrue(e.bound());
        assertEquals(25, e.semiMajorAxis(), 1e-9);
        assertEquals(1, e.eccentricity(), 1e-9);
        assertEquals(0, e.periapsis(), 1e-9);
        assertEquals(50, e.apoapsis(), 1e-9);
        assertEquals(OrbitMath.lapSeconds(gm, 25), e.period(), 1e-9);
    }

    @Test
    void theRadialSpeedIsNegativeGoingInAndPositiveGoingOut() {
        double gm = OrbitMath.strength(8);
        assertEquals(-3, OrbitMath.elements(gm, Vec3.ZERO, new Vec3(0, 50, 0), new Vec3(0, -3, 0)).radialSpeed(), 1e-9);
        assertEquals(3, OrbitMath.elements(gm, Vec3.ZERO, new Vec3(0, 50, 0), new Vec3(0, 3, 0)).radialSpeed(), 1e-9);
        assertEquals(0, OrbitMath.elements(gm, Vec3.ZERO, new Vec3(0, 50, 0), new Vec3(0, 0, 4)).radialSpeed(), 1e-9, "sideways is neither");
        assertEquals(4, OrbitMath.elements(gm, Vec3.ZERO, new Vec3(0, 50, 0), new Vec3(7, 4, 0)).radialSpeed(), 1e-9, "only the part along the way out counts");
    }

    @Test
    void fasterThanTheEscapeSpeedIsNotBoundAndHasOnlyAClosestPass() {
        double gm = OrbitMath.strength(8);
        double escape = Math.sqrt(2 * gm / 60);
        OrbitMath.Elements e = OrbitMath.elements(gm, Vec3.ZERO, new Vec3(60, 0, 0), new Vec3(0, 0, 1.5 * escape));
        assertFalse(e.bound());
        assertEquals(escape, e.escapeSpeed(), 1e-9);
        assertEquals(Double.POSITIVE_INFINITY, e.semiMajorAxis());
        assertEquals(Double.POSITIVE_INFINITY, e.apoapsis());
        assertEquals(Double.POSITIVE_INFINITY, e.period());
        assertEquals(3.5, e.eccentricity(), 1e-9);
        assertEquals(60, e.periapsis(), 1e-9, "sent off sideways from there, 60 is the closest it ever is");
    }

    @Test
    void exactlyTheEscapeSpeedIsNotBoundEither() {
        double gm = OrbitMath.strength(8);
        OrbitMath.Elements e = OrbitMath.elements(gm, Vec3.ZERO, new Vec3(60, 0, 0), new Vec3(0, 0, Math.sqrt(2 * gm / 60)));
        assertFalse(e.bound());
        assertEquals(1, e.eccentricity(), 1e-6);
        assertEquals(60, e.periapsis(), 1e-6, "sent off sideways, it is at its closest pass: half the parabola's parameter, 120 / 2");
    }

    @Test
    void goingStraightOutIsNotBoundAndNeverComesCloserThanTheMiddle() {
        double gm = OrbitMath.strength(8);
        OrbitMath.Elements e = OrbitMath.elements(gm, Vec3.ZERO, new Vec3(60, 0, 0), new Vec3(40, 0, 0));
        assertFalse(e.bound());
        assertEquals(1, e.eccentricity(), 1e-9);
        assertEquals(0, e.periapsis(), 1e-9);
        assertEquals(40, e.radialSpeed(), 1e-9);
    }

    @Test
    void aNearlyCircularOrbitNeverGivesANegativeEccentricityOrAnInvertedPair() {
        double gm = OrbitMath.strength(8);
        for (double scale : new double[] {1 - 1e-12, 1, 1 + 1e-12, 1 - 1e-6}) {
            OrbitMath.Elements e = OrbitMath.elements(gm, Vec3.ZERO, new Vec3(0, 0, 60), new Vec3(OrbitMath.circularSpeed(gm, 60) * scale, 0, 0));
            assertTrue(e.eccentricity() >= 0 && e.eccentricity() < 1e-3, "eccentricity " + e.eccentricity());
            assertTrue(e.periapsis() <= e.apoapsis() + 1e-6, "periapsis " + e.periapsis() + " apoapsis " + e.apoapsis());
            assertFalse(Double.isNaN(e.periapsis()) || Double.isNaN(e.apoapsis()) || Double.isNaN(e.period()));
        }
    }

    @Test
    void somethingAtTheMiddleOrRoundNoPullHasNoOrbit() {
        OrbitMath.Elements none = OrbitMath.elements(OrbitMath.strength(8), Vec3.ZERO, Vec3.ZERO, new Vec3(1, 2, 3));
        assertFalse(none.bound());
        assertEquals(0, none.distance(), 1e-12);
        assertEquals(Math.sqrt(14), none.speed(), 1e-12);
        assertEquals(0, none.periapsis(), 1e-12);
        assertFalse(Double.isNaN(none.radialSpeed()) || Double.isNaN(none.eccentricity()));
        OrbitMath.Elements weak = OrbitMath.elements(0, Vec3.ZERO, new Vec3(60, 0, 0), new Vec3(0, 0, 1));
        assertFalse(weak.bound());
        assertEquals(Double.POSITIVE_INFINITY, weak.period());
        assertEquals(60, weak.distance(), 1e-12);
        // Standing still round no pull: its energy is 0 over 0, and only the guard keeps that from NaN and "bound".
        OrbitMath.Elements still = OrbitMath.elements(0, Vec3.ZERO, new Vec3(60, 0, 0), Vec3.ZERO);
        assertFalse(still.bound(), "a pull of nothing holds nothing, even what stands still");
        assertEquals(Double.POSITIVE_INFINITY, still.period());
        assertFalse(Double.isNaN(still.semiMajorAxis()) || Double.isNaN(still.eccentricity()) || Double.isNaN(still.periapsis()));
    }

    /** The reach cuts the pull off (n1129d-bh5-reach): round an edge of 24, a reach of 480. */
    @Test
    void theEscapeSpeedCountsTheReachAndIsNoughtAtItsRim() {
        double edge = 24, gm = OrbitMath.strength(edge), reach = 20 * edge;
        assertEquals(0.0, OrbitMath.escapeSpeed(gm, reach, reach), "at the reach nothing pulls: no speed is needed to leave");
        assertEquals(0.0, OrbitMath.escapeSpeed(gm, reach + 10, reach));
        assertEquals(0.0, OrbitMath.escapeSpeed(gm, 0, reach), "at the middle there is no orbit");
        double r = 3 * edge;
        assertEquals(Math.sqrt(2 * gm * (1 / r - 1 / reach)), OrbitMath.escapeSpeed(gm, r, reach), 1e-12);
        assertTrue(OrbitMath.escapeSpeed(gm, r, reach) < OrbitMath.circularSpeed(gm, r) * Math.sqrt(2), "less than with the pull everywhere");
    }

    @Test
    void anOrbitIsBoundWithinTheReachOnlyWhenItsFarthestPassIsInsideIt() {
        double edge = 24, gm = OrbitMath.strength(edge), reach = 20 * edge;
        // At its closest pass, 3 r out, of an ellipse out to 25 r: bound were the pull everywhere, but past the reach.
        double rp = 3 * edge, ra = 25 * edge;
        OrbitMath.Elements far = OrbitMath.elements(gm, Vec3.ZERO, new Vec3(rp, 0, 0), new Vec3(0, 0, Math.sqrt(gm * (2 / rp - 2 / (rp + ra)))));
        assertTrue(far.bound(), "slower than escape speed with the pull everywhere");
        assertFalse(OrbitMath.boundWithin(far, reach), "its farthest pass, 25 r, is past the reach of 20 r");
        // A circle at 0.8 of the reach goes faster than the straight-out escape speed there, and never leaves: the farthest pass decides.
        double d = 0.8 * reach;
        OrbitMath.Elements circle = OrbitMath.elements(gm, Vec3.ZERO, new Vec3(d, 0, 0), new Vec3(0, 0, OrbitMath.circularSpeed(gm, d)));
        assertTrue(OrbitMath.boundWithin(circle, reach), "a circle inside the reach stays");
        assertTrue(circle.speed() > OrbitMath.escapeSpeed(gm, d, reach), "sideways, faster than the speed that would reach the rim going straight out");
    }
}
