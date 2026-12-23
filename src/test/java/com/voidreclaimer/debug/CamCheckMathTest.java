package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.flight.FlightAttitude;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.junit.jupiter.api.Test;

/** The sums of {@code /vrclient camcheck} ({@link CamCheckMath}): the expected view, the errors and the verdict. */
class CamCheckMathTest {
    private static final Vec3 SOUTH = new Vec3(0, 0, 1);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    @Test
    void vanillasDefaultSensitivityTurnsAPixelAboutAFifthOfADegree() {
        // Sensitivity 0.5: (0.5 x 0.6 + 0.2)^3 x 8 = 1, times Entity.turn's 0.15.
        assertEquals(0.15, CamCheckMath.degreesPerPixel(0.5), 1e-9);
        assertEquals(0.008 * 8 * 0.15, CamCheckMath.degreesPerPixel(0.0), 1e-9);
    }

    @Test
    void anglesReadBackAViewsYawPitchAndRoll() {
        FlightAttitude a = new FlightAttitude(30f, -20f, 45f);
        FlightAttitude.Basis b = a.basis();
        FlightAttitude read = CamCheckMath.angles(b.forward(), b.up());
        assertEquals(30.0, read.yaw(), 1e-3);
        assertEquals(-20.0, read.pitch(), 1e-3);
        assertEquals(45.0, read.roll(), 1e-3);
        assertEquals(90.0, CamCheckMath.degreesBetween(SOUTH, UP), 1e-9);
    }

    @Test
    void aCursorYawWhileRolledOnItsSideTurnsTheLookDown() {
        // Rolled 90° right, the body's up points at the world's right and its right at the world's down: yaw to the right looks down.
        CamCheckMath.Expected e = new CamCheckMath.Expected(new FlightAttitude(0f, 0f, 90f));
        e.turn(10.0, 0.0, true, true);
        Vec3 forward = e.attitude().basis().forward();
        assertEquals(-Math.sin(Math.toRadians(10.0)), forward.y, 1e-6);
        // The level turn instead yaws about the world's up, the roll turning the cursor's movement into pitch: still down, with the
        // pitch stopped at 90.
        CamCheckMath.Expected level = new CamCheckMath.Expected(new FlightAttitude(0f, 80f, 90f));
        level.turn(20.0, 0.0, false, true);
        assertEquals(90f, level.attitude().pitch(), 1e-4);
        // Looking 60° down, a yaw about the body's own up drops the pitch; the level turn keeps it.
        CamCheckMath.Expected free = new CamCheckMath.Expected(FlightAttitude.level(0f, 60f));
        free.turn(30.0, 0.0, true, true);
        CamCheckMath.Expected flat = new CamCheckMath.Expected(FlightAttitude.level(0f, 60f));
        flat.turn(30.0, 0.0, false, true);
        assertEquals(60f, flat.attitude().pitch(), 1e-4);
        assertTrue(free.attitude().pitch() < 55f, "free turn pitch " + free.attitude().pitch());
    }

    @Test
    void theRollKeysTickIsDrawnSpreadOverTheTick() {
        CamCheckMath.Expected e = new CamCheckMath.Expected(FlightAttitude.level(0f, 0f));
        e.tick(6.0);
        assertEquals(0.0, e.drawn(0f).roll(), 1e-4);
        assertEquals(3.0, e.drawn(0.5f).roll(), 1e-4);
        assertEquals(6.0, e.drawn(1f).roll(), 1e-4);
        e.tick(0.0);
        assertEquals(6.0, e.drawn(0f).roll(), 1e-4);
    }

    @Test
    void anOrbitAddsItsOffsetsAndKeepsTheBodysUpOnTop() {
        FlightAttitude level = CamCheckMath.orbitView(FlightAttitude.level(10f, 80f), 30f, 20f);
        assertEquals(40f, level.yaw(), 1e-4);
        assertEquals(90f, level.pitch(), 1e-4);
        assertEquals(0f, level.roll(), 1e-4);
        // Rolled 20° and orbited a quarter turn round at a pitch, the camera rolls so the body's up stays at the screen's top.
        FlightAttitude rolled = new FlightAttitude(0f, 0f, 20f);
        FlightAttitude view = CamCheckMath.orbitView(rolled, 90f, 30f);
        Vec3 bodyUp = rolled.basis().up();
        FlightAttitude.Basis b = view.basis();
        assertEquals(0.0, bodyUp.dot(b.right()), 1e-6);
        assertTrue(bodyUp.dot(b.up()) > 0.0);
    }

