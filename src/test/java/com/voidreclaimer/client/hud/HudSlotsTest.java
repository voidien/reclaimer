package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The HUD's slots never overlap (docs/design/ui.md, "HUD slots"): at the GUI widths of the plan's check, 320 (the smallest GUI), 480
 * (1080p at 4) and 960 (1080p at 2), with every piece of every slot showing at once, with and without a boss bar and the dust meter, no
 * two rectangles meet and all are on the screen. A slot that moves to {@link HudSlots} adds its pieces here.
 */
class HudSlotsTest {
    /** Width and height of each GUI size checked. */
    private static final int[][] SCREENS = {{320, 240}, {480, 270}, {960, 540}};
    /** Right of the hotbar at its tallest: dampener, speed, afterburner, tether, then the tool module (an item icon and its name). */
    private static final int[] RIGHT_OF_HOTBAR = {HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, ModuleHudLayer.HEIGHT};
    /** The top centre at its tallest: the sensor outside a cloud with the hum (clear, signal, its bar), the ore followed, the weather. */
    private static final int[] TOP_CENTRE = {DustSensorLayer.LINE, DustSensorLayer.LINE, DustSensorLayer.BAR_PIECE, HudPiece.ROW, HudPiece.ROW};
    /** The sensor's bar, the narrowest the top centre gets with its tallest pieces showing. */
    private static final int SENSOR_BAR = 100;
    /** The speed line at its usual longest, "99.9 m/s": it should show whole on every screen. */
    private static final int SPEED_WIDTH = 48;
    /** The dust meter with the four built-in kinds and amounts of up to four digits. */
    private static final int METER_KINDS = 4;
    private static final int METER_AMOUNT = 24;
    /** Vanilla's first boss bar: its name from y 3, the bar at 12 to 17. */
    private static final int BOSS_NAME_TOP = 3;
    private static final int BOSS_TOP = 12;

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
    void piecesStackDownwardInOrder() {
        assertArrayEquals(new int[] {4, 15, 20}, HudSlots.down(4, 11, 5, 10));
        assertArrayEquals(new int[0], HudSlots.down(4));
    }

    @Test
    void theTopCentreStartsUnderTheBossBars() {
        assertEquals(HudSlots.TOP, HudSlots.topCentreTop(0));
        assertTrue(HudSlots.topCentreTop(BOSS_TOP + HudSlots.BOSS_BAR) > BOSS_TOP + HudSlots.BOSS_BAR);
    }

    @Test
    void theTopCentreMovesRightOfTheDustMeterOnlyWhenItWouldMeetIt() {
        int meter = DustMeterLayer.right(METER_AMOUNT);
        assertEquals(new HudSlots.Band(HudSlots.EDGE, 960 - 2 * HudSlots.EDGE), HudSlots.topCentreBand(960, 300, 0), "no meter: the screen less its edges");
        assertEquals(480, HudSlots.topCentreBand(960, 300, meter).centre(), "a wide screen: still centred");
        HudSlots.Band narrow = HudSlots.topCentreBand(320, 150, meter);
        assertTrue(narrow.left() >= meter + HudSlots.BESIDE_METER && narrow.room() >= 150, "the smallest GUI: moved right, not cut");
        HudSlots.Band full = HudSlots.topCentreBand(320, 1000, meter);
        assertEquals(320 - HudSlots.EDGE, full.left() + full.room(), "too wide to fit: the band runs from the meter to the edge");
    }

    @Test
    void nothingOverlapsAtAnyWidth() {
        for (int[] screen : SCREENS) {
            for (boolean boss : new boolean[] {false, true}) {
                for (boolean meter : new boolean[] {false, true}) {
                    for (int centreWidth : new int[] {SENSOR_BAR, screen[0]}) {
                        check(screen[0], screen[1], boss, meter, centreWidth);
                    }
                }
            }
            assertTrue(HudSlots.rightOfHotbarRoom(screen[0]) >= SPEED_WIDTH, "the speed line is cut at " + screen[0] + " wide");
        }
    }

    /** Every piece of every slot at once, the top centre's pieces each {@code centreWidth} wide. */
    private static void check(int width, int height, boolean boss, boolean meter, int centreWidth) {
        List<Rect> rects = new ArrayList<>();
        rects.add(new Rect("hotbar", width / 2 - HudSlots.HOTBAR_HALF, height - HudSlots.HOTBAR_HEIGHT, HudSlots.HOTBAR_HALF * 2,
                HudSlots.HOTBAR_HEIGHT));

        int x = HudSlots.rightOfHotbarX(width);
        int room = HudSlots.rightOfHotbarRoom(width);
        int[] tops = HudSlots.up(height, RIGHT_OF_HOTBAR);
        for (int i = 0; i < RIGHT_OF_HOTBAR.length; i++) {
            rects.add(new Rect("right of the hotbar " + i, x, tops[i], room, RIGHT_OF_HOTBAR[i]));
        }

        int bossBottom = 0;
        if (boss) {
            bossBottom = BOSS_TOP + HudSlots.BOSS_BAR;
            rects.add(new Rect("boss bar", width / 2 - HudSlots.BOSS_WIDTH / 2, BOSS_NAME_TOP, HudSlots.BOSS_WIDTH, bossBottom - BOSS_NAME_TOP));
        }
        int meterRight = 0;
        int meterBottom = 0;
        if (meter) {
            meterRight = DustMeterLayer.right(METER_AMOUNT);
            meterBottom = DustMeterLayer.bottom(METER_KINDS);
            rects.add(new Rect("dust meter", PinnedObjectiveLayout.X, 4, meterRight - PinnedObjectiveLayout.X, meterBottom - 4));
        }
        HudSlots.Band band = HudSlots.topCentreBand(width, centreWidth, meterRight);
        int shown = Math.min(centreWidth, band.room());
        int centreLeft = band.centre() - (shown + 1) / 2;
        int[] downs = HudSlots.down(HudSlots.topCentreTop(bossBottom), TOP_CENTRE);
        for (int i = 0; i < TOP_CENTRE.length; i++) {
            rects.add(new Rect("top centre " + i, centreLeft, downs[i], shown, TOP_CENTRE[i]));
        }
        int centreBottom = downs[downs.length - 1] + TOP_CENTRE[TOP_CENTRE.length - 1];
        if (boss) {
            centreLeft = Math.min(centreLeft, width / 2 - HudSlots.BOSS_WIDTH / 2);
        }
        // Without the meter the objective sits as high as it can.
        rects.add(new Rect("pinned objective", PinnedObjectiveLayout.X, PinnedObjectiveLayout.y(meterBottom, centreBottom, centreLeft),
                PinnedObjectiveLayout.WIDTH, PinnedObjectiveLayout.HEIGHT));

        String at = " at " + width + "x" + height + (boss ? " under a boss bar" : "") + (meter ? " with the dust meter" : "")
                + ", the top centre " + shown + " wide";
        for (int i = 0; i < rects.size(); i++) {
            Rect rect = rects.get(i);
            assertTrue(rect.x >= 0 && rect.y >= 0 && rect.x + rect.width <= width && rect.y + rect.height <= height, rect.name + " is off the screen" + at);
            for (int j = i + 1; j < rects.size(); j++) {
                // Known: on the smallest GUI vanilla's boss bar crosses the dust meter. The mod shows none itself (docs/design/ui.md).
                boolean known = rect.name.equals("boss bar") && rects.get(j).name.equals("dust meter");
                if (rect.meets(rects.get(j)) && !known) {
                    fail(rect.name + " overlaps " + rects.get(j).name + at);
                }
            }
        }
    }
}
