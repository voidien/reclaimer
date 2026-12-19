package com.voidreclaimer.station;

import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Finds the box a Repair Bay's frame closes: frame blocks along all 12 edges of a rectangular box, the Repair Bay block itself on one of
 * them. Pure over a cell reader, so it is unit-tested with a plain set of positions ({@code BayShapeTest}); {@link RepairBays} reads the
 * level. A cell can be unknown (its chunk is not loaded): a search that meets one says so and never guesses, so a bay keeps its last
 * state rather than unforming on a read of "nothing there". The faces and the inside are not looked at: anything may stand there.
 */
public final class BayShape {
    /** The smallest box, blocks a side counting the frame: one block of room inside each way. */
    public static final int MIN_SIDE = 3;

    private static final Direction[] DOWN_TO_MIN = {Direction.WEST, Direction.DOWN, Direction.NORTH};
    private static final Direction[] UP_TO_MAX = {Direction.EAST, Direction.UP, Direction.SOUTH};

    private BayShape() {}

    /** What one cell holds, as far as the search can tell. */
    public enum Cell {
        /** A frame block, or the bay's own block. */
        FRAME,
        /** Anything else, air included. */
        OTHER,
        /** Not loaded: it could be either. */
        UNKNOWN
    }

    /** Why a frame does not form. */
    public enum Problem {
        /** A gap in an edge ({@link Result#at} is its place when known), or no box at all round the bay's block. */
        OPEN,
        /** Under {@link #MIN_SIDE} blocks one way. */
        TOO_SMALL,
        /** Over the most blocks a side one way. */
        TOO_BIG,
        /** A cell the search needed is not loaded ({@link Result#at}): the bay keeps what it was. */
        UNLOADED
    }

    /** The closed box, both corners on the frame. */
    public record Box(BlockPos min, BlockPos max) {
        public int sizeX() {
            return max.getX() - min.getX() + 1;
        }

        public int sizeY() {
            return max.getY() - min.getY() + 1;
        }

        public int sizeZ() {
            return max.getZ() - min.getZ() + 1;
        }

        /** Whether {@code pos} is on one of the 12 edges: on the box's outside at least two ways. */
        public boolean onEdge(BlockPos pos) {
            if (pos.getX() < min.getX() || pos.getX() > max.getX() || pos.getY() < min.getY() || pos.getY() > max.getY()
                    || pos.getZ() < min.getZ() || pos.getZ() > max.getZ()) {
                return false;
            }
            int outside = (pos.getX() == min.getX() || pos.getX() == max.getX() ? 1 : 0)
                    + (pos.getY() == min.getY() || pos.getY() == max.getY() ? 1 : 0)
                    + (pos.getZ() == min.getZ() || pos.getZ() == max.getZ() ? 1 : 0);
            return outside >= 2;
        }
    }

    /** The box, or why not and where, when a place is known. */
    public record Result(@Nullable Box box, @Nullable Problem problem, @Nullable BlockPos at) {
        static Result formed(Box box) {
            return new Result(box, null, null);
        }

        static Result failed(Problem problem, @Nullable BlockPos at) {
            return new Result(null, problem, at);
        }

        public boolean formed() {
            return box != null;
        }
    }

    /**
     * The box whose edges hold {@code bay}. The search walks the frame down to the box's lowest corner, measures the three edges from
     * there and then reads every cell of all 12 edges: at most about 12 x {@code maxSide} reads.
     *
     * @param cells   what each cell holds; {@code bay} must read as {@link Cell#FRAME}
     * @param bay     the Repair Bay block
     * @param maxSide the most blocks a side, counting the frame
     */
    public static Result find(Function<BlockPos, Cell> cells, BlockPos bay, int maxSide) {
        BlockPos corner = bay;
        boolean moved = true;
        // Each round walks west, down and north as far as the frame goes; on a box's edges three rounds reach its lowest corner from
        // anywhere, and a fourth finds nothing left to walk.
        for (int round = 0; round < 4 && moved; round++) {
            moved = false;
            for (Direction way : DOWN_TO_MIN) {
                int steps = 0;
                while (true) {
                    BlockPos next = corner.relative(way);
                    Cell cell = cells.apply(next);
                    if (cell == Cell.UNKNOWN) {
                        return Result.failed(Problem.UNLOADED, next);
                    }
                    if (cell != Cell.FRAME) {
                        break;
                    }
                    corner = next;
                    moved = true;
                    if (++steps >= maxSide) {
                        return Result.failed(Problem.TOO_BIG, null);
                    }
                }
            }
        }
        int[] sides = new int[3];
        for (int axis = 0; axis < 3; axis++) {
            BlockPos at = corner;
            int side = 1;
            while (true) {
                BlockPos next = at.relative(UP_TO_MAX[axis]);
                Cell cell = cells.apply(next);
                if (cell == Cell.UNKNOWN) {
                    return Result.failed(Problem.UNLOADED, next);
                }
                if (cell != Cell.FRAME) {
                    break;
                }
                at = next;
                if (++side > maxSide) {
                    return Result.failed(Problem.TOO_BIG, null);
                }
            }
            sides[axis] = side;
        }
        if (sides[0] == 1 || sides[1] == 1 || sides[2] == 1) {
            // The frame does not run three ways from a corner: a line, a flat ring or a lone block.
            return Result.failed(Problem.OPEN, null);
        }
        Box box = new Box(corner, corner.offset(sides[0] - 1, sides[1] - 1, sides[2] - 1));
        if (!box.onEdge(bay)) {
            return Result.failed(Problem.OPEN, null);
        }
        BlockPos unknown = null;
        for (int axis = 0; axis < 3; axis++) {
            for (int a = 0; a < 2; a++) {
                for (int b = 0; b < 2; b++) {
                    BlockPos start = edgeStart(box, axis, a, b);
                    for (int i = 0; i < sides[axis]; i++) {
                        BlockPos pos = start.relative(UP_TO_MAX[axis], i);
                        Cell cell = cells.apply(pos);
                        if (cell == Cell.OTHER) {
                            return Result.failed(Problem.OPEN, pos);
                        }
                        if (cell == Cell.UNKNOWN && unknown == null) {
                            unknown = pos;
                        }
                    }
                }
            }
        }
        if (unknown != null) {
            return Result.failed(Problem.UNLOADED, unknown);
        }
        if (sides[0] < MIN_SIDE || sides[1] < MIN_SIDE || sides[2] < MIN_SIDE) {
            return Result.failed(Problem.TOO_SMALL, null);
        }
        return Result.formed(box);
    }

    /** The low end of one of the four edges running along {@code axis} (0 x, 1 y, 2 z); {@code a} and {@code b} pick min or max the other two ways. */
    private static BlockPos edgeStart(Box box, int axis, int a, int b) {
        BlockPos min = box.min();
        BlockPos max = box.max();
        int x = min.getX();
        int y = min.getY();
        int z = min.getZ();
        switch (axis) {
            case 0 -> {
                y = a == 0 ? min.getY() : max.getY();
                z = b == 0 ? min.getZ() : max.getZ();
            }
            case 1 -> {
                x = a == 0 ? min.getX() : max.getX();
                z = b == 0 ? min.getZ() : max.getZ();
            }
            default -> {
                x = a == 0 ? min.getX() : max.getX();
                y = b == 0 ? min.getY() : max.getY();
            }
        }
        return new BlockPos(x, y, z);
    }
}
