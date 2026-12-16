package com.voidreclaimer.client.render.camera;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * The camera benchmark's pure parts ({@link CameraBenchMath}): a world point lands where the game's own camera would show it, the gate
 * lets five updates a second through and no more, the sensor keeps surface blocks, things and vessels in range and in view and nothing
 * else, and the two drawn pictures keep the nearest point and their scan lines.
 */
class CameraBenchMathTest {
    private static final int W = CameraBenchMath.WIDTH;
    private static final int H = CameraBenchMath.HEIGHT;

    private static CameraBenchMath.View view(float yaw, float pitch) {
        return new CameraBenchMath.View(0.5, 0.5, 0.5, yaw, pitch, 70.0, W, H);
    }

    @Test
    void theCameraLooksWhereTheGamesLookVectorPoints() {
        for (float yaw = -180f; yaw <= 180f; yaw += 30f) {
            for (float pitch = -80f; pitch <= 80f; pitch += 40f) {
                Vector3f forward = view(yaw, pitch).rotation().transform(new Vector3f(0f, 0f, -1f));
                double y = Math.toRadians(yaw);
                double p = Math.toRadians(pitch);
                // Entity.calculateViewVector: yaw 0 looks south (+Z), pitch up is negative.
                assertEquals(-Math.sin(y) * Math.cos(p), forward.x, 1e-5, "x at yaw " + yaw + " pitch " + pitch);
                assertEquals(-Math.sin(p), forward.y, 1e-5, "y at yaw " + yaw + " pitch " + pitch);
                assertEquals(Math.cos(y) * Math.cos(p), forward.z, 1e-5, "z at yaw " + yaw + " pitch " + pitch);
            }
        }
    }

    @Test
    void aPointAheadLandsInTheMiddleAndOneToTheRightOrAboveLandsThere() {
        CameraBenchMath.View south = view(0f, 0f);
        CameraBenchMath.Pixel ahead = CameraBenchMath.project(south, 0.5, 0.5, 10.5);
        assertNotNull(ahead);
        assertNear(W / 2, ahead.x());
        assertNear(H / 2, ahead.y());
        assertEquals(10.0, ahead.depth(), 1e-4);
        // Facing south, the camera's right is west (-X).
        CameraBenchMath.Pixel right = CameraBenchMath.project(south, -2.5, 0.5, 10.5);
        assertNotNull(right);
        assertTrue(right.x() > W / 2 + 10, "right of the middle: " + right);
        assertNear(H / 2, right.y());
        CameraBenchMath.Pixel above = CameraBenchMath.project(south, 0.5, 3.5, 10.5);
        assertNotNull(above);
        assertTrue(above.y() < H / 2 - 10, "above the middle: " + above);
        // Three blocks up at ten away is atan(0.3) = 16.7 degrees of the 35 above the middle: 45 * (0.3 / tan 35) = 19.3 pixels up.
        assertNear(H / 2 - 20, above.y());
        assertNull(CameraBenchMath.project(south, 0.5, 0.5, -9.5), "behind the camera");
        assertNull(CameraBenchMath.project(south, 30.5, 0.5, 10.5), "off the picture's side");
        CameraBenchMath.Pixel below = CameraBenchMath.project(view(0f, 90f), 0.5, -9.5, 0.5);
        assertNotNull(below, "looking straight down");
        assertNear(W / 2, below.x());
        assertNear(H / 2, below.y());
    }

    @Test
    void theGateLetsFiveASecondThroughAndKeepsTheBeat() {
        CameraBenchMath.Gate gate = new CameraBenchMath.Gate(5);
        long ms = 1_000_000L;
        assertTrue(gate.due(0));
        assertFalse(gate.due(100 * ms));
        assertFalse(gate.due(199 * ms));
        assertTrue(gate.due(210 * ms));
        // Kept to the beat: the next is due at 400, not at 410.
        assertTrue(gate.due(400 * ms));
        int through = 0;
        for (long t = 401; t < 1401; t++) {
            if (gate.due(t * ms)) {
                through++;
            }
        }
        assertEquals(5, through, "five in a second at a thousand frames a second");
        // After a long pause one runs at once, and the next a whole period after it, not straight after.
        assertTrue(gate.due(10_000 * ms));
        assertFalse(gate.due(10_050 * ms));
        gate.reset();
        assertTrue(gate.due(10_060 * ms), "due again at once after a reset");
    }

