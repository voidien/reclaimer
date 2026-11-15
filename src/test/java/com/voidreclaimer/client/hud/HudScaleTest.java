package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The HUD corners' size (docs/design/ui.md, "Config"): whole GUI scales, edges rounded outwards, and each corner kept in its quarter. */
class HudScaleTest {
    @Test
    void zeroAndTheGuiScaleItselfDrawAsUsual() {
        assertTrue(HudScale.of(3, 0).none());
        assertTrue(HudScale.of(3, 3).none());
        assertEquals(2f, HudScale.of(3, 6).factor(), 1e-6);
        assertEquals(0.5f, HudScale.of(4, 2).factor(), 1e-6, "smaller than the GUI scale too");
        assertEquals(HudScale.MAX, HudScale.of(2, 99).drawn(), "never past the config's range");
    }

    @Test
    void everyFramePixelIsWholeScreenPixels() {
        for (int gui = 1; gui <= 8; gui++) {
            for (int setting = 1; setting <= HudScale.MAX; setting++) {
                HudScale scale = HudScale.of(gui, setting);
                for (int width : new int[] {320, 427, 480, 641, 960}) {
                    double shift = scale.rightShift(width) * gui;
                    assertEquals(Math.rint(shift), shift, 1e-3, "the top right starts between screen pixels at GUI " + gui + ", setting " + setting);
                    assertEquals(width, scale.rightShift(width) + scale.factor() * width, 1e-3, "the top right's edge is off the screen's");
                }
            }
        }
    }

    @Test
    void edgesRoundOutwards() {
        for (int gui = 1; gui <= 6; gui++) {
            for (int setting = 1; setting <= HudScale.MAX; setting++) {
                HudScale scale = HudScale.of(gui, setting);
                float factor = scale.factor();
                for (int px = 0; px < 200; px++) {
                    assertTrue(scale.frameFar(px) * factor >= px - 1e-4, "a far edge comes in at " + px);
                    assertTrue(scale.frameNear(px) * factor <= px + 1e-4, "a near edge goes out at " + px);
                    assertTrue(scale.guiFar(px) >= px * factor - 1e-4, "a frame's far edge comes in at " + px);
                }
            }
        }
        HudScale twoThirds = HudScale.of(3, 2);
        assertEquals(8, twoThirds.frameFar(5));
        assertEquals(7, twoThirds.frameNear(5));
        assertEquals(5, twoThirds.guiFar(7));
    }

    @Test
    void aBigCornerStaysInItsQuarter() {
        for (int[] screen : new int[][] {{320, 240}, {480, 270}, {960, 540}, {640, 360}}) {
            for (int gui = 1; gui <= 4; gui++) {
                for (int setting = 0; setting <= HudScale.MAX; setting++) {
                    HudScale left = HudScale.topLeft(gui, setting, screen[0], screen[1]);
                    HudScale right = HudScale.topRight(gui, setting, screen[0], screen[1]);
                    String at = " at " + screen[0] + "x" + screen[1] + ", GUI " + gui + ", setting " + setting;
                    if (left.drawn() > left.gui()) {
                        assertTrue(left.guiFar(HudScale.TOP_LEFT_WIDTH) <= screen[0] / 2 && left.guiFar(HudScale.TOP_LEFT_HEIGHT) <= screen[1] / 2,
                                "the top left leaves its quarter" + at);
                    }
                    if (right.drawn() > right.gui()) {
                        assertTrue(right.guiFar(SignalMapperLayer.WIDTH) <= screen[0] / 2 && right.guiFar(SignalMapperLayer.HEIGHT) <= screen[1] / 2,
                                "the top right leaves its quarter" + at);
                    }
                    assertTrue(left.drawn() >= Math.min(setting == 0 ? gui : setting, gui) || left.none(), "fitting shrank the top left" + at);
                }
            }
        }
        assertEquals(3, HudScale.topLeft(2, 6, 960, 540).factor(), 1e-6, "1080p at GUI 2 has room for the biggest");
        assertTrue(HudScale.topLeft(3, 6, 320, 240).none(), "the smallest GUI has none to grow into");
    }

    @Test
    void aMeterWithADatapacksExtraKindsStillStaysInItsQuarter() {
        for (int kinds = HudScale.BUILT_IN_KINDS; kinds <= 16; kinds++) {
            for (int[] screen : new int[][] {{320, 240}, {480, 270}, {960, 540}, {640, 360}}) {
                for (int gui = 1; gui <= 4; gui++) {
                    for (int setting = 0; setting <= HudScale.MAX; setting++) {
                        HudScale left = HudScale.topLeft(gui, setting, screen[0], screen[1], kinds);
                        if (left.drawn() > left.gui()) {
                            assertTrue(left.guiFar(HudScale.topLeftHeight(kinds)) <= screen[1] / 2,
                                    "with " + kinds + " kinds the top left leaves its quarter at " + screen[0] + "x" + screen[1] + ", GUI " + gui + ", setting " + setting);
                        }
                    }
                }
            }
        }
        // 1080p at GUI 2: the built-in meter grows to the biggest, twelve rows only to half as big again.
        assertEquals(6, HudScale.topLeft(2, 6, 960, 540, HudScale.BUILT_IN_KINDS).drawn());
        assertEquals(3, HudScale.topLeft(2, 6, 960, 540, 12).drawn());
    }
}
