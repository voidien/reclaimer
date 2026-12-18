package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The Sliding Hatch's hand-off between its renderer and the chunk mesh: never a frame with the panel missing or twice. */
class HatchMeshTest {
    private static final int SETTLE = HatchMesh.SETTLE_FRAMES;

    /** A hatch whose door came to rest shut and whose section's mesh with the panel was built at {@code frame}. */
    private static HatchMesh inAMeshBuiltAt(int frame) {
        HatchMesh mesh = new HatchMesh();
        assertTrue(mesh.enter());
        mesh.snapshot().built(frame);
        return mesh;
    }

    @Test
    void aNewHatchIsDrawnByItsRendererAndTheMeshDrawsNothing() {
        HatchMesh mesh = new HatchMesh();
        assertFalse(mesh.meshed());
        assertFalse(mesh.snapshot().inMesh(), "a new hatch's block entity tells the mesh to draw nothing");
        assertFalse(mesh.hidden(1000));
        assertEquals(7.5f, mesh.drawnElapsed(7.5f, 0f, 1000), 1e-6f, "its slide runs on its door's own clock");
    }

    @Test
    void goingInTheRendererDrawsOnUntilTheMeshWithThePanelIsSurelyOnScreen() {
        HatchMesh mesh = new HatchMesh();
        assertTrue(mesh.enter());
        assertFalse(mesh.enter(), "once in is once");
        HatchMesh.Snapshot asked = mesh.snapshot();
        assertTrue(asked.inMesh());
        assertFalse(mesh.hidden(500), "no mesh read it yet: the renderer still draws it");
        asked.built(500);
        for (int frame = 500; frame < 500 + SETTLE; frame++) {
            assertFalse(mesh.hidden(frame), "frame " + frame + ": the mesh read it but may not be on screen yet");
        }
        assertTrue(mesh.hidden(500 + SETTLE), "the mesh with the panel is on screen: the renderer stops");
        assertTrue(mesh.hidden(9000));
    }

    @Test
    void aMeshBuiltBeforeTheDoorCameToRestDoesNotCount() {
        HatchMesh mesh = new HatchMesh();
        HatchMesh.Snapshot before = mesh.snapshot();
        assertTrue(mesh.enter());
        before.built(100);
        assertFalse(mesh.hidden(100 + 50 * SETTLE), "that mesh was built without the panel");
        mesh.snapshot().built(200);
        before.built(150);
        assertTrue(mesh.hidden(200 + SETTLE), "an older build read late takes nothing from the newer one");
    }

    @Test
    void aSecondBuildOfTheSameHandOffKeepsTheFirstFrame() {
        HatchMesh mesh = inAMeshBuiltAt(100);
        mesh.snapshot().built(400);
        assertTrue(mesh.hidden(100 + SETTLE), "on screen since the first build");
    }

    @Test
    void aMessageThatLeavesTheDoorShutChangesNothing() {
        HatchMesh mesh = inAMeshBuiltAt(100);
        assertFalse(mesh.leave(true, 50));
        assertTrue(mesh.meshed());
        assertTrue(mesh.hidden(100 + SETTLE));
    }

    @Test
    void comingOutThePanelIsHeldUntilTheMeshWithoutItIsSurelyOnScreen() {
        HatchMesh mesh = inAMeshBuiltAt(100);
        assertTrue(mesh.leave(false, 1000), "the door set off");
        assertFalse(mesh.meshed());
        assertFalse(mesh.hidden(200), "out of the mesh: the renderer draws it");
        assertFalse(mesh.snapshot().inMesh(), "the next mesh is built without it");
        assertTrue(mesh.holding());
        // Held where it set off while the mesh with the panel may still be on screen, though the door's clock runs on.
        assertEquals(0f, mesh.drawnElapsed(0.5f, 0.5f, 200), 1e-6f);
        mesh.snapshot().built(201);
        assertEquals(0f, mesh.drawnElapsed(1.0f, 1.0f, 201 + SETTLE - 1), 1e-6f, "built, but maybe not on screen yet");
        // On screen: the slide starts from where it set off and runs behind the door's clock by as long as it was held.
        assertEquals(0f, mesh.drawnElapsed(1.5f, 1.5f, 201 + SETTLE), 1e-6f);
        assertFalse(mesh.holding());
        assertEquals(2.5f, mesh.drawnElapsed(4.0f, 4.0f, 210), 1e-6f);
    }

    @Test
    void aHatchNoMeshEverDrewIsNotHeld() {
        // A level whose meshes never read model data: the panel was never in a mesh, so it slides at once.
        HatchMesh mesh = new HatchMesh();
        assertTrue(mesh.enter());
        assertTrue(mesh.leave(false, 1000));
        assertFalse(mesh.holding());
        assertEquals(0.75f, mesh.drawnElapsed(0.75f, 0.75f, 300), 1e-6f);
    }

