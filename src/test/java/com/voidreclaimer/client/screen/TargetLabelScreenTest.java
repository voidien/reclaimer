package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Where the strip a target's label is typed in stands (docs/design/ui.md, "HUD Link Mk II: navigation"). */
class TargetLabelScreenTest {
    @Test
    void itStandsUnderTheCrosshairAndIsWholeInTheSmallestWindow() {
        for (int height = 135; height <= 1080; height++) {
            int top = TargetLabelScreen.top(height);
            assertTrue(top + TargetLabelScreen.HEIGHT <= height, "whole at " + height);
            if (height >= 240) {
                assertTrue(top >= height / 2 + 30, "clear of the crosshair at " + height + ": " + top);
            }
        }
    }
}
