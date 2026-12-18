package com.voidreclaimer.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Rock with a shape cut in it, or laid by an angle, in one line: a collision or hold test states its groove, ramp, slot or slanted shaft
 * as {@code Wedges.rock(from, to).less(Wedges.shaft(through, 45, 0.9, -1, Wedges.OPEN))} and lays it with {@link #lay}, instead of a
 * loop of its own (n1128f-wedges-builder, from the crease-slide review).
 *
 * <p>Every shape is decided by the middle of each cell, so the pure part ({@link Shape#solid}, {@link Shape#solidCells}) needs no level and
 * is unit-tested ({@code WedgesTest}). An angle is in degrees, turned from the world's up toward east (about the z axis): 0 is straight up,
 * 90 lies along east. A cut's {@code from} and {@code to} are blocks along its axis from {@code through}; {@link #OPEN} leaves an end open.
 */
public final class Wedges {
    /** An end a cut does not have. */
    public static final double OPEN = Double.POSITIVE_INFINITY;

    private Wedges() {
    }

    /** A region of space, read at a cell's middle. */
    @FunctionalInterface
    public interface Region {
        boolean contains(Vec3 point);

        default Region or(Region other) {
            return point -> contains(point) || other.contains(point);
        }

        default Region and(Region other) {
            return point -> contains(point) && other.contains(point);
        }
    }

    /**
     * The cells from {@code from} to {@code to} (both corners in) that are rock: those whose middle is in {@code solid}. Cells of the box
     * that are not rock are air.
     */
    public record Shape(BlockPos from, BlockPos to, Region solid) {
        /** Whether {@code cell} is rock: in the box, and its middle in the shape. */
        public boolean solid(BlockPos cell) {
            return cell.getX() >= Math.min(from.getX(), to.getX()) && cell.getX() <= Math.max(from.getX(), to.getX())
                    && cell.getY() >= Math.min(from.getY(), to.getY()) && cell.getY() <= Math.max(from.getY(), to.getY())
                    && cell.getZ() >= Math.min(from.getZ(), to.getZ()) && cell.getZ() <= Math.max(from.getZ(), to.getZ())
                    && solid.contains(Vec3.atCenterOf(cell));
        }

        /** The rock's cells, in {@link BlockPos#betweenClosed} order. */
        public List<BlockPos> solidCells() {
            List<BlockPos> cells = new ArrayList<>();
            for (BlockPos cell : box()) {
                if (solid.contains(Vec3.atCenterOf(cell))) {
                    cells.add(cell.immutable());
                }
            }
            return cells;
        }

        /** Every cell of the box, rock or air. */
        public Iterable<BlockPos> box() {
            return BlockPos.betweenClosed(from, to);
        }

        /** This rock less what {@code cut} takes. */
        public Shape less(Region cut) {
            Region kept = solid;
            return new Shape(from, to, point -> kept.contains(point) && !cut.contains(point));
        }

        /** Only the part of this rock inside {@code region}. */
        public Shape within(Region region) {
            return new Shape(from, to, solid.and(region));
        }
    }

    /** A solid box of rock from {@code from} to {@code to}, both corners in. */
    public static Shape rock(BlockPos from, BlockPos to) {
        return new Shape(from.immutable(), to.immutable(), point -> true);
    }

    /** The way along a cut turned {@code degrees} from up toward east. */
    public static Vec3 axis(double degrees) {
        double turn = Math.toRadians(degrees);
        return new Vec3(Math.sin(turn), Math.cos(turn), 0.0);
    }

    /** Across a cut turned {@code degrees}: the axis's own east, in the x-y plane. */
    private static Vec3 side(double degrees) {
        double turn = Math.toRadians(degrees);
        return new Vec3(Math.cos(turn), -Math.sin(turn), 0.0);
    }

    /**
     * A round shaft of {@code radius} along the axis through {@code through}, turned {@code degrees} from up toward east, from
     * {@code from} to {@code to} blocks along it.
     */
    public static Region shaft(Vec3 through, double degrees, double radius, double from, double to) {
        return shaft(through, axis(degrees), radius, from, to);
    }

    /** {@link #shaft(Vec3, double, double, double, double)} along a way given as a vector (made unit here). */
    public static Region shaft(Vec3 through, Vec3 way, double radius, double from, double to) {
        Vec3 up = way.normalize();
        return point -> {
            Vec3 off = point.subtract(through);
            double along = off.dot(up);
            return along >= from && along <= to && off.subtract(up.scale(along)).length() <= radius;
        };
    }

    /**
     * A slot with a rectangular section along the axis through {@code through}, turned {@code degrees} from up toward east: within
     * {@code halfWidth} of the axis across it in the turn's plane, within {@code halfDepth} along z, from {@code from} to {@code to}
     * blocks along it. At 0 degrees through a cell's middle it is the cells with |dx| at most {@code halfWidth} and |dz| at most
     * {@code halfDepth}: a slot, a pit or a straight shaft.
     */
    public static Region slot(Vec3 through, double degrees, double halfWidth, double halfDepth, double from, double to) {
        Vec3 up = axis(degrees);
        Vec3 side = side(degrees);
        return point -> {
            Vec3 off = point.subtract(through);
            double along = off.dot(up);
            return along >= from && along <= to && Math.abs(off.dot(side)) <= halfWidth && Math.abs(off.z) <= halfDepth;
        };
    }

    /**
     * Everything under a ramp: the half of space below the plane through {@code through} whose slope rises {@code degrees} toward east
     * (its up turned {@code degrees} from the world's up toward west). Laid within a box, it is a staircase of that angle.
     */
    public static Region ramp(Vec3 through, double degrees) {
        Vec3 up = axis(-degrees);
        return point -> point.subtract(through).dot(up) <= 0.0;
    }

    /**
     * A groove along z: rock under two ramps that meet in its bottom line through {@code through}, each face {@code degrees} from the
     * floor, one rising toward west and one toward east (the crease-slide's wedge, in blocks).
     */
    public static Region groove(Vec3 through, double degrees) {
        return ramp(through, degrees).or(ramp(through, -degrees));
    }

    /** Lays {@code shape}: its rock cells as {@code rock}, its other cells as air, with {@code flags} as {@code setBlock}'s. */
    public static void lay(ServerLevel level, Shape shape, BlockState rock, int flags) {
        for (BlockPos cell : shape.box()) {
            level.setBlock(cell, shape.solid.contains(Vec3.atCenterOf(cell)) ? rock : Blocks.AIR.defaultBlockState(), flags);
        }
    }

    /** Sets every cell of {@code shape}'s box to air. */
    public static void clear(ServerLevel level, Shape shape, int flags) {
        for (BlockPos cell : shape.box()) {
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), flags);
        }
    }
}
