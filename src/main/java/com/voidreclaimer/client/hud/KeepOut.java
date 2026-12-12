package com.voidreclaimer.client.hud;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * Keeps a box out of the HUD's top pieces (docs/design/ui.md, "HUD slots"): the dust meter, the pinned objective, the top centre's lines
 * and the signal corner. They all hang from the top of the screen, so a box that touches one moves straight down, past it. The clusters'
 * plates stand on the screen's foot (the UI redo), so a mark or label that touches one moves up over it instead ({@link #clear}). Pure;
 * the pieces' boxes this frame are {@link HudKeepOut}'s.
 */
final class KeepOut {
    private KeepOut() {}

    /** A piece's box as it drew at {@code at} (ms). {@code labelsOnly}: marks stay put under it and only their labels move, as for Jade's box. */
    record Claim(int[] rect, long at, boolean labelsOnly) {}

    /** The boxes claimed within {@code freshMs} of {@code now}: the pieces every mark keeps out of, and with {@code forLabels} the labels-only ones too. */
    static List<int[]> fresh(Iterable<Claim> claims, long now, long freshMs, boolean forLabels) {
        List<int[]> out = new ArrayList<>();
        for (Claim claim : claims) {
            if (now - claim.at() <= freshMs && (forLabels || !claim.labelsOnly())) {
                out.add(claim.rect());
            }
        }
        return out;
    }

    /**
     * The top for a box {@code w} by {@code h} at {@code x, y} so that it touches none of {@code rects} (each {@code {x1, y1, x2, y2}}, the
     * far edges outside): {@code y} if it touches none, else {@code gap} under the lowest one it was moved past.
     */
    static int below(int x, int y, int w, int h, List<int[]> rects, int gap) {
        // Moving past one box can land on another under it: go round until nothing moves, at most once per box.
        for (int round = 0; round <= rects.size(); round++) {
            boolean moved = false;
            for (int[] rect : rects) {
                if (touches(x, y, w, h, rect)) {
                    y = rect[3] + gap;
                    moved = true;
                }
            }
            if (!moved) {
                break;
            }
        }
        return y;
    }

    /**
     * The top for a box {@code w} by {@code h} at {@code x, y} so that it touches none of {@code rects}, moving up: {@code y} if it touches
     * none, else {@code gap} over the highest one it was moved past. For the pieces that stand on the screen's foot, the clusters' plates.
     */
    static int above(int x, int y, int w, int h, List<int[]> rects, int gap) {
        for (int round = 0; round <= rects.size(); round++) {
            boolean moved = false;
            for (int[] rect : rects) {
                if (touches(x, y, w, h, rect)) {
                    y = rect[1] - gap - h;
                    moved = true;
                }
            }
            if (!moved) {
                break;
            }
        }
        return y;
    }

    /** Whether {@code rect} stands on the screen's foot rather than hanging from its top: its middle in the lower half of a screen {@code screenHeight} high. */
    static boolean onFoot(int[] rect, int screenHeight) {
        return (long) rect[1] + rect[3] > screenHeight;
    }

    /** The {@code rects} on the screen's foot ({@code foot}) or hanging from its top (not {@code foot}). */
    static List<int[]> part(List<int[]> rects, int screenHeight, boolean foot) {
        List<int[]> out = new ArrayList<>();
        for (int[] rect : rects) {
            if (onFoot(rect, screenHeight) == foot) {
                out.add(rect);
            }
        }
        return out;
    }

    /**
     * The top for a mark's box {@code w} by {@code h} at {@code x, y} clear of {@code rects} on a screen {@code screenHeight} high: down past
     * the pieces hanging from the top ({@link #below}), then up past those standing on the foot ({@link #above}), so a mark under the
     * body's or the vessel's cluster at the bottom stays on the screen, over the plate, rather than going down off it (known issue of the
     * vessel cluster, 2026-12-11).
     */
    static int clear(int x, int y, int w, int h, List<int[]> rects, int screenHeight, int gap) {
        int down = below(x, y, w, h, part(rects, screenHeight, false), gap);
        return above(x, down, w, h, part(rects, screenHeight, true), gap);
    }

