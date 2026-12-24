package com.voidreclaimer.station;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * The rules of a hangar pad, pure so they are unit tested ({@code HangarRulesTest}): which cradles are one pad, whether a ship over it may
 * be taken, where on the pad it comes to rest, and how it is drawn there. All places are in the carrier's own plot, so a pad on a ship that
 * flies and turns reads as one that stands still. The level side is {@link HangarCradleBlockEntity} and {@link HangarDraws}.
 */
public final class HangarRules {
    /** How far under the pad's top a hull may read and still be over it: a pose's rounding and a touch, not a block. */
    static final double SUNK = 0.5;
    /** Slower than this Sable may put a ship to sleep on its way (blocks a second). */
    static final double LEAST_SPEED = 0.3;
    /** How fast a ship is turned true, at most, in radians a second. */
    static final double TURN_RATE = Math.toRadians(30);
    /** Lined up, so it may come down: this near its berth across the pad, and this near true. */
    static final double LINED_UP = 0.2;
    static final double LINED_UP_ANGLE = Math.toRadians(2);
    /** There, so it may be docked. */
    static final double ARRIVED = 0.1;
    static final double ARRIVED_ANGLE = Math.toRadians(1.5);
    /** The share of what is left that a ship covers in a second, so it slows as it comes to its berth. */
    private static final double EASE = 3.0;

    private HangarRules() {}

    /** What a pad is doing, or why it takes nothing. */
    public enum Status {
        /** Not part of a ship or a station. */
        NOT_ON_SHIP,
        /** Its cradles make no filled rectangle. */
        UNEVEN,
        /** A side is longer than a pad may be. */
        OVERSIZE,
        /** Switched off, by hand or by a redstone signal. */
        OFF,
        /** Ready, with nothing over it. */
        EMPTY,
        /** A ship is being drawn in. */
        DRAWING,
        PARKED,
        /** It let a ship go that has not left it yet. */
        LEAVING,
        /** The rest are why the ship over the pad is not taken. */
        STATION, HELD, TOO_BIG, TOO_FAST, ASKEW, BLOCKED,
        /** The ship's blocks would not become a ship again. */
        FAILED;

        /** Whether it is why a ship over the pad was turned away. */
        public boolean refuses() {
            return switch (this) {
                case STATION, HELD, TOO_BIG, TOO_FAST, ASKEW, BLOCKED -> true;
                default -> false;
            };
        }
    }

    /** Cradles that touch side by side and face the same way: {@code status} is EMPTY for a pad, UNEVEN or OVERSIZE for none. */
    public record Region(Set<BlockPos> cells, BlockPos min, BlockPos max, Direction facing, Status status) {
        /** The cell that does the pad's work: the lowest, so each pad has one. */
        public BlockPos first() {
            return cells.stream().min(java.util.Comparator.naturalOrder()).orElse(min);
        }

        /** Its two sides, the longer first. */
        public int longSide() {
            return Math.max(side(true), side(false));
        }

        public int shortSide() {
            return Math.min(side(true), side(false));
        }

        private int side(boolean first) {
            int found = 0;
            for (Direction.Axis axis : Direction.Axis.values()) {
                if (axis != facing.getAxis()) {
                    int side = max.get(axis) - min.get(axis) + 1;
                    if (first) {
                        return side;
                    }
                    found = side;
                }
            }
            return found;
        }
    }