    @Test
    void aSectionNotBuiltAgainHoldsThePanelOnlySoLong() {
        HatchMesh mesh = inAMeshBuiltAt(100);
        assertTrue(mesh.leave(false, 1000));
        assertEquals(0f, mesh.drawnElapsed(5f, HatchMesh.MOST_HOLD_TICKS - 0.1f, 400), 1e-6f);
        assertEquals(0.5f, mesh.drawnElapsed(10.5f, HatchMesh.MOST_HOLD_TICKS + 0.5f, 401), 1e-6f,
                "let go: the slide starts now, the longest hold behind the door's clock");
        assertEquals(1.5f, mesh.drawnElapsed(11.5f, HatchMesh.MOST_HOLD_TICKS + 1.5f, 402), 1e-6f);
        assertEquals(4f, mesh.sinceHold(1004L, 0f), 1e-6f);
    }

    @Test
    void aDoorThatSetOffUnseenIsNeverDrawnFarBehind() {
        // Opened behind the camera: its first frame drawn is long after, and the slide runs at most the longest hold behind.
        HatchMesh mesh = inAMeshBuiltAt(100);
        assertTrue(mesh.leave(false, 1000));
        mesh.snapshot().built(110);
        assertEquals(100f - HatchMesh.MOST_HOLD_TICKS, mesh.drawnElapsed(100f, 100f, 500), 1e-6f);
    }

    @Test
    void aNewMotionOutOfTheMeshFollowsTheDoorsOwnClock() {
        HatchMesh mesh = inAMeshBuiltAt(100);
        assertTrue(mesh.leave(false, 1000));
        mesh.snapshot().built(110);
        assertEquals(0f, mesh.drawnElapsed(2f, 2f, 110 + SETTLE), 1e-6f);
        assertEquals(1f, mesh.drawnElapsed(3f, 3f, 120), 1e-6f, "two ticks behind");
        // The door was sent elsewhere mid-slide: the server's word on where it is now, and its clock from here.
        assertFalse(mesh.leave(false, 1004), "not in the mesh: nothing to build again");
        assertEquals(0.5f, mesh.drawnElapsed(0.5f, 4.5f, 130), 1e-6f);
    }

    @Test
    void comingBackToRestShutWhileHeldGoesStraightBackIn() {
        HatchMesh mesh = inAMeshBuiltAt(100);
        assertTrue(mesh.leave(false, 1000));
        assertTrue(mesh.enter());
        assertFalse(mesh.holding());
        assertTrue(mesh.snapshot().inMesh());
        assertFalse(mesh.hidden(100 + SETTLE), "the old mesh with the panel is of another hand-off: drawn until the new one is on screen");
    }

    @Test
    void theModelDrawsThePanelOnlyWhenAskedWithTheWordInAndAMeshBuildSaysSo() {
        HatchMesh mesh = new HatchMesh();
        assertFalse(HatchMesh.meshDraws(null, true, 10), "asked with no word from the hatch: nothing");
        assertFalse(HatchMesh.meshDraws(mesh.snapshot(), true, 10), "out of the mesh: nothing");
        mesh.enter();
        HatchMesh.Snapshot in = mesh.snapshot();
        assertTrue(HatchMesh.meshDraws(in, false, 20), "the block-breaking overlay draws on a shut door");
        assertFalse(mesh.hidden(20 + 10 * SETTLE), "the overlay is no mesh build");
        assertTrue(HatchMesh.meshDraws(in, true, 30));
        assertFalse(mesh.hidden(30 + SETTLE - 1));
        assertTrue(mesh.hidden(30 + SETTLE), "a mesh build read it at frame 30");
    }

    @Test
    void theFrameCountMayWrap() {
        HatchMesh mesh = inAMeshBuiltAt(Integer.MAX_VALUE - 1);
        assertFalse(mesh.hidden(Integer.MAX_VALUE));
        assertTrue(mesh.hidden(Integer.MIN_VALUE + SETTLE - 2));
    }

    @Test
    void framesSinceBuiltCountsOnlyABuildOfThePresentHandOff() {
        HatchMesh mesh = new HatchMesh();
        assertEquals(-1, mesh.framesSinceBuilt(50), "no build has read a new hatch");
        mesh = inAMeshBuiltAt(40);
        assertEquals(7, mesh.framesSinceBuilt(47));
        assertTrue(mesh.leave(false, 100L));
        assertEquals(-1, mesh.framesSinceBuilt(47), "the build read the hand-off before the door set off");
        mesh.snapshot().built(60);
        assertEquals(2, mesh.framesSinceBuilt(62));
    }
}
