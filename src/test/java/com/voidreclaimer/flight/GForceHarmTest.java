package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.CrashRules;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GForceHarmTest {
    @Test
    void aHeldLoadHarmsOnlyOverItsLimitAndInStepWithHowFarOver() {
        assertEquals(0.0, GForceHarm.held(9.0, 10.0, 0.5), 1e-12);
        assertEquals(0.0, GForceHarm.held(10.0, 10.0, 0.5), 1e-12);
        // 10% over takes a tenth of the rate, a twentieth of it each tick.
        assertEquals(0.5 * 0.1 / 20.0, GForceHarm.held(11.0, 10.0, 0.5), 1e-12);
        assertEquals(0.5 / 20.0, GForceHarm.held(20.0, 10.0, 0.5), 1e-12);
    }

    @Test
    void aHeldLimitOrRateOfNothingHarmsNothing() {
        assertEquals(0.0, GForceHarm.held(50.0, 0.0, 0.5), 1e-12);
        assertEquals(0.0, GForceHarm.held(50.0, 10.0, 0.0), 1e-12);
        assertEquals(0.0, GForceHarm.held(Double.NaN, 10.0, 0.5), 1e-12);
    }

    @Test
    void aReadingOverTheInstantLimitHarmsOnTheCrashCurveInG() {
        assertEquals(0.0, GForceHarm.instant(30.0, 30.0, 125.0, 1.0), 1e-12);
        assertEquals(0.0, GForceHarm.instant(20.0, 30.0, 125.0, 1.0), 1e-12);
        // A stop from top speed takes the crash rule's share at top speed; between, it grows with the square.
        assertEquals(1.0, GForceHarm.instant(125.0, 30.0, 125.0, 1.0), 1e-12);
        assertEquals(CrashRules.healthShare(60.0, 125.0, 30.0, 0.8), GForceHarm.instant(60.0, 30.0, 125.0, 0.8), 1e-12);
        assertEquals(0.25, GForceHarm.instant(77.5, 30.0, 125.0, 1.0), 1e-12);
    }

    @Test
    void anInstantLimitOfNothingOrAReadingThatIsNoNumberHarmsNothing() {
        assertEquals(0.0, GForceHarm.instant(500.0, 0.0, 125.0, 1.0), 1e-12);
        assertEquals(0.0, GForceHarm.instant(Double.NaN, 30.0, 125.0, 1.0), 1e-12);
        assertEquals(0.0, GForceHarm.instant(Double.POSITIVE_INFINITY, 30.0, 125.0, 1.0), 1e-12);
        assertEquals(0.0, GForceHarm.instant(60.0, 30.0, 125.0, 0.0), 1e-12);
    }

    @Test
    void aBodyThatBarelyMovesIsNotMadeOfGlass() {
        // A top speed under the limit goes by the limit, as a crash goes by the safe speed.
        assertEquals(1.0, GForceHarm.instant(60.0, 30.0, 10.0, 1.0), 1e-12);
        assertEquals(GForceHarm.instant(60.0, 30.0, 30.0, 1.0), GForceHarm.instant(60.0, 30.0, Double.NaN, 1.0), 1e-12);
    }

    @Test
    void theFrameTakesHarmFirstThenTheOthersInTurnThenHealth() {
        double[] rooms = {0.3, 0.2, 0.5};
        assertArrayEquals(new double[] {0.1, 0.0, 0.0, 0.0}, GForceHarm.spread(0.1, rooms, 1.0), 1e-12);
        assertArrayEquals(new double[] {0.3, 0.2, 0.1, 0.0}, GForceHarm.spread(0.6, rooms, 1.0), 1e-12);
        assertArrayEquals(new double[] {0.3, 0.2, 0.5, 0.25}, GForceHarm.spread(1.25, rooms, 1.0), 1e-12);
    }

    @Test
    void wearPerHarmSetsHowMuchASectionSpares() {
        // At 2 a section loses twice the share of health it spares: its 0.3 of room spares 0.15.
        assertArrayEquals(new double[] {0.3, 0.05}, GForceHarm.spread(0.2, new double[] {0.3}, 2.0), 1e-12);
        assertArrayEquals(new double[] {0.2, 0.0}, GForceHarm.spread(0.4, new double[] {0.3}, 0.5), 1e-12);
        // At 0 nothing wears: all of it is health.
        assertArrayEquals(new double[] {0.0, 0.0, 0.4}, GForceHarm.spread(0.4, new double[] {0.3, 0.5}, 0.0), 1e-12);
    }

    @Test
    void noRoomOrNoSectionsSendsAllToHealthAndNoHarmSendsNothing() {
        assertArrayEquals(new double[] {0.0, 0.0, 0.4}, GForceHarm.spread(0.4, new double[] {0.0, -1.0}, 1.0), 1e-12);
        assertArrayEquals(new double[] {0.4}, GForceHarm.spread(0.4, new double[0], 1.0), 1e-12);
        assertArrayEquals(new double[] {0.0, 0.0}, GForceHarm.spread(0.0, new double[] {0.3}, 1.0), 1e-12);
        assertArrayEquals(new double[] {0.0, 0.0}, GForceHarm.spread(Double.NaN, new double[] {0.3}, 1.0), 1e-12);
        assertArrayEquals(new double[] {0.0, 0.0}, GForceHarm.spread(Double.POSITIVE_INFINITY, new double[] {0.3}, 1.0), 1e-12);
    }

    @Test
    void theTrackReadsHowItMovedApartFromItsCrashes() {
        GForceTrack track = new GForceTrack();
        for (int tick = 0; tick < 3; tick++) {
            track.step(Vec3.ZERO, Vec3.ZERO, 1.0, 1.0);
        }
        track.impact(60.0);
        track.step(Vec3.ZERO, Vec3.ZERO, 1.0, 1.0);
        assertEquals(60.0, track.reading(), 1e-9);
        assertEquals(0.0, track.motion(), 1e-9);
        track.step(new Vec3(0.8, 0.0, 0.0), Vec3.ZERO, 1.0, 1.0);
        assertEquals(10.0, track.motion(), 1e-9);
        assertEquals(10.0, track.reading(), 1e-9);
    }

    @Test
    void harmOwedToHealthGathersUntilPaid() {
        GForceTrack track = new GForceTrack();
        assertEquals(0.0, track.owe(0.0), 1e-12);
        track.owe(0.01);
        track.owe(Double.NaN);
        track.owe(-1.0);
        assertEquals(0.03, track.owe(0.02), 1e-12);
        track.paid();
        assertTrue(track.owe(0.0) == 0.0);
    }

    @Test
    void owedHarmIsDueOnceItComesToAPointAndTheGraceWouldNotSwallowIt() {
        // Half a point of a 10 point mob stays owed; a whole point is taken.
        assertEquals(0f, GForceHarm.due(0.05, 10.0, 0));
        assertEquals(1f, GForceHarm.due(0.1, 10.0, 0), 1e-6f);
        // Vanilla's grace swallows a hurt while more than half a second of it is left.
        assertEquals(2.5f, GForceHarm.due(0.25, 10.0, GForceHarm.GRACE_FROM), 1e-6f);
        assertEquals(0f, GForceHarm.due(0.25, 10.0, GForceHarm.GRACE_FROM + 1));
    }

    @Test
    void owedHarmThatIsNoNumberOrBelowNothingIsNeverDueAndAHugeOneIsTheLargestFloat() {
        assertEquals(0f, GForceHarm.due(Double.NaN, 10.0, 0));
        assertEquals(0f, GForceHarm.due(-1.0, 10.0, 0));
        assertEquals(Float.MAX_VALUE, GForceHarm.due(Double.MAX_VALUE, 10.0, 0));
    }
}
