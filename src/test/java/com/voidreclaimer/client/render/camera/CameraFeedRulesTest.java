package com.voidreclaimer.client.render.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * The ship cameras' feed rules ({@link CameraFeedRules}, {@code cam-feeds}): a screen shows the nearest camera of its id, at most the cap
 * of cameras go live with the nearest screens first, the live feeds take turns one a frame, and a camera on a turned vessel looks the way
 * the vessel turns its facing.
 */
class CameraFeedRulesTest {
    private static CameraFeedRules.Camera camera(long key, int id, double x) {
        return new CameraFeedRules.Camera(key, id, x, 0, 0);
    }

    private static CameraFeedRules.Want want(long key, int feed, double x, double distance) {
        return new CameraFeedRules.Want(key, feed, x, 0, 0, distance);
    }

    @Test
    void twoCamerasSharingAnIdFeedTheScreensNearestThem() {
        List<CameraFeedRules.Camera> cameras = List.of(camera(1, 7, 0), camera(2, 7, 100), camera(3, 8, 10));
        assertEquals(1, CameraFeedRules.nearest(cameras, 7, 20, 0, 0).key());
        assertEquals(2, CameraFeedRules.nearest(cameras, 7, 80, 0, 0).key());
        assertEquals(3, CameraFeedRules.nearest(cameras, 8, 80, 0, 0).key(), "only a camera of the id");
        assertNull(CameraFeedRules.nearest(cameras, 9, 0, 0, 0), "none loaded of that id");
        // A tie goes to the lower key, whichever comes first in the list.
        assertEquals(1, CameraFeedRules.nearest(List.of(camera(2, 7, 100), camera(1, 7, 0)), 7, 50, 0, 0).key());
    }

