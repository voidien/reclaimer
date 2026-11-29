package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The black hole look's pure shape: the disk's swirl keeps moving however old the world is, its brightness is taken at each vertex so
 * the disk shows no spokes, its colour cools outward, and the full look stays within its cost.
 */
class BlackHoleShapeTest {
    private static final long HOUR = 20L * 60 * 60;

    /** The spread of the swirl at one place over one second from {@code seconds}, sampled each tick. */
    private static float spread(float angle, float share, double seconds) {
        float least = Float.MAX_VALUE, most = -Float.MAX_VALUE;
        for (int tick = 0; tick <= 20; tick++) {
            float swirl = BlackHoleShape.swirl(angle, share, seconds + tick / 20.0);
            least = Math.min(least, swirl);
            most = Math.max(most, swirl);
        }
        return most - least;
    }

    @Test
    void theSwirlMovesInAYoungWorldAndAfterAHundredHours() {
        for (long hours : new long[] {0, 1, 7, 100, 10_000}) {
            double seconds = BlackHoleShape.seconds(hours * HOUR, 0f);
            for (float share : new float[] {0f, 0.5f, 1f}) {
                assertTrue(spread(1.3f, share, seconds) > 0.2f, "after " + hours + " h, at " + share + " of the way out, the swirl moved "
                        + spread(1.3f, share, seconds));
            }
        }
    }

    @Test
    void theSwirlStaysBetweenItsDimmestAndFull() {
        for (int step = 0; step < 2000; step++) {
            float swirl = BlackHoleShape.swirl(step * 0.37f, (step % 11) / 10f, step * 1234.567);
            assertTrue(swirl >= 0.44f - 1e-6f && swirl <= 1f + 1e-6f, "swirl " + swirl);
        }
    }

    @Test
    void theSecondsKeepTheTicksFractionInAnOldWorld() {
        long old = 1000 * HOUR;
        assertEquals(0.025, BlackHoleShape.seconds(old, 0.5f) - BlackHoleShape.seconds(old, 0f), 1e-9);
        assertEquals(old / 20.0, BlackHoleShape.seconds(old, 0f), 1e-9);
    }

    @Test
    void theDiskIsHotterInwardInEveryChannel() {
        for (int ch = 0; ch < 3; ch++) {
            for (int j = 0; j < 10; j++) {
                assertTrue(BlackHoleShape.heat(j / 10f, ch) > BlackHoleShape.heat((j + 1) / 10f, ch), "channel " + ch + " at band " + j);
            }
        }
        assertEquals(1.0f, BlackHoleShape.heat(0f, 0), 1e-6f);
        assertEquals(0.04f, BlackHoleShape.heat(1f, 2), 1e-6f);
    }

    @Test
    void theSideTurningTowardTheViewerIsBrighterAndTheDiskFadesOutward() {
        // Seen from straight along v (a viewer level with the disk, looking along its v axis): at angle 0 the disk moves along v, away.
        float away = BlackHoleShape.approach(0f, 0f, 1f), toward = BlackHoleShape.approach((float) Math.PI, 0f, 1f);
        assertEquals(-1f, away, 1e-5f);
        assertEquals(1f, toward, 1e-5f);
        for (double seconds : new double[] {0, 3.7, 12_345.6}) {
            for (float share : new float[] {0f, 0.3f, 0.7f}) {
                float swirl = BlackHoleShape.swirl(1.1f, share, seconds);
                float towardAt = BlackHoleShape.brightness(1.1f, share, seconds, 1f), awayAt = BlackHoleShape.brightness(1.1f, share, seconds, -1f);
                assertTrue(towardAt > awayAt * 5, "toward " + towardAt + ", away " + awayAt + " (swirl " + swirl + ")");
            }
        }
        // With the swirl at its brightest everywhere (the same phase), farther out is dimmer.
        float last = Float.MAX_VALUE;
        for (int j = 0; j <= 10; j++) {
            float share = j / 10f;
            float swirlFree = BlackHoleShape.brightness(1.1f, share, 0, 1f) / BlackHoleShape.swirl(1.1f, share, 0);
            assertTrue(swirlFree < last, "at " + share + ": " + swirlFree);
            last = swirlFree;
        }
    }

