package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class MagClampPullMathTest {
    private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);

    @Test
    void closingIsHowFastTheFaceNearsThePointAlongTheLine() {
        assertEquals(3.0, MagClampPullMath.closing(new Vec3(2.0, 5.0, 0.0), new Vec3(-1.0, 0.0, 7.0), EAST), 1e-9, "only the speed along the line counts");
        assertEquals(-1.5, MagClampPullMath.closing(Vec3.ZERO, new Vec3(1.5, 0.0, 0.0), EAST), 1e-9, "parting");
    }

    private static MagClampPullMath.Progress looked(double... distances) {
        MagClampPullMath.Progress progress = MagClampPullMath.Progress.NONE;
        for (double distance : distances) {
            progress = progress.look(distance, 0.05);
        }
        return progress;
    }

    @Test
    void aPullThatKeepsClosingNeverStalls() {
        MagClampPullMath.Progress progress = MagClampPullMath.Progress.NONE;
        for (int look = 0; look < 100; look++) {
            progress = progress.look(10.0 - 0.2 * look, 0.05);
            assertTrue(!progress.stalled(20), "a pull closing 0.2 blocks a look stalled at look " + look);
        }
    }

    @Test
    void aDistanceThatHoldsStallsAtTheLookCount() {
        // The first look only starts it; each look after it that gained nothing counts one.
        assertTrue(!looked(2.0, 2.0, 2.0).stalled(3), "two looks of nothing are not three");
        assertTrue(looked(2.0, 2.0, 2.0, 2.0).stalled(3), "three looks of nothing are");
        // A push that reads as a speed but moves the ships a thousandth of a block (the pull against rock) gains nothing.
        double[] rock = new double[40];
        for (int look = 0; look < rock.length; look++) {
            rock[look] = 2.0 - 0.00005 * look;
        }
        assertTrue(looked(rock).stalled(20), "a distance that fell 0.002 blocks in 40 looks is not ground gained");
    }

    @Test
    void groundGainedStartsTheCountAgainFromTheNewDistance() {
        assertTrue(!looked(2.0, 2.0, 2.0, 1.9, 1.9, 1.9).stalled(3), "a fall of 0.1 starts again");
        assertTrue(looked(2.0, 2.0, 2.0, 1.9, 1.9, 1.9, 1.9).stalled(3), "and three looks later it has stalled again");
        // A slow creep counts from the distance kept, not from the look before: 0.02 a look gains 0.06 in three looks.
        assertTrue(!looked(2.0, 1.98, 1.96, 1.94, 1.92, 1.90, 1.88, 1.86).stalled(4), "a creep of 0.02 a look is ground gained every third look");
        // A fall of 0.04 over four looks has not gained the 0.05 yet, so four looks have counted.
        assertTrue(looked(2.0, 1.99, 1.98, 1.97, 1.96).stalled(4), "0.04 over four looks is not yet ground gained");
    }

    @Test
    void aShipThatMovesAwayStallsAndANumberThatIsNoneStartsAgain() {
        assertTrue(looked(2.0, 2.1, 2.2, 2.3).stalled(3), "parting gains no ground");
        assertTrue(!looked(2.0, 2.0, 2.0, Double.NaN, 2.0, 2.0).stalled(3), "a look with no distance starts again");
    }

    @Test
    void theClosingSpeedRisesByThePullAndNoFurtherThanTheMost() {
        double a = 100.0;
        double b = 300.0;
        double shared = a * b / (a + b);
        // Each gains the impulse by its own mass, so the closing speed rises by impulse / shared.
        double step = MagClampPullMath.impulse(a, b, 0.0, 0.8, 0.5, 0.05);
        assertEquals(0.5 * 0.05, step / shared, 1e-9, "from rest, the pull's share of a step");
        double near = MagClampPullMath.impulse(a, b, 0.79, 0.8, 0.5, 0.05);
        assertEquals(0.01, near / shared, 1e-9, "never past the most");
        assertEquals(0.0, MagClampPullMath.impulse(a, b, 0.8, 0.8, 0.5, 0.05), "already closing at the most");
        assertEquals(0.0, MagClampPullMath.impulse(a, b, 2.0, 0.8, 0.5, 0.05), "closing faster pulls nothing, and brakes nothing");
        double parting = MagClampPullMath.impulse(a, b, -3.0, 0.8, 0.5, 0.05);
        assertEquals(0.5 * 0.05, parting / shared, 1e-9, "parting fast, it pulls only by its own strength");
    }

    @Test
    void aLightShipPulledToAHeavyOneDoesTheMoving() {
        double light = 10.0;
        double heavy = 100_000.0;
        double impulse = MagClampPullMath.impulse(light, heavy, 0.0, 0.8, 0.5, 0.05);
        assertTrue(impulse / light > 1000.0 * (impulse / heavy), "the light ship gains far more speed");
        assertEquals(0.5 * 0.05, impulse / light + impulse / heavy, 1e-9, "together they close by the step's pull");
    }

    @Test
    void nothingIsPulledByANumberThatIsNone() {
        assertEquals(0.0, MagClampPullMath.impulse(0.0, 100.0, 0.0, 0.8, 0.5, 0.05), "a ship with no mass");
        assertEquals(0.0, MagClampPullMath.impulse(100.0, 100.0, Double.NaN, 0.8, 0.5, 0.05));
        assertEquals(0.0, MagClampPullMath.impulse(100.0, 100.0, 0.0, 0.8, 0.0, 0.05), "no pull set");
        assertEquals(0.0, MagClampPullMath.impulse(100.0, 100.0, 0.0, 0.8, 0.5, 0.0), "no time");
        assertEquals(0.0, MagClampPullMath.impulse(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, 0.0, 0.8, 0.5, 0.05), "two held still");
    }

    @Test
    void aShipHeldStillLeavesAllTheClosingToTheFreeOne() {
        // An Anchor takes back whatever a step gives its station: the free ship gets the whole of the pull's closing.
        double free = 400.0;
        double impulse = MagClampPullMath.impulse(Double.POSITIVE_INFINITY, free, 0.0, 0.8, 0.5, 0.05);
        assertEquals(0.5 * 0.05, impulse / free, 1e-9, "the free ship closes by the step's whole pull");
        assertEquals(impulse, MagClampPullMath.impulse(free, Double.POSITIVE_INFINITY, 0.0, 0.8, 0.5, 0.05), 1e-9, "either way round");
    }

    @Test
    void theDampenerLeavesThePullsClosingAloneAndHoldsTheRest() {
        org.joml.Vector3d east = new org.joml.Vector3d(1.0, 0.0, 0.0);
        org.joml.Vector3d left = MagClampPullMath.leaveOut(new org.joml.Vector3d(0.5, 0.05, -0.02), java.util.List.of(east), 0.8);
        assertEquals(0.0, left.x, 1e-9, "the closing toward the clamp is not the dampener's");
        assertEquals(0.05, left.y, 1e-9, "drift to the side is still held");
        assertEquals(-0.02, left.z, 1e-9);
        assertEquals(0.4, MagClampPullMath.leaveOut(new org.joml.Vector3d(1.2, 0.0, 0.0), java.util.List.of(east), 0.8).x, 1e-9,
                "past the clamp's closing speed the rest is held");
        assertEquals(-0.3, MagClampPullMath.leaveOut(new org.joml.Vector3d(-0.3, 0.0, 0.0), java.util.List.of(east), 0.8).x, 1e-9,
                "drifting away is still braked");
        assertEquals(0.3, MagClampPullMath.leaveOut(new org.joml.Vector3d(0.3, 0.0, 0.0), java.util.List.of(), 0.8).x, 1e-9, "no pull, all held");
    }
}