    @Test
    void aLetGoMayEaseTheRollButNotJumpIt() {
        // At 60 frames a second a 180°/s ease rolls 3° a frame: allowed. A camera behind the body turning with it carries its place.
        CamCheckMath.Jumps easing = new CamCheckMath.Jumps(180.0);
        Vec3 feet = new Vec3(5, 0, 5);
        for (int i = 0; i < 10; i++) {
            FlightAttitude.Basis b = new FlightAttitude(40f, 10f, 3f * i).basis();
            easing.add(b.forward(), b.up(), feet.add(b.forward().scale(-4.0)), feet, 1.0 / 60.0);
        }
        assertTrue(easing.pass(), easing.words());
        // The roll snapped 20° in one frame, and the camera's place jumped 0.3 b off the feet: both caught.
        CamCheckMath.Jumps snapped = new CamCheckMath.Jumps(180.0);
        FlightAttitude.Basis level = FlightAttitude.level(40f, 10f).basis();
        FlightAttitude.Basis rolled = new FlightAttitude(40f, 10f, 20f).basis();
        snapped.add(level.forward(), level.up(), feet, feet, 1.0 / 60.0);
        snapped.add(rolled.forward(), rolled.up(), feet, feet, 1.0 / 60.0);
        assertFalse(snapped.pass(), snapped.words());
        assertEquals(17.0, snapped.turnExcess(), 1e-3);
        CamCheckMath.Jumps moved = new CamCheckMath.Jumps(180.0);
        moved.add(level.forward(), level.up(), feet, feet, 1.0 / 60.0);
        moved.add(level.forward(), level.up(), feet.add(0, 0.3, 0), feet, 1.0 / 60.0);
        assertFalse(moved.pass(), moved.words());
        assertEquals(0.3, moved.moveMax(), 1e-9);
        // Eyes 24 b off the feet swinging round them at the ease's rate, 3° a frame at 60 frames a second, is an ease, not a jump;
        // the same swing in one frame is one.
        CamCheckMath.Jumps swung = new CamCheckMath.Jumps(180.0);
        for (int i = 0; i <= 60; i++) {
            double a = Math.toRadians(3.0 * i);
            swung.add(level.forward(), level.up(), feet.add(24.0 * Math.sin(a), 24.0 * Math.cos(a), 0), feet, 1.0 / 60.0);
        }
        assertTrue(swung.pass(), swung.words());
        CamCheckMath.Jumps flipped = new CamCheckMath.Jumps(180.0);
        flipped.add(level.forward(), level.up(), feet.add(0, 24.0, 0), feet, 1.0 / 60.0);
        flipped.add(level.forward(), level.up(), feet.add(0, -24.0, 0), feet, 1.0 / 60.0);
        assertFalse(flipped.pass(), flipped.words());
        // A leviathan's cockpit camera 4 b off the feet while its eyes, 12 b out, ease round: the eyes' reach sets the swing, not the camera's.
        CamCheckMath.Jumps cockpit = new CamCheckMath.Jumps(180.0);
        for (int i = 0; i <= 10; i++) {
            cockpit.add(level.forward(), level.up(), feet.add(0.6 * i - 3.0, 4.0, 0), feet, 12.0, 1.0 / 60.0);
        }
        assertTrue(cockpit.pass(), cockpit.words());
    }

