package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AccentMasksTest {
    /** Pixels as NativeImage gives them: ABGR. */
    private static final int OPAQUE_BLACK = 0xFF000000;
    private static final int CLEAR_BLACK = 0x00000000;

    @Test
    void aMaskBlackInEveryPixelLightsNothing() {
        assertTrue(AccentMasks.dark(new int[] {OPAQUE_BLACK, OPAQUE_BLACK, CLEAR_BLACK}));
    }

    @Test
    void oneLitPixelOfAnyChannelLightsTheMask() {
        assertFalse(AccentMasks.dark(new int[] {OPAQUE_BLACK, 0xFF0000FF}), "red");
        assertFalse(AccentMasks.dark(new int[] {OPAQUE_BLACK, 0xFF00FF00}), "green");
        assertFalse(AccentMasks.dark(new int[] {0xFFFF0000, OPAQUE_BLACK}), "blue");
        assertFalse(AccentMasks.dark(new int[] {OPAQUE_BLACK, 0xFF010101}), "even the faintest grey");
    }

    @Test
    void aSeeThroughPixelStillCountsByItsColourAsTheAdditiveBlendAddsIt() {
        assertFalse(AccentMasks.dark(new int[] {0x00FFFFFF}));
    }
}
