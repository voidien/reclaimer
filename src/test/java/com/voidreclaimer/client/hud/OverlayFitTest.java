package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class OverlayFitTest {
    @Test
    void aBoxThatFitsKeepsItsSize() {
        assertEquals(1f, OverlayFit.factor(3, 200, 60, 427, 240), "under half the width and a third of the height");
        assertEquals(1f, OverlayFit.factor(2, 160, 80, 320, 240), "just at both limits");
    }

    @Test
    void aBoxTooBigGoesDownByWholeStepsOfTheGuiScale() {
        assertEquals(2f / 3f, OverlayFit.factor(3, 285, 44, 427, 240), "too wide at scale 3: drawn as at 2");
        assertEquals(1f / 3f, OverlayFit.factor(3, 400, 60, 427, 240), "still too wide as at 2: drawn as at 1");
        assertEquals(0.5f, OverlayFit.factor(2, 100, 100, 320, 240), "too tall counts as well");
    }

    @Test
    void nothingIsSmallerThanGuiScaleOne() {
        assertEquals(1f, OverlayFit.factor(1, 900, 60, 1280, 720), "scale 1 has no sharp step under it");
        assertEquals(0.5f, OverlayFit.factor(2, 5000, 60, 320, 240), "a box that never fits stops at the size of scale 1");
    }

    @Test
    void aBoxOfUnknownSizeGoesByTheGuisWidth() {
        assertEquals(1f, OverlayFit.factorFor(2, 285, 640));
        assertEquals(2f / 3f, OverlayFit.factorFor(3, 285, 427));
        assertEquals(0.5f, OverlayFit.factorFor(2, 285, 320));
    }

    @Test
    void theGogglesReadoutShrinksUnderGui520Wide() {
        assertEquals(1f, OverlayFit.factorFor(2, GogglesFit.TYPICAL_WIDTH, 640), "640 wide: a usual readout is under half of it");
        assertEquals(0.5f, OverlayFit.factorFor(2, GogglesFit.TYPICAL_WIDTH, 480), "1080p at 4, as Jade's box there");
        assertEquals(1f, OverlayFit.factorFor(1, GogglesFit.TYPICAL_WIDTH, 320), "GUI scale 1 has nothing smaller");
        assertEquals(2f / 3f, OverlayFit.factorFor(3, GogglesFit.TYPICAL_WIDTH, 427), "720p at 3");
        assertEquals(0.5f, OverlayFit.factorFor(2, GogglesFit.TYPICAL_WIDTH, 320), "the smallest GUI");
    }
}
