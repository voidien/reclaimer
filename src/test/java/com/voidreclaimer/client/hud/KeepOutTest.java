package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class KeepOutTest {
    /** The dust meter at the top left: 0 to 90 across, 0 to 44 down. */
    private static final int[] METER = {0, 0, 90, 44};
    /** The pinned objective under it. */
    private static final int[] OBJECTIVE = {0, 46, 104, 74};

    @Test
    void aMarkOnTheMeterMovesUnderIt() {
        assertEquals(45, KeepOut.below(2, 10, 9, 9, List.of(METER), 1));
    }

    @Test
    void aMarkClearOfEveryPieceStays() {
        assertEquals(10, KeepOut.below(200, 10, 9, 9, List.of(METER, OBJECTIVE), 1), "right of the meter");
        assertEquals(44, KeepOut.below(2, 44, 9, 9, List.of(METER), 1), "just under it: the far edge is outside");
        assertEquals(10, KeepOut.below(90, 10, 9, 9, List.of(METER), 1), "just right of it");
    }

    @Test
    void movingPastOnePieceCanLandOnTheNextAndMovesOnAgain() {
        assertEquals(75, KeepOut.below(2, 10, 9, 9, List.of(METER, OBJECTIVE), 1));
        assertEquals(75, KeepOut.below(2, 10, 9, 9, List.of(OBJECTIVE, METER), 1), "in either order");
    }

    @Test
    void aWideLabelBesideTheMeterStillMovesUnderIt() {
        // A label centred on a mark just right of the meter reaches back over the meter's amounts.
        assertEquals(45, KeepOut.below(60, 20, 70, 9, List.of(METER), 1));
    }

    /** The signal corner at the top right of a 427 wide screen. */
    private static final int[] SIGNAL = {367, 0, 427, 40};

    @Test
    void aWideBoxAtTheTopSlidesRightOfTheObjectiveWhereItFits() {
        // Jade's box for the Steam Turbine at GUI 427: 200 wide, centred, reaching the objective.
        assertEquals(106, KeepOut.aside(80, 50, 200, 40, List.of(METER, OBJECTIVE, SIGNAL), 427, 2));
        assertEquals(80, KeepOut.aside(80, 80, 200, 40, List.of(METER, OBJECTIVE, SIGNAL), 427, 2), "under them all: stays");
    }

    @Test
    void aBoxThatWouldNotFitBesideStaysForBelowToMove() {
        assertEquals(20, KeepOut.aside(20, 30, 300, 40, List.of(METER, OBJECTIVE, SIGNAL), 427, 2), "slid, it would reach the signal corner");
        assertEquals(20, KeepOut.aside(20, 50, 330, 40, List.of(OBJECTIVE), 427, 2), "slid, it would leave the screen");
        assertEquals(0, KeepOut.aside(0, 10, 427, 20, List.of(METER, SIGNAL), 427, 2), "pieces on both halves");
    }

    @Test
    void aBoxTouchingTheRightCornerSlidesLeft() {
        assertEquals(165, KeepOut.aside(250, 10, 200, 20, List.of(SIGNAL), 427, 2));
    }

    /** One of our toasts at the top right of a 427 wide screen. */
    private static final int[] TOAST = {248, 0, 427, 40};

    @Test
    void aBoxGoesBesideAToastWhereItFitsAndNeverDownForIt() {
        // Jade's "Scaffold" box at the top centre, its right end under the toast: it slides left of it and stays at the top.
        assertArrayEquals(new int[] {146, 0}, KeepOut.place(164, 0, 100, 25, List.of(METER, OBJECTIVE), TOAST, 427, 2));
        // The Backup Core's wider box can't fit between the meter and the toast. Under the toast it would go on down over the middle of
        // the screen, so it stays at the top and the toast covers its end for its ten seconds.
        assertArrayEquals(new int[] {125, 0}, KeepOut.place(125, 0, 176, 46, List.of(METER, OBJECTIVE), TOAST, 427, 2));
        // With no toast, as aside and then below.
        assertArrayEquals(new int[] {106, 50}, KeepOut.place(80, 50, 200, 40, List.of(METER, OBJECTIVE, SIGNAL), null, 427, 2));
    }

    private static int label(int x, int y, int w, boolean up, List<int[]> labels, List<int[]> pieces) {
        return KeepOut.label(x, y, w, up, labels, pieces, 10, 9);
    }

    @Test
    void aLabelStepsClearOfTheLabelsPlacedBeforeIt() {
        List<int[]> wreck = List.of(new int[] {2, 100, 70});
        assertEquals(110, label(2, 100, 80, false, wreck, List.of()), "a station's label on a wreck's goes a line down");
        assertEquals(90, label(2, 104, 80, true, wreck, List.of()), "and a line up for a mark in the lower half");
        assertEquals(100, label(72, 100, 80, false, wreck, List.of()), "beside it, it stays");
        assertEquals(110, label(2, 110, 80, false, wreck, List.of()), "a line away, it stays");
    }

    @Test
    void aLabelGoesPastAWholeStackOfLabels() {
        // Shell, Wreck and a station far off the same way: the third goes past both, in whatever order they were placed.
        List<int[]> two = List.of(new int[] {2, 110, 70}, new int[] {2, 100, 70});
        assertEquals(120, label(2, 100, 90, false, two, List.of()));
        assertEquals(90, label(2, 110, 90, true, List.of(new int[] {2, 100, 70}, new int[] {2, 110, 70}), List.of()));
    }

    @Test
    void aLabelMovedDownByATopPieceGoesOnDownPastLabels() {
        // Going up it meets a label, then the meter over that: the meter sends it down, and it must not come back up onto the label.
        List<int[]> taken = List.of(new int[] {2, 50, 70});
        int y = label(2, 55, 70, true, taken, List.of(METER));
        assertEquals(60, y, "under the label that is under the meter");
        assertEquals(45, label(2, 10, 70, false, List.of(), List.of(METER)), "with no labels it is the plain keep-out");
    }

    @Test
    void aLabelsOnlyBoxMovesLabelsAndLeavesMarksAlone() {
        int[] meter = {0, 0, 80, 40};
        int[] jade = {100, 0, 220, 60};
        List<KeepOut.Claim> claims = List.of(new KeepOut.Claim(meter, 1000, false), new KeepOut.Claim(jade, 1000, true),
                new KeepOut.Claim(new int[] {0, 100, 50, 150}, 800, true));
        List<int[]> forMarks = KeepOut.fresh(claims, 1100, 150, false);
        List<int[]> forLabels = KeepOut.fresh(claims, 1100, 150, true);
        assertEquals(1, forMarks.size(), "a mark keeps out of the meter only");
        assertEquals(2, forLabels.size(), "a label keeps out of Jade's box too, and of nothing that stopped drawing");
        assertEquals(20, KeepOut.below(150, 20, 9, 9, forMarks, 1), "a mark over Jade's box stays on its target");
        assertEquals(61, KeepOut.label(150, 20, 60, true, List.of(), forLabels, 10, 9), "its label goes under the box");
    }

    @Test
    void aLabelStepsPastAnotherMarksDot() {
        // Two ores at one rock in a 240 high GUI, either side of the middle line: Quartz's dot at 200, 116 and Zinc's at 200, 124.
        int[] quartz = {200, 116};
        int[] zinc = {200, 124};
        assertEquals(104, KeepOut.label(152, 112, 96, true, List.of(), List.of(quartz), List.of(), 10, 9), "over the dot it would have covered");
        assertEquals(129, KeepOut.label(152, 121, 96, false, List.of(), List.of(zinc), List.of(), 10, 9), "and under one when it steps down");
        assertEquals(112, KeepOut.label(152, 112, 96, true, List.of(), List.of(new int[] {252, 116}), List.of(), 10, 9), "a dot beside the text moves nothing");
        assertEquals(121, KeepOut.label(152, 121, 96, false, List.of(), List.of(new int[] {210, 116}), List.of(), 10, 9),
                "nor one level with the label's own mark, under it");
        assertEquals(104, KeepOut.label(152, 104, 96, true, List.of(), List.of(new int[] {210, 116}), List.of(), 10, 9), "or over it");
    }

    @Test
    void aLabelSentBackDownStepsPastItsOwnMark() {
        // Copper's mark at 200, 130 under Zinc's at 200, 123. Where its label starts, over or under its own mark, nothing moves.
        List<int[]> dots = List.of(new int[] {200, 123}, new int[] {200, 130});
        assertEquals(135, KeepOut.label(152, 130 + KeepOut.LABEL_BELOW, 96, false, List.of(), dots, List.of(), 10, 9));
        assertEquals(118, KeepOut.label(152, 130 - KeepOut.LABEL_ABOVE, 96, true, List.of(), List.of(dots.get(1)), List.of(), 10, 9));
        // Going up it met the pinned objective, which sent it down again to 121: past Zinc's mark, and then past its own, not onto it.
        assertEquals(135, KeepOut.label(152, 121, 96, false, List.of(), dots, List.of(), 10, 9));
        // The whole way: up past Zinc's mark into a piece whose box ends at 115, and down again past both marks to under its own.
        assertEquals(135, KeepOut.label(152, 130 - KeepOut.LABEL_ABOVE, 96, true, List.of(), dots, List.of(new int[] {0, 60, 170, 115}), 10, 9));
        assertEquals(111, KeepOut.label(152, 130 - KeepOut.LABEL_ABOVE, 96, true, List.of(), dots, List.of(), 10, 9), "with no piece there it stays over Zinc's");
        // A label whose top is on a mark's lower rows is on the mark as much as one over its upper rows.
        assertEquals(128, KeepOut.label(152, 126, 96, false, List.of(), List.of(dots.get(0)), List.of(), 10, 9));
    }

    @Test
    void twoMarksCloseTogetherSendTheirLabelsTheSameWay() {
        assertTrue(KeepOut.labelOver(200, 124, 240, 52, List.of()), "the lower half: over the mark");
        assertFalse(KeepOut.labelOver(200, 116, 240, 52, List.of()), "the upper half: under it");
        List<int[]> zincPlaced = List.of(new int[] {200, 124, 1});
        assertTrue(KeepOut.labelOver(200, 116, 240, 52, zincPlaced), "as the mark placed just under it");
        assertFalse(KeepOut.labelOver(200, 100, 240, 52, zincPlaced), "too far over it for their labels to meet");
        assertFalse(KeepOut.labelOver(260, 116, 240, 52, zincPlaced), "too far beside it");
        // The pair as the Ore Prospector places it, Zinc first: both labels over both dots, and neither label's nine rows on a dot's seven.
        int[][] dots = {{200, 124}, {200, 116}};
        int zinc = KeepOut.label(152, 124 - KeepOut.LABEL_ABOVE, 96, true, List.of(), List.of(dots[1]), List.of(), 10, 9);
        boolean over = KeepOut.labelOver(200, 116, 240, 51 + KeepOut.DOT, zincPlaced);
        int quartz = KeepOut.label(149, 116 + (over ? -KeepOut.LABEL_ABOVE : KeepOut.LABEL_BELOW), 102, over, List.of(new int[] {152, zinc, 96}),
                List.of(dots[0]), List.of(), 10, 9);
        assertEquals(104, zinc);
        assertEquals(94, quartz);
        for (int label : new int[] {zinc, quartz}) {
            for (int[] dot : dots) {
                assertFalse(label <= dot[1] + 3 && dot[1] - 3 <= label + 8, "a label at " + label + " covers the dot at " + dot[1]);
            }
        }
    }

    @Test
    void noLabelOfALayerTouchesAMarkOfItALabelOrAPiece() {
        // Clusters of two to six marks anywhere on two sizes of screen, under the top pieces, placed as the Ore Prospector places them.
        java.util.Random random = new java.util.Random(20261123);
        List<int[]> pieces = List.of(METER, OBJECTIVE, SIGNAL);
        for (int round = 0; round < 20000; round++) {
            int screenWidth = round % 2 == 0 ? 427 : 320;
            int screenHeight = 240;
            int count = 2 + random.nextInt(5);
            int spread = 4 + random.nextInt(30);
            int cx = 24 + random.nextInt(screenWidth - 48);
            int cy = 24 + random.nextInt(screenHeight - 96);
            List<int[]> dots = new java.util.ArrayList<>();
            int[] widths = new int[count];
            for (int i = 0; i < count; i++) {
                int x = Math.max(24, Math.min(screenWidth - 24, cx + random.nextInt(2 * spread + 1) - spread));
                int y = Math.max(24, Math.min(screenHeight - 72, cy + random.nextInt(2 * spread + 1) - spread));
                // A mark slides down out of a top piece, as HudKeepOut.clear does.
                dots.add(new int[] {x, KeepOut.below(x - 4, y - 4, 9, 9, pieces, 1) + 4});
                widths[i] = i == count - 1 && random.nextBoolean() ? 0 : 60 + random.nextInt(60);
            }
            List<int[]> taken = new java.util.ArrayList<>();
            int[][] labels = KeepOut.labels(dots, widths, screenWidth, screenHeight, taken, pieces, 10, 9);
            String layout = "round " + round + ": dots " + dots.stream().map(java.util.Arrays::toString).toList() + ", widths " + java.util.Arrays.toString(widths)
                    + ", labels " + java.util.Arrays.deepToString(labels);
            for (int i = 0; i < count; i++) {
                if (widths[i] == 0) {
                    assertEquals(null, labels[i], layout);
                    continue;
                }
                int x = labels[i][0];
                int y = labels[i][1];
                for (int[] dot : dots) {
                    assertFalse(x <= dot[0] + 3 && dot[0] - 3 <= x + widths[i] - 1 && y <= dot[1] + 3 && dot[1] - 3 <= y + 8, "label " + i + " is on a mark. " + layout);
                }
                for (int j = 0; j < i; j++) {
                    if (widths[j] > 0) {
                        assertFalse(x < labels[j][0] + widths[j] && labels[j][0] < x + widths[i] && Math.abs(y - labels[j][1]) < 9,
                                "labels " + j + " and " + i + " overlap. " + layout);
                    }
                }
                assertEquals(y, KeepOut.below(x, y, widths[i], 9, pieces, 1), "label " + i + " is in a top piece. " + layout);
            }
        }
    }

    @Test
    void noLabelOfAFrameTouchesAnyLayersMarkALabelOrAPiece() {
        // A frame's marks as MarkLabels hands them over: every layer's together, some with no label (rocks), some spread over the screen and
        // some crowded on one stretch of an edge, where marks far off in one direction all land; short labels and long ones.
        java.util.Random random = new java.util.Random(20261124);
        List<int[]> pieces = List.of(METER, OBJECTIVE, SIGNAL);
        for (int round = 0; round < 20000; round++) {
            int screenWidth = round % 2 == 0 ? 427 : 320;
            int screenHeight = 240;
            int count = 2 + random.nextInt(9);
            boolean left = random.nextBoolean();
            int edgeY = 40 + random.nextInt(screenHeight - 130);
            List<int[]> dots = new java.util.ArrayList<>();
            int[] widths = new int[count];
            for (int i = 0; i < count; i++) {
                int x;
                int y;
                if (random.nextInt(3) == 0) {
                    x = left ? 24 : screenWidth - 24;
                    y = Math.max(24, Math.min(screenHeight - 72, edgeY + random.nextInt(41) - 20));
                } else {
                    x = 24 + random.nextInt(screenWidth - 47);
                    y = 24 + random.nextInt(screenHeight - 95);
                }
                dots.add(new int[] {x, KeepOut.below(x - 4, y - 4, 9, 9, pieces, 1) + 4});
                widths[i] = random.nextInt(4) == 0 ? 0 : 30 + random.nextInt(110);
            }
            List<int[]> taken = new java.util.ArrayList<>();
            int[][] labels = KeepOut.labels(dots, widths, screenWidth, screenHeight, taken, pieces, 10, 9);
            String layout = "round " + round + ": dots " + dots.stream().map(java.util.Arrays::toString).toList() + ", widths " + java.util.Arrays.toString(widths)
                    + ", labels " + java.util.Arrays.deepToString(labels);
            for (int i = 0; i < count; i++) {
                if (widths[i] == 0) {
                    assertEquals(null, labels[i], layout);
                    continue;
                }
                int x = labels[i][0];
                int y = labels[i][1];
                assertTrue(x >= 2 && x + widths[i] <= screenWidth - 2, "label " + i + " leaves the screen. " + layout);
                for (int[] dot : dots) {
                    assertFalse(x <= dot[0] + 3 && dot[0] - 3 <= x + widths[i] - 1 && y <= dot[1] + 3 && dot[1] - 3 <= y + 8, "label " + i + " is on a mark. " + layout);
                }
                for (int j = 0; j < i; j++) {
                    if (widths[j] > 0) {
                        assertFalse(x < labels[j][0] + widths[j] && labels[j][0] < x + widths[i] && Math.abs(y - labels[j][1]) < 9,
                                "labels " + j + " and " + i + " overlap. " + layout);
                    }
                }
                assertEquals(y, KeepOut.below(x, y, widths[i], 9, pieces, 1), "label " + i + " is in a top piece. " + layout);
            }
        }
    }

    /** Three marks on one spot (known issue L186): the first stays, the next two stand beside it, one each side, none touching. */
    @Test
    void threeMarksOnOneSpotStandSideBySide() {
        List<int[]> placed = new java.util.ArrayList<>();
        int[] xs = new int[3];
        for (int i = 0; i < 3; i++) {
            xs[i] = KeepOut.apart(200, 100, placed, 427);
            placed.add(new int[] {xs[i], 100});
        }
        assertArrayEquals(new int[] {200, 200 + KeepOut.MARK_APART, 200 - KeepOut.MARK_APART}, xs);
    }

    /** A mark that touches none stays where it is, and one at the screen's right edge goes left, not off the screen. */
    @Test
    void aFreeMarkStaysAndOneAtTheEdgeGoesInward() {
        assertEquals(50, KeepOut.apart(50, 60, List.of(new int[] {50 + KeepOut.MARK_APART, 60}, new int[] {50, 60 + KeepOut.MARK_APART}), 427));
        assertEquals(423 - KeepOut.MARK_APART, KeepOut.apart(423, 60, List.of(new int[] {423, 60}), 427));
    }

    /**
     * Seeded, many crowded frames: every mark placed keeps {@code MARK_APART} from every mark before it in at least one axis, and stays on
     * the screen, wherever the marks were and however many fall on one spot.
     */
    @Test
    void crowdedMarksNeverTouchAndStayOnTheScreen() {
        java.util.Random random = new java.util.Random(1128L);
        for (int frame = 0; frame < 5_000; frame++) {
            int width = 200 + random.nextInt(400);
            List<int[]> placed = new java.util.ArrayList<>();
            // Eight marks stretch over 137 px at most, so a row of 200 always has a free spot.
            int count = 1 + random.nextInt(8);
            for (int i = 0; i < count; i++) {
                int x = KeepOut.DOT + random.nextInt(random.nextBoolean() ? 20 : width - 2 * KeepOut.DOT);
                int y = 40 + random.nextInt(random.nextBoolean() ? 6 : 200);
                int at = KeepOut.apart(x, y, placed, width);
                assertTrue(at >= KeepOut.DOT && at <= width - KeepOut.DOT, "frame " + frame + ": mark " + i + " left the screen at " + at);
                for (int[] mark : placed) {
                    assertFalse(Math.abs(mark[0] - at) < KeepOut.MARK_APART && Math.abs(mark[1] - y) < KeepOut.MARK_APART,
                            "frame " + frame + ": mark " + i + " at " + at + "," + y + " touches one at " + mark[0] + "," + mark[1]);
                }
                placed.add(new int[] {at, y});
            }
        }
    }

    /**
     * Known issue L188: in a crowded middle a label sent over its mark, with four labels stacked there, goes under it instead of five lines
     * up; with one label in the way it steps a line up as before.
     */
    @Test
    void aLabelInACrowdGoesTheNearerWayToItsMark() {
        List<int[]> four = new java.util.ArrayList<>(List.of(new int[] {180, 138, 60}, new int[] {180, 128, 60}, new int[] {180, 118, 60},
                new int[] {180, 108, 60}));
        int[][] crowded = KeepOut.labels(List.of(new int[] {200, 150}), new int[] {40}, 427, 240, four, List.of(), 10, 9);
        assertEquals(150 + KeepOut.LABEL_BELOW, crowded[0][1], "the label climbed past the crowd instead of going under its mark");
        List<int[]> one = new java.util.ArrayList<>(List.of(new int[] {180, 138, 60}));
        int[][] stacked = KeepOut.labels(List.of(new int[] {200, 150}), new int[] {40}, 427, 240, one, List.of(), 10, 9);
        assertEquals(128, stacked[0][1], "one label in the way: a line up, the way it was sent");
    }

    /**
     * A mark under a cluster's plate on the screen's foot goes up over it and stays on the screen, at every size and place along the plate,
     * while a mark under a top piece still goes down past it (known issue of the vessel cluster, 2026-12-11: both went down, off the screen).
     */
    @Test
    void aMarkUnderAFootPlateGoesUpOverItAndStaysOnTheScreen() {
        java.util.Random random = new java.util.Random(1211L);
        for (int i = 0; i < 2000; i++) {
            int width = 320 + random.nextInt(640);
            int height = 240 + random.nextInt(300);
            int plateTop = height - 20 - random.nextInt(60);
            int[] plate = {width - 60 - random.nextInt(60), plateTop, width, height};
            int[] meter = {0, 0, 80, 20 + random.nextInt(30)};
            List<int[]> pieces = List.of(meter, plate);
            int x = plate[0] + random.nextInt(plate[2] - plate[0]) - 4;
            int y = plate[1] + random.nextInt(plate[3] - plate[1]) - 4;
            int top = KeepOut.clear(x, y, 9, 9, pieces, height, 1);
            String at = " at " + x + "," + y + " on " + width + "x" + height;
            assertTrue(top + 9 <= plate[1], "over the plate" + at);
            assertTrue(top >= 0 && top + 9 <= height, "on the screen" + at);
            int mx = random.nextInt(70);
            assertEquals(meter[3] + 1, KeepOut.clear(mx, 5, 9, 9, pieces, height, 1), "under the meter, down past it" + at);
        }
    }

    /** A mark's label that would lie on a foot plate steps up over it, and one clear of it stays where it starts. */
    @Test
    void aLabelOnAFootPlateStepsUpOverIt() {
        int[] plate = {200, 300, 320, 360};
        int y = KeepOut.label(230, 310, 40, false, new java.util.ArrayList<>(), List.of(), List.of(plate), 10, 9, 360);
        assertTrue(y + 9 <= 300, "over the plate: " + y);
        assertEquals(100, KeepOut.label(230, 100, 40, false, new java.util.ArrayList<>(), List.of(), List.of(plate), 10, 9, 360), "clear of it");
    }

    /**
     * Marks crowded at the screen's top edge (known issue mark-labels-top-edge: two wreck labels and an ore label on one spot in a
     * geode's cavern): every label stays on the screen, clear of the others, the marks and the top pieces.
     */
    @Test
    void labelsOfMarksCrowdedAtTheTopEdgeStayOnTheScreenAndApart() {
        java.util.Random random = new java.util.Random(20261212);
        int[] centre = {150, 0, 277, 22};
        for (int round = 0; round < 20000; round++) {
            int screenWidth = round % 2 == 0 ? 427 : 320;
            int screenHeight = 240;
            List<int[]> pieces = random.nextBoolean() ? List.of(METER, OBJECTIVE, SIGNAL) : List.of(METER, OBJECTIVE, SIGNAL, centre);
            int count = 2 + random.nextInt(7);
            int cx = 24 + random.nextInt(screenWidth - 48);
            List<int[]> dots = new java.util.ArrayList<>();
            int[] widths = new int[count];
            for (int i = 0; i < count; i++) {
                int x = Math.max(4, Math.min(screenWidth - 4, cx + random.nextInt(61) - 30));
                int y = 4 + random.nextInt(random.nextBoolean() ? 3 : 30);
                dots.add(new int[] {x, KeepOut.below(x - 4, y - 4, 9, 9, pieces, 1) + 4});
                widths[i] = random.nextInt(5) == 0 ? 0 : 30 + random.nextInt(90);
            }
            List<int[]> taken = new java.util.ArrayList<>();
            int[][] labels = KeepOut.labels(dots, widths, screenWidth, screenHeight, taken, pieces, 10, 9);
            String layout = "round " + round + ": dots " + dots.stream().map(java.util.Arrays::toString).toList() + ", widths " + java.util.Arrays.toString(widths)
                    + ", pieces " + pieces.size() + ", labels " + java.util.Arrays.deepToString(labels);
            for (int i = 0; i < count; i++) {
                if (widths[i] == 0) {
                    continue;
                }
                int x = labels[i][0];
                int y = labels[i][1];
                assertTrue(y >= 0 && y + 9 <= screenHeight, "label " + i + " leaves the screen. " + layout);
                for (int[] dot : dots) {
                    assertFalse(x <= dot[0] + 3 && dot[0] - 3 <= x + widths[i] - 1 && y <= dot[1] + 3 && dot[1] - 3 <= y + 8, "label " + i + " is on a mark. " + layout);
                }
                for (int j = 0; j < i; j++) {
                    if (widths[j] > 0) {
                        assertFalse(x < labels[j][0] + widths[j] && labels[j][0] < x + widths[i] && Math.abs(y - labels[j][1]) < 9,
                                "labels " + j + " and " + i + " overlap. " + layout);
                    }
                }
                assertEquals(y, KeepOut.below(x, y, widths[i], 9, pieces, 1), "label " + i + " is in a top piece. " + layout);
            }
        }
    }
}
