package com.voidreclaimer.station;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * Pure helpers for setting a ship down as blocks: a ship can only be placed back into the world turned by whole quarter
 * turns about the vertical, so its orientation is snapped to the nearest one and must be level enough to begin with.
 */
public final class StationMath {
    /** How far from upright (degrees) a ship may lean and still be set down. */
    public static final double LEVEL_TOLERANCE_DEGREES = 10.0;

    private StationMath() {}

    /**
     * Whole Replicator steps to make at game tick {@code tick} at {@code speed} steps per tick (at least 1): the steps
     * made by the end of this tick less those made before it, so over any run of ticks they add up to the speed times
     * the ticks, give or take one. A speed of 1.5 makes 1, 2, 1, 2 and so on.
     */
    public static int stepsAt(double speed, long tick) {
        double rate = Double.isFinite(speed) ? Math.max(1.0, speed) : 1.0;
        long before = (long) Math.floor(tick * rate);
        long after = (long) Math.floor((tick + 1) * rate);
        return (int) Math.max(1, after - before);
    }

    /**
     * A station perk of {@code multiplier} (1 = no bonus) given at {@code share} of its strength, 0 to 1: a Station Anchor gives a
     * share of a Station Core's perks, so a 1.5 times range at a quarter share is 1.125 times.
     */
    public static double scaled(double multiplier, double share) {
        return 1.0 + (multiplier - 1.0) * share(share);
    }

    /** {@code share} kept to 0 to 1; anything not a number is none. */
    public static double share(double share) {
        return Double.isFinite(share) ? Math.clamp(share, 0.0, 1.0) : 0.0;
    }

    /**
     * The nearest number of quarter turns about Y (0 to 3) that {@code orientation} (ship frame to world) amounts to,
     * in the sense of {@code Vec3.yRot}: the ship's own +Z turned by {@code quarterTurns * 90} degrees points where its
     * +Z points in the world.
     */
    public static int quarterTurns(Quaterniondc orientation) {
        Vector3d forward = orientation.transform(new Vector3d(0, 0, 1));
        double yaw = Math.atan2(forward.x, forward.z);
        int turns = (int) Math.round(yaw / (Math.PI / 2.0));
        return Math.floorMod(turns, 4);
    }

    /**
     * How far, in degrees (0 to 45), {@code orientation}'s yaw is from the nearest quarter turn: a docking visitor must
     * be within tolerance of one for its blocks to join the station's grid.
     */
    public static double yawResidualDegrees(Quaterniondc orientation) {
        Vector3d forward = orientation.transform(new Vector3d(0, 0, 1));
        double yaw = Math.toDegrees(Math.atan2(forward.x, forward.z));
        double nearest = Math.round(yaw / 90.0) * 90.0;
        return Math.abs(yaw - nearest);
    }

    /** Whether the ship's up is within {@code toleranceDegrees} of straight up. */
    public static boolean isLevel(Quaterniondc orientation, double toleranceDegrees) {
        Vector3d up = orientation.transform(new Vector3d(0, 1, 0));
        return up.y >= Math.cos(Math.toRadians(toleranceDegrees));
    }

    /** How far, in degrees (0 to 180), the ship's up leans from straight up: what "off level" means to the player. */
    public static double tiltDegrees(Quaterniondc orientation) {
        Vector3d up = orientation.transform(new Vector3d(0, 1, 0));
        return Math.toDegrees(Math.acos(Math.clamp(up.y / Math.max(up.length(), 1.0e-9), -1.0, 1.0)));
    }

    /**
     * How far the point x, y, z is from the blocks min to max (inclusive block coordinates, so the far faces are at max + 1),
     * 0 inside them: how far a docking visitor's hull is from a clamp's face.
     */
    public static double distanceToBlocks(double x, double y, double z, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return nearestInBlocks(x, y, z, minX, minY, minZ, maxX, maxY, maxZ).distance(x, y, z);
    }

    /**
     * The point of the blocks min to max (inclusive block coordinates, the far faces at max + 1) nearest x, y, z, the point itself when
     * inside them: where a docking visitor's hull is nearest a clamp's face, whose speed is the hull's there and not far outside it.
     */
    public static Vector3d nearestInBlocks(double x, double y, double z, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return new Vector3d(Math.clamp(x, minX, maxX + 1.0), Math.clamp(y, minY, maxY + 1.0), Math.clamp(z, minZ, maxZ + 1.0));
    }

    /** A block offset turned by {@code quarterTurns} quarter turns about Y, as {@code Vec3.yRot} would turn it. */
    public static BlockPos rotateY(BlockPos offset, int quarterTurns) {
        int x = offset.getX(), z = offset.getZ();
        return switch (Math.floorMod(quarterTurns, 4)) {
            case 1 -> new BlockPos(z, offset.getY(), -x);
            case 2 -> new BlockPos(-x, offset.getY(), -z);
            case 3 -> new BlockPos(-z, offset.getY(), x);
            default -> offset;
        };
    }

    /**
     * A point's offset from the lower corner of the block the turn is about, turned with the blocks: {@link #rotateY} turns a block's place about that
     * block, so its middle, not its corner, is what stays. Turned about the corner, a point would end up to 1.4 blocks off the blocks round it.
     */
    public static Vec3 rotatePoint(Vec3 offset, int quarterTurns) {
        double x = offset.x - 0.5, z = offset.z - 0.5;
        return switch (Math.floorMod(quarterTurns, 4)) {
            case 1 -> new Vec3(z + 0.5, offset.y, -x + 0.5);
            case 2 -> new Vec3(-x + 0.5, offset.y, -z + 0.5);
            case 3 -> new Vec3(-z + 0.5, offset.y, x + 0.5);
            default -> offset;
        };
    }

    /** The block-state rotation that goes with {@code quarterTurns} in Sable's assembly transform ({@code 4 - ordinal}). */
    public static Rotation blockRotation(int quarterTurns) {
        return Rotation.values()[Math.floorMod(4 - Math.floorMod(quarterTurns, 4), 4)];
    }
}
