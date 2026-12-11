package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitPlot;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The Cortex's {@code getOrbit()} table ({@link OrbitReadings#computer}) round a black hole with its edge at 8 and its reach at 160: the
 * Orbital Computer's readouts under the Helm's names where the two share one, and an infinite number left out.
 */
class OrbitComputerReadingsTest {
    private static final double EDGE = 8, REACH = 160;
    private static final double GM = OrbitMath.strength(EDGE);
    private static final Vec3 CENTRE = new Vec3(1000.5, 80.5, -2000.5);
    private static final OrbitPlot.Hole HOLE = new OrbitPlot.Hole(CENTRE, GM, EDGE, REACH);
    private static final String KIND = "void_reclaimer:stellar";
    private static final Set<String> KEYS = Set.of("x", "y", "z", "kind", "edge", "reach", "distance", "speed", "circularSpeed", "closest", "farthest",
            "period", "returns", "noReturn", "dipsNoReturn", "burn", "ship");
    private static final Set<String> BURN_KEYS = Set.of("prograde", "radial", "size", "seconds", "x", "y", "z");

    private static Map<String, Object> table(Vec3 out, Vec3 velocity, double thrust) {
        return table(out, velocity, thrust, false);
    }

    private static Map<String, Object> table(Vec3 out, Vec3 velocity, double thrust, boolean ship) {
        OrbitPlot.Readout readout = OrbitPlot.readout(HOLE, CENTRE.add(out), velocity, thrust);
        return OrbitReadings.computer(KIND, CENTRE, EDGE, REACH, out.length(), readout, ship);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> burn(Map<String, Object> table) {
        return (Map<String, Object>) table.get("burn");
    }

    /** At the closest pass, 30 out, of an ellipse out to 60: every key, the passes from the edge, a lap, and a burn to slow to a circle. */
    @Test
    void anEllipseThatComesRoundTellsEveryReadout() {
        double speed = Math.sqrt(GM * (2 / 30.0 - 1 / 45.0));
        Map<String, Object> table = table(new Vec3(30, 0, 0), new Vec3(0, 0, speed), 2.0);
        assertEquals(KEYS, table.keySet());
        assertEquals(BURN_KEYS, burn(table).keySet());
        assertEquals(1000.5, table.get("x"));
        assertEquals(-2000.5, table.get("z"));
        assertEquals(KIND, table.get("kind"));
        assertEquals(30.0, (double) table.get("distance"), 1e-9);
        assertEquals(speed, (double) table.get("speed"), 1e-9);
        assertEquals(Math.sqrt(GM / 30.0), (double) table.get("circularSpeed"), 1e-9);
        assertEquals(30.0 - EDGE, (double) table.get("closest"), 1e-6);
        assertEquals(60.0 - EDGE, (double) table.get("farthest"), 1e-6);
        assertEquals(2 * Math.PI * Math.sqrt(Math.pow(45.0, 3) / GM), (double) table.get("period"), 1e-6);
        assertTrue((boolean) table.get("returns"));
        assertEquals(OrbitMath.noReturn(GM, 2.0, EDGE, REACH), (double) table.get("noReturn"), 1e-9);
        assertEquals(30.0 <= OrbitMath.noReturn(GM, 2.0, EDGE, REACH), table.get("dipsNoReturn"));
        Map<String, Object> burn = burn(table);
        assertEquals(Math.sqrt(GM / 30.0) - speed, (double) burn.get("prograde"), 1e-9);
        assertEquals(0.0, (double) burn.get("radial"), 1e-9);
        assertEquals(speed - Math.sqrt(GM / 30.0), (double) burn.get("size"), 1e-9);
        assertEquals((double) burn.get("size") / 2.0, (double) burn.get("seconds"), 1e-9);
        assertEquals((double) burn.get("prograde"), (double) burn.get("z"), 1e-9);
    }

    /** A path that leaves the reach has no farthest pass nor lap, and with no thrust a burn has no time: each left out, not infinite. */
    @Test
    void whatIsInfiniteIsLeftOut() {
        Map<String, Object> table = table(new Vec3(30, 0, 0), new Vec3(0, 0, 3 * Math.sqrt(GM / 30.0)), 0.0);
        assertFalse(table.containsKey("farthest"));
        assertFalse(table.containsKey("period"));
        assertFalse((boolean) table.get("returns"));
        assertFalse(burn(table).containsKey("seconds"));
        assertTrue(burn(table).containsKey("size"));
    }

    /** A body at a circle's speed but falling in at 3 blocks a second is told to push 3 outward, along the world's x here, and nothing along its way. */
    @Test
    void aFallingBodyIsToldToPushOutward() {
        Map<String, Object> burn = burn(table(new Vec3(30, 0, 0), new Vec3(-3, 0, Math.sqrt(GM / 30.0)), 2.0));
        assertEquals(3.0, (double) burn.get("radial"), 1e-9);
        assertEquals(0.0, (double) burn.get("prograde"), 1e-9);
        assertEquals(3.0, (double) burn.get("x"), 1e-9);
        assertEquals(3.0, (double) burn.get("size"), 1e-9);
    }

    /**
     * The vessel the body rides (n1211b-orbq-whom) is told as one, {@code ship} true, and its burn has no {@code seconds}, its thrust not
     * being modelled (n1211b-orbq-ship-burn), even from a readout that has a time; the body's own reading says {@code ship} false and keeps
     * its time. The rest is the same table.
     */
    @Test
    void aShipsReadingSaysSoAndHasNoBurnTime() {
        Vec3 out = new Vec3(30, 0, 0);
        Vec3 velocity = new Vec3(-1, 0, 0.8 * Math.sqrt(GM / 30.0));
        Map<String, Object> ship = table(out, velocity, 2.0, true);
        Map<String, Object> body = table(out, velocity, 2.0, false);
        Map<String, Object> riding = table(out, velocity, Double.POSITIVE_INFINITY, true);
        assertEquals(Boolean.TRUE, ship.get("ship"));
        assertEquals(Boolean.FALSE, body.get("ship"));
        assertEquals(KEYS, ship.keySet());
        assertFalse(burn(ship).containsKey("seconds"));
        assertFalse(burn(riding).containsKey("seconds"));
        assertTrue(burn(body).containsKey("seconds"));
        assertTrue((double) burn(body).get("seconds") > 0);
        assertEquals((double) burn(body).get("size"), (double) burn(ship).get("size"), 1e-12);
        assertEquals(body.get("speed"), ship.get("speed"));
        assertEquals(body.get("closest"), ship.get("closest"));
    }
}
