package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** What is left of a sliding panel at its door's frame. */
class PanelCutTest {
    private static final float NEAR = 1e-5f;

    /** In a door four wide every panel is whole until it reaches the frame, and all are gone by the time the door is open. */
    @Test
    void aPanelIsWholeUntilTheFrameAndGoneWhenOpen() {
        for (int beyond = 0; beyond < 4; beyond++) {
            assertTrue(PanelCut.left(beyond, beyond) >= 1f, "whole, just touching the frame, " + beyond + " blocks off");
            assertEquals(0.5f, PanelCut.left(beyond, beyond + 0.5f), NEAR);
            assertTrue(PanelCut.left(beyond, 4f + 1f / 16f) < 0f, "gone from an open door, " + beyond + " blocks off");
        }
    }

    /** A face along the slide keeps its near corners, and its far ones come back with their texture, whichever corner it starts at. */
    @Test
    void aFaceIsShortenedWithItsTexture() {
        float[][] start = {{0, 0, 1, 1}, {0, 1, 1, 0}, {1, 1, 0, 0}, {1, 0, 0, 1}};
        for (float[] along : start) {
            float[] at = along.clone();
            float[] u = new float[4];
            float[] v = new float[4];
            for (int i = 0; i < 4; i++) {
                u[i] = 0.2f + 0.4f * along[i];
                v[i] = i;
            }
            assertTrue(PanelCut.cut(at, u, v, 0.25f, false));
            for (int i = 0; i < 4; i++) {
                assertEquals(along[i] == 0 ? 0f : 0.25f, at[i], NEAR);
                assertEquals(along[i] == 0 ? 0.2f : 0.3f, u[i], NEAR, "the texture is cut, not squeezed");
            }
        }
    }

    /** A side the frame does not reach is left as it is. */
    @Test
    void aSideShortOfTheFrameIsUntouched() {
        float[] along = {0.1f, 0.1f, 0.4f, 0.4f};
        float[] u = {0, 0, 1, 1};
        float[] v = {0, 1, 1, 0};
        assertTrue(PanelCut.cut(along, u, v, 0.5f, false));
        assertArrayEquals(new float[] {0.1f, 0.1f, 0.4f, 0.4f}, along);
        assertArrayEquals(new float[] {0, 0, 1, 1}, u);
    }

    /** Past the frame only the leading end stays, moved back to close the cut. */
    @Test
    void pastTheFrameOnlyTheLeadingEndStays() {
        float[] end = {1, 1, 1, 1};
        assertTrue(PanelCut.cut(end, new float[4], new float[4], 0.5f, true));
        assertArrayEquals(new float[] {0.5f, 0.5f, 0.5f, 0.5f}, end);
        assertFalse(PanelCut.cut(new float[] {0.8f, 0.8f, 0.8f, 0.8f}, new float[4], new float[4], 0.5f, false), "a rib's back edge past the frame");
        assertFalse(PanelCut.cut(new float[] {0.6f, 0.6f, 0.9f, 0.9f}, new float[4], new float[4], 0.5f, false), "a rib's face past the frame");
        assertTrue(PanelCut.cut(new float[] {0, 0, 0, 0}, new float[4], new float[4], 0.5f, false), "the trailing end is still in the opening");
    }
}
