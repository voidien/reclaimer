package com.voidreclaimer.hull;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;

/** A line a {@link TrimBlock}, or a railing, can have on a block's face, seen as if on a floor: along one of its four edges, or across its middle either way. */
public enum TrimLine {
    NORTH(Direction.NORTH, false, 0, 0, 16, 2),
    EAST(Direction.EAST, false, 14, 0, 16, 16),
    SOUTH(Direction.SOUTH, false, 0, 14, 16, 16),
    WEST(Direction.WEST, false, 0, 0, 2, 16),
    /** Through the middle, from west to east. */
    ACROSS(Direction.EAST, true, 0, 7, 16, 9),
    /** Through the middle, from north to south. */
    ALONG(Direction.SOUTH, true, 7, 0, 9, 16);

    /** This near an edge (a quarter of the face) a click means that edge. */
    private static final double EDGE = 0.25;

    /** The edge it is on; of a middle line, a way it runs. */
    private final Direction side;
    private final boolean middle;
    /** From x and z to x and z, in sixteenths; {@link TrimBlock#height()} says how high it stands. */
    private final int[] box;
    private final BooleanProperty property;

    TrimLine(Direction side, boolean middle, int... box) {
        this.side = side;
        this.middle = middle;
        this.box = box;
        this.property = BooleanProperty.create(name().toLowerCase(java.util.Locale.ROOT));
    }

    public BooleanProperty property() {
        return property;
    }

    /** From x and z to x and z on the floor, in sixteenths. */
    public int[] box() {
        return box.clone();
    }

    AABB floor(int height) {
        return new AABB(box[0] / 16.0, 0, box[1] / 16.0, box[2] / 16.0, height / 16.0, box[3] / 16.0);
    }

    /** The line a click at {@code x}, {@code z} on the face means: the edge it is near, or the nearer of the two middle ones. */
    public static TrimLine at(double x, double z) {
        double north = z;
        double south = 1 - z;
        double west = x;
        double east = 1 - x;
        double least = Math.min(Math.min(north, south), Math.min(west, east));
        if (least <= EDGE) {
            return least == north ? NORTH : least == south ? SOUTH : least == west ? WEST : EAST;
        }
        return Math.abs(x - 0.5) < Math.abs(z - 0.5) ? ALONG : ACROSS;
    }

    /** Which line this one is once its face has turned from {@code from} to {@code to}, every way turning as {@code turn} says. */
    TrimLine turned(Direction from, Direction to, java.util.function.UnaryOperator<Direction> turn) {
        Direction now = OnFace.local(to, turn.apply(OnFace.world(from, side)));
        for (TrimLine line : values()) {
            if (line.middle == middle && (middle ? line.side.getAxis() == now.getAxis() : line.side == now)) {
                return line;
            }
        }
        throw new IllegalStateException(this + " of " + from + " is nothing on " + to);
    }
}
