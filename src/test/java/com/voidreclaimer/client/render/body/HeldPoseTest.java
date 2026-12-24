package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** The moment of an animation bodies are held at for a picture ({@code /vrphoto pose}). */
class HeldPoseTest {
    @Test
    void aWordOfTheCommandPicksTheAnimation() {
        assertEquals("walk", HeldPose.of("walk", 25).mainKeys(false).getFirst());
        assertEquals(BodyLook.MODULE_WORK, HeldPose.of("swing", 25).mainKeys(false).getFirst());
        assertEquals(BodyLook.SEATED, HeldPose.of("seated", 25).mainKeys(false).getFirst());
        assertNull(HeldPose.of("dance", 25));
        for (String name : HeldPose.names()) {
            assertNotNull(HeldPose.of(name, 0), name);
        }
        for (BodyLook.Pose pose : BodyLook.Pose.values()) {
            assertTrue(HeldPose.names().contains(pose.animation()), pose.animation());
        }
    }

    @Test
    void aRigWithNoSuchAnimationFallsBackAsInPlay() {
        assertEquals(BodyLook.fallbacks(BodyLook.Pose.RUN), HeldPose.of("run", 0).mainKeys(false));
        assertEquals("idle", HeldPose.of("swing", 0).mainKeys(false).getLast());
        assertEquals("idle", HeldPose.of("seated", 0).mainKeys(true).getLast());
    }

    @Test
    void aSwingOnALayerLeavesTheBodyIdleBelowIt() {
        assertEquals(List.of("idle"), HeldPose.of("swing", 25).mainKeys(true));
        assertEquals(BodyLook.MODULE_WORK, HeldPose.of("swing", 25).layerKeys().getFirst());
    }

    @Test
    void thePercentIsHowFarThroughTheAnimation() {
        assertEquals(5.0, HeldPose.of("walk", 25).tick(20.0), 1e-9);
        assertEquals(0.0, HeldPose.of("walk", 0).tick(20.0), 1e-9);
        // The end is the start again: the last moment held is just short of it.
        double last = HeldPose.of("walk", 100).tick(20.0);
        assertTrue(last < 20.0 && last > 19.9, "held at " + last);
    }
}
