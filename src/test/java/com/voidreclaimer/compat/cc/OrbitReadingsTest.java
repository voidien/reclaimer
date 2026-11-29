package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.OrbitMath;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Helm's {@code getOrbit()} table round a black hole with its edge at 8: inner band 16 (2 r), working band 80 (10 r), reach 160 (20 r). */
class OrbitReadingsTest {
    private static final double GM = OrbitMath.strength(8);
    private static final double INNER = 16, WORKING = 80, REACH = 160;
    private static final Vec3 CENTRE = new Vec3(1000.5, 80.5, -2000.5);
    private static final String KIND = "void_reclaimer:stellar";
    private static final Set<String> BOUND_KEYS = Set.of("x", "y", "z", "kind", "edge", "reach", "distance", "speed", "radialSpeed", "circularSpeed",
            "escapeSpeed", "bound", "eccentricity", "periapsis", "semiMajorAxis", "apoapsis", "period", "band", "innerBand", "innerBandR", "workingBand",
            "workingBandR", "periapsisMargin", "periapsisMarginR", "staysInReach");

    private static Map<String, Object> ellipse() {
        // At its closest pass, 30 out, of an ellipse that goes out to 60.
        double speed = Math.sqrt(GM * (2 / 30.0 - 1 / 45.0));
        return OrbitReadings.row(KIND, CENTRE, 8, REACH, INNER, WORKING, OrbitMath.elements(GM, CENTRE, CENTRE.add(30, 0, 0), new Vec3(0, 0, speed)));
    }

    @Test
    void aBoundOrbitTellsItsBlackHoleAndTheWholeShape() {
        Map<String, Object> row = ellipse();
        assertEquals(BOUND_KEYS, row.keySet());
        assertEquals(1000.5, row.get("x"));
        assertEquals(80.5, row.get("y"));
        assertEquals(-2000.5, row.get("z"));
        assertEquals(KIND, row.get("kind"));
        assertEquals(8.0, row.get("edge"));
        assertEquals(160.0, row.get("reach"));
        assertEquals(30.0, (Double) row.get("distance"), 1e-9);
        assertEquals(true, row.get("bound"));
        assertEquals(30.0, (Double) row.get("periapsis"), 1e-9);
        assertEquals(60.0, (Double) row.get("apoapsis"), 1e-9);
        assertEquals(45.0, (Double) row.get("semiMajorAxis"), 1e-9);
        assertEquals(1 / 3.0, (Double) row.get("eccentricity"), 1e-9);
        assertEquals(OrbitMath.lapSeconds(GM, 45), (Double) row.get("period"), 1e-9);
        assertEquals(OrbitMath.circularSpeed(GM, 30), (Double) row.get("circularSpeed"), 1e-9);
        assertEquals(OrbitMath.escapeSpeed(GM, 30, REACH), (Double) row.get("escapeSpeed"), 1e-9, "the speed that reaches the reach, 160, going straight out");
        assertEquals(Math.sqrt(GM * (2 / 30.0 - 1 / 45.0)), (Double) row.get("speed"), 1e-9);
        assertEquals(0.0, (Double) row.get("radialSpeed"), 1e-9);
    }

    @Test
    void anOrbitThatIsNotBoundHasNoAxisNoFarthestPassAndNoLap() {
        double escape = Math.sqrt(2 * GM / 60);
        Map<String, Object> row = OrbitReadings.row(KIND, CENTRE, 8, REACH, INNER, WORKING,
                OrbitMath.elements(GM, CENTRE, CENTRE.add(0, 60, 0), new Vec3(2 * escape, 0, 0)));
        assertEquals(false, row.get("bound"));
        assertFalse(row.containsKey("semiMajorAxis"), "an axis that is infinite is told as nothing");
        assertFalse(row.containsKey("apoapsis"));
        assertFalse(row.containsKey("period"));
        assertEquals(60.0, (Double) row.get("periapsis"), 1e-9, "sent off sideways, it is at its closest pass");
        assertTrue((Double) row.get("eccentricity") > 1, "an orbit that leaves is more than a parabola");
        assertEquals(Set.of("x", "y", "z", "kind", "edge", "reach", "distance", "speed", "radialSpeed", "circularSpeed", "escapeSpeed", "bound", "eccentricity",
                "periapsis", "band", "innerBand", "innerBandR", "workingBand", "workingBandR", "periapsisMargin", "periapsisMarginR", "staysInReach"), row.keySet());
        assertEquals(false, row.get("staysInReach"), "an orbit that is not bound leaves the reach");
    }