    @Test
    void theGatesRateCanBeChangedWithinItsLimits() {
        CameraBenchMath.Gate gate = new CameraBenchMath.Gate(5);
        gate.setRate(20);
        assertEquals(20, gate.rate());
        assertEquals(20, throughInASecond(gate, 0), "twenty a second after the rate is set to 20");
        gate.setRate(1);
        assertEquals(1, throughInASecond(gate, 5_000), "one a second at rate 1");
        gate.setRate(0);
        assertEquals(1, gate.rate(), "never below one a second");
        gate.setRate(500);
        assertEquals(CameraBenchMath.MAX_RATE, gate.rate(), "never above the cap");
    }

    @Test
    void theRealPicturesFogEndsAtItsRangeAndNeverReachesFurther() {
        // Render distance 12: the game's terrain fog runs 172.8 to 192.
        float[] at64 = CameraBenchMath.fog(64, 172.8f, 192f);
        assertEquals(64f, at64[1], 1e-4, "the fog ends at the range");
        assertEquals(57.6f, at64[0], 1e-4, "and starts a tenth before it");
        float[] at16 = CameraBenchMath.fog(16, 172.8f, 192f);
        assertEquals(12f, at16[0], 1e-4, "never less than 4 blocks of fade");
        float[] at1000 = CameraBenchMath.fog(1000, 1500f, 2000f);
        assertEquals(936f, at1000[0], 1e-4, "never more than 64 blocks of fade");
        float[] beyond = CameraBenchMath.fog(256, 172.8f, 192f);
        assertArrayEquals(new float[] {172.8f, 192f}, beyond, 1e-4f, "a range past the fog's own end leaves it as it was");
        float[] full = CameraBenchMath.fog(0, 172.8f, 192f);
        assertArrayEquals(new float[] {172.8f, 192f}, full, 1e-4f, "range 0 is the whole render distance");
        float[] nearFog = CameraBenchMath.fog(64, 10f, 120f);
        assertEquals(10f, nearFog[0], 1e-4, "a fog that starts nearer already keeps its start");
    }

    /** How many updates the gate lets through in the second from {@code startMs}, asked every millisecond. */
    private static int throughInASecond(CameraBenchMath.Gate gate, long startMs) {
        gate.reset();
        int through = 0;
        for (long t = startMs; t < startMs + 1000; t++) {
            if (gate.due(t * 1_000_000L)) {
                through++;
            }
        }
        return through;
    }

    @Test
    void theSensorKeepsSurfaceBlocksThingsAndVesselsInRangeAndView() {
        CameraBenchMath.View south = view(0f, 0f);
        // A solid slab filling z 10 to 14 in front of the camera: only its two faces (z 10 and z 14) are open, the three layers between
        // them buried. A block's depth along the look is its z here, the camera being at z 0.5 looking south.
        CameraBenchMath.Blocks slab = (x, y, z) -> z >= 10 && z <= 14 && Math.abs(x) <= 40 && Math.abs(y) <= 40;
        List<CameraBenchMath.Point> points = CameraBenchMath.collect(south, 32.0, 1, slab, List.of(), List.of());
        long nearFace = points.stream().filter(p -> Math.abs(p.depth() - 10.0) < 1e-3).count();
        long farFace = points.stream().filter(p -> Math.abs(p.depth() - 14.0) < 1e-3).count();
        assertTrue(nearFace > 100, "a wall ten blocks off fills much of the picture: " + nearFace);
        assertTrue(farFace > nearFace, "the far face is open too, and more of it is in view");
        assertEquals(points.size(), nearFace + farFace, "nothing buried, nothing else");
        CameraBenchMath.Blocks wall = (x, y, z) -> z == 10 && Math.abs(x) <= 40 && Math.abs(y) <= 40;
        int one = CameraBenchMath.collect(south, 32.0, 1, wall, List.of(), List.of()).size();
        assertEquals(nearFace, one, "a wall one deep shows the same face");
        // Every second block: about a quarter of the face.
        int strided = CameraBenchMath.collect(south, 32.0, 2, wall, List.of(), List.of()).size();
        assertTrue(strided > one / 6 && strided < one / 3, "stride 2 keeps about a quarter: " + strided + " of " + one);
        // A shell from 20 out leaves the wall at 10 to the finer middle; one from 5 out keeps all of it.
        assertEquals(0, CameraBenchMath.collect(south, 20.0, 32.0, 1, wall, List.of(), List.of()).size());
        assertEquals(one, CameraBenchMath.collect(south, 5.0, 32.0, 1, wall, List.of(), List.of()).size());
        // Out of range: a wall at 40 is not seen with a range of 32.
        assertEquals(0, CameraBenchMath.collect(south, 32.0, 1, (x, y, z) -> z == 40, List.of(), List.of()).size());
        // Things and vessels: in view, a dot each; a vessel's box its eight corners and centre; behind the camera, nothing.
        List<CameraBenchMath.Point> things = CameraBenchMath.collect(south, 32.0, 1, (x, y, z) -> false,
                List.of(new double[] {0.5, 0.5, 8.0}, new double[] {0.5, 0.5, -8.0}),
                List.of(new double[] {-2, -2, 15, 3, 3, 20}));
        assertEquals(1, things.stream().filter(p -> p.kind() == CameraBenchMath.ENTITY).count());
        assertEquals(9, things.stream().filter(p -> p.kind() == CameraBenchMath.VESSEL).count());
    }

