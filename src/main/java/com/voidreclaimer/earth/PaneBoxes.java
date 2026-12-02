package com.voidreclaimer.earth;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/**
 * A level's portal panes in groups, by the cube of {@value #CUBE} blocks each stands in, with the box round each group's panes: the ships'
 * look at the portals ({@link ShipPortalTravel}) tests each ship against these few boxes first, and reads the panes of a group only when a
 * ship is near its box. It tested every pane against every ship every other tick, while no ship was near any portal (2026-12-01,
 * {@code portal-travel-panes-x-ships}). A pane near a ship lies in a box near that ship ({@link #near}), so the panes read and the rects
 * found are the same. Made once for each list of panes a level holds (the list is a new one whenever a pane comes or goes). Pure.
 */
final class PaneBoxes {
    /** Blocks along each side of a group's cube, a power of two: a portal of up to 32 x 32 panes falls in at most eight. */
    static final int CUBE = 64;
    private static final int SHIFT = Integer.numberOfTrailingZeros(CUBE);

    /** The panes these boxes were made from. */
    private final List<BlockPos> panes;
    /** For each pane, by its place in {@link #panes}, the box of its group. */
    private final int[] boxOf;
    /** Each box's least x, y and z, then its greatest, six numbers a box, in block positions (a box holds its corners' blocks). */
    private final int[] corners;

    private PaneBoxes(List<BlockPos> panes, int[] boxOf, int[] corners) {
        this.panes = panes;
        this.boxOf = boxOf;
        this.corners = corners;
    }

    /** {@code kept} while it was made from this very list {@code panes}, else boxes made afresh from it. */
    static PaneBoxes kept(@Nullable PaneBoxes kept, List<BlockPos> panes) {
        return kept != null && kept.panes == panes ? kept : of(panes);
    }

    /** The boxes of {@code panes}, made afresh. */
    static PaneBoxes of(List<BlockPos> panes) {
        Map<Long, Integer> groups = new HashMap<>();
        int[] boxOf = new int[panes.size()];
        int[] corners = new int[0];
        for (int i = 0; i < panes.size(); i++) {
            BlockPos pane = panes.get(i);
            long cube = BlockPos.asLong(pane.getX() >> SHIFT, pane.getY() >> SHIFT, pane.getZ() >> SHIFT);
            Integer box = groups.get(cube);
            if (box == null) {
                box = groups.size();
                groups.put(cube, box);
                corners = Arrays.copyOf(corners, corners.length + 6);
                int at = box * 6;
                corners[at] = corners[at + 3] = pane.getX();
                corners[at + 1] = corners[at + 4] = pane.getY();
                corners[at + 2] = corners[at + 5] = pane.getZ();
            } else {
                int at = box * 6;
                corners[at] = Math.min(corners[at], pane.getX());
                corners[at + 1] = Math.min(corners[at + 1], pane.getY());
                corners[at + 2] = Math.min(corners[at + 2], pane.getZ());
                corners[at + 3] = Math.max(corners[at + 3], pane.getX());
                corners[at + 4] = Math.max(corners[at + 4], pane.getY());
                corners[at + 5] = Math.max(corners[at + 5], pane.getZ());
            }
            boxOf[i] = box;
        }
        return new PaneBoxes(panes, boxOf, corners);
    }

    /** How many boxes there are. */
    int count() {
        return corners.length / 6;
    }

    /** The box of the pane at {@code pane} in the list. */
    int boxOf(int pane) {
        return boxOf[pane];
    }

    /**
     * For each box, whether any of the bounds {@code all} is near it ({@link #near}); null when none is near any, so no pane need be read.
     * Each bounds is its least x, y and z, then its greatest.
     */
    @Nullable
    boolean[] nearBounds(List<double[]> all) {
        boolean[] near = null;
        for (double[] bounds : all) {
            for (int box = 0; box < count(); box++) {
                int at = box * 6;
                if ((near == null || !near[box]) && near(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5],
                        corners[at], corners[at + 1], corners[at + 2], corners[at + 3], corners[at + 4], corners[at + 5])) {
                    if (near == null) {
                        near = new boolean[count()];
                    }
                    near[box] = true;
                }
            }
        }
        return near;
    }

    /**
     * Whether bounds from {@code (minX, minY, minZ)} to {@code (maxX, maxY, maxZ)} come within {@link ShipPortalTravel#PANE_REACH} of the
     * blocks from {@code (x0, y0, z0)} to {@code (x1, y1, z1)}, both corners' blocks included: for one pane both corners are the pane, the
     * test a ship is near a pane by ({@link ShipPortalTravel#nearAny}).
     */
    static boolean near(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int x0, int y0, int z0, int x1, int y1, int z1) {
        double reach = ShipPortalTravel.PANE_REACH;
        return x1 + 1 > minX - reach && x0 < maxX + reach
                && y1 + 1 > minY - reach && y0 < maxY + reach
                && z1 + 1 > minZ - reach && z0 < maxZ + reach;
    }
}