    @Test
    void theDisksBrightnessIsTakenAtEachVertexSoNoSpokesShow() {
        float[] glow = new float[(BlackHoleShape.SEGMENTS + 1) * (BlackHoleShape.RINGS + 1)];
        double seconds = 777.25;
        float uView = 0.6f, vView = -0.48f;
        BlackHoleShape.diskBrightness(glow, BlackHoleShape.SEGMENTS, BlackHoleShape.RINGS, seconds, uView, vView);
        for (int k = 0; k <= BlackHoleShape.SEGMENTS; k++) {
            float angle = (float) (2 * Math.PI * k / BlackHoleShape.SEGMENTS);
            for (int j = 0; j <= BlackHoleShape.RINGS; j++) {
                float want = BlackHoleShape.DISK_GAIN
                        * BlackHoleShape.brightness(angle, (float) j / BlackHoleShape.RINGS, seconds, BlackHoleShape.approach(angle, uView, vView));
                assertEquals(want, glow[k * (BlackHoleShape.RINGS + 1) + j], 1e-5f, "at edge " + k + ", band " + j);
            }
        }
        // All the way round, the last edge is the first: the disk closes without a seam.
        for (int j = 0; j <= BlackHoleShape.RINGS; j++) {
            assertEquals(glow[j], glow[BlackHoleShape.SEGMENTS * (BlackHoleShape.RINGS + 1) + j], 1e-4f, "band " + j);
        }
    }

    @Test
    void theNearHalfIsTheOneOnTheViewersSide() {
        // The viewer looks along +u: the half round angle pi (at -u) is nearer.
        assertTrue(BlackHoleShape.nearSide((float) Math.PI, 1f, 0f));
        assertTrue(!BlackHoleShape.nearSide(0f, 1f, 0f));
    }

    @Test
    void theBentImageIsBrightestAlongTheDisksNormal() {
        // The normal on screen points up: brightest straight up and down, faint to the sides, and the same either way round.
        assertEquals(1f, BlackHoleShape.arcWeight((float) (Math.PI / 2), 0f, 1f), 1e-5f);
        assertEquals(0.12f, BlackHoleShape.arcWeight(0f, 0f, 1f), 1e-5f);
        assertEquals(BlackHoleShape.arcWeight(0.7f, 0f, 1f), BlackHoleShape.arcWeight((float) (0.7 + Math.PI), 0f, 1f), 1e-5f);
    }

    @Test
    void theFullLookStaysWithinItsCost() {
        assertEquals(128 * 16, BlackHoleShape.quads(128, 10, 4));
        assertTrue(BlackHoleShape.quads() <= 2300, "the full look is " + BlackHoleShape.quads() + " quads");
    }

    @Test
    void theNearHalfFollowsTheHolesOwnLineOfSightWithTheCameraInsideTheDisk() {
        // The hole at the origin, the camera 3 radii out along u in the disk's plane: the line of sight runs along -u.
        float cx = -24f, cy = 0f, cz = 0f;
        float uView = BlackHoleShape.alongU(cx, cy, cz), vView = BlackHoleShape.alongV(cx, cy, cz);
        assertEquals(-1f, uView, 1e-6f);
        // Between the camera and the middle (toward +u) is in front of the shadow; beyond the middle is behind it.
        assertTrue(BlackHoleShape.nearSide(0f, uView, vView));
        assertTrue(BlackHoleShape.nearSide(0.4f, uView, vView));
        assertTrue(!BlackHoleShape.nearSide((float) Math.PI, uView, vView));
        assertTrue(!BlackHoleShape.nearSide((float) Math.PI - 0.4f, uView, vView));
    }

