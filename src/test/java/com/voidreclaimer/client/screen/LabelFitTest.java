package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LabelFitTest {
    @Test
    void aLabelThatFitsIsDrawnWholeAtFullSize() {
        LabelFit fit = LabelFit.of(60, 60);
        assertEquals(1f, fit.scale());
        assertFalse(fit.cut());
        assertEquals(1f, LabelFit.of(10, 96).scale());
    }

    @Test
    void aLabelALittleTooLongShrinksToFitAndIsNotCut() {
        LabelFit fit = LabelFit.of(80, 72);
        assertEquals(0.9f, fit.scale(), 1e-6f);
        assertFalse(fit.cut());
        assertEquals(80, fit.textRoom());
        assertTrue(80 * fit.scale() <= 72 + 1e-3f, "shrunk, it fits the room");
    }

    @Test
    void threeQuartersIsTheSmallestAndStillWhole() {
        LabelFit fit = LabelFit.of(96, 72);
        assertEquals(LabelFit.SMALLEST, fit.scale());
        assertFalse(fit.cut(), "exactly three quarters fits without a cut");
    }

    @Test
    void pastThreeQuartersItIsCutToTheRoomAtThreeQuarters() {
        LabelFit fit = LabelFit.of(200, 72);
        assertEquals(LabelFit.SMALLEST, fit.scale());
        assertTrue(fit.cut());
        assertEquals(96, fit.textRoom(), "72 px of button hold 96 px of label at three quarters");
        assertTrue(fit.textRoom() * fit.scale() <= 72, "the cut label fits the room");
    }

    @Test
    void aButtonWithNoRoomCutsEverything() {
        LabelFit fit = LabelFit.of(30, 0);
        assertTrue(fit.cut());
        assertEquals(0, fit.textRoom());
        assertEquals(LabelFit.SMALLEST, fit.scale());
    }
}
