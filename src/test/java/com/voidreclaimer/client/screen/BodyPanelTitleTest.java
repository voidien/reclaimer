package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.hud.HudShortFormsTest;
import org.junit.jupiter.api.Test;

/** The Body tab's details titles on the machine standard (the UI redo): a pane header, its lines under it, a long name cut to fit. */
class BodyPanelTitleTest {
    @Test
    void theLinesStartUnderTheTitlesRule() {
        assertTrue(BodyPanel.TITLE_STEP >= PaneHeader.HEIGHT + 1, "the first line runs into the title's rule");
    }

    @Test
    void aTitleThatFitsIsWhole() {
        assertEquals("STATS", BodyPanel.cutTitle("STATS", HudShortFormsTest::width, 150));
    }

    @Test
    void aLongSocketNameIsCutToItsRoomWithAnEllipsis() {
        String name = "COLOSSUS SECTION, LEFT SHOULDER MOUNT";
        int room = 120;
        String cut = BodyPanel.cutTitle(name, HudShortFormsTest::width, room);
        assertTrue(cut.endsWith("..."), cut);
        assertTrue(HudShortFormsTest.width(cut) <= room, cut + " is " + HudShortFormsTest.width(cut) + " px in " + room);
        String longer = name.substring(0, cut.length() - 3 + 1) + "...";
        assertTrue(HudShortFormsTest.width(longer) > room, "it keeps as much as fits: " + longer + " would fit too");
    }
}
