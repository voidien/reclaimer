package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

class PinnedObjectiveLayoutTest {
    @Test
    void itStaysBelowTheLinesCentredAtTheTop() {
        // The dust meter joined the body's cluster in the UI redo: nothing stands over it at the top left, and it still sits clear of the top.
        assertTrue(PinnedObjectiveLayout.y(0, 320) >= PinnedObjectiveLayout.CLEAR_OF_TOP);
    }

    @Test
    void itGoesUnderTheTopCentreWhereTheyWouldMeet() {
        // A storm warning 120 px wide under the sensor's lines ends at 51; on the smallest GUI it starts at x 100, over the objective's 4 to 154.
        assertTrue(PinnedObjectiveLayout.y(51, 100) > 51);
        assertTrue(PinnedObjectiveLayout.y(70, 100) > 70);
    }

    @Test
    void itHoldsStillWhereTheyWouldNot() {
        // The same lines on a 960 wide GUI start at x 420: the objective stays where it was.
        assertEquals(PinnedObjectiveLayout.y(0, 960), PinnedObjectiveLayout.y(51, 420));
    }

    @Test
    void itClearsTheCrosshairOnTheShortestScreen() {
        // The shortest GUI is 240 px tall; the crosshair is 15 px across at its middle.
        assertTrue(PinnedObjectiveLayout.y(0, 320) + PinnedObjectiveLayout.HEIGHT < 240 / 2 - 8);
    }

    @Test
    void itStaysInTheLeftHalfOfTheNarrowestScreen() {
        assertTrue(PinnedObjectiveLayout.X + PinnedObjectiveLayout.WIDTH <= 320 / 2);
    }

    @Test
    void theBarFillsByShareAndNeverSpills() {
        assertEquals(0, PinnedObjectiveLayout.filled(0f));
        assertEquals(PinnedObjectiveLayout.WIDTH / 2, PinnedObjectiveLayout.filled(0.5f));
        assertEquals(PinnedObjectiveLayout.WIDTH, PinnedObjectiveLayout.filled(1.7f));
        assertEquals(0, PinnedObjectiveLayout.filled(-1f));
    }

    /** Near enough the game's font: most letters 6 px, the narrow ones less, a space 4. */
    private static final ToIntFunction<String> FONT = text -> text.chars().map(c -> switch (c) {
        case 'i', ':', ';', '.', ',', '\'' -> 2;
        case 'l' -> 3;
        case 't', ' ', 'I' -> 4;
        case 'f', 'k' -> 5;
        default -> 6;
    }).sum();

    @Test
    void aLineThatFitsStaysOneLine() {
        assertEquals(List.of("1 of 2 kinds of dust"), PinnedObjectiveLayout.lines(FONT, "1 of 2 kinds of dust"));
    }

    @Test
    void aLongerLineWrapsSoTheItemToMakeKeepsItsName() {
        // First-hour pass, 2026-11-21: Starship's line read "0 of 4 items made; next: Cool..." on one cut line.
        for (String item : new String[] {"Coolant Frame Plate", "Carbon Composite Plate", "High-Efficiency Solar Cell", "Micro-Alloy Sheet"}) {
            List<String> lines = PinnedObjectiveLayout.lines(FONT, "0 of 4 items made; next: " + item);
            assertEquals(List.of("0 of 4 items made; next:", item), lines);
            lines.forEach(line -> assertTrue(FONT.applyAsInt(line) <= PinnedObjectiveLayout.WIDTH, line));
        }
    }

    @Test
    void whatIsLeftAfterTheLastLineIsCut() {
        String text = "0 of 9 items made; next: " + "A Very Long Name Indeed ".repeat(4).strip();
        List<String> lines = PinnedObjectiveLayout.lines(FONT, text);
        assertEquals(PinnedObjectiveLayout.MOST_LINES, lines.size());
        assertTrue(lines.get(lines.size() - 1).endsWith("..."), lines.toString());
        lines.forEach(line -> assertTrue(FONT.applyAsInt(line) <= PinnedObjectiveLayout.WIDTH, line));
    }

    @Test
    void aWordTooWideForALineIsCutOnTheFirst() {
        List<String> lines = PinnedObjectiveLayout.lines(FONT, "W".repeat(40) + " and more");
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).endsWith("..."));
    }

    @Test
    void itsHeightHoldsTheTitleTwoLinesAndTheThreePixelBarItsPlateEndsAt() {
        assertEquals(3, PinnedObjectiveLayout.BAR);
        assertEquals((1 + PinnedObjectiveLayout.MOST_LINES) * PinnedObjectiveLayout.LINE + 3, PinnedObjectiveLayout.HEIGHT);
    }

    /** sat-card-fold: the folded hint's plate keeps a pixel off the bar's foot, where the objective's plate ends, and its own plate is counted. */
    @Test
    void aFoldedHintsLineKeepsAPixelOffTheBarAndCountsItsPlate() {
        assertEquals(1, PinnedObjectiveLayout.FOLD_GAP - HudPlate.PAD);
        assertEquals(PinnedObjectiveLayout.FOLD_GAP + PinnedObjectiveLayout.FOLD_TEXT + HudPlate.PAD, PinnedObjectiveLayout.FOLD);
        assertEquals(13, PinnedObjectiveLayout.FOLD);
    }
}
