package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.OrbitMath;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class OrbitReadingsTest {
    private static final double GM = OrbitMath.strength(8);
    private static final Vec3 CENTRE = new Vec3(1000.5, 80.5, -2000.5);
    private static final String KIND = "void_reclaimer:stellar";
    private static final Set<String> BOUND_KEYS = Set.of("x", "y", "z", "kind", "edge", "reach", "distance", "speed", "radialSpeed", "circularSpeed",
            "escapeSpeed", "bound", "eccentricity", "periapsis", "semiMajorAxis", "apoapsis", "period");

    private static Map<String, Object> ellipse() {
        // At its closest pass, 30 out, of an ellipse that goes out to 60.
        double speed = Math.sqrt(GM * (2 / 30.0 - 1 / 45.0));
        return OrbitReadings.row(KIND, CENTRE, 8, 160, OrbitMath.elements(GM, CENTRE, CENTRE.add(30, 0, 0), new Vec3(0, 0, speed)));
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
        assertEquals(OrbitMath.circularSpeed(GM, 30) * Math.sqrt(2), (Double) row.get("escapeSpeed"), 1e-9);
        assertEquals(Math.sqrt(GM * (2 / 30.0 - 1 / 45.0)), (Double) row.get("speed"), 1e-9);
        assertEquals(0.0, (Double) row.get("radialSpeed"), 1e-9);
    }

    @Test
    void anOrbitThatIsNotBoundHasNoAxisNoFarthestPassAndNoLap() {
        double escape = Math.sqrt(2 * GM / 60);
        Map<String, Object> row = OrbitReadings.row(KIND, CENTRE, 8, 160,
                OrbitMath.elements(GM, CENTRE, CENTRE.add(0, 60, 0), new Vec3(2 * escape, 0, 0)));
        assertEquals(false, row.get("bound"));
        assertFalse(row.containsKey("semiMajorAxis"), "an axis that is infinite is told as nothing");
        assertFalse(row.containsKey("apoapsis"));
        assertFalse(row.containsKey("period"));
        assertEquals(60.0, (Double) row.get("periapsis"), 1e-9, "sent off sideways, it is at its closest pass");
        assertTrue((Double) row.get("eccentricity") > 1, "an orbit that leaves is more than a parabola");
        assertEquals(Set.of("x", "y", "z", "kind", "edge", "reach", "distance", "speed", "radialSpeed", "circularSpeed", "escapeSpeed", "bound", "eccentricity",
                "periapsis"), row.keySet());
    }

    @Test
    void everyValueIsAFiniteNumberABooleanOrAString() {
        double escape = Math.sqrt(2 * GM / 60);
        for (Vec3 velocity : new Vec3[] {Vec3.ZERO, new Vec3(0, 0, 3), new Vec3(0, 0, escape), new Vec3(40, 0, 0)}) {
            Map<String, Object> row = OrbitReadings.row(KIND, CENTRE, 8, 160, OrbitMath.elements(GM, CENTRE, CENTRE.add(60, 0, 0), velocity));
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                Object value = entry.getValue();
                assertTrue(value instanceof Double || value instanceof Boolean || value instanceof String, entry.getKey() + " is a " + value.getClass());
                if (value instanceof Double d) {
                    assertTrue(Double.isFinite(d), entry.getKey() + " is " + d + " for a speed of " + velocity);
                }
            }
        }
    }
}
