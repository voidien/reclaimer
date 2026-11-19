package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Which field of view the HUD's marks project with ({@link HudFov#chosen}). */
class HudFovTest {
    @Test
    void theMarksUseTheViewTheWorldWasDrawnWith() {
        assertEquals(77.0, HudFov.chosen(77.0, 70.0), 1e-9, "sprinting or a speed effect widened the view: the marks follow it, not the setting");
        assertEquals(30.0, HudFov.chosen(30.0, 70.0), 1e-9, "a spyglass or photo mode narrowed it");
    }

    @Test
    void beforeTheFirstFrameTheSettingStands() {
        assertEquals(70.0, HudFov.chosen(Double.NaN, 70.0), 1e-9);
        assertEquals(70.0, HudFov.chosen(0.0, 70.0), 1e-9, "no view is zero degrees wide");
    }
}
