package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The HUD background opacity (docs/design/ui.md, "Config") scales a background's alpha and nothing else. */
class HudBackgroundTest {
    @Test
    void fullKeepsTheColourAndClearHidesIt() {
        assertEquals(0x90202028, HudBackground.fade(0x90202028, 1.0));
        assertEquals(0x00202028, HudBackground.fade(0x90202028, 0.0));
        assertEquals(0xFF2A1A1C, HudBackground.fade(0xFF2A1A1C, 1.0), "an opaque track stays opaque at full");
    }

    @Test
    void betweenScalesOnlyTheAlpha() {
        assertEquals(0x48202028, HudBackground.fade(0x90202028, 0.5));
        assertEquals(0x802A1A1C, HudBackground.fade(0xFF2A1A1C, 0.5), "rounded to the nearest step");
        assertEquals(0x38000000, HudBackground.fade(0x70000000, 0.5));
    }

    @Test
    void outOfRangeIsClamped() {
        assertEquals(0x70000000, HudBackground.fade(0x70000000, 2.0));
        assertEquals(0x00000000, HudBackground.fade(0x70000000, -1.0));
    }
}