    /**
     * The left edge for a box {@code w} by {@code h} at {@code x, y} slid sideways clear of the corner pieces it touches, on a screen
     * {@code screenWidth} wide: right of those on the screen's left half, left of those on its right half, {@code gap} clear. {@code x}
     * as it was when it touches none, when it touches pieces on both halves, or when the slid box would leave the screen or touch another
     * piece: then {@link #below} moves it down instead. Jade's box at the top centre, too wide to fit beside the pinned objective, went
     * under it to the middle of the screen, over the crosshair and the goggles' box (2026-11-21); beside it, it stays at the top.
     */
    static int aside(int x, int y, int w, int h, List<int[]> rects, int screenWidth, int gap) {
        int right = Integer.MIN_VALUE;
        int left = Integer.MAX_VALUE;
        for (int[] rect : rects) {
            if (touches(x, y, w, h, rect)) {
                if (rect[0] + rect[2] < screenWidth) {
                    right = Math.max(right, rect[2] + gap);
                } else {
                    left = Math.min(left, rect[0] - gap - w);
                }
            }
        }
        if (right == Integer.MIN_VALUE && left == Integer.MAX_VALUE) {
            return x;
        }
        if (right != Integer.MIN_VALUE && left != Integer.MAX_VALUE) {
            return x;
        }
        int slid = right != Integer.MIN_VALUE ? right : left;
        if (slid < 0 || slid + w > screenWidth) {
            return x;
        }
        for (int[] rect : rects) {
            if (touches(slid, y, w, h, rect)) {
                return x;
            }
        }
        return slid;
    }

    /**
     * Where a box {@code w} by {@code h} at {@code x, y} goes, as {@code {x, y}}: {@link #aside} and then {@link #below} of {@code pieces},
     * and clear of {@code sideOnly} too (null for none) where that takes it no further down. A box kept clear of our toasts goes beside
     * them; one too wide to fit beside them went on down past them and under the pinned objective, over the crosshair, so then it stays
     * where the pieces alone put it and the toast covers its end for the toast's ten seconds (2026-11-21).
     */
    static int[] place(int x, int y, int w, int h, List<int[]> pieces, @Nullable int[] sideOnly, int screenWidth, int gap) {
        int alongX = aside(x, y, w, h, pieces, screenWidth, gap);
        int[] alone = {alongX, below(alongX, y, w, h, pieces, gap)};
        if (sideOnly == null) {
            return alone;
        }
        List<int[]> all = new ArrayList<>(pieces);
        all.add(sideOnly);
        int clearX = aside(x, y, w, h, all, screenWidth, gap);
        int clearY = below(clearX, y, w, h, all, gap);
        return clearY <= alone[1] ? new int[] {clearX, clearY} : alone;
    }

    private static boolean touches(int x, int y, int w, int h, int[] rect) {
        return x < rect[2] && rect[0] < x + w && y < rect[3] && rect[1] < y + h;
    }

    /** Everything over the screen's top edge, as a top piece's box: a label kept out of it stays on the screen (known issue mark-labels-top-edge). */
    private static final int[] SCREEN_TOP = {Integer.MIN_VALUE / 2, Integer.MIN_VALUE / 2, Integer.MAX_VALUE / 2, 0};

    /** Half a mark's dot: the marker shapes are 7 px across, and a label keeps a pixel clear of one. */
    static final int DOT = 4;
    /** Where a label's top goes against its own mark: this far above its centre, or {@link #LABEL_BELOW} under it. */
    static final int LABEL_ABOVE = 12;
    static final int LABEL_BELOW = 5;
    /** Two marks no farther apart than this, up or down, can reach each other's dots with their labels: a label's 12 px and half a dot. */
    static final int LABEL_REACH = LABEL_ABOVE + DOT;

