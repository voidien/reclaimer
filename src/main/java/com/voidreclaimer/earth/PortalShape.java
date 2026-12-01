package com.voidreclaimer.earth;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Finds the rectangle an Atmospheric Portal fills inside a frame. Pure over two predicates, so it is unit-tested with a
 * plain set of positions. The frame is a flat vertical rectangle of frame blocks (corners are not needed, like the
 * Nether portal); the interior must be empty and between {@link #MIN_SIZE} and {@link #MAX_SIZE} blocks each way.
 * The Ship (about 12 x 5.6 blocks) fits comfortably.
 */
public final class PortalShape {
    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 32;

    private PortalShape() {}

    /**
     * The interior rectangle.
     *
     * @param bottomLeft the interior block with the lowest x or z (the plane's "left") on the bottom row
     * @param axis       the horizontal axis the width runs along (X or Z); the plane faces the other one
     */
    public record Rect(BlockPos bottomLeft, Direction.Axis axis, int width, int height) {
        public BlockPos at(int across, int up) {
            return bottomLeft.relative(alongWidth(axis), across).above(up);
        }

        /** Whether {@code pos} is one of the rectangle's own cells: a pane's place, not its frame's. */
        public boolean contains(BlockPos pos) {
            boolean acrossX = axis == Direction.Axis.X;
            int across = acrossX ? pos.getX() - bottomLeft.getX() : pos.getZ() - bottomLeft.getZ();
            int off = acrossX ? pos.getZ() - bottomLeft.getZ() : pos.getX() - bottomLeft.getX();
            int up = pos.getY() - bottomLeft.getY();
            return off == 0 && across >= 0 && across < width && up >= 0 && up < height;
        }

        /** The middle of the bottom row, at floor level: where an entity would stand to face the portal. */
        public Vec3 centerBottom() {
            return axis == Direction.Axis.X
                    ? new Vec3(bottomLeft.getX() + width / 2.0, bottomLeft.getY(), bottomLeft.getZ() + 0.5)
                    : new Vec3(bottomLeft.getX() + 0.5, bottomLeft.getY(), bottomLeft.getZ() + width / 2.0);
        }

        /** The side of the plane, as a direction; {@code sign} positive is the south or east side. */
        public Direction normal(int sign) {
            if (axis == Direction.Axis.X) {
                return sign >= 0 ? Direction.SOUTH : Direction.NORTH;
            }
            return sign >= 0 ? Direction.EAST : Direction.WEST;
        }

        /** Which side of the plane an entity moving by {@code moved} (along the plane's normal axis) ends up on; positive if still. */
        public int travelSign(Vec3 moved) {
            double along = axis == Direction.Axis.X ? moved.z : moved.x;
            return along < -1.0e-3 ? -1 : 1;
        }

        public void forEach(Consumer<BlockPos> action) {
            for (int up = 0; up < height; up++) {
                for (int across = 0; across < width; across++) {
                    action.accept(at(across, up));
                }
            }
        }
    }

    private static Direction alongWidth(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
    }

    /** Why a frame does not light, for the Portal Igniter to say (UI 6.5b). */
    public enum Problem {
        /** A gap in the ring, a block in it that is not a frame block, or a ring lying flat. */
        OPEN,
        /** Under {@link #MIN_SIZE} inside, one way or the other. */
        TOO_SMALL,
        /** Over {@link #MAX_SIZE} inside, one way or the other. */
        TOO_BIG,
        /** The ring is whole, and something is inside it. */
        BLOCKED
    }

    /** What one search found: the rectangle, or why not and how far it got (a search that read more of a frame got further). */
    private record Check(@Nullable Rect rect, @Nullable Problem problem, int stage) {
        static Check failed(Problem problem, int stage) {
            return new Check(null, problem, stage);
        }
    }

    /**
     * @param frame whether a position holds a frame block
     * @param empty whether a position may be filled (air, or this portal's own blocks)
     * @param start an empty position inside the frame
     * @param axis  the axis the portal's width runs along
     */
    public static Optional<Rect> find(Predicate<BlockPos> frame, Predicate<BlockPos> empty, BlockPos start, Direction.Axis axis) {
        return Optional.ofNullable(check(frame, empty, start, axis, MAX_SIZE).rect());
    }

    /** The frame that has {@code clicked} in its ring, searched from each block next to it along both horizontal axes. */
    public static Optional<Rect> findAround(Predicate<BlockPos> frame, Predicate<BlockPos> empty, BlockPos clicked) {
        for (Direction face : Direction.values()) {
            for (Direction.Axis axis : AXES) {
                Optional<Rect> rect = find(frame, empty, clicked.relative(face), axis);
                if (rect.isPresent()) {
                    return rect;
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Why no frame around {@code clicked} lights ({@link #findAround} found none). The ring is searched for alone, as if
     * everything but frame blocks were empty: a ring that closes that way has something inside it; one that doesn't
     * says what is wrong with it from the search that read the most of it. Runs reach twice {@link #MAX_SIZE} and more,
     * so a ring too big to light is still read as one, from any of its blocks.
     */
    public static Problem problemAround(Predicate<BlockPos> frame, Predicate<BlockPos> empty, BlockPos clicked) {
        Predicate<BlockPos> notFrame = frame.negate();
        Check best = Check.failed(Problem.OPEN, -1);
        for (Direction face : Direction.values()) {
            for (Direction.Axis axis : AXES) {
                Check check = check(frame, notFrame, clicked.relative(face), axis, 2 * MAX_SIZE + 1);
                if (check.rect() != null) {
                    return Problem.BLOCKED;
                }
                if (check.stage() > best.stage()) {
                    best = check;
                }
            }
        }
        return best.problem();
    }

    private static final Direction.Axis[] AXES = {Direction.Axis.X, Direction.Axis.Z};

    /** One search from {@code start}; {@code reach} bounds the walks down and to each side. */
    private static Check check(Predicate<BlockPos> frame, Predicate<BlockPos> empty, BlockPos start, Direction.Axis axis, int reach) {
        if (axis.isVertical() || !empty.test(start)) {
            return Check.failed(Problem.OPEN, -1);
        }
        Direction right = alongWidth(axis);
        Direction left = right.getOpposite();

        BlockPos bottom = start;
        int fall = 0;
        while (empty.test(bottom.below())) {
            bottom = bottom.below();
            if (++fall > reach) {
                return Check.failed(Problem.OPEN, 0);
            }
        }
        if (!frame.test(bottom.below())) {
            return Check.failed(Problem.OPEN, 0);
        }

        int toLeft = 0;
        BlockPos leftmost = bottom;
        while (empty.test(leftmost.relative(left))) {
            leftmost = leftmost.relative(left);
            if (++toLeft > reach) {
                return Check.failed(Problem.OPEN, 1);
            }
        }
        if (!frame.test(leftmost.relative(left))) {
            return Check.failed(Problem.OPEN, 1);
        }
        int toRight = 0;
        BlockPos rightmost = bottom;
        while (empty.test(rightmost.relative(right))) {
            rightmost = rightmost.relative(right);
            if (++toRight > reach) {
                return Check.failed(Problem.OPEN, 1);
            }
        }
        if (!frame.test(rightmost.relative(right))) {
            return Check.failed(Problem.OPEN, 1);
        }
        int width = toLeft + toRight + 1;
        if (width < MIN_SIZE) {
            return Check.failed(Problem.TOO_SMALL, 2);
        }
        if (width > MAX_SIZE) {
            return Check.failed(Problem.TOO_BIG, 2);
        }

        Rect probe = new Rect(leftmost, axis, width, 1);
        for (int across = 0; across < width; across++) {
            if (!frame.test(probe.at(across, -1))) {
                return Check.failed(Problem.OPEN, 3);
            }
        }
        int height = 0;
        while (height <= MAX_SIZE && isInteriorRow(frame, empty, probe, height)) {
            height++;
        }
        if (height > MAX_SIZE) {
            return Check.failed(Problem.TOO_BIG, 4);
        }
        for (int across = 0; across < width; across++) {
            if (!frame.test(probe.at(across, height))) {
                return Check.failed(Problem.OPEN, 4);
            }
        }
        if (height < MIN_SIZE) {
            return Check.failed(Problem.TOO_SMALL, 5);
        }
        return new Check(new Rect(leftmost, axis, width, height), null, Integer.MAX_VALUE);
    }

    private static boolean isInteriorRow(Predicate<BlockPos> frame, Predicate<BlockPos> empty, Rect row, int up) {
        if (!frame.test(row.at(-1, up)) || !frame.test(row.at(row.width(), up))) {
            return false;
        }
        for (int across = 0; across < row.width(); across++) {
            if (!empty.test(row.at(across, up))) {
                return false;
            }
        }
        return true;
    }
}
