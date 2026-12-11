package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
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
    void theCornerSizeStepsFromAutoThroughEverySizeAndBack() {
        int setting = 0;
        StringBuilder seen = new StringBuilder();
        for (int i = 0; i < HudScale.MAX + 2; i++) {
            seen.append(setting).append(' ');
            setting = HudScale.next(setting);
        }
        assertEquals("0 1 2 3 4 5 6 0 ", seen.toString());
    }

    @Test
    void eachClusterReadsItsOwnSizeAndFallsBackWithout() {
        List<String> set = List.of("top_left=3", "bottom_left=5", "bottom_right=0", "top_right=x", "bottom_left2=4");
        assertEquals(3, HudScale.clusterSetting(set, HudScale.TOP_LEFT, 2));
        assertEquals(5, HudScale.clusterSetting(set, HudScale.BOTTOM_LEFT, 0));
        assertEquals(0, HudScale.clusterSetting(set, HudScale.BOTTOM_RIGHT, 0), "0 keeps the fallback");
        assertEquals(2, HudScale.clusterSetting(set, HudScale.TOP_RIGHT, 2), "an entry that is not a number keeps the fallback");
        assertEquals(4, HudScale.clusterSetting(List.of(), HudScale.TOP_RIGHT, 4), "none: the fallback, hudScale at the top");
        assertEquals(1, HudScale.clusterSetting(List.of("top_left=7", " top_left = 1 "), HudScale.TOP_LEFT, 0), "the last counts, spaces aside");
        assertEquals(2, HudScale.clusterSetting(List.of("top_left=4", "top_left=9"), HudScale.TOP_LEFT, 2), "past 6 counts as none");
    }

    @Test
    void settingAClusterReplacesOnlyItsOwnEntries() {
        List<String> set = List.of("top_left=3", "bottom_left=5", "bottom_left=2", "odd");
        assertEquals(List.of("top_left=3", "odd", "bottom_left=4"), HudScale.withCluster(set, HudScale.BOTTOM_LEFT, 4));
        assertEquals(List.of("top_left=3", "odd"), HudScale.withCluster(set, HudScale.BOTTOM_LEFT, 0), "Auto leaves no entry");
        for (int size = 0; size <= HudScale.MAX; size++) {
            List<String> stepped = HudScale.withCluster(set, HudScale.BOTTOM_RIGHT, size);
            assertEquals(size, HudScale.clusterSetting(stepped, HudScale.BOTTOM_RIGHT, 0), "a size set reads back");
            assertEquals(2, HudScale.clusterSetting(stepped, HudScale.BOTTOM_LEFT, 0), "another cluster's last entry stays");
        }
    }

    @Test
    void aBigBottomClusterNeverReachesTheHotbar() {
        for (int gui = 1; gui <= 6; gui++) {
            for (int setting = 1; setting <= HudScale.MAX; setting++) {
                for (int width : new int[] {320, 321, 427, 480, 641, 960, 1280}) {
                    int height = Math.max(240, width * 9 / 16);
                    for (boolean leftSide : new boolean[] {true, false}) {
                        HudScale scale = leftSide ? HudScale.bottomLeft(gui, setting, width, height) : HudScale.bottomRight(gui, setting, width, height);
                        int gap = leftSide ? HudScale.leftGap(width) : HudScale.rightGap(width);
                        int room = scale.clusterRoom(gap);
                        String at = (leftSide ? "left" : "right") + " at GUI " + gui + ", setting " + setting + ", " + width + " wide";
                        if (setting > gui) {
                            assertTrue(room >= HudSlots.leftOfHotbarRoom(320), "a bigger cluster keeps the smallest screen's room, " + at);
                            assertTrue(scale.frameNear(height) >= 240, "and its height, " + at);
                        }
                        // The widest cluster, its plate's pad and all, in GUI pixels: clear of the hotbar.
                        int reach = scale.guiFar(HudSlots.EDGE + room + HudPlate.PAD);
                        assertTrue(reach <= gap, "the cluster reaches the hotbar, " + at + ": " + reach + " of " + gap);
                    }
                }
            }
        }
        assertEquals(3, HudScale.bottomLeft(2, 3, 960, 540).drawn(), "room enough: the size set");
        assertTrue(HudScale.bottomLeft(2, 6, 320, 240).none(), "the smallest screen: no bigger than the GUI scale");
    }

    @Test
    void aBottomClustersEdgesRoundOutwardsAndItsFootMeetsTheScreens() {
        for (int gui = 1; gui <= 6; gui++) {
            for (int setting = 1; setting <= HudScale.MAX; setting++) {
                HudScale scale = HudScale.of(gui, setting);
                float f = scale.factor();
                for (int height : new int[] {240, 241, 270, 360, 540}) {
                    float shift = scale.rightShift(height);
                    assertEquals(height, shift + f * height, 1e-3, "the frame's foot is off the screen's");
                    for (int y = 0; y <= height; y += 7) {
                        assertTrue(shift + f * scale.frameAbove(height, y) <= y + 1e-3, "a bottom edge comes down past " + y);
                        assertTrue(shift + f * scale.frameBelow(height, y) >= y - 1e-3, "a ceiling comes up past " + y);
                        assertTrue(scale.guiTop(height, y) <= shift + f * y + 1e-3, "a top edge comes up past " + y);
                        assertTrue(scale.guiLeft(height, y) <= shift + f * y + 1e-3, "a left edge comes in past " + y);
                    }
                }
            }
        }
        HudScale none = HudScale.NONE;
        assertEquals(200, none.frameAbove(240, 200));
        assertEquals(200, none.guiTop(240, 200));
        assertEquals(100, none.clusterRoom(107), "at the GUI scale the room is as HudSlots has it");
    }
}
