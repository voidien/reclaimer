package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import org.junit.jupiter.api.Test;

/** Enter on a row of the body's socket tree opens its details and never closes them (the owner's answer of 2026-11-07). */
class BodyPanelEnterTest {
    @Test
    void enterOnTheOpenSocketKeepsItOpenWithItsMount() {
        BodyPanel panel = new BodyPanel(null, 0, 0, BodyPanel.Layout.beside(0, 300));
        BodyData.Mount mount = new BodyData.Mount("torso", ModuleKind.CORE, 0);
        panel.select("torso", mount);
        panel.open("torso");
        assertEquals("torso", panel.selectedSocket());
        assertEquals(mount, panel.selectedMount());
    }

    @Test
    void enterOnAnotherSocketOpensThatOne() {
        BodyPanel panel = new BodyPanel(null, 0, 0, BodyPanel.Layout.beside(0, 300));
        panel.select("torso", new BodyData.Mount("torso", ModuleKind.CORE, 0));
        panel.open("head");
        assertEquals("head", panel.selectedSocket());
        assertEquals(null, panel.selectedMount());
    }
}
