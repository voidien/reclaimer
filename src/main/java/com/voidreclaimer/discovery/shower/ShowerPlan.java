package com.voidreclaimer.discovery.shower;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * A rock shower's rocks, worked out from the run's spot, seed and start (docs/design/world-and-dust.md, "Exploration: discoveries", item
 * 9): {@code count} rocks spread over a disc {@code distance} blocks upstream of the spot, each on a straight line along one shared, mostly
 * level way, so they drift past the spot side by side. Config-free and unit-tested ({@code ShowerPlanTest}).
 */
public final class ShowerPlan {
    /** At most this share of the shared way is up or down. */
    static final double MOST_CLIMB = 0.1;
    /** Each rock's speed strays at most this share from the shower's. */
    static final double SPEED_STRAY = 0.1;
    /** Each rock's way strays at most this share of its speed off the shared way, so the lines stay roughly parallel. */
    static final double WAY_STRAY = 0.05;
    private static final long SALT = 0x5_40E_45L;

    private ShowerPlan() {}

    /**
     * One rock of a shower.
     *
     * @param start     where its middle is at {@code startTick}
     * @param velocity  blocks a tick
     * @param startTick the game time the run started
     * @param radius    its radius in blocks
     * @param seed      its own seed, for its shape, its ore and its tumble
     */
    public record Rock(Vec3 start, Vec3 velocity, long startTick, double radius, long seed) {
        /** Where its middle is at {@code tick}. */
        public Vec3 at(double tick) {
            return start.add(velocity.scale(tick - startTick));
        }
    }

    /**
     * The rocks of a shower near {@code spot}: {@code countMin} to {@code countMax} of them, each of radius {@code radiusMin} to
     * {@code radiusMax}, starting about {@code distance} upstream of the spot within {@code spread} of the way's line through it, and
     * moving at about {@code speed} blocks a second along the shared way.
     */
    public static List<Rock> plan(Vec3 spot, long seed, int countMin, int countMax, double radiusMin, double radiusMax, double distance,
            double spread, double speed, long startTick) {
        if (countMin < 0 || countMax < countMin || radiusMin <= 0 || radiusMax < radiusMin || speed <= 0) {
            throw new IllegalArgumentException("count " + countMin + ".." + countMax + ", radius " + radiusMin + ".." + radiusMax + ", speed " + speed);
        }
        Random random = new Random(seed ^ SALT);
        Vec3 way = way(random);
        Vec3 side = new Vec3(-way.z, 0, way.x).normalize();
        Vec3 up = side.cross(way).normalize();
        Vec3 middle = spot.subtract(way.scale(distance));
        int count = countMin + random.nextInt(countMax - countMin + 1);
        List<Rock> rocks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double radius = radiusMin + random.nextDouble() * (radiusMax - radiusMin);
            Vec3 start = middle.add(side.scale((random.nextDouble() * 2 - 1) * spread))
                    .add(up.scale((random.nextDouble() * 2 - 1) * spread / 2))
                    .add(way.scale((random.nextDouble() * 2 - 1) * spread / 2));
            double own = speed * (1 + (random.nextDouble() * 2 - 1) * SPEED_STRAY);
            Vec3 stray = side.scale((random.nextDouble() * 2 - 1) * WAY_STRAY).add(up.scale((random.nextDouble() * 2 - 1) * WAY_STRAY));
            Vec3 velocity = way.add(stray).normalize().scale(own / 20.0);
            rocks.add(new Rock(start, velocity, startTick, radius, random.nextLong()));
        }
        return rocks;
    }

    private static Vec3 way(Random random) {
        double yaw = random.nextDouble() * Math.PI * 2;
        double climb = (random.nextDouble() * 2 - 1) * MOST_CLIMB;
        double level = Math.sqrt(1 - climb * climb);
        return new Vec3(Math.cos(yaw) * level, climb, Math.sin(yaw) * level);
    }

    /** Whether the block at {@code offset} of a rock of {@code seed} is ore, about {@code share} of them. */
    public static boolean ore(BlockPos offset, long seed, double share) {
        return unit(seed, offset) < share;
    }

    /** Which of {@code kinds} ores a rock of {@code seed} holds: one kind a rock. */
    public static int oreKind(long seed, int kinds) {
        return kinds <= 0 ? -1 : (int) Math.floorMod(mix(seed ^ 0x0BE_0BEL), (long) kinds);
    }

    private static double unit(long seed, BlockPos offset) {
        return (mix(seed ^ SALT ^ offset.asLong() * 0x9E37_79B9_7F4A_7C15L) >>> 11) * 0x1.0p-53;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58_476D_1CE4_E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D0_49BB_1331_11EBL;
        return z ^ (z >>> 31);
    }
}