    @Test
    void theNearestPointWinsAPixelAndTheStylizedPictureHasScanLines() {
        // The near point first: drawn last, the far one would win if the last drawn won.
        List<CameraBenchMath.Point> two = List.of(new CameraBenchMath.Point(10, 10, 2.0, CameraBenchMath.BLOCK),
                new CameraBenchMath.Point(10, 10, 30.0, CameraBenchMath.BLOCK));
        int[] sensor = CameraBenchMath.drawSensor(two, W, H, 32.0);
        int near = CameraBenchMath.drawSensor(List.of(two.get(0)), W, H, 32.0)[10 * W + 10];
        int far = CameraBenchMath.drawSensor(List.of(two.get(1)), W, H, 32.0)[10 * W + 10];
        assertEquals(near, sensor[10 * W + 10], "the nearer point wins");
        assertTrue((near >> 8 & 0xFF) > (far >> 8 & 0xFF), "nearer is brighter");
        int sw = CameraBenchMath.STYLIZED_WIDTH;
        int sh = CameraBenchMath.STYLIZED_HEIGHT;
        List<CameraBenchMath.Point> wall = new java.util.ArrayList<>();
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                wall.add(new CameraBenchMath.Point(x, y, x < W / 2 ? 4.0 : 28.0, CameraBenchMath.BLOCK));
            }
        }
        int[] stylized = CameraBenchMath.drawStylized(wall, sw, sh, 32.0, W, H, 1.0);
        for (int x = 0; x < sw; x++) {
            assertEquals(0xFF000000, stylized[sw + x], "every other row is dark");
        }
        int left = stylized[2 * sw + 5];
        int right = stylized[2 * sw + sw - 5];
        assertTrue(left != right, "two depths, two bands");
        assertEquals(0xFFFFD070, stylized[2 * sw + sw / 2], "the step between them is an edge");
        // A near block is drawn as a square as wide as it looks: one point at 2 blocks with a splat of 8 fills four pixels across.
        int[] splat = CameraBenchMath.drawStylized(List.of(new CameraBenchMath.Point(80, 44, 2.0, CameraBenchMath.BLOCK)), sw, sh, 32.0, W, H, 8.0);
        int lit = 0;
        for (int x = 0; x < sw; x++) {
            if (splat[22 * sw + x] != 0xFF100804) {
                lit++;
            }
        }
        assertEquals(4, lit);
    }

    private static void assertNear(int expected, int actual) {
        assertTrue(Math.abs(expected - actual) <= 1, "expected about " + expected + ", was " + actual);
    }

    @Test
    void thePicturesTakeWhatTheirPixelsTake() {
        assertEquals(160L * 90 * 8, CameraBenchMath.bytes(W, H, true));
        assertEquals(80L * 45 * 4, CameraBenchMath.bytes(CameraBenchMath.STYLIZED_WIDTH, CameraBenchMath.STYLIZED_HEIGHT, false));
    }
}
