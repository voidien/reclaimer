package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.screen.Kit;
import org.junit.jupiter.api.Test;

/** The dim plates behind the HUD's stacks (the UI redo, row n1202k-ui-hud-opacity: 50% by default, the slider sets the plates only). */
class HudPlateTest {
    @Test
    void aPlateIsTheHudsGroundAtTheSlidersShare() {
        assertEquals(Kit.HUD_GROUND & 0xFFFFFF, HudPlate.colour(50) & 0xFFFFFF, "the plate is the HUD's dark ground");
        assertEquals(128, HudPlate.colour(50) >>> 24, "half solid at 50");
        assertEquals(255, HudPlate.colour(100) >>> 24);
    }

    @Test
    void noPlateAtNoneSoTheReadingsSitOnTheWorldAsBefore() {
        assertFalse(HudPlate.shows(0));
        assertTrue(HudPlate.shows(1));
        assertTrue(HudPlate.PAD > 0 && HudPlate.PAD <= 3, "a plate reaches a little past its readings, no more: " + HudPlate.PAD);
    }
}