    /**
     * Whether the label of a mark at {@code x, y} goes over it: over it in the screen's lower half and under it otherwise, but the way of
     * a mark placed before it ({@code placed}, each {@code {x, y, 1 if over}}) that lies within {@code reachX} sideways and
     * {@link #LABEL_REACH} up or down. Two marks close together either side of the middle line each sent their label onto the other's
     * dot (2026-11-23, Zinc and Quartz at one rock); going the same way, the two labels stack clear of both dots.
     */
    static boolean labelOver(int x, int y, int screenHeight, int reachX, List<int[]> placed) {
        for (int[] mark : placed) {
            if (Math.abs(mark[0] - x) <= reachX && Math.abs(mark[1] - y) <= LABEL_REACH) {
                return mark[2] != 0;
            }
        }
        return y > screenHeight / 2;
    }

    /**
     * The top for a mark's label {@code w} wide at {@code x, y} so that it touches none of this frame's {@code labels} (each
     * {@code {x, y, width}}, a {@code line} apart at least) and none of {@code pieces} (as in {@link #below}). It steps a line at a time
     * away from the screen's edge: up when {@code up}, as for a mark in the lower half, else down. A top piece only ever moves it down,
     * and from then on it goes down past labels too, so the two can't push it to and fro.
     */
    static int label(int x, int y, int w, boolean up, List<int[]> labels, List<int[]> pieces, int line, int height) {
        return label(x, y, w, up, labels, List.of(), pieces, line, height);
    }

    /**
     * As {@link #label(int, int, int, boolean, List, List, int, int)}, and clear of {@code dots} too: the centres ({@code {x, y}}) of
     * the marks of the label's own layer, its own mark's among them. It steps past a dot the way it steps past a label, to where that
     * dot's own label would sit, so a label never covers a mark. Where a label starts, over or under its own mark, touches nothing; one
     * that a top piece sent back down comes past its own mark too (Copper's label under the pinned objective lay on Copper's mark, 2026-11-23).
     */
    static int label(int x, int y, int w, boolean up, List<int[]> labels, List<int[]> dots, List<int[]> pieces, int line, int height) {
        return label(x, y, w, up, labels, dots, pieces, line, height, Integer.MAX_VALUE);
    }

    /**
     * As {@link #label(int, int, int, boolean, List, List, List, int, int)} on a screen {@code screenHeight} high: a piece on the screen's
     * foot ({@link #onFoot}, a cluster's plate) moves the label up past it, and from then on it goes up, as a top piece sends it down.
     */
    static int label(int x, int y, int w, boolean up, List<int[]> labels, List<int[]> dots, List<int[]> pieces, int line, int height,
            int screenHeight) {
        List<int[]> top = new ArrayList<>(part(pieces, screenHeight, false));
        // The screen's top edge is a top piece too: a label sent up past it comes back down under it, and goes on down from there.
        top.add(SCREEN_TOP);
        List<int[]> foot = part(pieces, screenHeight, true);
        // Each move goes one way, past a label, a dot or a piece it was not past before: twice round them all is the most there can be.
        for (int round = 0; round <= 2 * (labels.size() + dots.size() + top.size() + foot.size()) + 1; round++) {
            boolean moved = false;
            for (int[] taken : labels) {
                if (x < taken[0] + taken[2] && taken[0] < x + w && Math.abs(y - taken[1]) < line) {
                    y = up ? taken[1] - line : taken[1] + line;
                    moved = true;
                }
            }
            for (int[] dot : dots) {
                if (x < dot[0] + DOT && dot[0] - DOT < x + w && y > dot[1] - LABEL_ABOVE && y < dot[1] + LABEL_BELOW) {
                    y = up ? dot[1] - LABEL_ABOVE : dot[1] + LABEL_BELOW;
                    moved = true;
                }
            }
            int clear = below(x, y, w, height, top, 1);
            if (clear != y) {
                y = clear;
                up = false;
                moved = true;
            }
            int raised = above(x, y, w, height, foot, 1);
            if (raised != y) {
                y = raised;
                up = true;
                moved = true;
            }
            if (!moved) {
                break;
            }
        }
        return y;
    }