    @Test
    void aRolledFreeLookSwingsAlongTheScreensOwnAxes() {
        // Rolled a quarter turn right: the screen's sideways line is the world's vertical. A sideways swing turns the view about the
        // body's up, toward the body's right (straight down here), not about the world's up (known issue L18).
        FlightAttitude rolled = new FlightAttitude(0f, 0f, 90f);
        FlightAttitude.Basis body = rolled.basis();
        FlightAttitude.Basis swung = CamCheckMath.orbitView(rolled, 30f, 0f).basis();
        Vec3 wanted = body.forward().scale(Math.cos(Math.toRadians(30))).add(body.right().scale(Math.sin(Math.toRadians(30))));
        assertEquals(0.0, CamCheckMath.degreesBetween(wanted, swung.forward()), 1e-3);
        assertEquals(0.0, CamCheckMath.degreesBetween(body.up(), swung.up()), 1e-3);
        // An up-down swing turns it about the body's right: toward the body's up, which stays in the screen's plane.
        FlightAttitude.Basis tipped = CamCheckMath.orbitView(rolled, 0f, -20f).basis();
        Vec3 up = body.forward().scale(Math.cos(Math.toRadians(20))).add(body.up().scale(Math.sin(Math.toRadians(20))));
        assertEquals(0.0, CamCheckMath.degreesBetween(up, tipped.forward()), 1e-3);
        assertEquals(0.0, CamCheckMath.degreesBetween(body.right(), tipped.right()), 1e-3);
    }

    @Test
    void aThirdPersonCameraStandsBehindTheEyes() {
        Vec3 at = CamCheckMath.behind(new Vec3(1, 2, 3), new Vec3(0, 0, 2), 4.0);
        assertEquals(new Vec3(1, 2, -1), at);
    }

    private static CamCheckMath.Frame frame(double yawExpected, double yawDrawn, double z) {
        Vec3 e = FlightAttitude.level((float) yawExpected, 0f).basis().forward();
        Vec3 d = FlightAttitude.level((float) yawDrawn, 0f).basis().forward();
        return new CamCheckMath.Frame(e, UP, new Vec3(0, 0, z), d, UP, new Vec3(0, 0, z));
    }

    @Test
    void aCameraThatFollowsTheScriptPasses() {
        CamCheckMath.Tally t = new CamCheckMath.Tally();
        for (int i = 0; i < 20; i++) {
            t.add(frame(i * 2.0, i * 2.0, i * 0.1), false);
        }
        assertTrue(t.pass(), t.summary("turn"));
        assertEquals(20, t.frames());
        assertEquals(0.0, t.angleMax(), 1e-6);
        assertTrue(t.summary("turn").startsWith("turn: PASS, 20 frames"));
    }

    @Test
    void aCameraLaggingTheCursorWarnsWithItsError() {
        CamCheckMath.Tally t = new CamCheckMath.Tally();
        for (int i = 0; i < 10; i++) {
            t.add(frame(i * 2.0, i == 0 ? 0.0 : i * 2.0 - 2.0, 0), false);
        }
        assertEquals(2.0, t.angleMax(), 1e-3);
        assertEquals(1.8, t.angleMean(), 1e-3);
        assertFalse(t.pass());
        assertTrue(t.summary("turn").startsWith("turn: WARN"));
    }

    @Test
    void aOneFrameSnapCountsAsJitterUnlessItWasExpected() {
        CamCheckMath.Tally t = new CamCheckMath.Tally();
        t.add(frame(0, 0, 0), false);
        t.add(frame(1, 1.5, 0), false);
        t.add(frame(2, 2, 0), false);
        // The drawn camera turned 1.5° then 0.5°, the script 1° each: 0.5° beyond it.
        assertEquals(0.5, t.jitterDegrees(), 1e-3);
        CamCheckMath.Tally moved = new CamCheckMath.Tally();
        moved.add(new CamCheckMath.Frame(SOUTH, UP, Vec3.ZERO, SOUTH, UP, Vec3.ZERO), false);
        moved.add(new CamCheckMath.Frame(SOUTH, UP, Vec3.ZERO, SOUTH, UP, new Vec3(0, 0.2, 0)), false);
        assertEquals(0.2, moved.jitterBlocks(), 1e-9);
        CamCheckMath.Tally switched = new CamCheckMath.Tally();
        switched.add(new CamCheckMath.Frame(SOUTH, UP, Vec3.ZERO, SOUTH, UP, Vec3.ZERO), false);
        switched.add(new CamCheckMath.Frame(SOUTH, UP, Vec3.ZERO, SOUTH, UP, new Vec3(0, 0.2, 0)), true);
        assertEquals(0.0, switched.jitterBlocks(), 1e-9);
    }

    @Test
    void walkKeysThatPushAnAdriftBodyWarn() {
        CamCheckMath.Tally t = new CamCheckMath.Tally();
        t.add(frame(0, 0, 0), false);
        t.notePush(0.05);
        assertTrue(t.pass());
        t.notePush(0.5);
        assertFalse(t.pass());
        assertTrue(t.summary("adrift").endsWith("walk-key push 0.500 b/s (limit 0.10)"));
    }

