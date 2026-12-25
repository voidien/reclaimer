package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.core.Direction;

/**
 * Which bell each block of a patch of Engine Bells is part of: the patch is cut into squares, the biggest first and of two alike the one lowest and
 * then leftmost, so a full square of up to {@link #MOST} a side is one bell and an unfinished one shows the smaller bells that fit in it. The
 * same patch is always cut the same way, whichever block was set down last.
 */
public final class BellSquares {
    /** The biggest bell, in blocks a side (the owner's note: "Go up to 6x6"). */
    public static final int MOST = 6;

    private BellSquares() {}

    /** A block's place in the plane its patch lies in. */
    public record Cell(int across, int up) {}

    /** A block's place in its bell: how many blocks a side it has, and how far across and up from its lowest corner this one is. */
    public record Place(int size, int across, int up) {
        public static final Place ALONE = new Place(1, 0, 0);

        /** Whether this block is the one that draws the bell. */
        public boolean first() {
            return across == 0 && up == 0;
        }
    }

    public static Map<Cell, Place> of(Collection<Cell> patch) {
        List<Cell> cells = new ArrayList<>(patch);
        cells.sort(Comparator.comparingInt(Cell::up).thenComparingInt(Cell::across));
        Map<Cell, Place> out = new HashMap<>();
        for (int size = MOST; size > 0; size--) {
            for (Cell corner : cells) {
                if (free(patch, out, corner, size)) {
                    for (int across = 0; across < size; across++) {
                        for (int up = 0; up < size; up++) {
                            out.put(new Cell(corner.across() + across, corner.up() + up), new Place(size, across, up));
                        }
                    }
                }
            }
        }
        return out;
    }

    private static boolean free(Collection<Cell> patch, Map<Cell, Place> taken, Cell corner, int size) {
        for (int across = 0; across < size; across++) {
            for (int up = 0; up < size; up++) {
                Cell cell = new Cell(corner.across() + across, corner.up() + up);
                if (taken.containsKey(cell) || !patch.contains(cell)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The way {@link Cell#across} grows in the plane across {@code axis}, as an iris counts it ({@link IrisHatches#across}). */
    public static Direction across(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
    }

    /** The way {@link Cell#up} grows in the plane across {@code axis}. */
    public static Direction up(Direction.Axis axis) {
        return axis == Direction.Axis.Y ? Direction.SOUTH : Direction.UP;
    }

    /** {@code place} in a bell across {@code axis} once the whole bell is turned or mirrored by {@code turn}: its corner is another block then. */
    public static Place turned(Place place, Direction.Axis axis, UnaryOperator<Direction> turn) {
        Direction.Axis to = turn.apply(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE)).getAxis();
        int across = 0;
        int up = 0;
        for (boolean first : new boolean[] {true, false}) {
            Direction way = turn.apply(first ? across(axis) : up(axis));
            int along = first ? place.across() : place.up();
            int at = way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along : place.size() - 1 - along;
            if (way.getAxis() == across(to).getAxis()) {
                across = at;
            } else {
                up = at;
            }
        }
        return new Place(place.size(), across, up);
    }
}
