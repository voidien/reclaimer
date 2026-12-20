package com.voidreclaimer.discovery.comet;

import java.util.Random;
import net.minecraft.world.phys.Vec3;

/**
 * A comet's pass through the system: a straight line at a steady speed, nearest to the place it was planned for at the middle of its time
 * (docs/design/world-and-dust.md, "Exploration: discoveries"). Where the head is at any tick is worked out from the start, so the server and
 * every client agree on it from the same few numbers, and nothing about it needs saving but those. Config-free and unit-tested
 * ({@code CometPathTest}).
 *
 * @param start     where the head is at {@code startTick}
 * @param velocity  blocks a tick
 * @param startTick the level's game time the pass starts
 * @param ticks     how long the pass lasts
 */
public record CometPath(Vec3 start, Vec3 velocity, long startTick, int ticks) {
    /** At most this share of the way is up or down, so a pass stays near the height it was planned at and crosses the space players use. */
    static final double MOST_CLIMB = 0.15;

    public CometPath {
        if (ticks <= 0) {
            throw new IllegalArgumentException("a pass lasts at least a tick: " + ticks);
        }
    }

    /**
     * A pass of {@code seconds} at {@code speed} blocks a second whose nearest point to {@code near} is between {@code nearest} and
     * {@code farthest} blocks from it, at the middle of its time, starting at {@code startTick}; the way and the side come from {@code seed}.
     * The way is mostly level (its climb is at most {@link #MOST_CLIMB}) and the nearest point is level with {@code near}, so a pass planned
     * at a player's height crosses that height.
     */
    public static CometPath plan(Vec3 near, long seed, double speed, int seconds, double nearest, double farthest, long startTick) {
        if (speed <= 0 || seconds <= 0 || nearest < 0 || farthest < nearest) {
            throw new IllegalArgumentException("speed " + speed + ", seconds " + seconds + ", nearest " + nearest + ", farthest " + farthest);
        }
        Random random = new Random(seed);
        double yaw = random.nextDouble() * Math.PI * 2;
        double climb = (random.nextDouble() * 2 - 1) * MOST_CLIMB;
        double level = Math.sqrt(1 - climb * climb);
        Vec3 way = new Vec3(Math.cos(yaw) * level, climb, Math.sin(yaw) * level);
        // The side: level, at right angles to the way's level part, to the left or the right.
        Vec3 side = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)).scale(random.nextBoolean() ? 1 : -1);
        double miss = nearest + random.nextDouble() * (farthest - nearest);
        int ticks = seconds * 20;
        Vec3 velocity = way.scale(speed / 20.0);
        Vec3 middle = near.add(side.scale(miss));
        Vec3 start = middle.subtract(velocity.scale(ticks / 2.0));
        return new CometPath(start, velocity, startTick, ticks);
    }

    /** The tick the pass ends. */
    public long endTick() {
        return startTick + ticks;
    }

    /** Whether the pass is under way at {@code tick}. */
    public boolean during(long tick) {
        return tick >= startTick && tick < endTick();
    }

    /** Where the head is at {@code tick}, partway between ticks too; before the start and past the end the line goes on. */
    public Vec3 at(double tick) {
        return start.add(velocity.scale(tick - startTick));
    }

    /** Blocks a second. */
    public double speed() {
        return velocity.length() * 20.0;
    }

    /** The tick, within the pass, at which the head is nearest to {@code point}. */
    public long nearestTick(Vec3 point) {
        double speedSq = velocity.lengthSqr();
        if (speedSq == 0) {
            return startTick;
        }
        double t = point.subtract(start).dot(velocity) / speedSq;
        return startTick + Math.round(Math.max(0, Math.min(ticks, t)));
    }

    /** How near the head comes to {@code point} during the pass. */
    public double nearestDistance(Vec3 point) {
        return at(nearestTick(point)).distanceTo(point);
    }
}
