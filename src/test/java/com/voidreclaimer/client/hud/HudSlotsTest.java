package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The HUD's slots never overlap (docs/design/ui.md, "HUD slots"): at the GUI widths of the plan's check, 320 (the smallest GUI), 480
 * (1080p at 4) and 960 (1080p at 2), with every piece of every slot showing at once, no two rectangles meet and all are on the screen.
 * A slot that moves to {@link HudSlots} adds its pieces here.
 */
class HudSlotsTest {
    /** Width and height of each GUI size checked. */
    private static final int[][] SCREENS = {{320, 240}, {480, 270}, {960, 540}};
    /** Right of the hotbar at its tallest: dampener, speed, afterburner, tether, then the tool module (an item icon and its name). */
    private static final int[] RIGHT_OF_HOTBAR = {HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, ModuleHudLayer.HEIGHT};
    /** The speed line at its usual longest, "99.9 m/s": it should show whole on every screen. */
    private static final int SPEED_WIDTH = 48;

    private record Rect(String name, int x, int y, int width, int height) {
        boolean meets(Rect other) {
            return x < other.x + other.width && other.x < x + width && y < other.y + other.height && other.y < y + height;
        }
    }

    @Test
    void piecesStackUpwardInOrder() {
        assertArrayEquals(new int[] {230, 220, 202}, HudSlots.up(240, 10, 10, 18));
        assertArrayEquals(new int[0], HudSlots.up(240));
    }

    @Test
    void nothingOverlapsAtAnyWidth() {
        for (int[] screen : SCREENS) {
            int width = screen[0];
            int height = screen[1];
            List<Rect> rects = new ArrayList<>();
            rects.add(new Rect("hotbar", width / 2 - HudSlots.HOTBAR_HALF, height - HudSlots.HOTBAR_HEIGHT, HudSlots.HOTBAR_HALF * 2,
                    HudSlots.HOTBAR_HEIGHT));
            int x = HudSlots.rightOfHotbarX(width);
            int room = HudSlots.rightOfHotbarRoom(width);
            int[] tops = HudSlots.up(height, RIGHT_OF_HOTBAR);
            for (int i = 0; i < RIGHT_OF_HOTBAR.length; i++) {
                rects.add(new Rect("right of the hotbar " + i, x, tops[i], room, RIGHT_OF_HOTBAR[i]));
            }
            String at = " at " + width + "x" + height;
            for (int i = 0; i < rects.size(); i++) {
                Rect rect = rects.get(i);
                assertTrue(rect.x >= 0 && rect.y >= 0 && rect.x + rect.width <= width && rect.y + rect.height <= height, rect.name + " is off the screen" + at);
                for (int j = i + 1; j < rects.size(); j++) {
                    if (rect.meets(rects.get(j))) {
                        fail(rect.name + " overlaps " + rects.get(j).name + at);
                    }
                }
            }
            assertTrue(room >= SPEED_WIDTH, "the speed line is cut" + at);
        }
    }
}
