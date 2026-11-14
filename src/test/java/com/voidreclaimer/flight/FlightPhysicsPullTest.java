package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * A black hole's pull in the flight step (black holes Phase 2): the dampener does not hold a body against it (the owner's answer of
 * 2026-11-13), so an idle body falls in faster and faster, and only thrust stronger than the pull gets it out; but a pull weaker than a
 * share of the body's thrust it does hold against (the owner's answer of 2026-11-14, the config's quarter here).
 */
class FlightPhysicsPullTest {
    private static final double EPS = 1.0E-9;
    /** Starter drone defaults: accel 0.03, brake 0.04, top speed 0.5 blocks/tick. */
    private static final FlightStats STARTER = new FlightStats(1.0, 0.03, 0.04, 0.5);
    /** A third of the starter's thrust, toward +x. */
    private static final Vec3 WEAK = new Vec3(0.01, 0, 0);
    /** More than the starter's thrust, toward +x. */
    private static final Vec3 STRONG = new Vec3(0.05, 0, 0);
    private static final Vec3 AWAY = new Vec3(-1, 0, 0);
    /** A sixth of the starter's thrust, toward +x: under the quarter the dampener holds against. */
    private static final Vec3 FAINT = new Vec3(0.005, 0, 0);
    /** The config's default share of the thrust held against. */
    private static final double QUARTER = 0.25;

    private static Vec3 held(Vec3 velocity, Vec3 thrust, boolean powered, boolean dampener, Vec3 pull, int ticks) {
        for (int i = 0; i < ticks; i++) {
            velocity = FlightPhysics.step(velocity, thrust, powered, dampener, STARTER, FlightPhysics.CloudDrag.NONE, 0.0, FlightPhysics.DOWN,
                    Vec3.ZERO, 0.0, pull, QUARTER);
        }
        return velocity;
    }

    private static Vec3 step(Vec3 velocity, Vec3 thrust, boolean dampener, Vec3 pull) {
        return FlightPhysics.step(velocity, thrust, true, dampener, STARTER, FlightPhysics.CloudDrag.NONE, 0.0, FlightPhysics.DOWN,
                Vec3.ZERO, 0.0, pull);
    }

    private static Vec3 run(Vec3 velocity, Vec3 thrust, boolean dampener, Vec3 pull, int ticks) {
        for (int i = 0; i < ticks; i++) {
            velocity = step(velocity, thrust, dampener, pull);
        }
        return velocity;
    }

    @Test
    void anIdleBodyFallsFasterAndFasterWithTheDampenerOn() {
        Vec3 v = run(Vec3.ZERO, Vec3.ZERO, true, WEAK, 10);
        assertEquals(0.1, v.x, EPS, "ten ticks of the pull, none of it braked");
        assertEquals(0.0, v.y, EPS);
        assertEquals(0.0, v.z, EPS);
    }

    @Test
    void speedOffTheFallIsStillBraked() {
        Vec3 one = step(new Vec3(0, 0, 0.2), Vec3.ZERO, true, WEAK);
        assertEquals(0.16, one.z, EPS, "sideways speed is braked as anywhere");
        assertEquals(0.01, one.x, EPS);
        Vec3 ten = run(new Vec3(0, 0, 0.2), Vec3.ZERO, true, WEAK, 10);
        assertEquals(0.0, ten.z, EPS);
        assertEquals(0.1, ten.x, EPS);
    }

    @Test
    void thrustStrongerThanThePullGetsOut() {
        Vec3 v = run(Vec3.ZERO, AWAY, true, WEAK, 10);
        assertEquals(-0.2, v.x, EPS, "thrust less the pull, each tick");
    }

    @Test
    void aPullStrongerThanTheThrustStillPullsTheBodyIn() {
        Vec3 v = run(Vec3.ZERO, AWAY, true, STRONG, 10);
        assertEquals(0.2, v.x, EPS, "the pull less the thrust, each tick: past the point of no return");
    }

    @Test
    void speedAwayIsBrakedAndThenTheBodyFallsAgain() {
        Vec3 one = step(new Vec3(-0.2, 0, 0), Vec3.ZERO, true, WEAK);
        assertEquals(-0.15, one.x, EPS, "going away is braked, and the pull goes on");
        Vec3 later = run(new Vec3(-0.2, 0, 0), Vec3.ZERO, true, WEAK, 10);
        Vec3 next = step(later, Vec3.ZERO, true, WEAK);
        assertTrue(later.x > 0.0, "the body falls back in: " + later);
        assertEquals(later.x + 0.01, next.x, EPS, "and is no longer braked once it falls");
    }

