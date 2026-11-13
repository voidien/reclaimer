package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.PositionHold.Rules;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Keeping a vessel at a spot: the speed it should have toward it. */
class PositionHoldTest {
    private static final double EPS = 1e-9;
    private static final Rules RULES = Rules.DEFAULT;

    @Test
    void theWantedSpeedPointsAtTheSpotAndFallsWithTheDistance() {
        // Strong thrusters: the closing rule decides, a block a second for each block.
        assertEquals(4.0, PositionHold.axis(4, 100, 100, RULES), EPS);
        assertEquals(-4.0, PositionHold.axis(-4, 100, 100, RULES), EPS);
        assertEquals(0.5, PositionHold.axis(0.5, 100, 100, RULES), EPS);
        assertEquals(-0.02, PositionHold.axis(-0.02, 100, 100, RULES), EPS);
    }

    @Test
    void itIsNeverMoreThanTheShipCanStopFrom() {
        // Half of a brake of 4 stops 6 blocks a second in 9 blocks.
        assertEquals(6.0, PositionHold.axis(9, 4, 9, RULES), EPS);
        // The other way the other brake counts.
        assertEquals(-6.0, PositionHold.axis(-9, 9, 4, RULES), EPS);
        for (double brake : new double[] {0.01, 0.3, 2, 40}) {
            for (double distance : new double[] {0.02, 0.7, 5, 300, 1e6}) {
                double speed = PositionHold.axis(distance, brake, 1, RULES);
                assertTrue(speed > 0, "no speed toward a spot " + distance + " away");
                assertTrue(speed * speed / (2 * brake) <= distance * RULES.braking() + EPS, "from " + speed + " a brake of " + brake + " does not stop in " + distance);
                assertTrue(speed <= RULES.topSpeed());
            }
        }
        assertEquals(RULES.topSpeed(), PositionHold.axis(1e6, 1e6, 1e6, RULES), EPS);
    }

    @Test
    void aWeakAxisClosesGentlySoTheDampenerCanFollow() {
        // A brake of 0.5: an eighth of a block a second for each block, not one. The square root rule alone would say 1.41.
        assertEquals(0.5, PositionHold.axis(4, 0.5, 9, RULES), EPS);
        // The weaker of the two thrusts counts, whichever way it is.
        assertEquals(0.5, PositionHold.axis(4, 9, 0.5, RULES), EPS);
        assertEquals(-0.5, PositionHold.axis(-4, 0.5, 9, RULES), EPS);
        // A thrust of 4 or more closes a block a second for each block, and no more.
        assertEquals(2.0, PositionHold.axis(2, 4, 4, RULES), EPS);
        assertEquals(2.0, PositionHold.axis(2, 400, 400, RULES), EPS);
    }

    @Test
    void anAxisTheShipCannotPushAlongBothWaysIsLeftAlone() {
        // Nothing to stop with there.
        assertEquals(0.0, PositionHold.axis(4, 0, 9, RULES), EPS);
        // Nothing to go there with.
        assertEquals(0.0, PositionHold.axis(4, 9, 0, RULES), EPS);
        assertEquals(0.0, PositionHold.axis(-4, 0, 9, RULES), EPS);
        assertEquals(0.0, PositionHold.axis(-4, 9, 0, RULES), EPS);
    }

    @Test
    void atTheSpotOrNowhereNothingIsAsked() {
        assertEquals(0.0, PositionHold.axis(0, 9, 9, RULES), EPS);
        assertEquals(0.0, PositionHold.axis(RULES.arrived() / 2, 9, 9, RULES), EPS);
        assertEquals(0.0, PositionHold.axis(Double.NaN, 9, 9, RULES), EPS);
        assertEquals(0.0, PositionHold.axis(Double.POSITIVE_INFINITY, 9, 9, RULES), EPS);
        assertEquals(0.0, PositionHold.axis(4, Double.NaN, 9, RULES), EPS);
    }

    @Test
    void eachAxisGoesByItsOwnThrusters() {
        Vector3d wanted = PositionHold.wanted(new Vector3d(3, -2, 0.5), new Vector3d(100, 100, 100), new Vector3d(100, 0, 100), RULES);
        // No thruster stops a motion down the second axis: it is left alone.
        assertEquals(new Vector3d(3, 0, 0.5), wanted);
    }

