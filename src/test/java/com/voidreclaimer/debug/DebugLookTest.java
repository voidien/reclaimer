package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DebugLookTest {
    private static final Vec3 EYE = new Vec3(10.5, 64.0, -3.25);

    @Test
    void theFourWaysAndUpAndDownAreTheGamesOwnAngles() {
        assertAngles(0f, 0f, DebugLook.angles(EYE, EYE.add(0, 0, 5), 33f), "south");
        assertAngles(90f, 0f, DebugLook.angles(EYE, EYE.add(-5, 0, 0), 33f), "west");
        assertAngles(-90f, 0f, DebugLook.angles(EYE, EYE.add(5, 0, 0), 33f), "east");
        assertEquals(180f, Math.abs(DebugLook.angles(EYE, EYE.add(0, 0, -5), 33f).yaw()), 1.0e-4, "north");
        assertAngles(0f, -45f, DebugLook.angles(EYE, EYE.add(0, 5, 5), 33f), "up and south");
        assertAngles(33f, -90f, DebugLook.angles(EYE, EYE.add(0, 5, 0), 33f), "straight up keeps the yaw");
        assertAngles(33f, 90f, DebugLook.angles(EYE, EYE.add(0, -5, 0), 33f), "straight down keeps the yaw");
        assertAngles(33f, 0f, DebugLook.angles(EYE, EYE, 33f), "the point where the view is");
    }

    @Test
    void theGamesViewAlongTheAnglesGoesThroughThePoint() {
        Vec3[] points = {new Vec3(3, 70, 9), new Vec3(-40.5, 12, -3.2), new Vec3(10.5, 64.2, 96), new Vec3(11, 300, -3)};
        for (Vec3 point : points) {
            DebugLook.Angles angles = DebugLook.angles(EYE, point, 0f);
            Vec3 look = Vec3.directionFromRotation(angles.pitch(), angles.yaw());
            assertEquals(0.0, DebugLook.off(EYE, look, point), 0.01, "the view at " + point);
        }
    }

    @Test
    void offIsTheAngleBetweenTheViewAndTheLineToThePoint() {
        assertEquals(90.0, DebugLook.off(EYE, new Vec3(0, 0, 1), EYE.add(4, 0, 0)), 1.0e-6, "a point to the side");
        assertEquals(180.0, DebugLook.off(EYE, new Vec3(0, 0, 1), EYE.add(0, 0, -4)), 1.0e-6, "a point behind");
        assertEquals(45.0, DebugLook.off(EYE, new Vec3(0, 0, 2), EYE.add(0, 3, 3)), 1.0e-6, "a point half way up");
        assertEquals(0.0, DebugLook.off(EYE, new Vec3(0, 0, 1), EYE), 0.0, "the point where the view is");
    }

    @org.junit.jupiter.api.Test
    void theBareLookSaysWhatAClickLandsOnAndWhetherTheToolReaches() {
        assertEquals("Camera at 10.50 64.00 -3.25: yaw 12.5, pitch -30.0; a click lands on Depot at 1 2 3, its up face, 3.3 b away (reach 5.5 b)",
                DebugLook.reportLine(EYE, 12.5f, -30f, "Depot at 1 2 3, its up face", 3.26, 5.5, 4.0, null, 0));
        assertEquals("Camera at 10.50 64.00 -3.25: yaw 0.0, pitch 0.0; a click lands on Helper Drone, 3.8 b away (reach 4.0 b)",
                DebugLook.reportLine(EYE, 0f, 0f, "Helper Drone", 3.8, 4.0, 4.0, null, 0), "an entity is named with the reach for entities");
        assertEquals("Camera at 10.50 64.00 -3.25: yaw 0.0, pitch 0.0; a click lands on nothing in reach (blocks 5.5 b, entities 4.0 b); Asteroid Andesite at 9 9 9, its west face is 7.8 b ahead, out of reach",
                DebugLook.reportLine(EYE, 0f, 0f, null, 0, 5.5, 4.0, "Asteroid Andesite at 9 9 9, its west face", 7.84));
        assertEquals("Camera at 10.50 64.00 -3.25: yaw 0.0, pitch 0.0; a click lands on nothing in reach (blocks 16.0 b, entities 14.5 b), and nothing stands ahead",
                DebugLook.reportLine(EYE, 0f, 0f, null, 0, 16, 14.5, null, 0));
    }

    private static void assertAngles(float yaw, float pitch, DebugLook.Angles angles, String what) {
        assertEquals(yaw, angles.yaw(), 1.0e-4, what + ": yaw");
        assertEquals(pitch, angles.pitch(), 1.0e-4, what + ": pitch");
    }
}
