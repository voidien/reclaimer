package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import org.junit.jupiter.api.Test;

/** A fitted section's name in the Body tab's details keeps clear of its [Remove]. */
class BodyPanelNameTest {
    /** '[' and ']' in the game's font: 3 px wide and the pixel between glyphs (measured from 1.21.1's ascii.png). */
    private static final int BRACKET = 4;
    /** "[Remove]" in the game's font. */
    private static final int REMOVE = HudShortFormsTest.width("Remove") + 2 * BRACKET;

    @Test
    void aSectionsNameStopsASpaceShortOfItsRemove() {
        int remove = REMOVE;
        int space = HudShortFormsTest.width(" ");
        // Every width the details could take: a long section name ran into [Remove] in the Body tab's 150 px.
        for (int rightWidth = 60; rightWidth <= 600; rightWidth++) {
            // From the details' left edge: the text starts 2 px in, the name past its icon; [Remove] ends 2 px short of the right.
            int nameEnd = 2 + BodyPanel.NAME_INDENT + BodyPanel.sectionNameRoom(rightWidth, remove);
            int removeStart = rightWidth - 2 - remove;
            assertTrue(nameEnd + space <= removeStart || BodyPanel.sectionNameRoom(rightWidth, remove) == 0,
                    "at " + rightWidth + " wide the name ends at " + nameEnd + ", [Remove] starts at " + removeStart);
        }
    }

    @Test
    void aSectionThatCantBeRemovedHasTheWholeRow() {
        assertEquals(200 - 2 - 2 - BodyPanel.NAME_INDENT, BodyPanel.sectionNameRoom(200, 0));
        assertTrue(BodyPanel.sectionNameRoom(200, 0) > BodyPanel.sectionNameRoom(200, REMOVE));
    }

    @Test
    void aLongNameIsCutWhereItUsedToRunOn() {
        // The Body tab's details are 150 wide (the 2026-11-19 look's GUI dump); the name there had 90 px and ran 6 px under [Remove].
        int room = BodyPanel.sectionNameRoom(150, REMOVE);
        assertTrue(HudShortFormsTest.width("Colossus Back Frame") > room, "the Colossus's back frame is cut there, with an ellipsis");
        assertTrue(room > 0);
    }
}
