package com.voidreclaimer.ship.motion;

import com.voidreclaimer.body.BodyBoxes;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The first thing a fast ship would meet in one physics step, for the ship layer's sweep. Sable checks for contacts once a step, so a
 * ship that goes further in a step than its own thickness and a wall's can pass straight through the wall. This sweeps the ship's boxes
 * ({@link ShipShape}, turned with the ship) along the step's move against everything in the way, each going its own move, and gives the
 * earliest meeting. A box already in something may stay as deep as it is, as the hit boxes of big bodies may: sliding along a wall it
 * touches meets nothing, going deeper meets it at once. Pure, so it is unit tested.
 */
public final class ShipSweep {
    /** Boxes that only touch the swept path still count. */
    private static final double TOUCH = 1.0E-6;

    private ShipSweep() {}

    /** Something a ship could meet in a step: its box, how far it goes itself in the step, and the room it sweeps, worked out once. */
    public record Obstacle(BodyBoxes.Box box, Vector3dc step, AABB reach) {
        public static Obstacle of(BodyBoxes.Box box, Vector3dc step) {
            return new Obstacle(box, step, box.bounds().expandTowards(step.x(), step.y(), step.z()).inflate(TOUCH));
        }
    }

    /** The first meeting in a step: how far through it, as a fraction, which obstacle and which of the ship's boxes, and the way from the ship into it, unit long. */
    public record Hit(double time, int obstacle, int box, Vector3dc into) {}

    /** The earliest of {@code ship}'s boxes, going {@code step}, meeting any of {@code obstacles}, or empty if none does within the step. */
    public static Optional<Hit> firstHit(List<BodyBoxes.Box> ship, Vector3dc step, List<Obstacle> obstacles) {
        return firstHit(ship, step, obstacles, Set.of());
    }

    /** The same, leaving out the obstacles at the indices in {@code skip}. */
    public static Optional<Hit> firstHit(List<BodyBoxes.Box> ship, Vector3dc step, List<Obstacle> obstacles, Set<Integer> skip) {
        Hit best = null;
        for (int b = 0; b < ship.size(); b++) {
            BodyBoxes.Box box = ship.get(b);
            AABB bounds = box.bounds();
            AABB swept = bounds.expandTowards(step.x(), step.y(), step.z()).inflate(TOUCH);
            double deepest = deepest(box, bounds, obstacles, skip);
            for (int i = 0; i < obstacles.size(); i++) {
                Obstacle obstacle = obstacles.get(i);
                if (skip.contains(i) || !swept.intersects(obstacle.reach())) {
                    continue;
                }
                Optional<BodyBoxes.Meeting> meeting = BodyBoxes.firstContact(box, new Vector3d(step).sub(obstacle.step()), obstacle.box(), deepest);
                if (meeting.isPresent() && (best == null || meeting.get().time() < best.time())) {
                    best = new Hit(meeting.get().time(), i, b, meeting.get().into());
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * Where two boxes that touch meet: the middle of where their bounds overlap, or {@code ours}'s middle brought into {@code theirs}
     * along an axis they don't overlap on. Inside both, so a ship's turn is measured where it touches, not at the middle of a wall forty
     * blocks across.
     */
    public static Vector3d touching(BodyBoxes.Box ours, BodyBoxes.Box theirs) {
        AABB a = ours.bounds();
        AABB b = theirs.bounds();
        return new Vector3d(meet(a.minX, a.maxX, b.minX, b.maxX, ours.middle().x()), meet(a.minY, a.maxY, b.minY, b.maxY, ours.middle().y()),
                meet(a.minZ, a.maxZ, b.minZ, b.maxZ, ours.middle().z()));
    }

    private static double meet(double ourMin, double ourMax, double theirMin, double theirMax, double ourMiddle) {
        double low = Math.max(ourMin, theirMin);
        double high = Math.min(ourMax, theirMax);
        return low <= high ? (low + high) / 2.0 : Math.max(theirMin, Math.min(theirMax, ourMiddle));
    }

    /**
     * How near the way a ship presses another must be to the way that one is held against a wall, as the cosine between them, for the
     * wall to take the press: a ship hit side-on along a wall it is held against is shoved along it.
     */
    public static final double PRESSING = 0.5;

    /**
     * Whether a ship going {@code velocity}, meeting another along {@code way}, presses that other toward the wall it is held against along
     * {@code heldInto}: the meeting is toward the wall, and so is the ship itself.
     */
    public static boolean pressing(Vector3dc way, Vector3dc heldInto, Vector3dc velocity) {
        return way.dot(heldInto) >= PRESSING && velocity.dot(heldInto) > 0.0;
    }

    /** How fast a ship going {@code velocity} leaves the wall it is held against along {@code heldInto}; 0 if it isn't leaving it. */
    public static double leaving(Vector3dc velocity, Vector3dc heldInto) {
        return Math.max(0.0, -velocity.dot(heldInto));
    }

    /**
     * How fast two ships close along {@code way} where they touch, from how fast that point of one goes against the other's
     * ({@code relative}) and how fast their middles do ({@code straight}): the slower, so a turn alone never kicks a ship off what it
     * touches; 0 or less if they aren't closing.
     */
    public static double closing(Vector3dc relative, Vector3dc straight, Vector3dc way) {
        return Math.min(relative.dot(way), straight.dot(way));
    }

    /** How far {@code box} is already into the deepest of {@code obstacles}: it may stay that deep. */
    private static double deepest(BodyBoxes.Box box, AABB bounds, List<Obstacle> obstacles, @Nullable Set<Integer> skip) {
        double deepest = 0.0;
        for (int i = 0; i < obstacles.size(); i++) {
            Obstacle obstacle = obstacles.get(i);
            if ((skip != null && skip.contains(i)) || !bounds.intersects(obstacle.reach()) || !bounds.intersects(obstacle.box().bounds())) {
                continue;
            }
            Optional<Vector3d> out = BodyBoxes.push(box, obstacle.box());
            if (out.isPresent()) {
                deepest = Math.max(deepest, out.get().length());
            }
        }
        return deepest;
    }
}
