package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import org.junit.jupiter.api.Test;

/** A host screen set up again (back from JEI, or a resized window) makes a new panel; it keeps the old one's chosen socket. */
class BodyPanelKeepPlaceTest {
    private static BodyPanel panel() {
        return new BodyPanel(null, 0, 0, BodyPanel.Layout.beside(0, 300));
    }

    @Test
    void aNewPanelKeepsTheChosenSocketAndMount() {
        BodyPanel last = panel();
        BodyData.Mount mount = new BodyData.Mount("torso", ModuleKind.CORE, 0);
        last.select("torso", mount);
        BodyPanel next = panel();
        next.keepPlace(last);
        assertEquals("torso", next.selectedSocket());
        assertEquals(mount, next.selectedMount());
    }

    @Test
    void theFirstSetUpKeepsNothing() {
        BodyPanel first = panel();
        first.keepPlace(null);
        assertNull(first.selectedSocket());
        assertNull(first.selectedMount());
    }
}