    @Test
    void theNearHalfFollowsTheHolesOwnLineOfSightWithTheHoleOffTheMiddleOfTheScreen() {
        // The camera looks along +z and the hole is 30 degrees to one side. A piece a little toward -v and +u from the middle is
        // nearer than the hole along the camera's forward, but beyond the plane square to the line of sight, so it goes behind.
        float cx = (float) Math.sin(Math.toRadians(30)) * 500f, cz = (float) Math.cos(Math.toRadians(30)) * 500f;
        float angle = (float) (2 * Math.PI - 0.3);
        float alongForward = (float) (Math.sin(angle) * BlackHoleShape.V_Z);
        assertTrue(alongForward < 0, "the piece is nearer along the camera's forward");
        assertTrue(!BlackHoleShape.nearSide(angle, BlackHoleShape.alongU(cx, 0f, cz), BlackHoleShape.alongV(cx, 0f, cz)));
    }

    @Test
    void theBentImageIsAnEvenRingFaceOnAndBlendsSmoothlyToItsLobesEdgeOn() {
        float faceOn = BlackHoleShape.arcWeight(0f, 0f, 0f);
        for (int k = 0; k < 64; k++) {
            assertEquals(faceOn, BlackHoleShape.arcWeight((float) (2 * Math.PI * k / 64), 0f, 0f), 1e-6f);
        }
        // Edge-on, the lobes: 0.12 + 0.88 cos^4 from the normal's direction on screen.
        for (int k = 0; k < 64; k++) {
            double angle = 2 * Math.PI * k / 64, cos = Math.cos(angle - 0.5);
            assertEquals(0.12 + 0.88 * Math.pow(cos, 4), BlackHoleShape.arcWeight((float) angle, (float) Math.cos(0.5), (float) Math.sin(0.5)), 1e-5);
        }
        // From face-on to edge-on in small steps, nothing jumps, and the mean round the ring stays the same.
        float[] last = null;
        for (int step = 0; step <= 1000; step++) {
            float length = step / 1000f;
            float[] now = new float[64];
            double mean = 0;
            for (int k = 0; k < 64; k++) {
                now[k] = BlackHoleShape.arcWeight((float) (2 * Math.PI * k / 64), length * 0.6f, length * 0.8f);
                mean += now[k] / 64;
                if (last != null) {
                    assertTrue(Math.abs(now[k] - last[k]) < 0.01f, "at " + length + ", " + k + ": " + last[k] + " to " + now[k]);
                }
            }
            assertEquals(0.12 + 0.88 * 3 / 8.0, mean, 1e-4, "the ring's mean at " + length);
            last = now;
        }
    }

    @Test
    void theFullLooksDetailRisesWithItsSizeOnScreenAndNeverDropsUnderSixtyFour() {
        int lastSegments = 0, lastRings = 0;
        for (double pixels = 0; pixels <= 2000; pixels += 2.5) {
            int segments = BlackHoleShape.fullSegments(pixels), rings = BlackHoleShape.rings(pixels);
            assertTrue(segments >= lastSegments && rings >= lastRings, "at " + pixels + " px");
            assertTrue(segments >= 64 && segments <= 128 && segments % 8 == 0, segments + " at " + pixels + " px");
            assertTrue(rings >= 6 && rings <= 10, rings + " at " + pixels + " px");
            lastSegments = segments;
            lastRings = rings;
        }
        assertEquals(128, BlackHoleShape.fullSegments(400));
        assertEquals(10, BlackHoleShape.rings(400));
        assertEquals(64, BlackHoleShape.fullSegments(0));
        assertEquals(64, BlackHoleShape.fullSegments(Double.NaN));
        assertEquals(6, BlackHoleShape.rings(Double.NaN));
        assertEquals(64, BlackHoleShape.fullSegments(-5));
    }

    @Test
    void theDisksBrightnessAtLowDetailIsTakenAtItsOwnVertices() {
        float[] glow = new float[(64 + 1) * (6 + 1)];
        BlackHoleShape.diskBrightness(glow, 64, 6, 12.5, 0.3f, 0.7f);
        float angle = (float) (2 * Math.PI * 5 / 64);
        assertEquals(BlackHoleShape.DISK_GAIN * BlackHoleShape.brightness(angle, 2 / 6f, 12.5, BlackHoleShape.approach(angle, 0.3f, 0.7f)),
                glow[5 * 7 + 2], 1e-5f);
    }

