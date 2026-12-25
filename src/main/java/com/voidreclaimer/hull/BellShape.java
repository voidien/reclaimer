package com.voidreclaimer.hull;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The lines of an Engine Bell, in sixteenths of a block, as if it stood on a floor with its mouth up: a mount {@link #MOUNT} thick over its whole
 * square, a chamber on it, a throat, and a wall that opens fast and then straightens toward the lip, as a real nozzle's does. It is as wide
 * as its square and about three quarters as long, so a big one stands out behind its blocks, and is cut shorter where something is in the way.
 */
public final class BellShape {
    /** How thick the plate is that every block of a bell has, and that is its model in the chunk. */
    public static final int MOUNT = 3;
    /** The gap from the lip to the edge of the bell's square. */
    static final float CLEAR = 0.25f;
    private static final VoxelShape[] MADE = new VoxelShape[Direction.values().length * 7 * 6 * 6];

    private BellShape() {}

    /** Sides round the bell: always a multiple of four, so one lies flat along each edge of the square. */
    public static int sides(int size) {
        return size < 3 ? 8 : size < 5 ? 12 : 16;
    }

    /** From the foot of the mount to the lip, with nothing in the way. */
    public static float length(int size) {
        return size == 1 ? 16 : 4 + 12 * size;
    }

    /** Rows of blocks a bell of {@code size} would reach through, its own included. */
    public static int rows(int size) {
        return (int) Math.ceil(length(size) / 16);
    }

    /** From the foot of the mount to the lip with {@code rows} rows to stand in, its own the first. */
    public static float length(int size, int rows) {
        return Math.min(length(size), 16 * Math.max(1, rows)) - 0.05f;
    }

    /** The lip's outer radius, to the middle of a side. */
    public static float lip(int size) {
        return 8 * size - CLEAR;
    }

    public static float chamber(int size) {
        return size == 1 ? 4.5f : 3.6f * size;
    }

    public static float throat(int size) {
        return size == 1 ? 3 : 2.6f * size;
    }

    /** Where the throat is, for a bell of {@code length}. */
    public static float throatAt(float length) {
        return MOUNT + (length - MOUNT) * 0.2f;
    }

    /** The wall's outer radius at {@code height}, from the throat up. */
    public static float wall(int size, float length, float height) {
        float from = throatAt(length);
        double share = Math.max(0, Math.min(1, (height - from) / (length - from)));
        return throat(size) + (lip(size) - thick(size) - throat(size)) * (float) Math.pow(share, 0.62);
    }

    /** How far the lip and the hoops stand out from the wall. */
    public static float thick(int size) {
        return 0.5f + 0.15f * size;
    }

    /**
     * What one block of a bell takes up: its piece of the mount, and as much of the bell as is in the block's own row. What stands out past that
     * row stops nothing: a block's shape is worked out from its state alone, and what is behind an engine is empty space.
     */
    static VoxelShape boxes(Direction facing, BellSquares.Place place) {
        int at = ((facing.ordinal() * 7 + place.size()) * 6 + place.across()) * 6 + place.up();
        VoxelShape made = MADE[at];
        if (made == null) {
            made = Shapes.create(OnFace.turned(facing, new AABB(0, 0, 0, 1, MOUNT / 16.0, 1)));
            float radius = place.size() == 1 ? lip(1) : wall(place.size(), length(place.size()), 16);
            double half = place.size() / 2.0;
            Direction.Axis axis = facing.getAxis();
            // The part of a square round the bell's axis that is in this block, unless only the square's corner reaches in and not the round bell.
            double fromAcross = Math.max(0, half - radius / 16 - place.across());
            double toAcross = Math.min(1, half + radius / 16 - place.across());
            double fromUp = Math.max(0, half - radius / 16 - place.up());
            double toUp = Math.min(1, half + radius / 16 - place.up());
            double nearAcross = Math.max(0, Math.max(place.across() - half, half - place.across() - 1));
            double nearUp = Math.max(0, Math.max(place.up() - half, half - place.up() - 1));
            if (toAcross > fromAcross && toUp > fromUp && Math.hypot(nearAcross, nearUp) < radius / 16) {
                double low = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? MOUNT / 16.0 : 0;
                double high = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 1 - MOUNT / 16.0;
                made = Shapes.or(made, Shapes.create(switch (axis) {
                    case X -> new AABB(low, fromUp, fromAcross, high, toUp, toAcross);
                    case Y -> new AABB(fromAcross, low, fromUp, toAcross, high, toUp);
                    case Z -> new AABB(fromAcross, fromUp, low, toAcross, toUp, high);
                }));
            }
            MADE[at] = made;
        }
        return made;
    }
}
