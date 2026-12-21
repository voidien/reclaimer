package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.FlightStats;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The hold-lift readout's numbers and words ({@link HoldLift}). */
class HoldLiftTest {
    /** A Mech's handling: thrust over mass 0.023 b/t², as the config's comment gives it, and no side thrust. */
    private static final FlightStats MECH = new FlightStats(1.0, 0.023, 0.05, 0.5);
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 DOWN = new Vec3(0.0, -1.0, 0.0);
    private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
    /** A flyer's weight under normal gravity at the default hoverWeightFactor (0.08 × 0.12). */
    private static final double WEIGHT = 0.0096;

    @Test
    void spaceStraightOutBeatsTheWeightByWhatIsLeft() {
        assertEquals(0.023 - WEIGHT, HoldLift.netOut(UP, true, true, MECH, WEIGHT, DOWN, 1.0, UP), 1.0E-12);
        // Without the dampener the thrust goes on whole and the weight pulls whole: the same net straight out.
        assertEquals(0.023 - WEIGHT, HoldLift.netOut(UP, true, false, MECH, WEIGHT, DOWN, 1.0, UP), 1.0E-12);
    }

    @Test
    void sideThrustAddsOnSpace() {
        FlightStats withSide = new FlightStats(1.0, 0.023, 0.05, 0.5, 0.0, 0.004);
        assertEquals(0.027 - WEIGHT, HoldLift.netOut(UP, true, true, withSide, WEIGHT, DOWN, 1.0, UP), 1.0E-12);
        assertEquals(0.023 - WEIGHT, HoldLift.netOut(UP, true, true, withSide, WEIGHT, DOWN, 0.0, UP), 1.0E-12);
    }

    @Test
    void thrustAcrossTheWayOutLiftsNothing() {
        // The dampener spends the weight's worth of thrust holding it; the rest goes east, none of it out.
        assertEquals(0.0, HoldLift.netOut(EAST, true, true, MECH, WEIGHT, DOWN, 1.0, UP), 1.0E-12);
        // With the dampener off the weight pulls it back down.
        assertEquals(-WEIGHT, HoldLift.netOut(EAST, true, false, MECH, WEIGHT, DOWN, 1.0, UP), 1.0E-12);
    }

    @Test
    void unpoweredItFallsByItsWeight() {
        assertEquals(-WEIGHT, HoldLift.netOut(UP, false, true, MECH, WEIGHT, DOWN, 1.0, UP), 1.0E-12);
    }

    @Test
    void tooHeavyHangsOrFalls() {
        FlightStats titan = new FlightStats(1.0, 0.0044, 0.05, 0.5);
        assertEquals(0.0044 - WEIGHT, HoldLift.netOut(UP, true, true, titan, WEIGHT, DOWN, 1.0, UP), 1.0E-12);
    }

    @Test
    void alongIsTheShareOfThrustOut() {
        assertEquals(1.0, HoldLift.along(UP, UP), 1.0E-12);
        assertEquals(0.0, HoldLift.along(EAST, UP), 1.0E-12);
        assertEquals(-1.0, HoldLift.along(DOWN.scale(2.0), UP), 1.0E-12);
        assertEquals(1.0, HoldLift.along(UP, UP.scale(3.0)), 1.0E-12);
        assertTrue(Double.isNaN(HoldLift.along(Vec3.ZERO, UP)));
    }

    @Test
    void perSecondScalesByTheTicksSeen() {
        assertEquals(-3.0, HoldLift.perSecond(40.0, 37.0, 20), 1.0E-9);
        assertEquals(-6.0, HoldLift.perSecond(40.0, 37.0, 10), 1.0E-9);
        assertTrue(Double.isNaN(HoldLift.perSecond(40.0, 37.0, 0)));
    }

    @Test
    void keysInThePlayersOrder() {
        assertEquals("none", HoldLift.keys(false, false, false, false, false, false, false));
        assertEquals("Space W", HoldLift.keys(true, true, false, false, false, false, false));
        assertEquals("A S D Shift Ctrl", HoldLift.keys(false, false, true, true, true, true, true));
    }