    /**
     * Where the labels of one layer's marks go: for each of {@code dots} (a mark's centre, {@code {x, y}}, in the layer's order, nearest
     * first) whose entry in {@code widths} is over 0, the label's {@code {x, y}}, and null for a mark with no label. A label is centred
     * on its mark and kept on a screen {@code screenWidth} wide, goes over or under it as {@link #labelOver} says, unless the other side
     * of its mark keeps it two lines nearer at least, and keeps clear of every dot, of {@code pieces} and of {@code labels}, to which each
     * placed label is added.
     */
    static int[][] labels(List<int[]> dots, int[] widths, int screenWidth, int screenHeight, List<int[]> labels, List<int[]> pieces, int line, int height) {
        int[][] out = new int[dots.size()][];
        List<int[]> placed = new ArrayList<>();
        for (int i = 0; i < out.length; i++) {
            int w = widths[i];
            if (w <= 0) {
                continue;
            }
            int[] dot = dots.get(i);
            int x = Math.max(2, Math.min(dot[0] - w / 2, screenWidth - w - 2));
            boolean over = labelOver(dot[0], dot[1], screenHeight, w / 2 + DOT, placed);
            int start = dot[1] + (over ? -LABEL_ABOVE : LABEL_BELOW);
            int y = label(x, start, w, over, labels, dots, pieces, line, height, screenHeight);
            // In a crowd the way it was sent can stack it far from its mark (GATE four lines up, L188): the other side of its mark, when
            // that is two lines nearer at least, keeps it by its mark. A line's step is ordinary stacking and keeps the way it was sent.
            int otherStart = dot[1] + (over ? LABEL_BELOW : -LABEL_ABOVE);
            int other = label(x, otherStart, w, !over, labels, dots, pieces, line, height, screenHeight);
            if (Math.abs(other - otherStart) + 2 * line <= Math.abs(y - start)) {
                y = other;
                over = !over;
            }
            placed.add(new int[] {dot[0], dot[1], over ? 1 : 0});
            labels.add(new int[] {x, y, w});
            out[i] = new int[] {x, y};
        }
        return out;
    }

    /** How far apart two marks' centres stand at least, across or up and down: a mark's 7 px and two clear between. */
    static final int MARK_APART = 2 * DOT + 1;

    /**
     * Where along its row a mark at {@code x, y} goes so that it touches none of {@code placed} (the centres, {@code {x, y}}, of the marks
     * drawn before it this frame): where it is when it touches none, else the free spot nearest it, right before left at a tie, kept on a
     * screen {@code screenWidth} wide. Three marks on one spot (two ores in one rock and a wreck behind it) stand side by side instead of on
     * top of each other. A mark with no free spot in its row stays where it is.
     */
    static int apart(int x, int y, List<int[]> placed, int screenWidth) {
        if (free(x, y, placed)) {
            return x;
        }
        // The free spot nearest x is at the edge of a blocked stretch, a step from a mark, or at the screen's edge.
        int best = x;
        int bestAway = Integer.MAX_VALUE;
        List<Integer> spots = new ArrayList<>(List.of(DOT, screenWidth - DOT));
        for (int[] mark : placed) {
            spots.add(mark[0] + MARK_APART);
            spots.add(mark[0] - MARK_APART);
        }
        for (int at : spots) {
            int away = Math.abs(at - x);
            if (at >= DOT && at <= screenWidth - DOT && (away < bestAway || away == bestAway && at > best) && free(at, y, placed)) {
                best = at;
                bestAway = away;
            }
        }
        return best;
    }

    private static boolean free(int x, int y, List<int[]> placed) {
        for (int[] mark : placed) {
            if (Math.abs(mark[0] - x) < MARK_APART && Math.abs(mark[1] - y) < MARK_APART) {
                return false;
            }
        }
        return true;
    }
}
