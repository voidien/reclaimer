package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The assembly view's change box: a value goes under its label where the box would run past the view's left edge. */
class ChangeBoxLayoutTest {
    /** "Sun charging" in the game's font. */
    private static final int LABEL = 68;
    /** "0.035 > 0.033 ↓", Core Mk II's sun charging: beside its label the box was 155 px, 14 over the view at 1280x720 and GUI 3. */
    private static final int VALUE = 75;
    /** "Core Mk II". */
    private static final int PART = 51;
    /** Core Mk II's rows: energy, sun charging, mass and acceleration. */
    private static final int ROWS = 4;
    private static final int PAD = ChangeBoxLayout.PAD;

    private static ChangeBoxLayout on(int guiWidth, int guiHeight, int rows) {
        // The view's height: a GUI this small has no frame, so it runs from under the title (20) to a gutter (6) above the bottom.
        return ChangeBoxLayout.of(LABEL, VALUE, PART, rows, AssemblyScreen.viewWidth(guiWidth, guiHeight) - 2 * PAD, guiHeight - 26 - 2 * PAD);
    }

    @Test
    void coreMkIIsChangesStackInsideTheViewAt1280x720AndGui3() {
        int view = AssemblyScreen.viewWidth(427, 240);
        assertEquals(141, view, "the view between the tree and the details at 1280x720, GUI 3");
        ChangeBoxLayout box = on(427, 240, ROWS);
        assertTrue(box.stacked(), "beside their labels the values make a box wider than the view");
        assertTrue(box.width() <= view - 2 * PAD, "stacked, the box fits inside the view: " + box.width() + " px of " + (view - 2 * PAD));
        assertEquals(PAD + ChangeBoxLayout.INDENT, box.valueX(LABEL), "a value under its label is indented");
        for (int i = 0; i < ROWS; i++) {
            assertEquals(box.labelY(i) + ChangeBoxLayout.LINE, box.valueY(i), "row " + i + "'s value is the line under its label");
            if (i + 1 < ROWS) {
                assertEquals(box.valueY(i) + ChangeBoxLayout.LINE, box.labelY(i + 1), "row " + (i + 1) + " starts under row " + i + "'s value");
            }
        }
        assertEquals(box.height() - 1, box.valueY(ROWS - 1) + ChangeBoxLayout.LINE, "the last value's line ends a pixel above the bottom, as a last row beside its label does");
    }

    @Test
    void aBoxThatFitsKeepsItsValuesBesideTheirLabelsAsBefore() {
        ChangeBoxLayout box = on(640, 360, ROWS);
        assertFalse(box.stacked(), "at GUI 640 x 360 the view is wide enough");
        // The layout before the stacking: label + value + 12 wide, a line each with the part's name on top, the value 9 px past the label.
        assertEquals(LABEL + VALUE + 12, box.width());
        assertEquals((ROWS + 1) * 10 + 4, box.height());
        for (int i = 0; i < ROWS; i++) {
            assertEquals(13 + i * 10, box.labelY(i));
            assertEquals(box.labelY(i), box.valueY(i), "beside its label");
        }
        assertEquals(LABEL + 9, box.valueX(LABEL));
    }

    @Test
    void aLongPartNameSetsTheWidthEitherWay() {
        ChangeBoxLayout box = ChangeBoxLayout.of(20, 20, 120, 2, 135, 200);
        assertFalse(box.stacked());
        assertEquals(120 + 2 * PAD, box.width());
    }

    @Test
    void aStackedBoxTooTallForTheViewStaysSideBySide() {
        ChangeBoxLayout box = on(427, 240, 12);
        assertFalse(box.stacked(), "twelve rows stacked are taller than the view, so they run past its left edge instead");
        assertEquals(LABEL + VALUE + 12, box.width());
    }
}
