package com.voidreclaimer.probe;

import net.minecraft.world.phys.Vec3;

/**
 * The numbers of a Probe Launcher, pure. The owner wants travel to stay the main way around, so a launcher is short and slow as built and only comes
 * good after many coils. All of it is given the config's numbers, so it can be tested without them.
 */
public final class ProbeMath {
    private static final double SECONDS_PER_TICK = 0.05;
    private static final double BLOCKS_A_UNIT = 1_000.0;

    private ProbeMath() {}

    /** How far a launcher with {@code coils} fires, in blocks. */
    public static double range(int coils, double base, double perCoil) {
        return base + Math.max(0, coils) * perCoil;
    }

    /**
     * A range as a menu's data slot carries it: a slot reaches the client as a 16-bit short, and the config lets a launcher fire up to 1.3 million
     * blocks, so a longer one would arrive wrapped, as a short or even negative range.
     */
    public static int slotRange(double range) {
        return (int) Math.max(0.0, Math.min(Short.MAX_VALUE, range));
    }

    /** Seconds a shot takes for each thousand blocks, falling evenly from {@code slowest} with no coils to {@code fastest} with all of them. */
    public static double secondsPerThousand(int coils, int mostCoils, double slowest, double fastest) {
        double share = mostCoils <= 0 ? 0.0 : Math.min(1.0, Math.max(0, coils) / (double) mostCoils);
        return slowest + (fastest - slowest) * share;
    }

    /** How long a shot of {@code distance} blocks flies, in ticks: never no time at all. */
    public static int flightTicks(double distance, double secondsPerThousand) {
        return Math.max(1, (int) Math.ceil(distance / BLOCKS_A_UNIT * secondsPerThousand / SECONDS_PER_TICK));
    }

    /** The Forge Energy a shot of {@code distance} blocks costs. */
    public static int shotEnergy(double distance, int base, int perThousand) {
        return base + (int) Math.ceil(distance / BLOCKS_A_UNIT * perThousand);
    }

    /** The pixel of a map {@code size} across, {@code radius} blocks from middle to edge, for a place {@code blocks} from the middle. */
    public static int chartPixel(double blocks, double radius, int size) {
        return (int) Math.round(size / 2.0 + blocks / radius * size / 2.0);
    }

    /** The other way: how many blocks from the middle a pixel of that map is. */
    public static double chartWorld(double pixel, double radius, int size) {
        return (pixel - size / 2.0) / (size / 2.0) * radius;
    }

    /** A compass bearing of a direction, from 0 for north clockwise to 359. */
    public static int compass(double x, double z) {
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(x, -z))), 360);
    }

    /** How far a unit direction points up, in degrees, or down when negative. */
    public static int elevation(double y) {
        return (int) Math.round(Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, y)))));
    }

    /** Which stage a capsule shows with {@code left} of its {@code total} ticks to go, from 0 for shut to {@code last} for open. */
    public static int capsuleStage(long left, int total, int last) {
        return total <= 0 ? last : (int) Math.max(0L, Math.min(last, (total - left) * (last + 1) / total));
    }

    /** Whether a target is within reach. */
    public static boolean inRange(double distance, double range) {
        return distance <= range;
    }

    /**
     * How far along the straight line from {@code from} to {@code to} it first meets a ball of {@code radius} round {@code centre}, as a share of
     * the line from 0 to 1: 0 when it starts inside, and -1 when it never meets it (black holes Phase 3, a shot lost to a black hole's edge).
     */
    public static double crossing(Vec3 from, Vec3 to, Vec3 centre, double radius) {
        Vec3 off = from.subtract(centre);
        double outside = off.lengthSqr() - radius * radius;
        if (outside <= 0.0) {
            return 0.0;
        }
        Vec3 line = to.subtract(from);
        double length = line.lengthSqr();
        if (length == 0.0) {
            return -1.0;
        }
        // |off + t line| = radius: length t^2 + 2 half t + outside = 0. From outside, the nearer root is where it first meets the ball.
        double half = off.dot(line);
        double square = half * half - length * outside;
        if (square < 0.0) {
            return -1.0;
        }
        double share = (-half - Math.sqrt(square)) / length;
        return share >= 0.0 && share <= 1.0 ? share : -1.0;
    }
}
