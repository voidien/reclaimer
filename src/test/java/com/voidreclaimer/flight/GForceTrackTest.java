package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GForceTrackTest {
    private static final Vec3 ONE_G_DOWN = new Vec3(0.0, -GForce.G, 0.0);
    private static final double RISE = GForce.share(2.0);
    private static final double FALL = GForce.share(3.0);

    private static void still(GForceTrack track, Vec3 at, Vec3 pull, int ticks) {
        for (int i = 0; i < ticks; i++) {
            track.step(at, pull, RISE, FALL);
        }
    }

    @Test
    void aBodyStandingStillUnderFullGravityReadsOneGOnceItHasTwoMoves() {
        GForceTrack track = new GForceTrack();
        track.step(Vec3.ZERO, ONE_G_DOWN, RISE, FALL);
        track.step(Vec3.ZERO, ONE_G_DOWN, RISE, FALL);
        // The first two ticks have no change of speed to read.
        assertEquals(0.0, track.reading(), 1e-9);
        track.step(Vec3.ZERO, ONE_G_DOWN, RISE, FALL);
        assertEquals(1.0, track.reading(), 1e-9);
        assertTrue(track.measured());
    }

    @Test
    void aBodyFallingFreelyReadsNothing() {
        GForceTrack track = new GForceTrack();
        Vec3 at = new Vec3(5.0, 100.0, 5.0);
        Vec3 speed = Vec3.ZERO;
        for (int i = 0; i < 20; i++) {
            track.step(at, ONE_G_DOWN, RISE, FALL);
            speed = speed.add(ONE_G_DOWN);
            at = at.add(speed);
        }
        assertEquals(0.0, track.reading(), 1e-9);
        assertEquals(0.0, track.load(), 1e-9);
    }

    @Test
    void aSteadyPushReadsAsItsAccelerationAndTheLoadClimbsTowardIt() {
        GForceTrack track = new GForceTrack();
        // 11 g along x in zero gravity: x = a n^2 / 2.
        double a = 11.0 * GForce.G;
        for (int n = 0; n < 400; n++) {
            track.step(new Vec3(a * n * n / 2.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        }
        assertEquals(11.0, track.reading(), 1e-6);
        assertTrue(track.load() > 10.0 && track.load() < 11.0, "load " + track.load());
    }

    @Test
    void aTeleportIsNoAcceleration() {
        GForceTrack track = new GForceTrack();
        still(track, Vec3.ZERO, Vec3.ZERO, 5);
        Vec3 far = new Vec3(GForceTrack.JUMP + 1.0, 0.0, 0.0);
        track.step(far, Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        track.step(far, Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        assertEquals(0.0, track.peak(), 1e-9);
    }

    @Test
    void aBodyFlyingFasterThanAJumpATickStillReads() {
        GForceTrack track = new GForceTrack();
        // 40 blocks a tick, then 1 g of push along it.
        Vec3 at = Vec3.ZERO;
        Vec3 speed = new Vec3(40.0, 0.0, 0.0);
        for (int i = 0; i < 5; i++) {
            track.step(at, Vec3.ZERO, RISE, FALL);
            at = at.add(speed);
        }
        assertEquals(0.0, track.reading(), 1e-9);
        speed = speed.add(GForce.G, 0.0, 0.0);
        at = at.add(GForce.G, 0.0, 0.0);
        track.step(at, Vec3.ZERO, RISE, FALL);
        assertEquals(1.0, track.reading(), 1e-6);
    }

    @Test
    void aTeleportFromAStandingStartIsNoAcceleration() {
        GForceTrack track = new GForceTrack();
        track.within("level a");
        track.step(Vec3.ZERO, Vec3.ZERO, RISE, FALL);
        Vec3 far = new Vec3(500.0, 0.0, 0.0);
        track.step(far, Vec3.ZERO, RISE, FALL);
        track.step(far, Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        track.step(far, Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        assertEquals(0.0, track.peak(), 1e-9);
    }

    @Test
    void aMoveJustUnderAJumpStillReads() {
        GForceTrack track = new GForceTrack();
        still(track, Vec3.ZERO, Vec3.ZERO, 5);
        double move = GForceTrack.JUMP - 1.0;
        track.step(new Vec3(move, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        assertEquals(move / GForce.G, track.reading(), 1e-6);
    }

    @Test
    void sittingDownStartsTheTrackAgainSoTheMoveToTheSeatReadsNothing() {
        GForceTrack track = new GForceTrack();
        track.within("standing");
        still(track, Vec3.ZERO, Vec3.ZERO, 5);
        track.within("seated");
        track.step(new Vec3(3.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        track.step(new Vec3(3.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        // The same frame again changes nothing.
        track.within("seated");
        track.step(new Vec3(3.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
    }

    @Test
    void aCrashReadsItsImpactForOneTick() {
        GForceTrack track = new GForceTrack();
        still(track, Vec3.ZERO, Vec3.ZERO, 5);
        track.impact(GForce.impact(0.25));
        track.impact(1.0);
        track.step(Vec3.ZERO, Vec3.ZERO, RISE, FALL);
        assertEquals(62.5, track.reading(), 1e-9);
        assertEquals(62.5, track.peak(), 1e-9);
        track.step(Vec3.ZERO, Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        // One tick at 62.5 g leaves the load well under the held limit: a short burst does no harm.
        assertTrue(track.load() < 2.0, "load " + track.load());
    }

    @Test
    void aBodyItsClientFliesReadsOnlyItsCrashes() {
        GForceTrack track = new GForceTrack();
        track.step(null, ONE_G_DOWN, RISE, FALL);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        assertFalse(track.measured());
        track.impact(40.0);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(40.0, track.reading(), 1e-9);
        track.impact(Double.NaN);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
    }

    @Test
    void thePeakIsForgottenAfterFiveSeconds() {
        GForceTrack track = new GForceTrack();
        track.impact(50.0);
        track.step(Vec3.ZERO, Vec3.ZERO, RISE, FALL);
        still(track, Vec3.ZERO, Vec3.ZERO, GForceTrack.PEAK_TICKS);
        assertEquals(50.0, track.peak(), 1e-9);
        assertEquals(GForceTrack.PEAK_TICKS, track.peakAge());
        track.step(Vec3.ZERO, Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.peak(), 1e-9);
    }

    @Test
    void theLoadCoolsWhenTheReadingDrops() {
        GForceTrack track = new GForceTrack();
        for (int i = 0; i < 100; i++) {
            track.impact(20.0);
            track.step(null, Vec3.ZERO, RISE, FALL);
        }
        double hot = track.load();
        assertTrue(hot > 15.0, "load " + hot);
        for (int i = 0; i < 60; i++) {
            track.step(null, Vec3.ZERO, RISE, FALL);
        }
        // Three seconds at nothing take about two thirds of it off.
        assertEquals(hot / Math.E, track.load(), 0.05);
    }

    @Test
    void theReadoutSaysWhenTheHeldLimitIsNeverReached() {
        GForceTrack track = new GForceTrack();
        still(track, Vec3.ZERO, ONE_G_DOWN, 3);
        var lines = track.lines("Steve", 10.0, 30.0, RISE);
        assertTrue(lines.get(0).startsWith("G-force of Steve: 1.00 g now"), lines.get(0));
        assertTrue(lines.get(1).endsWith("never"), lines.get(1));
        assertTrue(lines.get(2).startsWith("Measured here"), lines.get(2));
        track.impact(20.0);
        track.step(Vec3.ZERO, ONE_G_DOWN, RISE, FALL);
        assertTrue(track.lines("Steve", 10.0, 30.0, RISE).get(1).contains("in "), track.lines("Steve", 10.0, 30.0, RISE).get(1));
    }

    @Test
    void aBodyNotMeasuredHereReadsWhatItsClientSaidUntilItSaysAgain() {
        GForceTrack track = new GForceTrack();
        track.hear(3.0);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(3.0, track.reading(), 1e-9);
        assertFalse(track.measured());
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(3.0, track.reading(), 1e-9, "a client sends only on a change: the last word stands");
        track.hear(0.5);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(0.5, track.reading(), 1e-9);
    }

    @Test
    void aSpikeHeardBetweenTwoTicksCountsOnce() {
        GForceTrack track = new GForceTrack();
        track.hear(9.0);
        track.hear(2.0);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(9.0, track.reading(), 1e-9, "two reports in one server tick lost the spike");
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(2.0, track.reading(), 1e-9, "the spike read again, or the last word was lost");
    }

    @Test
    void aCrashOnTopOfWhatTheClientSaidReadsTheHigher() {
        GForceTrack track = new GForceTrack();
        track.hear(4.0);
        track.impact(50.0);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(50.0, track.reading(), 1e-9);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(4.0, track.reading(), 1e-9);
    }

    @Test
    void whatTheClientSaidIsForgottenOnANewFrameAndWhenMeasuredHere() {
        GForceTrack track = new GForceTrack();
        track.within("deep space");
        track.hear(6.0);
        track.within("seat");
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9, "a new frame kept the client's old word");
        track.hear(6.0);
        track.step(Vec3.ZERO, ONE_G_DOWN, RISE, FALL);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9, "a tick measured here kept the client's old word");
    }

    @Test
    void aClientWordThatIsNoNumberIsHeardAsNothing() {
        GForceTrack track = new GForceTrack();
        track.hear(Double.NaN);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        track.hear(-5.0);
        track.step(null, ONE_G_DOWN, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        assertEquals(0.0, track.load(), 1e-9);
    }

    @Test
    void aStateIsToldOnceUntilItChanges() {
        GForceTrack track = new GForceTrack();
        assertTrue(track.tell("calm"), "a new track has told nothing");
        assertFalse(track.tell("calm"));
        assertFalse(track.tell(new String("calm")), "an equal state is no news");
        assertTrue(track.tell("pulling"));
        assertTrue(track.tell("calm"), "going back is news");
        track.within("a seat");
        assertFalse(track.tell("calm"), "a new frame keeps what the HUD was told");
    }
    /** A body coasting at 1 block a tick along x in zero gravity, stepped at game times {@code from} to {@code from + ticks - 1}. */
    private static double coast(GForceTrack track, long from, int ticks) {
        for (int i = 0; i < ticks; i++) {
            track.at(from + i);
            track.step(new Vec3(from + i, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        }
        return from + ticks;
    }

    @Test
    void aStepThatIsNotTheNextTickStartsTheTrackAgain() {
        GForceTrack track = new GForceTrack();
        coast(track, 100L, 4);
        assertEquals(0.0, track.reading(), 1e-9);
        // Tick 104 was missed (a seat that wasn't ticked): two ticks of coasting in one step would read 12.5 g.
        track.at(105L);
        track.step(new Vec3(105.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        // A step back in time too.
        coast(track, 106L, 3);
        track.at(50L);
        track.step(new Vec3(110.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
    }

    @Test
    void theNextTickKeepsReading() {
        GForceTrack track = new GForceTrack();
        coast(track, 100L, 3);
        // A stop in one tick: 1 block a tick lost, 12.5 g.
        track.at(103L);
        track.step(new Vec3(102.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        assertEquals(1.0 / GForce.G, track.reading(), 1e-9);
    }

    @Test
    void stepsWithinOneTickCountAsOneApart() {
        GForceTrack track = new GForceTrack();
        for (int i = 0; i < 3; i++) {
            track.at(7L);
            track.step(Vec3.ZERO, Vec3.ZERO, RISE, FALL);
        }
        track.at(7L);
        track.step(new Vec3(1.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        assertEquals(1.0 / GForce.G, track.reading(), 1e-9);
    }

    @Test
    void jumpedForgetsTheSpeedAndKeepsTheLoad() {
        GForceTrack track = new GForceTrack();
        for (int i = 0; i < 20; i++) {
            track.impact(40.0);
            track.step(Vec3.ZERO, Vec3.ZERO, RISE, FALL);
        }
        double load = track.load();
        assertTrue(load > 5.0);
        track.jumped();
        // Two blocks off where it stood: no speed is read from it.
        track.step(new Vec3(2.0, 0.0, 0.0), Vec3.ZERO, RISE, FALL);
        assertEquals(0.0, track.reading(), 1e-9);
        assertTrue(track.load() < load && track.load() > 0.9 * load, "the load cools as before: " + track.load());
    }

    @Test
    void aLandingIsTheTickItLandsInAndTheNext() {
        GForceTrack track = new GForceTrack();
        assertFalse(track.landed());
        track.land();
        assertTrue(track.landed());
        assertTrue(track.landed());
        assertFalse(track.landed());
        // Landing again while one is counted starts the count again; it never stacks.
        track.land();
        assertTrue(track.landed());
        track.land();
        track.land();
        assertTrue(track.landed());
        assertTrue(track.landed());
        assertFalse(track.landed());
    }

    @Test
    void whatAJumpCarriesReadsNothingWhicheverTickTheMoveComesIn() {
        for (int late = 1; late <= 3; late++) {
            GForceTrack track = new GForceTrack();
            Vec3 at = new Vec3(0, 64, 0);
            for (long tick = 0; tick < 5; tick++) {
                track.at(tick);
                track.step(at, Vec3.ZERO, 1.0, 1.0);
            }
            track.carried(4 + 3);
            for (long tick = 5; tick < 12; tick++) {
                track.at(tick);
                track.step(tick >= 4 + late ? at.add(0, 0, 10) : at, Vec3.ZERO, 1.0, 1.0);
                assertEquals(0.0, track.reading(), 1e-9, "a 10-block move " + late + " ticks after the jump read as flight at tick " + tick);
            }
        }
    }

    @Test
    void aMovePastWhatAJumpCarriesReadsAgain() {
        GForceTrack track = new GForceTrack();
        Vec3 at = new Vec3(0, 64, 0);
        track.carried(3);
        for (long tick = 0; tick < 8; tick++) {
            track.at(tick);
            track.step(at, Vec3.ZERO, 1.0, 1.0);
        }
        track.at(8);
        track.step(at.add(0, 0, 10), Vec3.ZERO, 1.0, 1.0);
        assertTrue(track.reading() > 100.0, "a 10-block move long after the jump read " + track.reading());
    }
}