    @Test
    void theFullLookFadesInOverItsBandSmoothlyAndTheFarDiscFadesOut() {
        assertEquals(0, BlackHoleShape.lookWeight(0));
        assertEquals(0, BlackHoleShape.lookWeight(4));
        assertEquals(1, BlackHoleShape.lookWeight(10));
        assertEquals(1, BlackHoleShape.lookWeight(500));
        assertEquals(0, BlackHoleShape.lookWeight(Double.NaN));
        assertEquals(0.5, BlackHoleShape.lookWeight(7), 1e-12);
        double last = 0;
        for (double pixels = 0; pixels <= 14; pixels += 0.01) {
            double w = BlackHoleShape.lookWeight(pixels);
            assertTrue(w >= last && w - last < 0.004, "at " + pixels + " px: " + last + " to " + w);
            // The far disc shows the rest: the two always make one.
            assertEquals(1, w + (1 - w), 1e-12);
            last = w;
        }
        // The band's ends are where it says.
        assertTrue(BlackHoleShape.lookWeight(4.2) > 0 && BlackHoleShape.lookWeight(9.8) < 1);
    }

    @Test
    void theFullLookGoesToTheBiggestOnScreenAndTiesNeverFlicker() {
        double[] pixels = {3, 12, 6, 30, 12, 9, 2};
        double[] x = {0, 50, 0, 0, 10, 0, 0}, y = new double[7], z = new double[7];
        boolean[] picked = BlackHoleShape.pickFull(pixels, x, y, z, 4);
        // 30, then the two at 12 (both), then 9; not the one at 6, nor any under the band.
        assertArrayEquals(new boolean[] {false, true, false, true, true, true, false}, picked);
        // With room for only two, of the two at 12 the one whose middle comes first takes it, whichever way they are listed.
        assertArrayEquals(new boolean[] {false, false, false, true, true, false, false}, BlackHoleShape.pickFull(pixels, x, y, z, 2));
        double[] swapped = {3, 12, 6, 30, 12, 9, 2}, xs = {0, 10, 0, 0, 50, 0, 0};
        assertArrayEquals(new boolean[] {false, true, false, true, false, false, false}, BlackHoleShape.pickFull(swapped, xs, y, z, 2));
        // None under the band, however few there are.
        assertArrayEquals(new boolean[] {false, false}, BlackHoleShape.pickFull(new double[] {4, 1}, new double[2], new double[2], new double[2], 4));
    }

    @Test
    void theGlowDimsAsTheDiskFillsTheScreenDownToItsFloor() {
        double height = 1080;
        // Under a fifth of the screen across, whole; across all of it and beyond, the floor.
        assertEquals(1, BlackHoleShape.exposure(100, height));
        assertEquals(1, BlackHoleShape.exposure(108, height));
        assertEquals(0.45, BlackHoleShape.exposure(540, height), 1e-12);
        assertEquals(0.45, BlackHoleShape.exposure(50_000, height), 1e-12);
        assertEquals(1, BlackHoleShape.exposure(0, height));
        assertEquals(1, BlackHoleShape.exposure(Double.NaN, height));
        double last = 1;
        for (double pixels = 0; pixels <= 800; pixels += 0.5) {
            double exposed = BlackHoleShape.exposure(pixels, height);
            assertTrue(exposed <= last && last - exposed < 0.003, "at " + pixels + " px: " + last + " to " + exposed);
            assertTrue(exposed >= 0.45 - 1e-12);
            last = exposed;
        }
    }

    @Test
    void theShadowIsLeftOutExactlyFromInsideThePhotonRing() {
        assertTrue(BlackHoleShape.insideRing(15.9, 16));
        assertTrue(!BlackHoleShape.insideRing(16, 16));
        assertTrue(!BlackHoleShape.insideRing(40, 16));
        assertTrue(BlackHoleShape.insideRing(0, 16));
    }
}