    @Test
    void theFallIsCappedAtTopSpeed() {
        Vec3 v = run(Vec3.ZERO, Vec3.ZERO, true, STRONG, 100);
        assertEquals(STARTER.maxSpeed(), v.length(), EPS);
    }

    @Test
    void withTheDampenerOffTheBodyFallsFreely() {
        Vec3 v = run(new Vec3(0, 0, 0.2), Vec3.ZERO, false, WEAK, 10);
        assertEquals(0.1, v.x, EPS);
        assertEquals(0.2, v.z, EPS);
    }

    @Test
    void anIdleBodyIsHeldAgainstAWeakPull() {
        assertEquals(Vec3.ZERO, held(Vec3.ZERO, Vec3.ZERO, true, true, FAINT, 40), "a sixth of its thrust, and it stays where it is");
    }

    @Test
    void aBodyFallingInUnderAWeakPullIsBrakedToAStop() {
        Vec3 one = held(new Vec3(0.1, 0, 0), Vec3.ZERO, true, true, FAINT, 1);
        assertEquals(0.06, one.x, EPS, "braked as anywhere, and the pull cancelled");
        assertEquals(Vec3.ZERO, held(new Vec3(0.1, 0, 0), Vec3.ZERO, true, true, FAINT, 10));
    }

    @Test
    void holdingAgainstAWeakPullSpendsItsWorthOfThrust() {
        Vec3 v = held(Vec3.ZERO, AWAY, true, true, FAINT, 10);
        assertEquals(-0.25, v.x, EPS, "thrust less the pull, each tick, as with a pull too strong to hold");
        Vec3 in = held(Vec3.ZERO, AWAY.reverse(), true, true, FAINT, 10);
        assertEquals(0.25, in.x, EPS, "toward the hole too: the thrusters still cancel the pull");
    }

    @Test
    void aPullOfAQuarterOfTheThrustOrMoreIsNotHeld() {
        assertEquals(0.1, held(Vec3.ZERO, Vec3.ZERO, true, true, WEAK, 10).x, EPS, "a third of its thrust: it falls");
        Vec3 quarter = new Vec3(0.0075, 0, 0);
        assertEquals(0.075, held(Vec3.ZERO, Vec3.ZERO, true, true, quarter, 10).x, EPS, "a quarter exactly: it falls");
    }

    @Test
    void aWeakPullIsHeldOnlyWithTheDampenerOnAndPower() {
        assertEquals(0.05, held(Vec3.ZERO, Vec3.ZERO, true, false, FAINT, 10).x, EPS, "the dampener off: it falls");
        assertEquals(0.05, held(Vec3.ZERO, Vec3.ZERO, false, true, FAINT, 10).x, EPS, "no power: it falls");
        assertTrue(FlightPhysics.holdsAgainst(FAINT, STARTER, true, true, QUARTER));
        assertTrue(!FlightPhysics.holdsAgainst(FAINT, STARTER, true, true, 0.0), "a share of 0 holds against none");
        assertTrue(!FlightPhysics.holdsAgainst(Vec3.ZERO, STARTER, true, true, QUARTER), "no pull, nothing to hold");
    }

    @Test
    void holdingAgainstAWeakPullCostsItsShareOfTheThrust() {
        assertEquals(0.005 / 0.03, FlightPhysics.heldShare(FAINT, STARTER, true, true, QUARTER), EPS, "a sixth of its thrust, a sixth of its cost");
        assertEquals(0.0, FlightPhysics.heldShare(WEAK, STARTER, true, true, QUARTER), EPS, "a pull not held costs nothing to hold");
        assertEquals(0.0, FlightPhysics.heldShare(FAINT, STARTER, true, false, QUARTER), EPS, "the dampener off: nothing held");
    }

    @Test
    void theFallIsTheSpeedTowardWhereThePullPulls() {
        assertEquals(new Vec3(0.3, 0, 0), FlightPhysics.fall(new Vec3(0.3, 0.4, 0), new Vec3(0.02, 0, 0)));
        assertEquals(Vec3.ZERO, FlightPhysics.fall(new Vec3(-0.3, 0.4, 0), new Vec3(0.02, 0, 0)), "going away is no fall");
        assertEquals(Vec3.ZERO, FlightPhysics.fall(new Vec3(0.3, 0.4, 0), Vec3.ZERO), "no pull, no fall");
    }
}
