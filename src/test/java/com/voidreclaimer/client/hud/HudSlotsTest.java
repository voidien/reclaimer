package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The HUD's slots never overlap (docs/design/ui.md, "HUD slots"): at the GUI widths of the plan's check, 320 (the smallest GUI), 480
 * (1080p at 4) and 960 (1080p at 2), with every piece of every slot showing at once, with and without a boss bar and the dust meter, and
 * the top left corner at every size the HUD corner size draws it at there ({@link HudScale#topLeft}), no
 * two rectangles meet and all are on the screen. A slot that moves to {@link HudSlots} adds its pieces here.
 */
class HudSlotsTest {
    /** Width and height of each GUI size checked. */
    private static final int[][] SCREENS = {{320, 240}, {480, 270}, {960, 540}};
    /**
     * Right of the hotbar at its tallest: the gravity felt, then the orbit camera's line. The flight readout and the tool module moved to
     * the body's cluster at the bottom left (the UI redo, {@link #BODY_FLYING}), and the G-force meter, a flying body's black hole row and
     * the tether to the warning band over it ({@link #WARNING_BAND}).
     */
    private static final int[] RIGHT_OF_HOTBAR = {HudPiece.ROW, HudPiece.ROW};
    /**
     * The warning band over the body's cluster at its tallest while flying (the UI redo, 2026-12-11), lowest first: the flight's "LOW
     * POWER" or "THRUSTERS OFF" (one row on any GUI, {@code LowPowerWordTest}, {@code ThrustersOffWordTest}), the tether (one row on any
     * GUI, {@code HudShortFormsTest}), the black hole row, the collision warning ({@link ClosingHudLine}, one row), then the G-force meter. At a Helm the vessel's cluster says the black hole for
     * the vessel, and a rider has no flight word ({@link #WARNING_BAND_SEATED}).
     */
    private static final int[] WARNING_BAND = {HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, GForceHudLine.HEIGHT};
    /** The warning band at its tallest at a Helm: the tether, the collision warning, then the G-force meter. */
    private static final int[] WARNING_BAND_SEATED = {HudPiece.ROW, HudPiece.ROW, GForceHudLine.HEIGHT};
    /** The dust meter with the four built-in kinds, at the top of the body's cluster. */
    private static final int METER_KINDS = 4;
    /**
     * The body's cluster at the bottom left at its tallest (the UI redo, {@link BodyClusterLayer}): a flight warning wrapped onto two rows
     * (the readout's status while the thrusters are on; with them off the readout is empty and "LOW POWER" or "THRUSTERS OFF" stands in
     * the warning band, {@link #WARNING_BAND}, but the check takes both at their tallest at once),
     * the speed to a ship with a long name wrapped as far as a line wraps, the afterburner, the tool module (an item icon and its name),
     * then the dust meter and the row of the body's toggles.
     */
    private static final int[] BODY_FLYING = {2 * HudPiece.ROW, HudPiece.MAX_ROWS * HudPiece.ROW, HudPiece.ROW, ModuleHudLayer.HEIGHT,
            DustMeterLayer.height(METER_KINDS), ToggleIcons.HEIGHT};
    /**
     * The body's cluster while piloting: the tool module and the dust meter (the Helm's rows say the rest, right of the hotbar; the body's
     * toggles leave while seated).
     */
    private static final int[] BODY_PILOTING = {ModuleHudLayer.HEIGHT, DustMeterLayer.height(METER_KINDS)};
    /**
     * Right of the hotbar while piloting, at its tallest: the thrust coverage glyph ({@link CoverageGlyph#HEIGHT}), the thrusters,
     * energy, fuel, the two holds, the steering mode, the speed, the vertical speed on Earth (off Earth the far-out row has its
     * place) and the Leave Seat line wrapped into two (or in its place the hull row or the gravity felt, each shorter: there is room
     * for one of them at 320 x 240 under a boss bar, {@link #theSeatLineHoldsOneLineAtAHelm}) (the tool module is in the body's
     * cluster now, {@link #BODY_PILOTING}, and the tether in its warning band, {@link #WARNING_BAND_SEATED}).
     */
    private static final int[] PILOTING = {CoverageGlyph.HEIGHT, HudPiece.ROW, HudPiece.ROW, HudPiece.ROW,
            HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, HudPiece.ROW, 2 * HudPiece.ROW};
    /**
     * The top centre at its tallest: the sensor outside a cloud with the hum (clear, signal, its bar), the ore followed, the weather. The
     * alert that the main body in the link can't be read ({@link HomeUnreadableLine}) is one row that takes the ore line's place while
     * it shows, never a row more: with one more row (ten pixels) the body's cluster left out its top piece at 320 x 240.
     */
    private static final int[] TOP_CENTRE = {DustSensorLayer.LINE, DustSensorLayer.LINE, DustSensorLayer.BAR_PIECE, HudPiece.ROW, HudPiece.ROW};
    /** The sensor's bar, the narrowest the top centre gets with its tallest pieces showing. */
    private static final int SENSOR_BAR = 100;
    /** The speed line at its usual longest, "99.9 b/s": it should show whole on every screen. */
    private static final int SPEED_WIDTH = 48;
    /**
     * Something at the top left that the top centre's band moves right of: the dust meter was, before the UI redo moved it to the body's
     * cluster ({@link TopCentreLayer} passes 0 now); the band still clears one.
     */
    private static final int LEFT_PIECE = 90;
    /** Vanilla's first boss bar: its name from y 3, the bar at 12 to 17. */
    private static final int BOSS_NAME_TOP = 3;
    private static final int BOSS_TOP = 12;
    /** Max health of the bodies checked: the Drone's 20, then up past where the health bar reaches its full size. */
    private static final float[] MAX_HEALTH = {20, 60, 200, 600, 2000};
    /** A digit's or slash's width in the game's font, and a space's. */
    private static final int GLYPH = 6;
    private static final int SPACE = 4;
    /** A line of text with its shadow, and a row of vanilla's icons (hearts, armour). */
    private static final int TEXT_HEIGHT = 9;
    private static final int ICONS = 81;
    /** Vanilla's experience bar, between the hotbar and the stacks over it. */
    private static final int XP_TOP = 29;
    private static final int XP_HEIGHT = 5;
    /** The chat at its default width and scale; a line of it. */
    private static final int CHAT_WIDTH = 320;
    private static final int CHAT_LINE = 9;
    /** A long action bar line, wider than the room between the pilot's attitude rows and the stack right of the hotbar. */
    private static final int ACTION_BAR_LINE = 300;
    /** The pilot's widest row over the attitude box, "PIT +90 ROL -180". */
    private static final int TILT_ROW = 88;

    /**
     * The chat may draw over docking mode's block, as it does over the crosshair: at its default 320 px it crosses the middle of any
     * screen under 640 GUI px wide, and more than a few lines reach the crosshair, so a piece in the centre slot cannot stay clear of it.
     * The crosshair too, where the action bar goes over it.
     */
    private static boolean chatOverTheCentre(Rect a, Rect b) {
        return either(a, b, "chat", "docking block") || either(a, b, "chat", "action bar") || either(a, b, "chat", "action bar's one row")
                || either(a, b, "chat", "crosshair");
    }

    /** Whether {@code a} and {@code b} are the two named, either way round. */
    private static boolean either(Rect a, Rect b, String one, String other) {
        return a.name.equals(one) && b.name.equals(other) || a.name.equals(other) && b.name.equals(one);
    }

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
    void aStackKeepsItsLowestPiecesUnderItsCeiling() {
        assertEquals(3, HudSlots.fitting(100, 0, 10, 20, 30), "room for all");
        assertEquals(3, HudSlots.fitting(100, 40, 10, 20, 30), "the last reaches the ceiling exactly");
        assertEquals(2, HudSlots.fitting(100, 41, 10, 20, 30), "the top piece would cross it: left out");
        assertEquals(1, HudSlots.fitting(100, 95, 10, 20, 30), "the lowest always shows");
        assertEquals(1, HudSlots.fitting(100, 75, 10, 50, 5), "a piece that doesn't fit leaves out the ones over it too, however small");
    }

    @Test
    void theTopCentreStartsUnderTheBossBars() {
        assertEquals(HudSlots.TOP, HudSlots.topCentreTop(0));
        assertTrue(HudSlots.topCentreTop(BOSS_TOP + HudSlots.BOSS_BAR) > BOSS_TOP + HudSlots.BOSS_BAR);
    }

    @Test
    void theTopCentreMovesRightOfWhatStandsAtTheTopLeftOnlyWhenItWouldMeetIt() {
        int meter = LEFT_PIECE;
        assertEquals(new HudSlots.Band(HudSlots.EDGE, 960 - 2 * HudSlots.EDGE), HudSlots.topCentreBand(960, 300, 0), "no meter: the screen less its edges");
        assertEquals(480, HudSlots.topCentreBand(960, 300, meter).centre(), "a wide screen: still centred");
        HudSlots.Band narrow = HudSlots.topCentreBand(320, 150, meter);
        assertTrue(narrow.left() >= meter + HudSlots.BESIDE_METER && narrow.room() >= 150, "the smallest GUI: moved right, not cut");
        HudSlots.Band full = HudSlots.topCentreBand(320, 1000, meter);
        assertEquals(320 - HudSlots.EDGE, full.left() + full.room(), "too wide to fit: the band runs from the meter to the edge");
    }

    /** The stack keeps left of the signal bars and the map at the top right: moved left while it fits, narrowed when it can't. */
    @Test
    void theTopCentreKeepsLeftOfTheTopRightCorner() {
        int meter = LEFT_PIECE;
        assertEquals(HudSlots.topCentreBand(960, 300, meter), HudSlots.topCentreBand(960, 300, meter, 960), "nothing at the top right: as before");
        assertEquals(480, HudSlots.topCentreBand(960, 300, meter, 880).centre(), "a wide screen: still centred");
        HudSlots.Band moved = HudSlots.topCentreBand(427, 150, 0, 270);
        assertTrue(moved.centre() < 427 / 2 && moved.centre() + 75 <= 270 - HudSlots.BESIDE_METER, "moved left of the map, whole: " + moved);
        HudSlots.Band tight = HudSlots.topCentreBand(320, 1000, meter, 240);
        assertEquals(meter + HudSlots.BESIDE_METER, tight.left(), "too wide: from the meter");
        assertTrue(tight.left() + tight.room() <= 240 - HudSlots.BESIDE_METER && tight.room() >= 240 - 2 * HudSlots.BESIDE_METER - meter - 1,
                "to the map and no further: " + tight);
        assertEquals(0, HudSlots.topCentreBand(200, 100, 150, 120).room(), "no room between the two: nothing, never a negative width");
    }

    @Test
    void nothingOverlapsAtAnyWidth() {
        for (int[] screen : SCREENS) {
            for (boolean boss : new boolean[] {false, true}) {
                for (int centreWidth : new int[] {SENSOR_BAR, screen[0]}) {
                    for (int[] right : new int[][] {RIGHT_OF_HOTBAR, PILOTING}) {
                        for (HudScale corner : topLeftScales(screen[0], screen[1])) {
                            check(screen[0], screen[1], boss, centreWidth, right, corner);
                        }
                    }
                }
            }
            assertTrue(HudSlots.leftOfHotbarRoom(screen[0]) >= SPEED_WIDTH, "the speed line is cut at " + screen[0] + " wide");
            assertEquals(HudSlots.rightOfHotbarRoom(screen[0]), HudSlots.leftOfHotbarRoom(screen[0]), "the body's cluster has the room the stack right of the hotbar has");
        }
    }

    /** Every size the top left corner is drawn at on a GUI {@code width} by {@code height}, at any GUI scale and HUD corner size. */
    private static Set<HudScale> topLeftScales(int width, int height) {
        Set<HudScale> scales = new LinkedHashSet<>();
        for (int gui = 1; gui <= 4; gui++) {
            for (int setting = 0; setting <= HudScale.MAX; setting++) {
                scales.add(HudScale.topLeft(gui, setting, width, height));
            }
        }
        return scales;
    }

    /** {@code x, y, w, h} in the top left corner's frame, as GUI pixels: rounded outwards. */
    private static Rect inGui(String name, HudScale corner, int x, int y, int w, int h) {
        double f = corner.factor();
        int left = (int) Math.floor(x * f);
        int top = (int) Math.floor(y * f);
        return new Rect(name, left, top, corner.guiFar(x + w) - left, corner.guiFar(y + h) - top);
    }

    /**
     * Every piece of every slot at once, the top centre's pieces each {@code centreWidth} wide, the stack right of the hotbar {@code right},
     * the top left corner drawn at {@code corner}.
     */
    private static void check(int width, int height, boolean boss, int centreWidth, int[] right, HudScale corner) {
        List<Rect> rects = new ArrayList<>();
        rects.add(new Rect("hotbar", width / 2 - HudSlots.HOTBAR_HALF, height - HudSlots.HOTBAR_HEIGHT, HudSlots.HOTBAR_HALF * 2,
                HudSlots.HOTBAR_HEIGHT));

        addVessel(rects, width, height, right);

        int bossBottom = 0;
        if (boss) {
            bossBottom = BOSS_TOP + HudSlots.BOSS_BAR;
            rects.add(new Rect("boss bar", width / 2 - HudSlots.BOSS_WIDTH / 2, BOSS_NAME_TOP, HudSlots.BOSS_WIDTH, bossBottom - BOSS_NAME_TOP));
        }
        HudSlots.Band band = HudSlots.topCentreBand(width, centreWidth, 0);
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
        int objectiveY = PinnedObjectiveLayout.y(corner.frameFar(centreBottom), corner.frameNear(centreLeft));
        rects.add(inGui("pinned objective", corner, PinnedObjectiveLayout.X, objectiveY, PinnedObjectiveLayout.WIDTH, PinnedObjectiveLayout.HEIGHT));

        String at = " at " + width + "x" + height + (boss ? " under a boss bar" : "")
                + ", the top centre " + shown + " wide" + (right == PILOTING ? ", piloting" : "")
                + (corner.none() ? "" : ", the top left drawn at " + corner.drawn() + " for GUI " + corner.gui());
        for (int i = 0; i < rects.size(); i++) {
            Rect rect = rects.get(i);
            assertTrue(rect.x >= 0 && rect.y >= 0 && rect.x + rect.width <= width && rect.y + rect.height <= height, rect.name + " is off the screen" + at);
            for (int j = i + 1; j < rects.size(); j++) {
                if (rect.meets(rects.get(j))) {
                    fail(rect + " overlaps " + rects.get(j) + at);
                }
            }
        }
    }

    /**
     * The vessel's cluster at the bottom right ({@link RightOfHotbarLayer}) at its widest, every row as wide as the room right of the
     * hotbar, the pieces {@code heights} tall from the screen's bottom, the top one with its plate's pad over it, as the plate is drawn:
     * against the screen's right edge. Its plate's left edge.
     */
    private static int addVessel(List<Rect> rects, int width, int height, int[] heights) {
        int room = HudSlots.rightOfHotbarRoom(width);
        int x = HudSlots.vesselClusterX(width, room);
        int[] tops = HudSlots.up(height, heights);
        for (int i = 0; i < heights.length; i++) {
            int pad = i == heights.length - 1 ? HudPlate.PAD : 0;
            rects.add(new Rect("vessel's cluster " + i, x - HudPlate.PAD, tops[i] - pad, room + 2 * HudPlate.PAD, heights[i] + pad));
        }
        return x - HudPlate.PAD;
    }

    /**
     * The vessel's cluster stands against the screen's right edge (SE's ship cluster) at any width and for any widest piece: its plate
     * ends at the edge, it is as wide as its widest piece up to the room right of the hotbar, and it never reaches the hotbar. Seeded.
     */
    @Test
    void theVesselsClusterHugsTheRightEdge() {
        Random random = new Random(1211);
        for (int n = 0; n < 20_000; n++) {
            int width = 320 + random.nextInt(1601);
            int room = HudSlots.rightOfHotbarRoom(width);
            int widest = random.nextInt(room + 80);
            int x = HudSlots.vesselClusterX(width, widest);
            String at = " at " + width + " wide, its widest piece " + widest;
            assertEquals(width, x + Math.min(widest, room) + HudSlots.EDGE, "its right edge is the screen's less the edge" + at);
            assertTrue(x >= HudSlots.rightOfHotbarX(width), "it reaches left of the stack's old place" + at);
            int plateLeft = x - HudPlate.PAD;
            assertTrue(plateLeft > width / 2 + HudSlots.HOTBAR_HALF, "its plate meets the hotbar" + at);
            assertTrue(x + Math.min(widest, room) + HudPlate.PAD <= width, "its plate runs off the screen" + at);
        }
        assertEquals(480 - HudSlots.EDGE - 40, HudSlots.vesselClusterX(480, 40), "a narrow cluster moves right, to the edge");
        assertEquals(HudSlots.rightOfHotbarX(480), HudSlots.vesselClusterX(480, 1000), "a cluster wider than the room is cut to it");
    }

    /**
     * At a Helm the Leave Seat line's place holds one line: the hull row while it warns, else the gravity felt, else the Leave Seat line.
     * Two of them would run the stack into the top centre at 320 x 240 under a boss bar (measured 2026-11-19: a GRAV row on top of the
     * tallest stack above met the top centre's last line). The G-force meter is in the warning band at the bottom left now, so it takes
     * no one's place.
     */
    /**
     * The band keeps its room before any of the body's cluster: with a warning showing, even the cluster's lowest piece waits when it would
     * reach past the ceiling (at a Helm on a ship at 320 x 240, the tether and the G-force meter over the tool module); with none, the
     * lowest always shows, as {@link HudSlots#fitting} has it.
     */
    @Test
    void withAWarningShowingEvenTheClustersLowestPieceGivesWay() {
        assertEquals(0, HudSlots.bodyClusterKept(100, 90, true, 16, 20), "the lowest reaches past the ceiling: the band's room wins");
        assertEquals(1, HudSlots.bodyClusterKept(100, 90, false, 16, 20), "no warning: the lowest shows anyway");
        assertEquals(1, HudSlots.bodyClusterKept(100, 84, true, 16, 20), "the lowest fits exactly: it shows, the next waits");
        assertEquals(2, HudSlots.bodyClusterKept(100, 64, true, 16, 20));
        assertEquals(0, HudSlots.bodyClusterKept(100, 90, true), "nothing to keep");
    }

    @Test
    void theSeatLineHoldsOneLineAtAHelm() {
        assertTrue(HudSlots.leaveLineShows(false, false), "nothing else to show: how to get up");
        assertFalse(HudSlots.leaveLineShows(true, false), "the hull row takes its place");
        assertFalse(HudSlots.leaveLineShows(false, true), "the gravity felt takes its place");
        assertFalse(HudSlots.leaveLineShows(true, true));
        assertTrue(HudSlots.gravityShowsAtHelm(false));
        assertFalse(HudSlots.gravityShowsAtHelm(true), "the gravity felt gives way to the hull row");
    }

    /**
     * The warning band stands over the body's cluster on a plate of its own, a gap clear of the cluster's plate, or where the cluster would
     * start when it shows nothing; the cluster's ceiling keeps the band's room free under the pinned objective, so a warning never waits
     * on the cluster. Seeded.
     */
    @Test
    void theWarningBandStandsOverTheBodysCluster() {
        Random random = new Random(1211_2);
        for (int n = 0; n < 20_000; n++) {
            int bottom = 120 + random.nextInt(900);
            int clusterTop = bottom - 1 - random.nextInt(100);
            int objective = random.nextInt(clusterTop);
            int band = random.nextInt(3) == 0 ? 0 : 1 + random.nextInt(40);
            String at = " for a cluster from " + clusterTop + " to " + bottom + ", the objective's foot at " + objective + ", a band " + band + " tall";
            int bandBottom = HudSlots.warningBandBottom(bottom, clusterTop);
            assertEquals(clusterTop - HudSlots.WARNING_GAP, bandBottom + HudPlate.PAD, "the band's plate ends a gap over the cluster's" + at);
            assertEquals(bottom, HudSlots.warningBandBottom(bottom, null), "no cluster: the band starts where it would" + at);
            int ceiling = HudSlots.bodyClusterCeiling(objective, band);
            int clusterTextTop = ceiling + random.nextInt(50);
            int bandPlateTop = HudSlots.warningBandBottom(bottom, clusterTextTop - HudPlate.PAD) - band - HudPlate.PAD;
            if (band == 0) {
                assertEquals(objective + HudPlate.PAD + 1, ceiling, "no band: the cluster's plate keeps a pixel under the objective" + at);
            } else {
                assertTrue(bandPlateTop > objective, "the band's plate meets the pinned objective" + at);
                assertEquals(objective + 1, HudSlots.warningBandBottom(bottom, ceiling - HudPlate.PAD) - band - HudPlate.PAD,
                        "at the ceiling the band's plate keeps exactly a pixel under the objective" + at);
            }
        }
    }

    @Test
    void theBodysClusterSitsAtTheBottomOrOverTheAttitudeIndicator() {
        assertEquals(240, HudSlots.bodyClusterBottom(240, false, false), "flying: at the screen's bottom, as SE's suit cluster");
        assertEquals(HudSlots.attitudeTop(240, false) - 1, HudSlots.bodyClusterBottom(240, true, false), "at a Helm: a pixel over the box");
        assertEquals(HudSlots.attitudeTop(240, true) - 1, HudSlots.bodyClusterBottom(240, true, true), "on a ship: over the box's rows");
    }

    @Test
    void theChatRisesOnlyOverWhatItReaches() {
        int height = 240;
        List<HudSlots.Below> below = List.of(new HudSlots.Below(69, 190), new HudSlots.Below(400, 100));
        assertEquals(189, HudSlots.chatBottom(332, height, below));
        assertEquals(height - HudSlots.CHAT_BOTTOM, HudSlots.chatBottom(60, height, below), "nothing reached: where vanilla puts it");
        assertEquals(height - HudSlots.CHAT_BOTTOM, HudSlots.chatBottom(332, height, List.of(new HudSlots.Below(0, 230))), "never lower than vanilla");
        assertEquals(332, HudSlots.chatRight(0, CHAT_WIDTH, 1.0));
    }

    @Test
    void theChatsYUndoesNeoForgesScale() {
        int vanilla = 240 - HudSlots.CHAT_BOTTOM;
        assertEquals(vanilla - 20, HudSlots.chatPosY(vanilla, 240, vanilla - 20, 1.0));
        // At half scale NeoForge moves the chat twice the change in Y.
        assertEquals(vanilla - 10, HudSlots.chatPosY(vanilla, 240, vanilla - 20, 0.5));
        assertEquals(vanilla - 30, HudSlots.chatPosY(vanilla - 30, 240, vanilla - 20, 1.0), "another mod's higher chat stays");
    }

    /** Where the action bar's line would meet the docking block, on a short screen, it goes over the crosshair (known issue L190). */
    @Test
    void theActionBarGoesOverTheCrosshairWhereItWouldMeetTheDockingBlock() {
        // 320 x 240: vanilla's place, 68 over the bottom, is under the block's last rows (132 to 182).
        assertTrue(ActionBarClearance.meetsDocking(HudSlots.actionBarCentreY(240, 39, 39), 240), "the line meets the block at 240");
        int lastY = ActionBarClearance.overCentreLastY(240);
        assertEquals(120 - DockingLayer.BELOW_CENTRE, lastY + TEXT_HEIGHT + HudSlots.ACTION_BAR_PAD,
                "its backdrop ends as far over the middle as the block starts under it");
        assertTrue(lastY + TEXT_HEIGHT + HudSlots.ACTION_BAR_PAD < 120 - 7, "the line is clear of the crosshair's top arm");
        assertTrue(lastY - (HudSlots.ACTION_BAR_ROWS - 1) * HudSlots.ACTION_BAR_PITCH - HudSlots.ACTION_BAR_PAD >= 0, "three rows stay on the screen");
        // A tall screen leaves the line in vanilla's place, under the block.
        assertFalse(ActionBarClearance.meetsDocking(HudSlots.actionBarCentreY(360, 39, 39), 360), "the line meets the block at 360");
    }

    /**
     * The bars over the hotbar, vanilla's experience bar and armour, the stack right of the hotbar, the attitude indicator and the chat's
     * lowest line never meet, for every body from the Drone to past the health bar's full size, flying, piloting off a ship and on one.
     */
    @Test
    void theActionBarWrapsBetweenWhatStandsBesideIt() {
        assertEquals(270 - 68, HudSlots.actionBarCentreY(270, 39, 39), "vanilla's place");
        assertEquals(270 - 89, HudSlots.actionBarCentreY(270, 80, 39), "NeoForge's, over a tall stack over the hotbar");
        assertEquals(270 - 68 - 4 + 9 + 2, HudSlots.actionBarBottom(270 - 68));
        // At 480 wide the attitude box ends at 139 and the stack right of the hotbar starts at 336: the nearer, 96 off the centre, sets it.
        int room = HudSlots.actionBarRoom(480, HudSlots.attitudeX(480) + HudSlots.ATTITUDE_HALF + 1, HudSlots.rightOfHotbarX(480));
        assertEquals(2 * (96 - 3), room);
        int left = 240 - room / 2 - HudSlots.ACTION_BAR_PAD;
        int right = 240 + (room - room / 2) + HudSlots.ACTION_BAR_PAD;
        assertTrue(left > HudSlots.attitudeX(480) + HudSlots.ATTITUDE_HALF + 1 && right < HudSlots.rightOfHotbarX(480), "a pixel clear on both sides: " + left + ".." + right);
        assertEquals(0, HudSlots.actionBarRoom(480, 238, 242), "no room at all");
    }

    /**
     * Seeded: a line of any length, wrapped as {@link ActionBarClearance} wraps it (no row wider than its room, a row centred on the
     * screen), keeps every row's backdrop on the screen and a pixel clear of what stands beside it, whether something does or nothing
     * (2026-11-30: with nothing beside it the room was unbounded, and a line wider than the screen, the extractor's casing line at 720p,
     * was left to vanilla and cut at both edges).
     */
    @Test
    void aWrappedActionBarLineNeverRunsPastTheScreensEdges() {
        long seed = 1130L;
        Random random = new Random(seed);
        int pad = HudSlots.ACTION_BAR_PAD;
        for (int i = 0; i < 20_000; i++) {
            int width = 64 + random.nextInt(1_900);
            int centre = width / 2;
            boolean left = random.nextBoolean();
            boolean right = random.nextBoolean();
            int clearLeft = left ? random.nextInt(centre - 20) : Integer.MIN_VALUE / 2;
            int clearRight = right ? centre + 20 + random.nextInt(width - centre - 19) : Integer.MAX_VALUE / 2;
            int line = 1 + random.nextInt(4 * width);
            int room = ActionBarClearance.room(width, clearLeft, clearRight);
            String at = " (seed " + seed + ", case " + i + ": width " + width + ", clear " + (left ? clearLeft : "none") + ".."
                    + (right ? clearRight : "none") + ", line " + line + ", room " + room + ")";
            assertTrue(room > 0, "room for the line" + at);
            int rowWidth = Math.min(line, room);
            int x = centre - rowWidth / 2;
            int from = x - pad;
            int to = x + rowWidth + pad;
            assertTrue(from >= 0 && to <= width, "a row runs past the screen's edge: " + from + ".." + to + at);
            assertTrue(from > clearLeft && to < clearRight, "a row meets what stands beside it: " + from + ".." + to + at);
        }
    }

    @Test
    void theBottomOfTheScreenClearsAtAnyWidth() {
        for (int[] screen : SCREENS) {
            for (float maxHealth : MAX_HEALTH) {
                for (int pilot = 0; pilot < 3; pilot++) {
                    for (int[] band : new int[][] {{}, pilot > 0 ? WARNING_BAND_SEATED : WARNING_BAND}) {
                        for (HudScale corner : topLeftScales(screen[0], screen[1])) {
                            checkBottom(screen[0], screen[1], maxHealth, pilot, band, corner, 0);
                        }
                    }
                }
            }
        }
    }

    /**
     * sat-card-fold (2026-12-20): a hint folded under the pinned objective adds its line there, and the body's cluster still clears it at
     * every size, seated or flying, warnings or none: its top pieces wait meanwhile where the room is short.
     */
    @Test
    void theBottomOfTheScreenClearsAFoldedHintsLine() {
        assertTrue(checkBottom(640, 360, 20, 0, new int[0], HudScale.NONE, PinnedObjectiveLayout.FOLD) > 0,
                "the folded line gave way on the default window, flying with no warning: the test checks nothing");
        assertTrue(checkBottom(320, 240, 20, 2, WARNING_BAND_SEATED, HudScale.NONE, PinnedObjectiveLayout.FOLD) == 0,
                "the folded line showed where it meets the warning band at a Helm on a ship on the smallest GUI");
        for (int[] screen : SCREENS) {
            for (int pilot = 0; pilot < 3; pilot++) {
                for (int[] band : new int[][] {{}, pilot > 0 ? WARNING_BAND_SEATED : WARNING_BAND}) {
                    for (HudScale corner : topLeftScales(screen[0], screen[1])) {
                        checkBottom(screen[0], screen[1], MAX_HEALTH[MAX_HEALTH.length - 1], pilot, band, corner, PinnedObjectiveLayout.FOLD);
                    }
                }
            }
        }
    }

    /**
     * The bottom of the screen with everything showing; {@code pilot} 0 flying, 1 at a Helm off a ship, 2 on one; with the pinned objective
     * at its lowest (under the top centre's tallest stack and a boss bar), the top left drawn at {@code corner}: the body's cluster, with
     * the dust meter in it, grows up towards it, under the warning band's rows {@code band} (none when empty), which always show whole.
     */
    /** Gives back the folded line's height as placed: {@code fold}, or 0 where it gave way. */
    private static int checkBottom(int width, int height, float maxHealth, int pilot, int[] band, HudScale corner, int fold) {
        List<Rect> rects = new ArrayList<>();
        int[] downs = HudSlots.down(HudSlots.topCentreTop(BOSS_TOP + HudSlots.BOSS_BAR), TOP_CENTRE);
        int centreBottom = downs[downs.length - 1] + TOP_CENTRE[TOP_CENTRE.length - 1];
        int objectiveY = PinnedObjectiveLayout.y(corner.frameFar(centreBottom), 0);
        if (fold > 0) {
            // The folded hint's line shows only where it keeps over the least the bottom left takes (HudSlots.foldFits).
            int least = HudSlots.leastStackTop(HudSlots.bodyClusterBottom(height, pilot > 0, pilot == 2), (pilot > 0 ? BODY_PILOTING : BODY_FLYING)[0],
                    java.util.Arrays.stream(band).sum());
            Rect withFold = inGui("pinned objective", corner, PinnedObjectiveLayout.X, objectiveY, PinnedObjectiveLayout.WIDTH,
                    PinnedObjectiveLayout.HEIGHT + fold);
            if (!HudSlots.foldFits(withFold.y + withFold.height, least)) {
                fold = 0;
            }
        }
        rects.add(inGui("pinned objective", corner, PinnedObjectiveLayout.X, objectiveY, PinnedObjectiveLayout.WIDTH, PinnedObjectiveLayout.HEIGHT + fold));
        int hotbarX = width / 2 - HudSlots.HOTBAR_HALF;
        rects.add(new Rect("hotbar", hotbarX, height - HudSlots.HOTBAR_HEIGHT, HudSlots.HOTBAR_HALF * 2, HudSlots.HOTBAR_HEIGHT));
        rects.add(new Rect("experience bar", hotbarX, height - XP_TOP, HudSlots.HOTBAR_HALF * 2, XP_HEIGHT));

        int leftHeight = HudSlots.OVER_HOTBAR;
        int rightHeight = HudSlots.OVER_HOTBAR;
        int barWidth = HealthBarMath.width(maxHealth);
        int barHeight = HealthBarMath.height(maxHealth);
        int barTop = HealthBarMath.top(height, leftHeight, barHeight);
        rects.add(new Rect("health bar", hotbarX - 1, barTop - 1, barWidth + 2, barHeight + 2));
        int digits = String.valueOf(Math.round(maxHealth)).length();
        rects.add(new Rect("health numbers", hotbarX, barTop - HealthBarMath.NUMBERS_ABOVE, 2 * digits * GLYPH + GLYPH + 2 * SPACE, TEXT_HEIGHT));
        rightHeight = HudSlots.rightHeightOverHealth(rightHeight, leftHeight, barWidth, barHeight);
        leftHeight += HealthBarMath.taken(barHeight);
        // Vanilla's next row on the left, the armour, and on the right the energy cells in the food's place.
        rects.add(new Rect("armour", hotbarX, height - leftHeight, ICONS, TEXT_HEIGHT));
        leftHeight += HudPiece.ROW;
        rects.add(new Rect("energy cells", width / 2 + HudSlots.HOTBAR_HALF - HudSlots.ENERGY_WIDTH, height - rightHeight, HudSlots.ENERGY_WIDTH,
                TEXT_HEIGHT));
        rightHeight += HudPiece.ROW;

        int[] right = pilot > 0 ? PILOTING : RIGHT_OF_HOTBAR;
        int[] tops = HudSlots.up(height, right);
        int vesselLeft = addVessel(rects, width, height, right);
        int vesselTop = tops[tops.length - 1] - HudPlate.PAD;

        // The body's cluster at the bottom left (the UI redo), its plate a pad wider each side, from the screen's edge.
        int[] body = pilot > 0 ? BODY_PILOTING : BODY_FLYING;
        int bodyBottom = HudSlots.bodyClusterBottom(height, pilot > 0, pilot == 2);
        Rect objective = rects.get(0);
        int bandHeight = java.util.Arrays.stream(band).sum();
        int kept = HudSlots.bodyClusterKept(bodyBottom, HudSlots.bodyClusterCeiling(objective.y + objective.height, bandHeight), band.length > 0,
                body);
        int[] bodyTops = HudSlots.up(bodyBottom, body);
        int bodyRoom = HudSlots.leftOfHotbarRoom(width);
        for (int i = 0; i < kept; i++) {
            // The top piece's plate reaches a pad over it.
            int pad = i == kept - 1 ? HudPlate.PAD : 0;
            rects.add(new Rect("body's cluster " + i, HudSlots.EDGE, bodyTops[i] - pad, bodyRoom, body[i] + pad));
        }
        if (pilot == 0 && band.length == 0 && fold == 0) {
            assertEquals(body.length, kept, "the body's cluster leaves out its top pieces while flying at " + width + "x" + height);
        }
        // With nothing of the cluster kept, the band starts where the cluster would (HudSlots.warningBandBottom with no cluster).
        Integer bodyTop = kept > 0 ? bodyTops[kept - 1] - HudPlate.PAD : null;
        int bodyRight = HudSlots.EDGE + bodyRoom + HudPlate.PAD;
        if (band.length > 0) {
            // The warning band on its own plate over the cluster's, every row as wide as the room.
            int[] bandTops = HudSlots.up(HudSlots.warningBandBottom(bodyBottom, bodyTop), band);
            for (int i = 0; i < band.length; i++) {
                int pad = i == band.length - 1 ? HudPlate.PAD : 0;
                // The plate reaches a pad under the lowest row's last line of pixels (HudPlate.draw fills to that edge plus the pad, exclusive).
                int under = i == 0 ? HudPlate.PAD - 1 : 0;
                rects.add(new Rect("body's cluster's warning band " + i, HudSlots.EDGE - HudPlate.PAD, bandTops[i] - pad, bodyRoom + 2 * HudPlate.PAD,
                        band[i] + pad + under));
            }
            bodyTop = bandTops[band.length - 1] - HudPlate.PAD;
        }

        List<HudSlots.Below> below = new ArrayList<>();
        below.add(new HudSlots.Below(HudSlots.EDGE, bodyTop));
        below.add(HudSlots.overHotbarLeft(width, height, leftHeight));
        below.add(HudSlots.overHotbarRight(width, height, rightHeight));
        below.add(new HudSlots.Below(vesselLeft, vesselTop));
        if (pilot > 0) {
            boolean onShip = pilot == 2;
            int cx = HudSlots.attitudeX(width);
            int cy = HudSlots.attitudeY(height);
            int half = HudSlots.ATTITUDE_HALF;
            rects.add(new Rect("attitude box", cx - half - 1, cy - half - 1, 2 * half + 2, 2 * half + 2));
            int left = cx - half - 1;
            if (onShip) {
                int rowX = PilotHudLayer.rowX(cx, TILT_ROW);
                int rowsTop = HudSlots.attitudeTop(height, true);
                rects.add(new Rect("attitude rows", rowX, rowsTop, TILT_ROW, HudSlots.ATTITUDE_ROWS * HudPiece.ROW - 1));
                left = Math.min(left, rowX);
                // Docking mode's block under the crosshair, at its widest.
                int dockingWidth = DockingLayer.room(width, height, TILT_ROW);
                rects.add(new Rect("docking block", width / 2 - dockingWidth / 2, DockingLayer.top(height), dockingWidth,
                        DockingLayer.ROWS * HudPiece.ROW - 1));
            }
            below.add(new HudSlots.Below(left, HudSlots.attitudeTop(height, onShip)));
        }
        int chatRight = HudSlots.chatRight(0, CHAT_WIDTH, 1.0);
        int chatBottom = HudSlots.chatBottom(chatRight, height, below);
        rects.add(new Rect("chat", 0, chatBottom - CHAT_LINE, Math.min(width, chatRight), CHAT_LINE));

        // A long action bar line (ActionBarClearance), wrapped between what stands beside it: at its worst, every row as wide as the room.
        int centreY = HudSlots.actionBarCentreY(height, leftHeight, rightHeight);
        int barBottom = HudSlots.actionBarBottom(centreY);
        int clearLeft = pilot > 0 && HudSlots.attitudeTop(height, pilot == 2) < barBottom
                ? PilotHudLayer.attitudeRight(HudSlots.attitudeX(width), pilot == 2 ? TILT_ROW : 0) : Integer.MIN_VALUE / 2;
        if (bodyTop < barBottom) {
            clearLeft = Math.max(clearLeft, bodyRight);
        }
        int clearRight = vesselTop < barBottom ? vesselLeft : Integer.MAX_VALUE / 2;
        int room = ActionBarClearance.room(width, clearLeft, clearRight);
        int ceiling = pilot == 2 ? DockingLayer.bottom(height) : Integer.MIN_VALUE / 2;
        int rows = ACTION_BAR_LINE <= room ? 1 : HudSlots.actionBarRows(centreY, ceiling);
        int lastY = centreY - HudSlots.ACTION_BAR_TEXT_UP;
        if (pilot == 2 && ActionBarClearance.meetsDocking(centreY, height)) {
            // Vanilla's place is under the docking block's last rows: the line goes over the crosshair, between what stands beside it there.
            lastY = ActionBarClearance.overCentreLastY(height);
            int overBottom = lastY + TEXT_HEIGHT + HudSlots.ACTION_BAR_PAD;
            int overLeft = HudSlots.attitudeTop(height, true) < overBottom
                    ? PilotHudLayer.attitudeRight(HudSlots.attitudeX(width), TILT_ROW) : Integer.MIN_VALUE / 2;
            if (bodyTop < overBottom) {
                overLeft = Math.max(overLeft, bodyRight);
            }
            int overRight = vesselTop < overBottom ? vesselLeft : Integer.MAX_VALUE / 2;
            room = ActionBarClearance.room(width, overLeft, overRight);
            rows = ACTION_BAR_LINE <= room ? 1 : HudSlots.ACTION_BAR_ROWS;
            rects.add(new Rect("crosshair", width / 2 - 7, height / 2 - 7, 15, 15));
        }
        int rowWidth = Math.min(ACTION_BAR_LINE, room);
        int pad = HudSlots.ACTION_BAR_PAD;
        rects.add(new Rect(rows == 1 ? "action bar's one row" : "action bar", width / 2 - rowWidth / 2 - pad, lastY - (rows - 1) * HudSlots.ACTION_BAR_PITCH - pad, rowWidth + 2 * pad,
                (rows - 1) * HudSlots.ACTION_BAR_PITCH + TEXT_HEIGHT + 2 * pad));

        String at = " at " + width + "x" + height + " with " + Math.round(maxHealth) + " health"
                + (pilot == 0 ? "" : pilot == 1 ? ", at a Helm off a ship" : ", at a Helm on a ship")
                + (corner.none() ? "" : ", the top left drawn at " + corner.drawn() + " for GUI " + corner.gui());
        for (int i = 0; i < rects.size(); i++) {
            Rect rect = rects.get(i);
            assertTrue(rect.x >= 0 && rect.y >= 0 && rect.x + rect.width <= width && rect.y + rect.height <= height, rect.name + " is off the screen" + at);
            for (int j = i + 1; j < rects.size(); j++) {
                // The pinned objective is here for the body's cluster growing up to it; the rest of the top left is checked above.
                boolean objectiveAndOther = (rect.name.equals("pinned objective") || rects.get(j).name.equals("pinned objective"))
                        && !rect.name.startsWith("body's cluster") && !rects.get(j).name.startsWith("body's cluster");
                if (rect.meets(rects.get(j)) && !chatOverTheCentre(rect, rects.get(j)) && !objectiveAndOther) {
                    fail(rect + " overlaps " + rects.get(j) + at);
                }
            }
        }
        return fold;
    }

    @Test
    void theFallAlertStandsOverTheActionBarTheItemNameAndTheStacks() {
        for (int height : new int[] {240, 241, 360, 540}) {
            for (int stacks = 39; stacks <= 140; stacks++) {
                int top = HudSlots.fallingTop(height, stacks);
                // Its plate's lowest row, the font's 9 rows and the plate's pad under them.
                int plateBottom = top + HudSlots.FALLING_LINE - 1 + HudPlate.PAD;
                int actionBar = height - Math.max(stacks + 9, 68);
                int itemName = height - Math.max(stacks, 59);
                String at = height + " tall over stacks " + stacks;
                assertTrue(plateBottom < actionBar - HudSlots.ACTION_BAR_REACH, "the alert meets the action bar's backdrop, " + at);
                assertTrue(plateBottom < itemName, "the alert meets the item's name, " + at);
                assertTrue(plateBottom < height - stacks, "the alert meets the stacks over the hotbar, " + at);
                assertTrue(top - HudPlate.PAD >= 0, "the alert leaves the screen, " + at);
            }
        }
        assertEquals(240 - 68 - 18, HudSlots.fallingTop(240, 49), "over plain health and energy: 18 px over the action bar's centre");
    }
}
