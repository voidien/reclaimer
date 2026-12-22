package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.FlightStats;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FlightPhysicsTest {
    @Test
    void onlyAFastDescentIsAFall() {
        assertTrue(FlightPhysics.falling(-0.5));
        assertFalse(FlightPhysics.falling(-FlightPhysics.FALLING_SPEED));
        assertFalse(FlightPhysics.falling(0.0));
        assertFalse(FlightPhysics.falling(0.5), "going up is no fall");
    }

    private static final double EPS = 1.0E-6;
    /** Starter drone defaults: accel 0.03, brake 0.04, top speed 0.5 blocks/tick. */
    private static final FlightStats STARTER = new FlightStats(1.0, 0.03, 0.04, 0.5);
    private static final Vec3 FORWARD = new Vec3(0, 0, 1);

    @Test
    void thrustAcceleratesByThrustOverMass() {
        Vec3 v = FlightPhysics.step(Vec3.ZERO, FORWARD, true, true, STARTER);
        assertEquals(0.03, v.z, EPS);

        FlightStats heavy = new FlightStats(3.0, 0.03, 0.04, 0.5);
        Vec3 slow = FlightPhysics.step(Vec3.ZERO, FORWARD, true, true, heavy);
        assertEquals(0.01, slow.z, EPS);
    }

    @Test
    void thrustDirectionIsNormalized() {
        Vec3 v = FlightPhysics.step(Vec3.ZERO, new Vec3(3, 0, 4), true, true, STARTER);
        assertEquals(0.03, v.length(), EPS);
    }

    @Test
    void speedIsHardCapped() {
        Vec3 v = Vec3.ZERO;
        for (int i = 0; i < 200; i++) {
            v = FlightPhysics.step(v, FORWARD, true, true, STARTER);
        }
        assertEquals(0.5, v.length(), EPS);
    }

    @Test
    void noDragWhenCoastingWithDampenerOff() {
        Vec3 start = new Vec3(0.2, -0.1, 0.3);
        Vec3 v = start;
        for (int i = 0; i < 100; i++) {
            v = FlightPhysics.step(v, Vec3.ZERO, true, false, STARTER);
        }
        assertEquals(start, v);
    }

    @Test
    void dampenerBrakesToExactlyZero() {
        Vec3 v = new Vec3(0, 0, 0.5);
        int ticks = 0;
        while (v.lengthSqr() > 0 && ticks < 100) {
            v = FlightPhysics.step(v, Vec3.ZERO, true, true, STARTER);
            ticks++;
        }
        assertEquals(Vec3.ZERO, v);
        // 0.5 / 0.04 = 12.5 -> 13 ticks
        assertEquals(13, ticks);
    }

    @Test
    void holdingAKeyBrakesTheDriftOffTheNose() {
        assertVec(new Vec3(0.36, 0, 0.03), FlightPhysics.step(new Vec3(0.4, 0, 0), FORWARD, true, true, STARTER));
    }

    @Test
    void velocitySwingsOntoTheNose() {
        Vec3 v = new Vec3(0.5, 0, 0);
        for (int i = 0; i < 40; i++) {
            v = FlightPhysics.step(v, FORWARD, true, true, STARTER);
        }
        assertVec(new Vec3(0, 0, 0.5), v);
    }

    @Test
    void theAxisBeingThrustAlongIsLeftToTheThrust() {
        assertEquals(0.33, FlightPhysics.step(new Vec3(0, 0, 0.3), FORWARD, true, true, STARTER).z, EPS);
        assertEquals(-0.27, FlightPhysics.step(new Vec3(0, 0, -0.3), FORWARD, true, true, STARTER).z, EPS);
    }

    @Test
    void aSmallDriftTrimsToExactlyNothing() {
        assertEquals(0.0, FlightPhysics.step(new Vec3(0.01, 0, 0), FORWARD, true, true, STARTER).x);
    }

    @Test
    void theTrimFollowsAKeyPairOnADiagonal() {
        Vec3 heading = new Vec3(1, 0, 1).normalize();
        Vec3 side = new Vec3(1, 0, -1).normalize();
        Vec3 v = FlightPhysics.step(heading.scale(0.2).add(side.scale(0.3)), new Vec3(1, 0, 1), true, true, STARTER);
        assertEquals(0.23, v.dot(heading), EPS);
        assertEquals(0.26, v.dot(side), EPS);
    }

    @Test
    void withTheDampenerOffOrNoPowerTheDriftStays() {
        Vec3 drift = new Vec3(0.4, 0, 0);
        assertVec(new Vec3(0.4, 0, 0.03), FlightPhysics.step(drift, FORWARD, true, false, STARTER));
        assertVec(drift, FlightPhysics.step(drift, FORWARD, false, true, STARTER));
    }

    @Test
    void lowPowerDisablesThrustAndDampener() {
        Vec3 drift = new Vec3(0.1, 0, 0);
        assertEquals(drift, FlightPhysics.step(drift, FORWARD, false, true, STARTER));
        assertEquals(drift, FlightPhysics.step(drift, Vec3.ZERO, false, true, STARTER));
    }

    @Test
    void lowPowerStillCapsSpeed() {
        Vec3 tooFast = new Vec3(0, 0, 2.0);
        assertEquals(0.5, FlightPhysics.step(tooFast, Vec3.ZERO, false, false, STARTER).length(), EPS);
    }

    @Test
    void thrustDirectionIsViewRelative() {
        FlightInput forward = FlightInput.of(true, false, false, false, false, false);
        FlightInput right = FlightInput.of(false, false, false, true, false, false);
        FlightInput up = FlightInput.of(false, false, false, false, true, false);

        // Yaw 0, pitch 0 faces +Z (south); the player's right is -X (west); up is +Y.
        assertVec(new Vec3(0, 0, 1), FlightPhysics.thrustDirection(0f, 0f, forward));
        assertVec(new Vec3(-1, 0, 0), FlightPhysics.thrustDirection(0f, 0f, right));
        assertVec(new Vec3(0, 1, 0), FlightPhysics.thrustDirection(0f, 0f, up));

        // Looking straight up (pitch -90): forward thrust goes up, "up" thrust goes backward (-Z).
        assertVec(new Vec3(0, 1, 0), FlightPhysics.thrustDirection(-90f, 0f, forward));
        assertVec(new Vec3(0, 0, -1), FlightPhysics.thrustDirection(-90f, 0f, up));

        // Strafe stays horizontal regardless of pitch.
        assertEquals(0.0, FlightPhysics.thrustDirection(45f, 30f, right).y, EPS);
    }

    @Test
    void opposingKeysCancel() {
        FlightInput both = FlightInput.of(true, true, false, false, false, false);
        assertEquals(0.0, FlightPhysics.thrustDirection(0f, 0f, both).length(), EPS);
        assertTrue(!both.isThrusting());
    }

    @Test
    void speedLimitCheck() {
        Vec3 start = Vec3.ZERO;
        // 20 ticks at the 0.5 b/t cap with tolerance 1.5 and slack 1 allows 16 blocks.
        assertTrue(!FlightPhysics.exceedsSpeedLimit(start, new Vec3(10, 0, 0), 20, 0.5, 1.5, 1.0));
        assertTrue(!FlightPhysics.exceedsSpeedLimit(start, new Vec3(16, 0, 0), 20, 0.5, 1.5, 1.0));
        assertTrue(FlightPhysics.exceedsSpeedLimit(start, new Vec3(16.5, 0, 0), 20, 0.5, 1.5, 1.0));
    }

    @Test
    void theAllowedDistanceIsWhereTheLimitBreaks() {
        // 0.5 b/t for 20 ticks at tolerance 1.5 and slack 1: 16 blocks, and a move of exactly that is still legal.
        double allowed = FlightPhysics.allowedDistance(20, 0.5, 1.5, 1.0);
        assertEquals(16.0, allowed, EPS);
        assertFalse(FlightPhysics.exceedsSpeedLimit(Vec3.ZERO, new Vec3(allowed, 0, 0), 20, 0.5, 1.5, 1.0));
        assertTrue(FlightPhysics.exceedsSpeedLimit(Vec3.ZERO, new Vec3(allowed + 0.01, 0, 0), 20, 0.5, 1.5, 1.0));
        assertEquals(1.0, FlightPhysics.allowedDistance(0, 0.5, 1.5, 1.0), EPS, "no ticks leaves only the slack");
    }

    @Test
    void cloudDragSlowsDriftEvenWithDampenerOff() {
        FlightPhysics.CloudDrag dense = new FlightPhysics.CloudDrag(1.0, 0.04, 0.6);
        Vec3 v = new Vec3(0, 0, 0.1);
        Vec3 next = FlightPhysics.step(v, Vec3.ZERO, true, false, STARTER, dense);
        assertEquals(0.096, next.z, EPS);
        Vec3 unpowered = FlightPhysics.step(v, Vec3.ZERO, false, false, STARTER, dense);
        assertEquals(0.096, unpowered.z, EPS);
    }

    @Test
    void cloudLowersTopSpeedSmoothly() {
        FlightPhysics.CloudDrag dense = new FlightPhysics.CloudDrag(1.0, 0.04, 0.6);
        // Entering the core at full speed bleeds off at most 8% per tick on top of drag, never snapping.
        Vec3 entering = FlightPhysics.step(new Vec3(0, 0, 0.5), Vec3.ZERO, true, false, STARTER, dense);
        assertTrue(entering.z < 0.5 && entering.z > 0.5 * 0.96 * 0.92 - EPS, "z=" + entering.z);

        Vec3 v = Vec3.ZERO;
        for (int i = 0; i < 400; i++) {
            v = FlightPhysics.step(v, FORWARD, true, true, STARTER, dense);
        }
        // Top speed in the densest core is at most 40% of the normal 0.5 blocks/tick.
        assertTrue(v.length() <= 0.2 + EPS, "core top speed " + v.length());
        assertTrue(v.length() > 0.1, "thrusters still make headway: " + v.length());
    }

    @Test
    void noCloudMeansNoDrag() {
        Vec3 v = new Vec3(0.3, 0, 0);
        assertEquals(v, FlightPhysics.step(v, Vec3.ZERO, true, false, STARTER, FlightPhysics.CloudDrag.NONE));
    }

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals(expected.x, actual.x, EPS, "x");
        assertEquals(expected.y, actual.y, EPS, "y");
        assertEquals(expected.z, actual.z, EPS, "z");
    }

    /** Hover tests: a weight of 0.048, chosen to sit between the WEAK and STRONG test bodies (not the real default weight). */
    private static final double WEIGHT = 0.048;
    /** Accel 0.075: more than WEIGHT, so it can hover with 0.027 left to steer. */
    private static final FlightStats STRONG = new FlightStats(1.0, 0.075, 0.04, 0.5);
    /** Accel 0.03: less than WEIGHT, so it cannot hold itself up. */
    private static final FlightStats WEAK = new FlightStats(1.0, 0.03, 0.04, 0.5);

    private static Vec3 run(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, FlightStats stats, int ticks) {
        for (int i = 0; i < ticks; i++) {
            velocity = FlightPhysics.step(velocity, thrust, powered, dampener, stats, FlightPhysics.CloudDrag.NONE, WEIGHT);
        }
        return velocity;
    }

    @Test
    void zeroWeightIsExactlyTheWeightlessStep() {
        Vec3 start = new Vec3(0.2, -0.1, 0.3);
        for (Vec3 thrust : new Vec3[] {Vec3.ZERO, FORWARD, new Vec3(0, 1, 0)}) {
            for (boolean dampener : new boolean[] {true, false}) {
                assertEquals(FlightPhysics.step(start, thrust, true, dampener, STARTER),
                        FlightPhysics.step(start, thrust, true, dampener, STARTER, FlightPhysics.CloudDrag.NONE, 0.0));
            }
        }
    }

    @Test
    void dampenerHoldsAltitudeWhenThrustCoversWeight() {
        Vec3 v = run(Vec3.ZERO, Vec3.ZERO, true, true, STRONG, 100);
        assertEquals(0.0, v.y, EPS);
        assertEquals(0.0, v.x, EPS);
    }

    @Test
    void weightComesFirstAndOnlyTheRemainderSteers() {
        Vec3 v = FlightPhysics.step(Vec3.ZERO, FORWARD, true, true, STRONG, FlightPhysics.CloudDrag.NONE, WEIGHT);
        assertEquals(0.075 - WEIGHT, v.z, EPS);
        assertEquals(0.0, v.y, EPS, "weight is still cancelled while steering");
    }

    @Test
    void aBodyThatCannotCoverItsWeightFallsSlowlyAndDoesNotSteer() {
        Vec3 coasting = run(Vec3.ZERO, Vec3.ZERO, true, true, WEAK, 100);
        assertEquals(-(WEIGHT - 0.03), coasting.y, EPS, "falls at the unsupported weight, not at full gravity");
        assertTrue(coasting.y > -WEIGHT, "partial lift slows the fall");
        Vec3 steering = run(Vec3.ZERO, FORWARD, true, true, WEAK, 20);
        assertEquals(0.0, steering.z, EPS, "no thrust is left to steer");
    }

    @Test
    void aFallIsDriftTooWhileAKeyIsHeld() {
        Vec3 v = FlightPhysics.step(new Vec3(0, -0.2, 0), FORWARD, true, true, STRONG, FlightPhysics.CloudDrag.NONE, WEIGHT);
        assertEquals(-0.16, v.y, EPS);
        assertEquals(0.075 - WEIGHT, v.z, EPS);
    }

    @Test
    void dampenerOffOrNoPowerFallsUnderFullWeight() {
        assertEquals(-WEIGHT * 10, run(Vec3.ZERO, Vec3.ZERO, true, false, STRONG, 10).y, EPS);
        assertEquals(-WEIGHT * 10, run(Vec3.ZERO, Vec3.ZERO, false, true, STRONG, 10).y, EPS);
    }

    @Test
    void aFieldsWeightPullsWhicheverWayItPoints() {
        Vec3 east = new Vec3(1, 0, 0);
        Vec3 falling = Vec3.ZERO;
        for (int i = 0; i < 10; i++) {
            falling = FlightPhysics.step(falling, Vec3.ZERO, true, false, STRONG, FlightPhysics.CloudDrag.NONE, WEIGHT, east, Vec3.ZERO, 0.0);
        }
        assertEquals(WEIGHT * 10, falling.x, EPS, "with the dampener off it falls east at the full weight");
        assertEquals(0.0, falling.y, EPS, "and not down");
        Vec3 held = Vec3.ZERO;
        for (int i = 0; i < 100; i++) {
            held = FlightPhysics.step(held, Vec3.ZERO, true, true, STRONG, FlightPhysics.CloudDrag.NONE, WEIGHT, east, Vec3.ZERO, 0.0);
        }
        assertEquals(0.0, held.length(), EPS, "the dampener holds it against a sideways pull as against a planet's");
        assertEquals(FlightPhysics.step(new Vec3(0, -0.2, 0), FORWARD, true, true, STRONG, FlightPhysics.CloudDrag.NONE, WEIGHT),
                FlightPhysics.step(new Vec3(0, -0.2, 0), FORWARD, true, true, STRONG, FlightPhysics.CloudDrag.NONE, WEIGHT, FlightPhysics.DOWN, Vec3.ZERO, 0.0),
                "straight down is a planet's weight");
    }

    @Test
    void upThrustClimbsAtTheSteeringRemainder() {
        Vec3 v = run(Vec3.ZERO, new Vec3(0, 1, 0), true, true, STRONG, 4);
        assertEquals(4 * (0.075 - WEIGHT), v.y, EPS);
    }

    @Test
    void hoverShareIsTheShareOfThrustSpentOnWeight() {
        assertEquals(WEIGHT / 0.075, FlightPhysics.hoverShare(STRONG, WEIGHT, true, true), EPS);
        assertEquals(1.0, FlightPhysics.hoverShare(WEAK, WEIGHT, true, true), EPS, "a weak body spends everything");
        assertEquals(0.0, FlightPhysics.hoverShare(STRONG, WEIGHT, false, true), EPS, "no dampener, no station-keeping");
        assertEquals(0.0, FlightPhysics.hoverShare(STRONG, WEIGHT, true, false), EPS, "no power");
        assertEquals(0.0, FlightPhysics.hoverShare(STRONG, 0.0, true, true), EPS, "zero-G costs nothing");
        // A heavier body of the same thrust pays a bigger share.
        FlightStats heavy = new FlightStats(1.5, 0.075, 0.04, 0.5);
        assertTrue(FlightPhysics.hoverShare(heavy, WEIGHT, true, true) > FlightPhysics.hoverShare(STRONG, WEIGHT, true, true));
    }

    @Test
    void windCarriesAnUnpoweredBodyUpToWindSpeed() {
        Vec3 wind = new Vec3(0.05, 0, -0.02);
        Vec3 v = Vec3.ZERO;
        for (int i = 0; i < 400; i++) {
            v = FlightPhysics.step(v, Vec3.ZERO, false, false, STARTER, FlightPhysics.CloudDrag.NONE, 0.0, wind);
        }
        assertEquals(wind.x, v.x, 1.0E-3);
        assertEquals(wind.z, v.z, 1.0E-3);
        assertEquals(0.0, v.y, EPS, "the wind is horizontal");
    }

    @Test
    void theDampenerHoldsAgainstTheWind() {
        // The strongest push is WIND_COUPLING times the wind speed, far below the starter brake of 0.04 per tick.
        Vec3 wind = new Vec3(0.075, 0, 0);
        Vec3 v = Vec3.ZERO;
        for (int i = 0; i < 200; i++) {
            v = FlightPhysics.step(v, Vec3.ZERO, true, true, STARTER, FlightPhysics.CloudDrag.NONE, 0.0, wind);
        }
        assertTrue(v.length() < 0.01, "the body drifted at " + v);
    }

    @Test
    void noWindIsTheSameStepAsBefore() {
        Vec3 v = new Vec3(0.1, 0.02, -0.1);
        assertEquals(FlightPhysics.step(v, FORWARD, true, true, STARTER, FlightPhysics.CloudDrag.NONE, 0.0),
                FlightPhysics.step(v, FORWARD, true, true, STARTER, FlightPhysics.CloudDrag.NONE, 0.0, Vec3.ZERO));
    }

    @Test
    void theDriftIsAFractionOfTheDifferenceToTheAir() {
        Vec3 drift = FlightPhysics.windDrift(new Vec3(0.1, 0.3, 0.0), new Vec3(0.0, 0.0, 0.2));
        assertEquals(-0.1 * FlightPhysics.WIND_COUPLING, drift.x, EPS);
        assertEquals(0.0, drift.y, EPS);
        assertEquals(0.2 * FlightPhysics.WIND_COUPLING, drift.z, EPS);
    }

    @Test
    void aLightVesselFeelsAllTheWindAndAHeavyOneLessByItsMass() {
        assertEquals(1.0, FlightPhysics.windShare(10.0, 20.0), EPS);
        assertEquals(1.0, FlightPhysics.windShare(20.0, 20.0), EPS);
        assertEquals(0.5, FlightPhysics.windShare(40.0, 20.0), EPS);
        assertEquals(20.0 / 138.0, FlightPhysics.windShare(138.0, 20.0), EPS);
        assertEquals(1.0, FlightPhysics.windShare(0.0, 20.0), EPS, "a vessel not weighed yet");
    }

    @Test
    void sideBrakeTrimsDriftOffTheNoseAndLeavesTheNoseAlone() {
        FlightStats jets = new FlightStats(1.0, 0.03, 0.04, 0.5, 0.06, 0.0);
        Vec3 drift = new Vec3(0.3, 0, 0.2);
        Vec3 plain = FlightPhysics.step(drift, FORWARD, true, true, STARTER);
        Vec3 trimmed = FlightPhysics.step(drift, FORWARD, true, true, jets);
        assertEquals(0.26, plain.x, 1e-9);
        assertEquals(0.20, trimmed.x, 1e-9);
        assertEquals(plain.z, trimmed.z, 1e-9);
    }

    @Test
    void sideBrakeIsTheDampenersAndDoesNothingWithItOff() {
        FlightStats jets = new FlightStats(1.0, 0.03, 0.04, 0.5, 0.06, 0.0);
        Vec3 drift = new Vec3(0.3, 0, 0.2);
        assertVec(FlightPhysics.step(drift, FORWARD, true, false, STARTER), FlightPhysics.step(drift, FORWARD, true, false, jets));
        assertVec(FlightPhysics.step(drift, Vec3.ZERO, true, true, STARTER), FlightPhysics.step(drift, Vec3.ZERO, true, true, jets));
    }

    @Test
    void sideThrustGoesByTheShareOffTheNose() {
        FlightStats jets = new FlightStats(1.0, 0.03, 0.04, 0.5, 0.0, 0.05);
        Vec3 right = new Vec3(1, 0, 0);
        Vec3 full = FlightPhysics.step(Vec3.ZERO, right, true, true, jets, FlightPhysics.CloudDrag.NONE, 0.0, Vec3.ZERO, 1.0);
        assertEquals(0.08, full.length(), 1e-9);
        Vec3 half = FlightPhysics.step(Vec3.ZERO, right, true, true, jets, FlightPhysics.CloudDrag.NONE, 0.0, Vec3.ZERO, 0.5);
        assertEquals(0.055, half.length(), 1e-9);
        assertEquals(0.03, FlightPhysics.step(Vec3.ZERO, FORWARD, true, true, jets).length(), 1e-9);
    }

    @Test
    void theShareOffTheNoseComesFromTheKeys() {
        assertEquals(0.0, FlightPhysics.sideShare(FlightInput.of(true, false, false, false, false, false)), 1e-9);
        assertEquals(1.0, FlightPhysics.sideShare(FlightInput.of(false, false, true, false, false, false)), 1e-9);
        assertEquals(1.0, FlightPhysics.sideShare(FlightInput.of(false, false, false, false, true, false)), 1e-9);
        assertEquals(Math.sqrt(0.5), FlightPhysics.sideShare(FlightInput.of(true, false, true, false, false, false)), 1e-9);
        assertEquals(0.0, FlightPhysics.sideShare(FlightInput.of(false, false, false, false, false, false)), 1e-9);
    }

    /** A small body rolls at the roll speed; a big one as fast as it turns, so more gyros roll it faster, up to the roll speed. */
    @Test
    void aBodyRollsAtTheRollSpeedAndNoFasterThanItTurns() {
        double perTick = FlightPhysics.ROLL_SPEED / FlightStats.TICKS_PER_SECOND;
        assertEquals(180.0, FlightPhysics.ROLL_SPEED, "a half roll in a second");
        assertEquals(perTick, FlightPhysics.rollPerTick(FlightPhysics.ROLL_SPEED, Double.POSITIVE_INFINITY), 1e-9, "a Drone");
        double titan = 15.0 / FlightStats.TICKS_PER_SECOND;
        assertEquals(titan, FlightPhysics.rollPerTick(FlightPhysics.ROLL_SPEED, titan), 1e-9, "a leviathan rolls as it turns");
        double shuttle = 120.0 / FlightStats.TICKS_PER_SECOND;
        assertEquals(shuttle, FlightPhysics.rollPerTick(FlightPhysics.ROLL_SPEED, shuttle), 1e-9, "a Shuttle's whole turn rate (it was held to 90)");
        assertEquals(perTick, FlightPhysics.rollPerTick(FlightPhysics.ROLL_SPEED, 2 * shuttle), 1e-9, "gyros past the roll speed add nothing");
    }

    /** A Compact Gyro's roll speed adds to a small body's roll, up to twice the roll speed; a big body still rolls as it turns. */
    @Test
    void rollGyrosSpeedASmallBodysRollUpToTwiceTheRollSpeed() {
        double free = Double.POSITIVE_INFINITY;
        assertEquals(270.0 / 20, FlightPhysics.rollPerTick(180.0, 90.0, free), 1e-9, "one Compact Gyro on a Drone");
        assertEquals(360.0 / 20, FlightPhysics.rollPerTick(180.0, 180.0, free), 1e-9, "two of them");
        assertEquals(360.0 / 20, FlightPhysics.rollPerTick(180.0, 900.0, free), 1e-9, "no more than twice the roll speed");
        assertEquals(180.0 / 20, FlightPhysics.rollPerTick(180.0, -50.0, free), 1e-9, "a datapack's negative roll speed slows nothing");
        assertEquals(FlightPhysics.rollPerTick(180.0, free), FlightPhysics.rollPerTick(180.0, 0.0, free), 1e-9, "none is the old roll");
        double titan = 15.0 / 20;
        assertEquals(titan, FlightPhysics.rollPerTick(180.0, 90.0, titan), 1e-9, "a leviathan still rolls as it turns");
    }

    /** A hit counts only the speed the body brought into it, never this tick's thrust, and never more than the hit took. */
    @Test
    void aHitCountsOnlyTheSpeedBroughtIntoIt() {
        Vec3 up = new Vec3(0.0, 0.433, 0.0);
        assertEquals(Vec3.ZERO, FlightPhysics.broughtIn(Vec3.ZERO, up), "thrust held against a ceiling from rest brings nothing in");
        assertEquals(0.3, FlightPhysics.broughtIn(new Vec3(0.0, 0.3, 0.0), up).y, 1e-9, "what it carried, not the thrust on top");
        assertEquals(0.3, FlightPhysics.broughtIn(new Vec3(0.0, 0.5, 0.0), new Vec3(0.0, 0.3, 0.0)).y, 1e-9,
                "a braked touchdown hits with what it kept");
        assertEquals(Vec3.ZERO, FlightPhysics.broughtIn(new Vec3(0.0, -0.4, 0.0), up), "going away from the hit brings nothing");
        assertEquals(Vec3.ZERO, FlightPhysics.broughtIn(new Vec3(0.0, 0.4, 0.0), Vec3.ZERO), "no hit, nothing");
        Vec3 slant = FlightPhysics.broughtIn(new Vec3(0.3, 0.3, 0.0), new Vec3(0.0, 0.5, 0.0));
        assertEquals(0.0, slant.x, 1e-9, "the hit's own way");
        assertEquals(0.3, slant.y, 1e-9, "only the share going into it");
    }

    @Test
    void aTopSpeedCapLowersOnlyTheTopSpeed() {
        FlightStats stats = new FlightStats(2.0, 0.08, 0.05, 0.6, 0.04, 0.03);
        FlightStats capped = FlightPhysics.capTopSpeed(stats, 0.35);
        assertEquals(new FlightStats(2.0, 0.08, 0.05, 0.35, 0.04, 0.03), capped);
    }

    @Test
    void aTopSpeedCapOverTheTopSpeedOrNotKnownYetChangesNothing() {
        FlightStats stats = new FlightStats(2.0, 0.08, 0.05, 0.3, 0.04, 0.03);
        assertEquals(stats, FlightPhysics.capTopSpeed(stats, 0.35));
        assertEquals(stats, FlightPhysics.capTopSpeed(stats, 0.0));
    }
}
