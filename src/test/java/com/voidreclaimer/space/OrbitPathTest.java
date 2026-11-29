package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The radial timing of an orbit, for the catch-up's path (black holes Phase 5, n1129j-catchup-unsafe), against the textbook oracles. */
class OrbitPathTest {
    /** A medium black hole: an edge of 24 blocks and a pull a starter Drone just escapes at 3 r. */
    private static final double GM = 12.0 * 72 * 72;
    private static final Vec3 CENTRE = new Vec3(34410, 710, 22989);

    /** At its closest pass, {@code rp} out, with eccentricity {@code e}. */
    private static OrbitPath.Conic atClosest(double rp, double e) {
        return OrbitPath.of(GM, CENTRE, CENTRE.add(rp, 0, 0), new Vec3(0, 0, Math.sqrt(GM * (1 + e) / rp)));
    }

    private static void relative(double expected, double actual, String what) {
        assertEquals(expected, actual, 1e-9 * Math.abs(expected), what);
    }

    @Test
    void anEllipsesTimeFromItsClosestPassIsKeplersByTheEccentricAnomaly() {
        double rp = 40, e = 0.6;
        OrbitPath.Conic conic = atClosest(rp, e);
        double a = rp / (1 - e);
        relative(a * (1 + e), conic.ra(), "its farthest pass");
        for (double r : new double[] {40, 41, 60, 100, 150, 159.9, 160}) {
            double big = Math.acos(Math.max(-1, Math.min(1, (1 - r / a) / e)));
            relative((big - e * Math.sin(big)) * Math.sqrt(a * a * a / GM), conic.sinceClosest(r), "out to " + r);
        }
        relative(conic.period() / 2, conic.sinceClosest(conic.ra()), "the farthest pass is half a lap on");
        assertTrue(Double.isNaN(conic.sinceClosest(39)) && Double.isNaN(conic.sinceClosest(161)), "it is never inside its closest pass nor past its farthest");
    }

    @Test
    void aHyperbolasTimeFromItsClosestPassIsByTheHyperbolicAnomaly() {
        double rp = 50, e = 1.8;
        OrbitPath.Conic conic = atClosest(rp, e);
        double a = rp / (e - 1);
        assertEquals(Double.POSITIVE_INFINITY, conic.ra());
        for (double r : new double[] {50, 51, 80, 300, 2000}) {
            double h = acosh((r / a + 1) / e);
            relative((e * Math.sinh(h) - h) * Math.sqrt(a * a * a / GM), conic.sinceClosest(r), "out to " + r);
        }
    }

    @Test
    void goingStraightOutAtEscapeSpeedTakesTheParabolasTime() {
        double r0 = 100;
        OrbitPath.Conic conic = OrbitPath.of(GM, CENTRE, CENTRE.add(r0, 0, 0), new Vec3(Math.sqrt(2 * GM / r0), 0, 0));
        assertEquals(0, conic.rp(), 1e-9, "a straight line passes through the middle");
        for (double r : new double[] {1, 100, 480}) {
            relative(Math.sqrt(2 * r * r * r / (9 * GM)), conic.sinceClosest(r), "out to " + r);
        }
        relative(Math.sqrt(2 * r0 * r0 * r0 / (9 * GM)), conic.tau0(), "now is that long after leaving the middle");
    }

    @Test
    void fallingFromRestTakesTheFreeFallTime() {
        double big = 240;
        OrbitPath.Conic conic = OrbitPath.of(GM, CENTRE, CENTRE.add(0, 0, big), Vec3.ZERO);
        double scale = Math.sqrt(big * big * big / (2 * GM));
        relative(Math.PI / 2 * scale, conic.tau0(), "at rest it is at its farthest pass, half a lap from the middle");
        for (double r : new double[] {24, 48, 120, 239}) {
            double x = r / big;
            double fall = scale * (Math.sqrt(x * (1 - x)) + Math.acos(Math.sqrt(x)));
            relative(Math.PI / 2 * scale - fall, conic.sinceClosest(r), "out to " + r);
            relative(fall, conic.firstAt(r, false), "falls to " + r);
        }
        relative(Math.PI / 2 * scale, conic.nextClosest(), "it reaches the middle after the whole fall");
    }

