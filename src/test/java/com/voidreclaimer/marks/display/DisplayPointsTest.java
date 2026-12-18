package com.voidreclaimer.marks.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArRebind;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import java.util.UUID;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** {@link DisplayPoints}: the server's own check of a look or click a client reports on the world display. */
class DisplayPointsTest {
    private static final ArLimits LIMITS = new ArLimits(256, 8_192, 64, 20, 512);
    private static final Vector3d EYE = new Vector3d(0, 0, -10);
    private static final Vector3d LOOK = new Vector3d(0, 0, 1);

    /** A layer at (0, 0, 5), scaled by 2, holding a box 2 wide at its middle ({@code button}, interactive) and a plain one ({@code label}). */
    private static ArScene scene() {
        ArScene scene = new ArScene();
        assertNull(scene.setGroup("ui", ArGroup.Options.NONE.withPlace(0, 0, 5).withScale(2), LIMITS));
        assertNull(scene.add("ui", "button", new ArShape(new ArShape.Box(0, 0, 0, 2, 2, 2), 0xFFFFFF, 1, false, true), LIMITS));
        assertNull(scene.add("ui", "label", ArShape.of(new ArShape.Box(0, 0, 3, 2, 2, 2)), LIMITS));
        return scene;
    }

    private static String check(ArScene scene, String id, Vector3d hit, Vector3d point) {
        return DisplayPoints.check(scene, "ui", id, ArRebind.Pose.WORLD, EYE, LOOK, hit, LIMITS.distance(), point);
    }

    @Test
    void aHitOnTheInteractiveObjectStandsAndIsGivenInTheLayersFrame() {
        Vector3d point = new Vector3d();
        // The box is 4 wide in the world (scale 2), so its near face is at z = 3.
        assertNull(check(scene(), "button", new Vector3d(0, 0, 3), point));
        assertEquals(0, point.x, 1e-9);
        assertEquals(-1, point.z, 1e-9, "z = 3 in the world is -1 in the layer: (3 - 5) / 2");
    }

    @Test
    void aReportNotOnTheObjectOrOffTheLookOrTooFarIsDropped() {
        Vector3d point = new Vector3d();
        assertEquals(DisplayPoints.OFF_THE_OBJECT, check(scene(), "button", new Vector3d(0, 0, 9), point), "past the box: the box is met first");
        assertEquals(DisplayPoints.OFF_THE_LOOK, check(scene(), "button", new Vector3d(3, 0, 3), point));
        assertEquals(DisplayPoints.TOO_FAR, DisplayPoints.check(scene(), "ui", "button", ArRebind.Pose.WORLD, EYE, LOOK,
                new Vector3d(0, 0, 3), 5, point));
    }

    @Test
    void aBootForgetsEveryLookAtThatComputerOnly() {
        UUID player = UUID.randomUUID();
        try {
            DisplayPoints.lookedAt(player, 7, "ui", "button");
            DisplayPoints.lookedAt(player, 8, "ui", "button");
            DisplayPoints.booted(7);
            assertNull(DisplayPoints.looking(player, 7), "the rebooted computer's looks are forgotten");
            assertEquals("ui\u0000button", DisplayPoints.looking(player, 8), "another computer's look stays");
        } finally {
            DisplayPoints.forget(player);
        }
    }

    @Test
    void aPointThatIsNotAFiniteNumberIsDropped() {
        Vector3d point = new Vector3d();
        assertEquals(DisplayPoints.OFF_THE_OBJECT, check(scene(), "button", new Vector3d(Double.NaN, Double.NaN, Double.NaN), point));
        assertEquals(DisplayPoints.OFF_THE_OBJECT, check(scene(), "button", new Vector3d(0, 0, Double.POSITIVE_INFINITY), point));
    }

    @Test
    void onlyAShownInteractiveObjectThatIsThereCounts() {
        Vector3d point = new Vector3d();
        assertEquals(DisplayPoints.NOT_INTERACTIVE, check(scene(), "label", new Vector3d(0, 0, 9), point));
        assertEquals(DisplayPoints.NOT_THERE, check(scene(), "gone", new Vector3d(0, 0, 3), point));
        assertEquals(DisplayPoints.NOT_THERE, DisplayPoints.check(scene(), "ui", "button", null, EYE, LOOK, new Vector3d(0, 0, 3),
                LIMITS.distance(), point), "a vessel's frame not found");
        ArScene hidden = scene();
        assertNull(hidden.setGroup("ui", ArGroup.Options.NONE.withShown(false), LIMITS));
        assertEquals(DisplayPoints.NOT_THERE, check(hidden, "button", new Vector3d(0, 0, 3), point));
    }

    @Test
    void eachKindIsRateLimitedApartOverTwentyTicks() {
        UUID player = UUID.randomUUID();
        try {
            for (int i = 0; i < DisplayPoints.RATE; i++) {
                assertTrue(DisplayPoints.allow(player, DisplayPoints.Kind.LOOK, 100));
            }
            assertFalse(DisplayPoints.allow(player, DisplayPoints.Kind.LOOK, 100));
            assertTrue(DisplayPoints.allow(player, DisplayPoints.Kind.CLICK, 100), "clicks count apart from looks");
            assertFalse(DisplayPoints.allow(player, DisplayPoints.Kind.LOOK, 119));
            assertTrue(DisplayPoints.allow(player, DisplayPoints.Kind.LOOK, 120));
        } finally {
            DisplayPoints.forget(player);
        }
    }
}