    @Test
    void everyValueIsAFiniteNumberABooleanOrAString() {
        double escape = Math.sqrt(2 * GM / 60);
        for (Vec3 velocity : new Vec3[] {Vec3.ZERO, new Vec3(0, 0, 3), new Vec3(0, 0, escape), new Vec3(40, 0, 0)}) {
            Map<String, Object> row = OrbitReadings.row(KIND, CENTRE, 8, REACH, INNER, WORKING, OrbitMath.elements(GM, CENTRE, CENTRE.add(60, 0, 0), velocity));
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                Object value = entry.getValue();
                assertTrue(value instanceof Double || value instanceof Boolean || value instanceof String, entry.getKey() + " is a " + value.getClass());
                if (value instanceof Double d) {
                    assertTrue(Double.isFinite(d), entry.getKey() + " is " + d + " for a speed of " + velocity);
                }
            }
        }
    }

    /** Something {@code distance} out going {@code velocity} round the black hole: its table. */
    private static Map<String, Object> at(double distance, Vec3 velocity) {
        return OrbitReadings.row(KIND, CENTRE, 8, REACH, INNER, WORKING, OrbitMath.elements(GM, CENTRE, CENTRE.add(distance, 0, 0), velocity));
    }

    @Test
    void anEllipseInTheWorkingBandTellsItsBandsItsMarginAndThatItStaysInReach() {
        Map<String, Object> row = ellipse();
        assertEquals("working", row.get("band"), "30 out is past the inner band (16) and within the working band (80)");
        assertEquals(16.0, row.get("innerBand"));
        assertEquals(2.0, (Double) row.get("innerBandR"), 1e-9);
        assertEquals(80.0, row.get("workingBand"));
        assertEquals(10.0, (Double) row.get("workingBandR"), 1e-9);
        assertEquals(14.0, (Double) row.get("periapsisMargin"), 1e-9, "its closest pass, 30, is 14 outside the inner band");
        assertEquals(1.75, (Double) row.get("periapsisMarginR"), 1e-9);
        assertEquals(true, row.get("staysInReach"), "its farthest pass, 60, is inside the reach");
    }

    @Test
    void anEllipseFromThreeToTwentyFiveRadiiLeavesTheReach() {
        // At its closest pass, 3 r (24) out, of an ellipse out to 25 r (200): past the reach of 20 r (160).
        double speed = Math.sqrt(GM * (2 / 24.0 - 1 / 112.0));
        Map<String, Object> row = at(24, new Vec3(0, 0, speed));
        assertEquals(false, row.get("bound"), "bound counts the reach (n1129d-bh5-reach): its farthest pass is past it");
        assertEquals(200.0, (Double) row.get("apoapsis"), 1e-6, "an orbit that would come round were the pull everywhere keeps its farthest pass, past the reach");
        assertEquals(false, row.get("staysInReach"), "its farthest pass is past the reach");
        assertEquals(8.0, (Double) row.get("periapsisMargin"), 1e-6);
    }

    @Test
    void aFallStraightInHasAMarginUnderNothing() {
        Map<String, Object> row = at(60, new Vec3(-5, 0, 0));
        assertEquals(0.0, (Double) row.get("periapsis"), 1e-6, "it falls through the middle");
        assertEquals(-16.0, (Double) row.get("periapsisMargin"), 1e-6, "its closest pass is the whole inner band inside it");
        assertEquals(-2.0, (Double) row.get("periapsisMarginR"), 1e-6);
        assertEquals("working", row.get("band"));
    }

    @Test
    void eachDistanceReadsItsBand() {
        assertEquals("inside", at(5, Vec3.ZERO).get("band"), "inside the edge, 8");
        assertEquals("inner", at(12, Vec3.ZERO).get("band"));
        assertEquals("inner", at(16, Vec3.ZERO).get("band"), "a band holds its outer side");
        assertEquals("working", at(40, Vec3.ZERO).get("band"));
        assertEquals("outer", at(120, Vec3.ZERO).get("band"));
        assertEquals("beyond", at(200, Vec3.ZERO).get("band"));
    }
}
