package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** How solid a see-through screen is (the UI redo, row n1202k-ui-backdrop: panels 80% solid by default, with a slider). */
class ScreenOpacityTest {
    @Test
    void theDefaultIsEightyPercentSolid() {
        assertEquals(80, ScreenOpacity.DEFAULT_PERCENT);
        assertEquals(204, ScreenOpacity.of(Kit.HUD_GROUND, ScreenOpacity.DEFAULT_PERCENT) >>> 24);
    }

    @Test
    void theColourIsKeptAndTheEndsAreClearAndSolid() {
        assertEquals(Kit.HUD_GROUND & 0xFFFFFF, ScreenOpacity.of(Kit.HUD_GROUND, 50) & 0xFFFFFF);
        assertEquals(0, ScreenOpacity.of(Kit.HUD_GROUND, 0) >>> 24);
        assertEquals(255, ScreenOpacity.of(Kit.HUD_GROUND, 100) >>> 24);
        assertEquals(0, ScreenOpacity.of(Kit.HUD_GROUND, -20) >>> 24, "below 0 is clear");
        assertEquals(255, ScreenOpacity.of(Kit.HUD_GROUND, 140) >>> 24, "above 100 is solid");
    }

    @Test
    void overDrawsAColourOnAnother() {
        assertEquals(0xFFFFFFFF, Contrast.over(0x00000000, 0xFFFFFFFF), "a clear colour shows what is below");
        assertEquals(0xFF000000, Contrast.over(0xFF000000, 0xFFFFFFFF), "a solid colour hides it");
        assertEquals(0xFF7F7F7F, Contrast.over(0x80000000, 0xFFFFFFFF), "half black over white is mid grey");
    }
}