    @Test
    void atMostTheCapOfCamerasGoLiveNearestScreensFirst() {
        List<CameraFeedRules.Camera> cameras = new ArrayList<>();
        List<CameraFeedRules.Want> wants = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            cameras.add(camera(100 + i, i, 0));
            // Listed farthest first (screen 1 at 6 blocks, screen 6 at 1), so only the sort puts them in order.
            wants.add(want(i, i, 0, 7 - i));
        }
        CameraFeedRules.Live live = CameraFeedRules.live(wants, cameras, 4);
        assertEquals(List.of(106L, 105L, 104L, 103L), live.cameras(), "the four nearest screens' cameras");
        assertEquals(4, live.shows().size());
        assertFalse(live.shows().containsKey(2L), "a fifth screen is not fed");
        assertEquals(105L, live.shows().get(5L));
        assertTrue(CameraFeedRules.live(wants, cameras, 0).cameras().isEmpty(), "a cap of 0 feeds none");
    }

    @Test
    void screensShowingOneCameraShareItsFeedUnderTheCap() {
        List<CameraFeedRules.Camera> cameras = List.of(camera(11, 1, 0), camera(12, 2, 0));
        List<CameraFeedRules.Want> wants = List.of(want(1, 1, 0, 1), want(2, 1, 0, 2), want(3, 1, 0, 3), want(4, 2, 0, 4));
        CameraFeedRules.Live live = CameraFeedRules.live(wants, cameras, 2);
        assertEquals(List.of(11L, 12L), live.cameras());
        assertEquals(Map.of(1L, 11L, 2L, 11L, 3L, 11L, 4L, 12L), live.shows());
    }

    @Test
    void aWantWithNoCameraLoadedTakesNoPlaceUnderTheCap() {
        List<CameraFeedRules.Camera> cameras = List.of(camera(12, 2, 0));
        CameraFeedRules.Live live = CameraFeedRules.live(List.of(want(1, 1, 0, 1), want(2, 2, 0, 2)), cameras, 1);
        assertEquals(List.of(12L), live.cameras());
        assertEquals(Map.of(2L, 12L), live.shows());
    }

    @Test
    void screensOverTheCapOrTooFarGetTheSensorPictureUpToItsMost() {
        List<CameraFeedRules.Camera> cameras = List.of(camera(11, 1, 0), camera(12, 2, 0), camera(13, 3, 0), camera(14, 4, 0));
        double far = CameraFeedRules.WATCH_RANGE + 1;
        // Screen 1 near (live), screen 2 near but over a cap of 1, screen 3 too far, screen 4 too far and past a sensor most of 2,
        // screen 5 near showing camera 1 (shares the live feed), screen 6 far with no camera loaded.
        List<CameraFeedRules.Want> wants = List.of(want(1, 1, 0, 1), want(2, 2, 0, 2), want(3, 3, 0, far), want(4, 4, 0, far + 1),
                want(5, 1, 0, 3), want(6, 9, 0, far));
        CameraFeedRules.Choice choice = CameraFeedRules.choose(wants, cameras, 1, 2);
        assertEquals(Map.of(1L, 11L, 5L, 11L), choice.live().shows(), "only the nearest goes live, the cap is 1");
        assertEquals(Map.of(2L, 12L, 3L, 13L), choice.sensors().shows(), "over the cap and too far: SENSOR, the nearest first");
        assertEquals(List.of(12L, 13L), choice.sensors().cameras());
        // A screen too far never goes live, even under the cap.
        CameraFeedRules.Choice wide = CameraFeedRules.choose(List.of(want(3, 3, 0, far)), cameras, 4, 2);
        assertTrue(wide.live().cameras().isEmpty());
        assertEquals(Map.of(3L, 13L), wide.sensors().shows());
        // A cap of 0: every screen gets the SENSOR picture.
        assertEquals(Map.of(1L, 11L), CameraFeedRules.choose(List.of(want(1, 1, 0, 1)), cameras, 0, 2).sensors().shows());
    }

    @Test
    void liveFeedsTakeTurnsOneAFrame() {
        long period = CameraFeedRules.period(5);
        assertEquals(200_000_000L, period);
        List<Long> live = List.of(1L, 2L, 3L, 4L);
        Map<Long, Long> drawn = new HashMap<>();
        long now = 0;
        List<Long> order = new ArrayList<>();
        // 60 frames a second for two seconds.
        for (int frame = 0; frame < 120; frame++) {
            List<Long> due = CameraFeedRules.due(live, drawn, now, period, 1);
            assertTrue(due.size() <= 1, "never two in a frame");
            for (Long key : due) {
                drawn.put(key, now);
                order.add(key);
            }
            now += 1_000_000_000L / 60;
        }
        assertEquals(List.of(1L, 2L, 3L, 4L, 1L, 2L, 3L, 4L), order.subList(0, 8), "round robin, a new feed first");
        for (long key = 1; key <= 4; key++) {
            final long k = key;
            long times = order.stream().filter(o -> o == k).count();
            assertTrue(times >= 9 && times <= 10, "about five a second each over two seconds: " + times);
        }
    }

    @Test
    void aNewFeedIsDrawnBeforeOnesThatHaveAPicture() {
        Map<Long, Long> drawn = new HashMap<>(Map.of(1L, 0L, 2L, 10L));
        assertEquals(List.of(3L), CameraFeedRules.due(List.of(1L, 2L, 3L), drawn, 1_000_000_000L, 100, 1));
        assertEquals(List.of(3L, 1L), CameraFeedRules.due(List.of(1L, 2L, 3L), drawn, 1_000_000_000L, 100, 2));
        assertTrue(CameraFeedRules.due(List.of(1L, 2L), drawn, 50, 100, 1).isEmpty(), "none due before its period");
    }

    @Test
    void aCameraLooksOutOfItsFace() {
        assertLook(0, 0, 1, new Vector3f(0, 0, 1));
        assertLook(0, 0, -1, new Vector3f(0, 0, -1));
        assertLook(1, 0, 0, new Vector3f(1, 0, 0));
        assertLook(-1, 0, 0, new Vector3f(-1, 0, 0));
        assertLook(0, 1, 0, new Vector3f(0, 1, 0));
        assertLook(0, -1, 0, new Vector3f(0, -1, 0));
    }

    private static void assertLook(int x, int y, int z, Vector3f expected) {
        float[] look = CameraFeedRules.lookOf(x, y, z);
        Quaternionf turn = CameraFeedRules.worldTurn(null, look[0], look[1]);
        assertClose(expected, turn.transform(new Vector3f(0, 0, -1)), "facing " + x + " " + y + " " + z);
        float[] angles = CameraFeedRules.anglesOf(expected.x, expected.y, expected.z);
        assertEquals(look[1], angles[1], 1e-3, "its pitch read back");
        if (y == 0) {
            assertEquals(0, Math.floorMod(Math.round(look[0] - angles[0]), 360), "its yaw read back");
        }
    }

    @Test
    void aCameraOnATurnedVesselLooksTheWayTheVesselTurnsItsFacing() {
        Quaternionf[] turns = {new Quaternionf().rotationY(0.7f), new Quaternionf().rotationXYZ(0.4f, -1.1f, 0.9f), new Quaternionf().rotationZ((float) Math.PI / 2),
                new Quaternionf().rotationX(-1.3f).rotateY(2.5f)};
        int[][] facings = {{0, 0, 1}, {1, 0, 0}, {0, 0, -1}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        for (Quaternionf turn : turns) {
            for (int[] f : facings) {
                float[] look = CameraFeedRules.lookOf(f[0], f[1], f[2]);
                Quaternionf drawn = CameraFeedRules.worldTurn(turn, look[0], look[1]);
                // The way it looks is the vessel's turn of its facing.
                assertClose(turn.transform(new Vector3f(f[0], f[1], f[2])), drawn.transform(new Vector3f(0, 0, -1)), "forward");
                // And the picture's up turns with the vessel too: the camera's own up, turned by the vessel.
                Vector3f up = CameraFeedRules.rotation(look[0], look[1], 0f).transform(new Vector3f(0, 1, 0));
                assertClose(turn.transform(up), drawn.transform(new Vector3f(0, 1, 0)), "up");
            }
        }
    }

    private static void assertClose(Vector3f expected, Vector3f actual, String what) {
        assertTrue(expected.distance(actual) < 1e-3f, what + ": expected " + expected + " got " + actual);
    }

    /**
     * A camera turned by its computer (cam-turn) looks right and up of its facing in its own picture: one looking north turned 30
     * degrees right looks east of north, then 20 up looks up; one on a ship turns with the ship; one looking straight up turns toward its
     * picture's right (east: its top is north) and keeps its up along its own look.
     */
    @Test
    void aTurnedCameraLooksRightAndUpOfItsFacingInItsOwnPicture() {
        float[] north = CameraFeedRules.lookOf(0, 0, -1);
        Quaternionf right = CameraFeedRules.worldTurn(null, north[0], north[1], 30f, 0f);
        float s30 = (float) Math.sin(Math.toRadians(30)), c30 = (float) Math.cos(Math.toRadians(30));
        assertClose(new Vector3f(s30, 0, -c30), right.transform(new Vector3f(0, 0, -1)), "north turned 30 right");
        Quaternionf both = CameraFeedRules.worldTurn(null, north[0], north[1], 30f, 20f);
        float s20 = (float) Math.sin(Math.toRadians(20)), c20 = (float) Math.cos(Math.toRadians(20));
        assertClose(new Vector3f(s30 * c20, s20, -c30 * c20), both.transform(new Vector3f(0, 0, -1)), "north turned 30 right and 20 up");
        Quaternionf ship = new Quaternionf().rotationY((float) Math.toRadians(90));
        Quaternionf aboard = CameraFeedRules.worldTurn(ship, north[0], north[1], 30f, 20f);
        assertClose(ship.transform(new Vector3f(s30 * c20, s20, -c30 * c20)), aboard.transform(new Vector3f(0, 0, -1)), "aboard a turned ship");
        float[] up = CameraFeedRules.lookOf(0, 1, 0);
        Quaternionf upRight = CameraFeedRules.worldTurn(null, up[0], up[1], 30f, 0f);
        Vector3f rightOfPicture = CameraFeedRules.worldTurn(null, up[0], up[1], 0f, 0f).transform(new Vector3f(1, 0, 0));
        Vector3f forward = upRight.transform(new Vector3f(0, 0, -1));
        assertTrue(forward.y > 0.85f && forward.dot(rightOfPicture) > 0.45f, "looking up turned right looks " + forward + ", its picture's right " + rightOfPicture);
        assertClose(new Vector3f(0, 0, -1), CameraFeedRules.worldTurn(null, north[0], north[1], 0f, 0f).transform(new Vector3f(0, 0, -1)), "no turn");
    }
}
