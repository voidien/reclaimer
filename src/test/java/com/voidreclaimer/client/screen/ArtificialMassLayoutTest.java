package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The Artificial Mass block on the machine standard (the UI redo, {@code ui-artificial-mass}), as the Gravity Generator's: the strip
 * under the title, the mass's row and its three lines inside one pane, the panel round them.
 */
class ArtificialMassLayoutTest {
    @Test
    void theRowAndLinesKeepInsideThePaneUnderTheStrip() {
        assertTrue(ArtificialMassScreen.STRIP_Y + StatusStrip.HEIGHT <= ArtificialMassScreen.PANES_TOP, "the strip runs into the pane");
        assertTrue(ArtificialMassScreen.TOP > ArtificialMassScreen.PANES_TOP, "the mass's buttons stand on the pane's edge");
        assertTrue(ArtificialMassScreen.TOP + ArtificialMassScreen.BUTTON_HEIGHT < ArtificialMassScreen.FIRST_LINE_Y, "the mass's row runs into the gravity line");
        int lastLineBottom = ArtificialMassScreen.FIRST_LINE_Y + (ArtificialMassScreen.LINES - 1) * 11 + 9;
        assertTrue(lastLineBottom < ArtificialMassScreen.PANE_BOTTOM, "the use line leaves the pane");
        assertTrue(ArtificialMassScreen.PANE_BOTTOM < ArtificialMassScreen.HEIGHT, "the pane leaves the panel");
        assertTrue(ArtificialMassScreen.MORE_X + ArtificialMassScreen.STEP_WIDTH < ArtificialMassScreen.PANE_RIGHT, "the plus button leaves the pane");
        assertTrue(ArtificialMassScreen.LEFT + ArtificialMassScreen.TEXT_ROOM < ArtificialMassScreen.PANE_RIGHT, "a line's room runs past the pane");
    }
}