    private static HoldLift.Reading reading(String frame, double weight, double thrust, double net, double speedOut, boolean lowPower,
                                            boolean off, boolean engaged, boolean space) {
        return new HoldLift.Reading(frame, frame == null ? Double.NaN : 0.08, weight, thrust, 0.0, 1.0, net, speedOut, 40f, 100f, -3.0,
                lowPower, off, engaged, frame == null, true, space, space ? "Space" : "none");
    }

    @Test
    void whyGoesByTheFirstThatHolds() {
        assertEquals("not held, no pull here: nothing to lift off from", HoldLift.why(reading(null, 0.0, 0.023, 0.023, 0.0, false, false, false, true)));
        assertTrue(HoldLift.why(reading("the rock", WEIGHT, 0.023, 0.0134, 0.0, true, true, false, true)).startsWith("thrusters switched off"));
        assertTrue(HoldLift.why(reading("the rock", WEIGHT, 0.0, 0.0, 0.0, true, false, false, true)).startsWith("no thrust"));
        assertTrue(HoldLift.why(reading("the rock", WEIGHT, 0.023, -WEIGHT, 0.0, true, false, false, true)).startsWith("low power"));
        assertEquals("Space's thrust along the way out does not beat the weight: net -2.08 b/s²",
                HoldLift.why(reading("the rock", WEIGHT, 0.0044, 0.0044 - WEIGHT, 0.0, false, false, false, true)));
        assertEquals("held: Space lets go and gives +5.36 b/s² out", HoldLift.why(reading("the rock", WEIGHT, 0.023, 0.0134, 0.0, false, false, false, false)));
        assertEquals("engaged, still held: waiting for the server to let go", HoldLift.why(reading("the rock", WEIGHT, 0.023, 0.0134, 0.0, false, false, true, true)));
        assertEquals("Space gives +5.36 b/s² out on paper, but it went out only 0.20 b/s: something else holds it back",
                HoldLift.why(reading(null, WEIGHT, 0.023, 0.0134, 0.2, false, false, true, true)));
        // Fast enough out, or Space not held, or no second seen yet: it lifts.
        assertEquals("lifts: Space gives +5.36 b/s² out", HoldLift.why(reading(null, WEIGHT, 0.023, 0.0134, 0.5, false, false, true, true)));
        assertEquals("lifts: Space gives +5.36 b/s² out", HoldLift.why(reading(null, WEIGHT, 0.023, 0.0134, 0.2, false, false, true, false)));
        assertEquals("lifts: Space gives +5.36 b/s² out", HoldLift.why(reading(null, WEIGHT, 0.023, 0.0134, Double.NaN, false, false, true, true)));
    }

    @Test
    void linesWhileHeld() {
        List<String> lines = HoldLift.lines(reading("the rock", WEIGHT, 0.023, 0.0134, 0.2, false, false, false, true));
        assertEquals(List.of("HOLD LIFT  held by the rock, pull 0.0800 b/t² (1.00 g)",
                "thrust 0.0230 + side 0.0000 b/t², 100% along the way out",
                "weight as a flyer 0.0096 b/t² (0.12 g)",
                "net out with Space +0.0134 b/t² (+5.36 b/s²); moved out +0.20 b/s",
                "energy 40.0/100 (-3.0/s); low power no",
                "thrusters on, not engaged, not flying; dampener on; keys: Space",
                "-> held: Space lets go and gives +5.36 b/s² out"), lines);
    }

    @Test
    void linesWhenNotHeld() {
        assertEquals("HOLD LIFT  not held", HoldLift.lines(reading(null, 0.0, 0.023, 0.023, Double.NaN, false, false, false, false)).get(0));
        List<String> flying = HoldLift.lines(reading(null, WEIGHT, 0.023, 0.0134, Double.NaN, true, false, true, false));
        assertEquals("HOLD LIFT  not held, flying in a pull", flying.get(0));
        assertTrue(flying.get(3).endsWith("moved out (a second not seen yet)"), flying.get(3));
        assertTrue(flying.get(4).contains("low power YES"), flying.get(4));
        // A share a hair under nothing reads 0%, not -0%.
        HoldLift.Reading across = new HoldLift.Reading("the rock", 0.08, WEIGHT, 0.023, 0.0, -1.0E-4, 0.0, 0.0, 40f, 100f, 0.0, false, false, false,
                false, true, false, "none");
        assertEquals("thrust 0.0230 + side 0.0000 b/t², 0% along the way out", HoldLift.lines(across).get(1));
    }
}
