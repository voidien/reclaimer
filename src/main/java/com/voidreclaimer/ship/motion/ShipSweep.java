package com.voidreclaimer.ship.motion;

import com.voidreclaimer.body.BodyBoxes;
import java.util.ArrayList;
import java.util.Collections;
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
    /** How many pieces a turning ship's box is cut into along one of its axes at most ({@link #pieces}). */
    static final int MOST_CUTS = 16;
    /** How many pieces one box is cut into at most: past this they are made bigger. */
    static final int MOST_PIECES = 64;
    /** How many pieces all of one ship's boxes are cut into at most: past this every piece is made bigger, so a big spinning ship stays cheap. */
    static final int MOST_SHIP_PIECES = 512;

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
        return firstHit(ship, Collections.nCopies(ship.size(), step), obstacles, skip);
    }

    /**
     * The same, each of {@code ship}'s boxes going its own step in {@code steps}: a ship that turns moves each part of itself its own way
     * ({@link #pieces}).
     */
    public static Optional<Hit> firstHit(List<BodyBoxes.Box> ship, List<? extends Vector3dc> steps, List<Obstacle> obstacles, Set<Integer> skip) {
        return firstHit(ship, steps, obstacles, skip, Set.of());
    }

    /** One of {@code ship}'s boxes and one obstacle, as a key for {@code pairs} in {@link #firstHit}. */
    public static long pair(int box, int obstacle) {
        return ((long) box << 32) | (obstacle & 0xFFFFFFFFL);
    }

    /**
     * The same, also leaving out each box and obstacle pair in {@code pairs} ({@link #pair}): one piece of a turning ship that touches a wall
     * and parts from it is done with that wall, while its other pieces may still go into it.
     */
    public static Optional<Hit> firstHit(List<BodyBoxes.Box> ship, List<? extends Vector3dc> steps, List<Obstacle> obstacles, Set<Integer> skip,
                                         Set<Long> pairs) {
        Hit best = null;
        for (int b = 0; b < ship.size(); b++) {
            BodyBoxes.Box box = ship.get(b);
            Vector3dc step = steps.get(b);
            AABB bounds = box.bounds();
            AABB swept = bounds.expandTowards(step.x(), step.y(), step.z()).inflate(TOUCH);
            double deepest = deepest(box, bounds, obstacles, skip);
            for (int i = 0; i < obstacles.size(); i++) {
                Obstacle obstacle = obstacles.get(i);
                if (skip.contains(i) || (!pairs.isEmpty() && pairs.contains(pair(b, i))) || !swept.intersects(obstacle.reach())) {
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
     * How far the furthest corner of {@code bounds} is from {@code centre}: no part of a ship inside {@code bounds} turning about
     * {@code centre} is further from it, so its turn moves no part faster than its spin times this.
     */
    public static double farthest(Vector3dc centre, AABB bounds) {
        double x = Math.max(Math.abs(bounds.minX - centre.x()), Math.abs(bounds.maxX - centre.x()));
        double y = Math.max(Math.abs(bounds.minY - centre.y()), Math.abs(bounds.maxY - centre.y()));
        double z = Math.max(Math.abs(bounds.minZ - centre.z()), Math.abs(bounds.maxZ - centre.z()));
        return Math.sqrt(x * x + y * y + z * z);
    }

    /**
     * How far the furthest corner of {@code box} is from {@code centre}: the reach of a ship's turn from its own boxes, closer than its
     * box in the world, which for a ring spun for gravity was up to the square root of 3 times too far and swept it every step.
     */
    public static double farthest(Vector3dc centre, BodyBoxes.Box box) {
        double most = 0.0;
        Vector3dc half = box.half();
        for (int corner = 0; corner < 8; corner++) {
            Vector3d at = new Vector3d((corner & 1) == 0 ? -half.x() : half.x(), (corner & 2) == 0 ? -half.y() : half.y(), (corner & 4) == 0 ? -half.z() : half.z());
            box.turn().transform(at);
            most = Math.max(most, at.add(box.middle()).distance(centre));
        }
        return most;
    }

    /**
     * A turning ship's {@code boxes} cut into pieces for a sweep: a piece is swept along how fast its own middle goes, so one long box
     * turning about its middle, whose ends go opposite ways, is not swept as if it stood still. Each is cut along its own axes until no
     * corner of a piece goes more than {@code tolerance} blocks further in a step of {@code seconds} than the piece's middle, at
     * {@code spin} radians a second; at most {@link #MOST_CUTS} pieces along an axis, {@link #MOST_PIECES} a box and {@link #MOST_SHIP_PIECES} for
     * all of them, a little less close past that. The boxes as they are when that is already so.
     */
    public static List<BodyBoxes.Box> pieces(List<BodyBoxes.Box> boxes, double spin, double seconds, double tolerance) {
        double turn = spin * seconds;
        if (turn <= 0.0) {
            return boxes;
        }
        // A corner as far as h from a piece's middle goes at most turn * h further than the middle; a piece whose half sizes are each at
        // most this has its corners no further than tolerance / turn from its middle.
        double most = tolerance / turn / Math.sqrt(3.0);
        // All of a ship's boxes together get at most MOST_SHIP_PIECES: past that every piece is bigger, swept a little less closely.
        while (true) {
            List<BodyBoxes.Box> pieces = cut(boxes, most);
            if (pieces.size() <= MOST_SHIP_PIECES || pieces.size() <= boxes.size()) {
                return pieces;
            }
            most *= 1.25;
        }
    }

    /** {@code boxes} cut into pieces at most {@code most} each way, as {@link #pieces} says. */
    private static List<BodyBoxes.Box> cut(List<BodyBoxes.Box> boxes, double most) {
        List<BodyBoxes.Box> pieces = new ArrayList<>();
        for (BodyBoxes.Box box : boxes) {
            Vector3dc half = box.half();
            double size = most;
            int nx = cuts(half.x(), size);
            int ny = cuts(half.y(), size);
            int nz = cuts(half.z(), size);
            // A big box at a fast spin: bigger pieces, each swept a little less closely, rather than thousands.
            while (nx * ny * nz > MOST_PIECES) {
                size *= 1.25;
                nx = cuts(half.x(), size);
                ny = cuts(half.y(), size);
                nz = cuts(half.z(), size);
            }
            if (nx * ny * nz == 1) {
                pieces.add(box);
                continue;
            }
            Vector3d small = new Vector3d(half.x() / nx, half.y() / ny, half.z() / nz);
            for (int i = 0; i < nx; i++) {
                for (int j = 0; j < ny; j++) {
                    for (int k = 0; k < nz; k++) {
                        Vector3d offset = new Vector3d(-half.x() + small.x * (2 * i + 1), -half.y() + small.y * (2 * j + 1), -half.z() + small.z * (2 * k + 1));
                        box.turn().transform(offset);
                        pieces.add(new BodyBoxes.Box(box.socket(), offset.add(box.middle()), small, box.turn(), box.speed()));
                    }
                }
            }
        }
        return pieces;
    }

    /** How many pieces a box is cut into along an axis {@code half} long each way, so each is at most {@code most} each way. */
    private static int cuts(double half, double most) {
        return (int) Math.max(1, Math.min(MOST_CUTS, Math.ceil(half / most - 1.0E-9)));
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