    @Test
    void aCaseWithNoFramesNeverPasses() {
        assertFalse(new CamCheckMath.Tally().pass());
    }

    @Test
    void aCsvRowHasEveryHeaderColumn() {
        String row = CamCheckMath.csvRow(3, 0.25, 1, frame(10, 10, 1), new Vec3(1, 2, 3), 4.5, 10f, 0f, -180f, 25.0);
        assertEquals(CamCheckMath.CSV_HEADER.split(",").length, row.split(",").length);
        assertTrue(row.startsWith("3,0.2500,1,10.000,0.000,0.000,"));
        assertTrue(row.endsWith(",10.000,0.000,-180.000,25.000"));
    }

    @Test
    void aCameraThatShowsTheVesselsWholeRollOnTimePasses() {
        CamCheckMath.RollTrack t = new CamCheckMath.RollTrack();
        for (int i = 0; i < 60; i++) {
            t.add(i * 3.0, i * 3.0);
        }
        assertEquals(1.0, t.ratio(), 1e-9);
        assertEquals(0, t.lag());
        assertTrue(t.pass());
    }

    @Test
    void aHalvedTiltReadsAsHalf() {
        CamCheckMath.RollTrack t = new CamCheckMath.RollTrack();
        for (int i = 0; i < 60; i++) {
            t.add(i * 2.0, i * 1.0);
        }
        assertEquals(0.5, t.ratio(), 1e-9);
        assertFalse(t.pass());
        assertTrue(t.words().contains("roll shown 0.500 of the vessel's"));
    }

    @Test
    void aCameraTrailingTheHullByFourFramesReadsFour() {
        CamCheckMath.RollTrack t = new CamCheckMath.RollTrack();
        for (int i = 0; i < 80; i++) {
            // A roll that speeds up and slows down, so a shift is not a constant offset.
            t.add(40.0 * Math.sin(i * 0.08), 40.0 * Math.sin(Math.max(0, i - 4) * 0.08));
        }
        assertEquals(4, t.lag());
        assertEquals(1.0, t.ratio(), 0.02);
        assertFalse(t.pass());
    }

    @Test
    void aRollPastHalfATurnKeepsCounting() {
        CamCheckMath.RollTrack t = new CamCheckMath.RollTrack();
        for (int i = 0; i < 60; i++) {
            double roll = i * 6.0;
            double wrapped = ((roll + 180.0) % 360.0) - 180.0;
            t.add(wrapped, wrapped);
        }
        assertEquals(1.0, t.ratio(), 1e-9);
    }

    @Test
    void aVesselThatHardlyRolledGivesNoRatio() {
        CamCheckMath.RollTrack t = new CamCheckMath.RollTrack();
        for (int i = 0; i < 30; i++) {
            t.add(i * 0.1, 0.0);
        }
        assertTrue(Double.isNaN(t.ratio()));
        assertTrue(t.pass());
    }

    @Test
    void theEndTableTakesEachCasesNumbers() {
        String helm = "helm/drone/1p/x1: WARN, 400 frames, angle max 12.000° mean 3.000° (limits 1.0/0.3), position max 0.000 b (limit 0.05),"
                + " jitter 0.500° 0.000 b (limits 1.0/0.05), roll shown 0.500 of the vessel's (limits 0.95-1.05), trailing 3 frames (limit 1)";
        assertEquals("helm/drone/1p/x1         WARN     12.000°   0.500°  0.500    3", CamCheckMath.tableRow(helm));
        assertEquals("turn                     ABORTED        -        -      -    -", CamCheckMath.tableRow("turn: ABORTED, no player"));
    }

    @Test
    void aFramesOwnDirectionTurnsWithItAndBack() {
        // A quarter turn about the world's up (counter-clockwise seen from above) takes the frame's south to its east.
        Quaterniond quarter = new Quaterniond().rotateY(Math.toRadians(90.0));
        Vec3 east = CamCheckMath.turned(quarter, SOUTH);
        assertEquals(1.0, east.x, 1e-9);
        assertEquals(0.0, east.z, 1e-9);
        Vec3 back = CamCheckMath.unturned(quarter, east);
        assertEquals(1.0, back.z, 1e-9);
        assertEquals(0.0, back.x, 1e-9);
    }

