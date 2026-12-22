package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class BoneProbeTest {
    @AfterEach
    void stop() {
        BoneProbe.capture(false);
        BoneProbe.wantOthers(Set.of());
    }

    @Test
    void withoutCapturingNothingIsRecorded() {
        BoneProbe.capture(false);
        BoneProbe.begin();
        assertFalse(BoneProbe.recording(), "drawing a body costs nothing while no one is looking");
        BoneProbe.end();
        assertTrue(BoneProbe.latest().isEmpty());
    }

    @Test
    void aFrameReplacesTheOneBeforeOnlyWhenItEnds() {
        BoneProbe.capture(true);
        BoneProbe.begin();
        BoneProbe.add("head", BoneProbe.Kind.SOCKET, true, new Vector3f(1, 2, 3), "head", null);
        BoneProbe.end();
        assertEquals(1, BoneProbe.latest().size());
        BoneProbe.begin();
        BoneProbe.add("a", BoneProbe.Kind.MOUNT, false, new Vector3f(), "head", null);
        BoneProbe.add("b", BoneProbe.Kind.MOUNT, false, new Vector3f(), "head", null);
        assertEquals("head", BoneProbe.latest().get(0).name(), "a screen mid-frame still sees a whole frame");
        BoneProbe.end();
        assertEquals(2, BoneProbe.latest().size());
        BoneProbe.capture(false);
        assertTrue(BoneProbe.latest().isEmpty(), "turning it off forgets the points");
    }

    @Test
    void anotherPlayersPointsAreFromWhereItIsDrawnAndGoWithItsThrust() {
        BoneProbe.wantOthers(Set.of(7));
        assertFalse(BoneProbe.beginOther(8), "a body whose thrusters are not firing costs nothing");
        assertTrue(BoneProbe.beginOther(7));
        BoneProbe.add("leg", BoneProbe.Kind.MOUNT, true, new Vector3f(11, 2, 3), "leg", null);
        BoneProbe.endOther(7, new Vector3f(10, 1, 5));
        assertFalse(BoneProbe.recording(), "the next body drawn is not read into this one");
        assertEquals(new Vector3f(1, 1, -2), BoneProbe.latestOf(7).get(0).at());
        assertTrue(BoneProbe.latest().isEmpty(), "the player's own points are another matter");
        assertTrue(BoneProbe.latestOf(8).isEmpty());
        BoneProbe.wantOthers(Set.of());
        assertTrue(BoneProbe.latestOf(7).isEmpty(), "its next burst starts from fresh points");
    }
}
