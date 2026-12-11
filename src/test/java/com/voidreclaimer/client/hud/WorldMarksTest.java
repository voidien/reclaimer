package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import org.junit.jupiter.api.Test;

class WorldMarksTest {
    @Test
    void theKeyStepsNamesPinsOffAndRoundAgain() {
        assertEquals(WorldMarks.PINS, WorldMarks.NAMES.next());
        assertEquals(WorldMarks.OFF, WorldMarks.PINS.next());
        assertEquals(WorldMarks.NAMES, WorldMarks.OFF.next());
    }

    @Test
    void namesHidesNothing() {
        assertFalse(WorldMarks.NAMES.hides(MarkLabels.ID));
        HudPieces.ALL.forEach(piece -> assertFalse(WorldMarks.NAMES.hides(piece), piece.toString()));
    }

    @Test
    void pinsHidesTheLabelsAndKeepsEveryMark() {
        assertTrue(WorldMarks.PINS.hides(MarkLabels.ID), "every label is written by the labels' layer");
        HiddenLayers.MARKS.forEach(mark -> assertFalse(WorldMarks.PINS.hides(mark), mark + " stays as a pin"));
        HudPieces.ALL.forEach(piece -> assertFalse(WorldMarks.PINS.hides(piece), piece.toString()));
    }

    @Test
    void offHidesEveryMarkAndItsLabelAndNothingElse() {
        assertTrue(WorldMarks.OFF.hides(MarkLabels.ID));
        HiddenLayers.MARKS.forEach(mark -> assertTrue(WorldMarks.OFF.hides(mark), mark.toString()));
        for (var piece : HudPieces.ALL) {
            assertEquals(HiddenLayers.MARKS.contains(piece), WorldMarks.OFF.hides(piece), piece.toString());
        }
        assertFalse(WorldMarks.OFF.hides(VoidReclaimer.id("signal_mapper")), "the signal map's marks are a map, not the world's");
    }

    @Test
    void eachStepSaysItselfOnTheActionBar() {
        assertEquals("message.void_reclaimer.world_marks.pins", WorldMarks.PINS.messageKey());
    }
}
