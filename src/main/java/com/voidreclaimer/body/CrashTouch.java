package com.voidreclaimer.body;

import javax.annotation.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Whether a hull block really touches the block it met (i150, the reviewer's touch test): two unit cubes, each turned its own way, the
 * hull's grown on every side by a little and by a tick at its speed now. A ship braked to a stop short of a wall touches nothing there,
 * so the stop is its own braking, not a crash. Config-free and touching no game state, so it can be unit-tested.
 */
public final class CrashTouch {
    /** How much the hull block's box is grown on every side, in blocks, before a tick at its speed is added: rounding and contact slop. */
    public static final double GROW = 0.1;

    private CrashTouch() {}

    /**
     * Whether the unit cube at {@code hull}, its edges along {@code hullAxes} (three unit vectors) and grown by {@code grow} on every side,
     * overlaps the unit cube at {@code met}, its edges along {@code metAxes}: the separating axis test on the fifteen axes two boxes have.
     * Faces that only meet count as touching.
     */
    public static boolean touches(Vector3dc hull, Vector3dc[] hullAxes, double grow, Vector3dc met, Vector3dc[] metAxes) {
        return touches(hull, hullAxes, grow, met, metAxes, 0.0);
    }

    /**
     * As {@link #touches(Vector3dc, Vector3dc[], double, Vector3dc, Vector3dc[])}, with the met block's box grown by {@code metGrow} on
     * every side too: how far its collision shape reaches past its cell, as a fence's top does ({@link #overhang}).
     */
    public static boolean touches(Vector3dc hull, Vector3dc[] hullAxes, double grow, Vector3dc met, Vector3dc[] metAxes, double metGrow) {
        double hullHalf = 0.5 + Math.max(0.0, grow);
        double metHalf = 0.5 + Math.max(0.0, metGrow);
        Vector3d between = new Vector3d(met).sub(hull);
        Vector3d axis = new Vector3d();
        for (int i = 0; i < 3; i++) {
            if (apart(between, hullAxes[i], hullHalf, hullAxes, metHalf, metAxes)) {
                return false;
            }
            if (apart(between, metAxes[i], hullHalf, hullAxes, metHalf, metAxes)) {
                return false;
            }
        }
        for (Vector3dc a : hullAxes) {
            for (Vector3dc b : metAxes) {
                a.cross(b, axis);
                // Two edges along the same line give no axis of their own: the face axes cover that case.
                if (axis.lengthSquared() > 1.0e-12 && apart(between, axis.normalize(), hullHalf, hullAxes, metHalf, metAxes)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * How far a block's collision shape, its bounds in its own cell (0 to 1 on each axis), reaches past that cell on any side: 0.5 for a
     * fence or a wall, 0 for a full block, a slab or no shape at all.
     */
    public static double overhang(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return Math.max(0.0, Math.max(Math.max(-minX, Math.max(-minY, -minZ)), Math.max(maxX - 1.0, Math.max(maxY - 1.0, maxZ - 1.0))));
    }

    /**
     * How far the hull's box, its edges along {@code hullAxes} and grown by {@code grow}, reaches from its centre along each of
     * {@code frame}'s three axes: the half-size of the box that holds it, in another block's own frame, so the cells it could touch can
     * be looked through.
     */
    public static Vector3d reach(Vector3dc[] hullAxes, double grow, Vector3dc[] frame) {
        double half = 0.5 + Math.max(0.0, grow);
        double[] out = new double[3];
        for (int k = 0; k < 3; k++) {
            for (int i = 0; i < 3; i++) {
                out[k] += half * Math.abs(hullAxes[i].dot(frame[k]));
            }
        }
        return new Vector3d(out[0], out[1], out[2]);
    }

    /** The blocks near a hull block, in their owner's own frame: how far the shape of the block in a cell reaches past it, NaN for none. */
    @FunctionalInterface
    public interface Cells {
        /** How far the shape of the owner's block in the cell at {@code x, y, z} reaches past it; NaN where the owner has none there. */
        double overhang(int x, int y, int z);
    }

    /**
     * The cell nearest the hull block whose block it touches, all in the frame of what it met (the world's, or the met ship's plot, its
     * blocks along its own axes): the hull block at {@code hull}, its edges along {@code hullAxes} (in that frame) and grown by
     * {@code grow}, looked at against every cell its box can reach, and cells whose shape reaches up to {@code shapeReach} past them; null
     * if it touches none. A corner that hits first goes off along the wall, so the block met along its change of speed can be the one
     * beside the block it touches.
     */
    @Nullable
    public static int[] nearestTouched(Vector3dc hull, Vector3dc[] hullAxes, double grow, double shapeReach, Cells cells) {
        Vector3dc[] own = worldAxes();
        Vector3d half = reach(hullAxes, grow, own).add(shapeReach, shapeReach, shapeReach);
        int x0 = (int) Math.floor(hull.x() - half.x - 1.0e-6);
        int y0 = (int) Math.floor(hull.y() - half.y - 1.0e-6);
        int z0 = (int) Math.floor(hull.z() - half.z - 1.0e-6);
        int x1 = (int) Math.floor(hull.x() + half.x);
        int y1 = (int) Math.floor(hull.y() + half.y);
        int z1 = (int) Math.floor(hull.z() + half.z);
        int[] nearest = null;
        double best = Double.MAX_VALUE;
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    double over = cells.overhang(x, y, z);
                    if (Double.isNaN(over)) {
                        continue;
                    }
                    Vector3d centre = new Vector3d(x + 0.5, y + 0.5, z + 0.5);
                    double distance = centre.distanceSquared(hull);
                    if (distance < best && touches(hull, hullAxes, grow, centre, own, over)) {
                        nearest = new int[] {x, y, z};
                        best = distance;
                    }
                }
            }
        }
        return nearest;
    }

    /** The world's own axes: a block of the world, or a ship that has not turned. */
    public static Vector3dc[] worldAxes() {
        return new Vector3dc[] {new Vector3d(1.0, 0.0, 0.0), new Vector3d(0.0, 1.0, 0.0), new Vector3d(0.0, 0.0, 1.0)};
    }

    /** Whether the two boxes' shadows on {@code axis} (a unit vector) leave a gap between them. */
    private static boolean apart(Vector3dc between, Vector3dc axis, double hullHalf, Vector3dc[] hullAxes, double metHalf, Vector3dc[] metAxes) {
        double hullReach = 0.0;
        double metReach = 0.0;
        for (int i = 0; i < 3; i++) {
            hullReach += hullHalf * Math.abs(hullAxes[i].dot(axis));
            metReach += metHalf * Math.abs(metAxes[i].dot(axis));
        }
        return Math.abs(between.dot(axis)) > hullReach + metReach + 1.0e-9;
    }
}