    @Test
    void theCommandAsksForAVelocityInTheWorldWhateverWayTheShipIsTurned() {
        // A ship turned a quarter left about up: its own -z (the nose) points west. It has thrusters along its nose only.
        Quaterniond turned = new Quaterniond().rotateY(Math.toRadians(90));
        Autopilot.HoldPosition hold = new Autopilot.HoldPosition(10, 64, 20);
        assertEquals("holdPosition", hold.name());
        Vector3d noseOnly = new Vector3d(0, 0, 100);
        Autopilot.Situation west = new Autopilot.Situation(new Vector3d(13, 64, 20), new Vector3d(), turned, noseOnly, noseOnly, null);
        Vector3d wanted = hold.velocity(west);
        assertEquals(-3.0, wanted.x, EPS);
        assertEquals(0.0, wanted.y, EPS);
        assertEquals(0.0, wanted.z, EPS);
        // A spot off to its side, where it has no thruster: nothing, and nothing asked of the heading either.
        Autopilot.Situation north = new Autopilot.Situation(new Vector3d(10, 64, 26), new Vector3d(), turned, noseOnly, noseOnly, null);
        // The spot is in the world, not at the origin: the same ship elsewhere is asked for another speed.
        assertEquals(-5.0, hold.velocity(new Autopilot.Situation(new Vector3d(15, 64, 20), new Vector3d(), turned, noseOnly, noseOnly, null)).x, EPS);
        assertEquals(0.0, hold.velocity(north).length(), EPS);
        assertNull(hold.facing(north));
        // The other commands name no velocity.
        assertNull(new Autopilot.FaceVelocity().velocity(west));
        assertNull(Autopilot.FaceDirection.of(1, 0, 0).velocity(west));
    }

    @Test
    void aServersNumbersChangeHowTheHoldCloses() {
        // Half the closing speed for each block, a top speed of 2, all of the braking counted on.
        Rules slow = Rules.of(0.5, 2.0, 1.0, RULES.arrived(), RULES.damping());
        assertEquals(1.5, PositionHold.axis(3, 100, 100, slow), EPS);
        assertEquals(2.0, PositionHold.axis(40, 100, 100, slow), EPS);
        // A brake of 4 from 9 blocks out: 6 with half of it counted on, as the code has it, and the root of 72 with all of it.
        assertEquals(6.0, PositionHold.axis(9, 4, 9, Rules.of(1.0, 100.0, 0.5, RULES.arrived(), RULES.damping())), EPS);
        assertEquals(Math.sqrt(72.0), PositionHold.axis(9, 4, 9, Rules.of(1.0, 100.0, 1.0, RULES.arrived(), RULES.damping())), EPS);
        // Where an axis counts as there: a quarter of a block out is flown by the code's number and is there by a server's half block.
        assertEquals(0.25, PositionHold.axis(0.25, 100, 100, RULES), EPS);
        assertEquals(0.0, PositionHold.axis(0.25, 100, 100, Rules.of(1.0, 8.0, 0.5, 0.5, RULES.damping())), EPS);
        // The damping: a weak axis (thrust 2) closes at thrust over damping for each block, a half by the code's 4 and a quarter by 8.
        assertEquals(0.5, PositionHold.axis(1, 2, 2, RULES), EPS);
        assertEquals(0.25, PositionHold.axis(1, 2, 2, Rules.of(1.0, 8.0, 0.5, RULES.arrived(), 8.0)), EPS);
        // The command closes by the numbers it is told, not the code's own.
        Autopilot.HoldPosition hold = new Autopilot.HoldPosition(10, 64, 20);
        Vector3d strong = new Vector3d(100, 100, 100);
        Autopilot.Situation told = new Autopilot.Situation(new Vector3d(4, 64, 20), new Vector3d(), new Quaterniond(), strong, strong, null, null, slow);
        assertEquals(2.0, hold.velocity(told).x, EPS);
        assertEquals(6.0, hold.velocity(new Autopilot.Situation(new Vector3d(4, 64, 20), new Vector3d(), new Quaterniond(), strong, strong, null)).x, EPS);
        // And so does the approach to a clamp: three blocks out along the line in, not yet sent in, it stands off and asks nothing;
        // seven out it closes on the stand-off spot four blocks on.
        Autopilot.Dock dock = new Autopilot.Dock(new Vector3d(0, 0, -7), new Vector3d(0, 0, 1), new Vector3d(), new Quaterniond(), new Vector3d(0, 0, -1), false, false);
        Autopilot.ApproachDock approach = new Autopilot.ApproachDock();
        double byDefault = approach.velocity(new Autopilot.Situation(new Vector3d(), new Vector3d(), new Quaterniond(), strong, strong, null, dock)).length();
        double bySlow = approach.velocity(new Autopilot.Situation(new Vector3d(), new Vector3d(), new Quaterniond(), strong, strong, null, dock, slow)).length();
        assertEquals(byDefault / 2.0, bySlow, EPS);
        assertTrue(bySlow > 0.5);
    }

    @Test
    void theConfigsDefaultsAreTheCodesOwn() {
        Rules same = Rules.of(RULES.closing(), RULES.topSpeed(), RULES.braking(), RULES.arrived(), RULES.damping());
        assertEquals(RULES, same);
    }

    @Test
    void aSpotThatIsNotANumberIsRefused() {
        assertEquals("bad argument #2 (number expected, got nan)",
                assertThrows(IllegalArgumentException.class, () -> new Autopilot.HoldPosition(0, Double.NaN, 0)).getMessage());
        assertEquals("bad argument #3 (number expected, got inf)",
                assertThrows(IllegalArgumentException.class, () -> new Autopilot.HoldPosition(0, 0, Double.NEGATIVE_INFINITY)).getMessage());
    }
}