    @Test
    void itIsWhereTheEventsSayWhenAdvancedThere() {
        // A second before its closest pass, on an ellipse from 40 to 160 b.
        double rp = 40, e = 0.6;
        Vec3 start = CENTRE.add(rp, 0, 0);
        Vec3 fast = new Vec3(0, 0, Math.sqrt(GM * (1 + e) / rp));
        OrbitMath.Flight back = OrbitMath.advance(GM, CENTRE, start, fast, -1);
        OrbitPath.Conic conic = OrbitPath.of(GM, CENTRE, back.at(), back.velocity());
        assertTrue(conic.tau0() < 0, "coming in, its closest pass is still to come: " + conic.tau0());
        relative(1, conic.nextClosest(), "a second from its closest pass");
        for (double radius : new double[] {60, 150}) {
            for (boolean outward : new boolean[] {true, false}) {
                double when = conic.firstAt(radius, outward);
                OrbitMath.Flight there = OrbitMath.advance(GM, CENTRE, back.at(), back.velocity(), when);
                Vec3 out = there.at().subtract(CENTRE);
                assertEquals(radius, out.length(), 1e-6, "at " + radius + (outward ? " going out" : " coming in") + " after " + when + " s");
                assertTrue(outward == out.dot(there.velocity()) > 0, "the wrong way at " + radius);
            }
        }
        OrbitMath.Flight past = OrbitMath.advance(GM, CENTRE, back.at(), back.velocity(), 3);
        OrbitPath.Conic going = OrbitPath.of(GM, CENTRE, past.at(), past.velocity());
        assertTrue(going.tau0() > 0, "going out, its closest pass is behind it");
        relative(going.period() - 2, going.nextClosest(), "the next closest pass is the next lap's");
        OrbitMath.Flight closest = OrbitMath.advance(GM, CENTRE, past.at(), past.velocity(), going.nextClosest());
        assertEquals(rp, closest.at().distanceTo(CENTRE), 1e-6, "advanced to its next closest pass, it is there");
    }

    @Test
    void aHyperbolaGoingOutNeverComesBackAndACircleHasNoEvents() {
        OrbitPath.Conic leaving = atClosest(50, 1.8);
        OrbitMath.Flight later = OrbitMath.advance(GM, CENTRE, CENTRE.add(50, 0, 0), new Vec3(0, 0, Math.sqrt(GM * 2.8 / 50)), 2);
        OrbitPath.Conic out = OrbitPath.of(GM, CENTRE, later.at(), later.velocity());
        assertTrue(Double.isNaN(out.nextClosest()), "a hyperbola going out has no next closest pass");
        assertTrue(Double.isNaN(out.firstAt(60, false)), "nor comes back in");
        assertTrue(out.firstAt(5000, true) > 0, "it does go on out");
        assertTrue(leaving.tau0() == 0, "at its closest pass, no time since it");
        OrbitPath.Conic circle = OrbitPath.of(GM, CENTRE, CENTRE.add(120, 0, 0), new Vec3(0, 0, Math.sqrt(GM / 120)));
        assertTrue(circle.circle(), "a circle: " + circle.e());
        assertTrue(Double.isNaN(circle.firstAt(120, true)) && Double.isNaN(circle.nextClosest()), "a circle keeps its distance: no radial events");
    }

    /** The oracle's acosh, its argument held at 1 or more: at the closest pass rounding can put it a hair under. */
    private static double acosh(double x) {
        double at = Math.max(1, x);
        return Math.log(at + Math.sqrt(at * at - 1));
    }
}
