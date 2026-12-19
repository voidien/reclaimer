package com.voidreclaimer.station;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
        UNKNOWN,
        /** Another Repair Bay: it stands in for a frame block, and a box with fewer of them wins a tie. */
        BAY
    }

    /** Why a frame does not form. */
    public enum Problem {
        /** A gap in an edge of the smallest box the frame could make ({@link Result#at}, when there is one), or no box at all. */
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

        /** The longest of the three sides, counting the frame: what a Repair Bay's Forge Energy a block goes by. */
        public int longestSide() {
            return Math.max(sizeX(), Math.max(sizeY(), sizeZ()));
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

    /** The most boxes one search looks at whole; past it, what is left reads as open (only a frame built to confuse it gets there). */
    static final int MOST_CHECKED = 256;
    /** The most boxes one search lists before it sorts them. */
    static final int MOST_LISTED = 4096;

    /**
     * {@link #find(Function, BlockPos, int, Box)} with no box from before.
     */
    public static Result find(Function<BlockPos, Cell> cells, BlockPos bay, int maxSide) {
        return find(cells, bay, maxSide, null);
    }

    /**
     * The smallest box round {@code bay} whose 12 edges all close, the bay on one of them. Frame blocks off the edges never stop a box
     * from closing, and two bays may share a face or an edge, each with its own box: of two boxes the same size, the one with fewer other
     * bays on its edges wins, then the one with the lowest corner. The boxes looked at are those whose corners lie on the frame lines
     * through the bay; each is read whole, the smallest first.
     *
     * <p>A box the bay formed before ({@code last}) is read first: a gap known in it unforms the bay at once, even when some other cell the
     * search would read first is not loaded.
     *
     * @param cells   what each cell holds; {@code bay} must read as {@link Cell#FRAME}
     * @param bay     the Repair Bay block
     * @param maxSide the most blocks a side, counting the frame
     * @param last    the box the bay formed last, or null
     */
    public static Result find(Function<BlockPos, Cell> cells, BlockPos bay, int maxSide, @Nullable Box last) {
        Map<BlockPos, Cell> read = new HashMap<>();
        Search search = new Search(pos -> read.computeIfAbsent(pos.immutable(), cells), bay, maxSide);
        if (last != null && last.onEdge(bay)) {
            Look before = search.look(last);
            if (before.gap() != null) {
                return Result.failed(Problem.OPEN, before.gap());
            }
        }
        return search.run();
    }

    /** One box read whole: a known gap, else a cell not loaded, else neither (closed). */
    private record Look(@Nullable BlockPos gap, @Nullable BlockPos unknown, int otherBays) {
        boolean closed() {
            return gap == null && unknown == null;
        }
    }

    private static final class Search {
        private final Function<BlockPos, Cell> cells;
        private final BlockPos bay;
        private final int maxSide;
        private final Map<Long, Integer> reach = new HashMap<>();
        @Nullable
        private BlockPos unknown;
        private boolean tooBig;

        Search(Function<BlockPos, Cell> cells, BlockPos bay, int maxSide) {
            this.cells = cells;
            this.bay = bay;
            this.maxSide = maxSide;
        }

        private boolean frame(BlockPos pos) {
            Cell cell = cells.apply(pos);
            if (cell == Cell.UNKNOWN && unknown == null) {
                unknown = pos;
            }
            return cell == Cell.FRAME || cell == Cell.BAY;
        }

        /** How many frame blocks run on from {@code from} the way {@code way}, at most {@code maxSide - 1}. */
        private int run(BlockPos from, Direction way) {
            long key = from.asLong() * 6 + way.ordinal();
            Integer known = reach.get(key);
            if (known != null) {
                return known;
            }
            int steps = 0;
            BlockPos at = from;
            while (steps < maxSide - 1 && frame(at.relative(way))) {
                at = at.relative(way);
                steps++;
            }
            if (steps == maxSide - 1 && frame(at.relative(way))) {
                tooBig = true;
            }
            reach.put(key, steps);
            return steps;
        }

        Result run() {
            Set<Box> boxes = new LinkedHashSet<>();
            for (int axis = 0; axis < 3; axis++) {
                list(axis, boxes);
            }
            List<Box> order = new ArrayList<>(boxes);
            order.sort(Comparator.comparingLong(Search::volume)
                    .thenComparingInt(box -> box.min().getX()).thenComparingInt(box -> box.min().getY()).thenComparingInt(box -> box.min().getZ()));
            boolean tooSmall = false;
            BlockPos firstGap = null;
            long settled = -1;
            Box best = null;
            int bestBays = Integer.MAX_VALUE;
            BlockPos unsure = null;
            int checked = 0;
            for (Box box : order) {
                if (settled >= 0 && volume(box) > settled) {
                    break;
                }
                if (++checked > MOST_CHECKED) {
                    break;
                }
                Look look = look(box);
                boolean small = box.sizeX() < MIN_SIDE || box.sizeY() < MIN_SIDE || box.sizeZ() < MIN_SIDE;
                if (look.gap() != null) {
                    if (firstGap == null && !small) {
                        firstGap = look.gap();
                    }
                    continue;
                }
                if (small) {
                    tooSmall |= look.closed();
                    continue;
                }
                settled = volume(box);
                if (look.closed()) {
                    if (look.otherBays() < bestBays) {
                        best = box;
                        bestBays = look.otherBays();
                    }
                } else if (unsure == null) {
                    unsure = look.unknown();
                }
            }
            if (best != null) {
                return Result.formed(best);
            }
            if (unsure != null) {
                return Result.failed(Problem.UNLOADED, unsure);
            }
            if (unknown != null) {
                return Result.failed(Problem.UNLOADED, unknown);
            }
            if (tooSmall) {
                return Result.failed(Problem.TOO_SMALL, null);
            }
            if (tooBig) {
                return Result.failed(Problem.TOO_BIG, null);
            }
            return Result.failed(Problem.OPEN, firstGap);
        }

        private static long volume(Box box) {
            return (long) box.sizeX() * box.sizeY() * box.sizeZ();
        }

        /** Every box whose edge through the bay runs along {@code axis} and whose corners lie on frame lines from that edge. */
        private void list(int axis, Set<Box> boxes) {
            Direction up = UP_TO_MAX[axis];
            Direction down = DOWN_TO_MIN[axis];
            int below = run(bay, down);
            int above = run(bay, up);
            int[] others = {(axis + 1) % 3, (axis + 2) % 3};
            for (int signB = -1; signB <= 1; signB += 2) {
                for (int signC = -1; signC <= 1; signC += 2) {
                    Direction wayB = signB > 0 ? UP_TO_MAX[others[0]] : DOWN_TO_MIN[others[0]];
                    Direction wayC = signC > 0 ? UP_TO_MAX[others[1]] : DOWN_TO_MIN[others[1]];
                    for (int lo = -below; lo <= 0; lo++) {
                        BlockPos low = bay.relative(up, lo);
                        int lowB = run(low, wayB);
                        int lowC = run(low, wayC);
                        if (lowB == 0 || lowC == 0 || !frame(low.relative(up))) {
                            continue;
                        }
                        for (int hi = Math.max(lo + 1, 0); hi <= above && hi - lo + 1 <= maxSide; hi++) {
                            BlockPos high = bay.relative(up, hi);
                            int most = Math.min(lowB, run(high, wayB));
                            int mostC = Math.min(lowC, run(high, wayC));
                            if (most == 0 || mostC == 0 || !frame(high.relative(down))) {
                                continue;
                            }
                            for (int b = 1; b <= most; b++) {
                                if (!frame(low.relative(wayB, b).relative(up))) {
                                    continue;
                                }
                                for (int c = 1; c <= mostC; c++) {
                                    if (!frame(low.relative(wayC, c).relative(up))) {
                                        continue;
                                    }
                                    BlockPos far = high.relative(wayB, b).relative(wayC, c);
                                    boxes.add(new Box(min(low, far), max(low, far)));
                                    if (boxes.size() >= MOST_LISTED) {
                                        return;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        /** Reads all 12 edges of {@code box}: a known gap is said before a cell not loaded. */
        Look look(Box box) {
            BlockPos gap = null;
            BlockPos notLoaded = null;
            int otherBays = 0;
            int[] sides = {box.sizeX(), box.sizeY(), box.sizeZ()};
            for (int axis = 0; axis < 3 && gap == null; axis++) {
                for (int a = 0; a < 2 && gap == null; a++) {
                    for (int b = 0; b < 2 && gap == null; b++) {
                        BlockPos start = edgeStart(box, axis, a, b);
                        for (int i = 0; i < sides[axis]; i++) {
                            BlockPos pos = start.relative(UP_TO_MAX[axis], i);
                            Cell cell = cells.apply(pos);
                            if (cell == Cell.OTHER) {
                                gap = pos;
                                break;
                            }
                            if (cell == Cell.UNKNOWN && notLoaded == null) {
                                notLoaded = pos;
                            }
                            // A corner is on three edges: count its bay once, on the edge along x, or y for the corners' own.
                            if (cell == Cell.BAY && !pos.equals(bay) && firstEdgeOf(box, pos) == axis) {
                                otherBays++;
                            }
                        }
                    }
                }
            }
            return new Look(gap, notLoaded, otherBays);
        }

        private static int firstEdgeOf(Box box, BlockPos pos) {
            boolean x = pos.getX() == box.min().getX() || pos.getX() == box.max().getX();
            boolean y = pos.getY() == box.min().getY() || pos.getY() == box.max().getY();
            boolean z = pos.getZ() == box.min().getZ() || pos.getZ() == box.max().getZ();
            // An edge along x has y and z on the outside; the lowest such axis is the one the edge loop reaches it on first.
            if (y && z) {
                return 0;
            }
            if (x && z) {
                return 1;
            }
            return 2;
        }

        private static BlockPos min(BlockPos a, BlockPos b) {
            return new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        }

        private static BlockPos max(BlockPos a, BlockPos b) {
            return new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        }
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