    /** The cradles joined to the one at {@code cell}, which faces {@code facing}; {@code cradle} says where another that faces the same way is. */
    public static Region region(BlockPos cell, Direction facing, int most, Predicate<BlockPos> cradle) {
        Set<BlockPos> cells = new LinkedHashSet<>();
        ArrayDeque<BlockPos> look = new ArrayDeque<>();
        cells.add(cell);
        look.add(cell);
        BlockPos min = cell, max = cell;
        while (!look.isEmpty() && cells.size() <= most * most) {
            BlockPos at = look.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (side.getAxis() != facing.getAxis() && !cells.contains(next) && cradle.test(next)) {
                    cells.add(next);
                    look.add(next);
                    min = BlockPos.min(min, next);
                    max = BlockPos.max(max, next);
                }
            }
        }
        BlockPos size = max.subtract(min).offset(1, 1, 1);
        boolean oversize = cells.size() > most * most || size.getX() > most || size.getY() > most || size.getZ() > most;
        boolean filled = cells.size() == size.getX() * size.getY() * size.getZ();
        return new Region(cells, min, max, facing, oversize ? Status.OVERSIZE : filled ? Status.EMPTY : Status.UNEVEN);
    }

    /**
     * Where a ship comes to rest: its block {@code from}, in its own plot, at {@code to} in the carrier's, and the rest round it by
     * {@code turns} quarter turns about the carrier's up.
     */
    public record Berth(BlockPos from, BlockPos to, int turns) {
        /** Where {@code point}, a place in the ship's plot, comes to rest in the carrier's. */
        public Vec3 rest(Vec3 point) {
            return StationMath.rotatePoint(point.subtract(Vec3.atLowerCornerOf(from)), turns).add(Vec3.atLowerCornerOf(to));
        }

        /** How the ship comes to lie in the carrier's frame. */
        public Quaterniond turn() {
            return new Quaterniond().rotationY(turns * Math.PI / 2);
        }
    }

    /**
     * The ship over a pad.
     *
     * @param min      the lowest corner of its blocks, in its own plot
     * @param max      the highest, inclusive
     * @param middle   the middle of that box, in the carrier's plot
     * @param lies     how it lies in the carrier's frame
     * @param speed    how fast it goes past the pad, its spin at its ends counted, in blocks a second
     */
    public record Visitor(BlockPos min, BlockPos max, Vec3 middle, Quaterniondc lies, double speed) {
        BlockPos size() {
            BlockPos size = max.subtract(min).offset(1, 1, 1);
            return StationMath.quarterTurns(lies) % 2 == 0 ? size : new BlockPos(size.getZ(), size.getY(), size.getX());
        }
    }

    /** The most a ship may differ and still be taken: how far off the pad, how fast, and how far from level and from a quarter turn. */
    public record Limits(double reach, double speed, double degrees) {}

    /** EMPTY for a ship that is not over the pad, a reason it is not taken, or DRAWING with where it is to rest. */
    public record Verdict(Status status, @Nullable Berth berth) {}

    /** Judges {@code ship} over {@code pad}, by all that needs no look at the level. */
    public static Verdict judge(Region pad, Visitor ship, Limits limits) {
        if (!over(pad, ship, limits.reach(), 0)) {
            return new Verdict(Status.EMPTY, null);
        }
        Berth berth = berth(pad, ship);
        if (berth == null) {
            return new Verdict(Status.TOO_BIG, null);
        }
        if (ship.speed() > limits.speed()) {
            return new Verdict(Status.TOO_FAST, null);
        }
        if (!StationMath.isLevel(ship.lies(), limits.degrees()) || StationMath.yawResidualDegrees(ship.lies()) > limits.degrees()) {
            return new Verdict(Status.ASKEW, null);
        }
        return new Verdict(Status.DRAWING, berth);
    }

    /** Whether the ship's middle is over the pad and its near side no farther off than {@code reach}, with {@code margin} blocks more each way. */
    public static boolean over(Region pad, Visitor ship, double reach, double margin) {
        for (Direction.Axis axis : Direction.Axis.values()) {
            double at = ship.middle().get(axis);
            if (axis != pad.facing().getAxis() && (at < pad.min().get(axis) - margin || at > pad.max().get(axis) + 1 + margin)) {
                return false;
            }
        }
        double gap = gap(pad, ship);
        return gap >= -SUNK - margin && gap <= reach + margin;
    }

    /** How far the ship's near side is from the pad's top, as if it lay true. */
    static double gap(Region pad, Visitor ship) {
        Direction.Axis axis = pad.facing().getAxis();
        boolean up = pad.facing().getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double top = up ? pad.max().get(axis) + 1 : pad.min().get(axis);
        double off = (ship.middle().get(axis) - top) * (up ? 1 : -1);
        return off - ship.size().get(axis) / 2.0;
    }

    /** Where {@code ship} rests on {@code pad}: straight in from where it is, whole on the pad; null when it is too big for it. */
    @Nullable
    public static Berth berth(Region pad, Visitor ship) {
        BlockPos size = ship.size();
        int[] low = new int[3];
        for (Direction.Axis axis : Direction.Axis.values()) {
            int long_ = size.get(axis);
            int from = pad.min().get(axis), to = pad.max().get(axis);
            if (axis == pad.facing().getAxis()) {
                low[axis.ordinal()] = pad.facing().getAxisDirection() == Direction.AxisDirection.POSITIVE ? to + 1 : from - long_;
            } else if (long_ > to - from + 1) {
                return null;
            } else {
                low[axis.ordinal()] = Math.clamp(Math.round(ship.middle().get(axis) - long_ / 2.0), from, to + 1 - long_);
            }
        }
        int turns = StationMath.quarterTurns(ship.lies());
        BlockPos far = StationMath.rotateY(ship.max().subtract(ship.min()), turns);
        // The lowest corner of the turned box is not the turned lowest corner.
        BlockPos lowest = BlockPos.min(BlockPos.ZERO, far);
        return new Berth(ship.min(), new BlockPos(low[0], low[1], low[2]).subtract(lowest), turns);
    }

    /** How a ship on its way in should move now against the carrier, in its frame: {@code linear} blocks and {@code angular} radians a second. */
    public record Way(Vec3 linear, Vec3 angular, boolean linedUp, boolean arrived) {}

    /**
     * The way in for a ship {@code off} blocks from its berth ({@code off} points to it) that lies {@code lies} and is to lie {@code berth}:
     * first across the pad and true, held off it far enough to turn, then down. Once {@code linedUp} it stays so, and only comes down.
     *
     * @param longest the ship's longest side, whose ends dip as it turns level
     */
    public static Way way(Vec3 off, Quaterniondc lies, Quaterniondc berth, Direction facing, double longest, boolean linedUp, double speed) {
        Vec3 up = Vec3.atLowerCornerOf(facing.getNormal());
        double height = -off.dot(up);
        Vec3 across = off.add(up.scale(height));
        Vector3d turn = turn(lies, berth);
        double angle = turn.length();
        boolean lined = linedUp || across.length() <= LINED_UP && angle <= LINED_UP_ANGLE;
        boolean arrived = lined && off.length() <= ARRIVED && angle <= ARRIVED_ANGLE;
        double aim = lined ? 0 : Math.max(height, clearance(longest, angle));
        Vec3 left = across.add(up.scale(aim - height));
        double distance = left.length();
        Vec3 linear = distance < 1.0e-6 ? Vec3.ZERO : left.scale(Math.min(speed, Math.max(LEAST_SPEED, EASE * distance)) / distance);
        // The last bit is not run past: a step is at most a tick long.
        if (distance < linear.length() / 20) {
            linear = left.scale(20);
        }
        Vector3d angular = angle < 1.0e-6 ? new Vector3d() : turn.mul(Math.min(TURN_RATE, EASE * angle) / angle);
        return new Way(linear, new Vec3(angular.x, angular.y, angular.z), lined, arrived);
    }

    /** How far off the pad a ship {@code longest} blocks long must be to turn by {@code angle} with neither end touching it. */
    static double clearance(double longest, double angle) {
        return 0.1 + longest / 2 * Math.sin(Math.min(angle, Math.PI / 2));
    }

    /** The turn from {@code lies} to {@code berth}, as an axis whose length is the angle, the short way round. */
    static Vector3d turn(Quaterniondc lies, Quaterniondc berth) {
        Quaterniond left = new Quaterniond(berth).mul(new Quaterniond(lies).conjugate()).normalize();
        if (left.w < 0) {
            left.set(-left.x, -left.y, -left.z, -left.w);
        }
        Vector3d axis = new Vector3d(left.x, left.y, left.z);
        double sin = axis.length();
        return sin < 1.0e-9 ? new Vector3d() : axis.mul(2 * Math.atan2(sin, left.w) / sin);
    }
}