    @Test
    void anUpIsLaidSquareToTheForward() {
        Vec3 up = CamCheckMath.squareUp(new Vec3(0, 1, 1), SOUTH);
        assertEquals(0.0, up.dot(SOUTH), 1e-9);
        assertEquals(1.0, up.y, 1e-9);
        assertNull(CamCheckMath.squareUp(new Vec3(0, 0, 2), SOUTH));
    }

    @Test
    void theTurnBetweenTwoOrientationsIsItsAngle() {
        Quaterniond still = new Quaterniond();
        Quaterniond turned = new Quaterniond().rotateX(Math.toRadians(30.0)).rotateY(Math.toRadians(0.0));
        assertEquals(0.0, CamCheckMath.turnDegrees(still, still), 1e-6);
        assertEquals(30.0, CamCheckMath.turnDegrees(still, turned), 1e-6);
        // q and -q are one orientation.
        Quaterniond negated = new Quaterniond(-turned.x, -turned.y, -turned.z, -turned.w);
        assertEquals(0.0, CamCheckMath.turnDegrees(turned, negated), 1e-6);
        assertEquals(170.0, CamCheckMath.turnDegrees(still, new Quaterniond().rotateZ(Math.toRadians(170.0))), 1e-6);
    }

    @Test
    void theHullGapPassesOnlyWithinBothLimits() {
        CamCheckMath.HullGap none = new CamCheckMath.HullGap();
        assertTrue(none.pass());
        assertTrue(none.words().contains("not read"));
        CamCheckMath.HullGap close = new CamCheckMath.HullGap();
        close.add(0.05, 0.005);
        close.add(0.01, 0.001);
        assertTrue(close.pass());
        assertTrue(close.words().contains("max 0.050° 0.0050 b over 2 frames"), close.words());
        CamCheckMath.HullGap turned = new CamCheckMath.HullGap();
        turned.add(0.2, 0.0);
        assertFalse(turned.pass());
        CamCheckMath.HullGap moved = new CamCheckMath.HullGap();
        moved.add(0.0, 0.02);
        assertFalse(moved.pass());
    }

    @Test
    void aFrameThatHardlyTurnedIsSaid() {
        assertTrue(CamCheckMath.frameWords(4.9).contains("hardly"));
        assertFalse(CamCheckMath.frameWords(5.0).contains("hardly"));
        assertTrue(CamCheckMath.frameWords(75.25).contains("frame turned up to 75.3°"), CamCheckMath.frameWords(75.25));
    }

    @Test
    void theEndTableKeepsASkippedCase() {
        String row = CamCheckMath.tableRow("ring/titan/1p/x1: SKIP, held with no look in its frame");
        // A row of the table, its number columns empty, not the line itself.
        assertTrue(row.matches("ring/titan/1p/x1 +SKIP +- +- +- +-"), row);
    }

    @Test
    void aCamerasDistanceIsReadAlongTheViewOnly() {
        Vec3 eye = new Vec3(0, 0, 0);
        // 4 blocks behind a south-facing view and 0.5 off to the side: the distance is 4, the side is left for the position check.
        assertEquals(4.0, CamCheckMath.drawnDistance(eye, new Vec3(0, 0, 2), new Vec3(0.5, 0, -4)), 1e-9);
    }

    @Test
    void anAbortSaysWhatItWaitedForAndWhatItSaw() {
        CamCheckMath.SetupWatch watch = new CamCheckMath.SetupWatch();
        assertTrue(watch.words("held standing").contains("no tick of the wait was watched"), watch.words("held standing"));
        // Held 3 ticks, standing 2 of them, a look in 1; a tick standing but not held counts for nothing; seated once.
        watch.tick(true, true, true, false, "a");
        watch.tick(true, true, false, false, "b");
        watch.tick(true, false, false, false, "c");
        watch.tick(false, true, true, false, "d");
        watch.tick(false, false, false, true, "the last");
        assertEquals(5, watch.ticks());
        assertEquals("; waited 5 ticks for held standing: held 3 of them (standing 2, with a look 1), seated 1; last seen: the last",
                watch.words("held standing"));
    }
}
