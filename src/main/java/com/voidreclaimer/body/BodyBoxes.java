package com.voidreclaimer.body;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.HitBox;
import com.voidreclaimer.api.body.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * Where a big body's boxes are in the world, whether two boxes overlap, how far a body can move among blocks, and whether it can turn
 * among them. Pure, so it can be unit tested.
 *
 * <p>A body's own axes are right +X, up +Y and forward -Z, turned about its feet, as {@code BodyLook.turn} turns the model. A box
 * stays aligned with the body, so a world block or anything else that does not turn is a box with no turn at all.
 */
public final class BodyBoxes {
    /** Overlaps smaller than this do not count, so two boxes that only touch do not push. */
    private static final double TOUCHING = 1.0E-7;
    /** A cross of two nearly parallel axes says nothing, and its length is too small to divide by. */
    private static final double PARALLEL = 1.0E-10;
    /** The longest step {@link #resolve} takes at a time. */
    private static final double SUB_STEP = 0.5;
    /** How many times one tick's move can lose part of itself to what it hit. After that the rest is dropped, so a move always ends. */
    private static final int SLIDES = 8;
    /** A move or a speed along an axis below this is no move. */
    private static final double STILL = 1.0E-12;
    /** Two faces nearer parallel than this (the length of the cross of their normals) make no crease to slide along. */
    private static final double CREASE = 1.0E-6;
    /** The furthest a turn can push a body in a tick, in blocks: more than this and the server's speed check could see it. */
    public static final double MOST_PUSH = 0.25;
    private static final Vec3 FAR_AWAY = new Vec3(0.0, 1.0E6, 0.0);
    /** How many pushes a turn can take to get clear. */
    private static final int PUSHES = 4;
    /** Two pushes this far apart, as the cosine of the angle, are from opposite sides: the body is wedged, and no more pushes will help. */
    private static final double OPPOSITE = -0.5;
    private static final Vector3dc NOT_MOVED = new Vector3d();
    private static final Quaterniondc NO_TURN = new Quaterniond();
    private static final Vector3dc NOT_MOVING = new Vector3d();
    private static final Vector3dc WORLD_X = new Vector3d(1, 0, 0);
    private static final Vector3dc WORLD_Y = new Vector3d(0, 1, 0);
    private static final Vector3dc WORLD_Z = new Vector3d(0, 0, 1);

    /**
     * A box in the world.
     *
     * @param socket the socket it belongs to, empty for anything that is not a body
     * @param middle its middle
     * @param half   half its size along its own axes
     * @param turn   its own axes to the world's
     */
    public record Box(String socket, Vector3dc middle, Vector3dc half, Quaterniondc turn, Vector3dc speed) {
        /** A box that isn't moving by itself. */
        public Box(String socket, Vector3dc middle, Vector3dc half, Quaterniondc turn) {
            this(socket, middle, half, turn, NOT_MOVING);
        }

        /** A box that does not turn, such as a block. */
        public static Box of(AABB aabb) {
            Vec3 middle = aabb.getCenter();
            return new Box("", new Vector3d(middle.x, middle.y, middle.z),
                    new Vector3d(aabb.getXsize() / 2.0, aabb.getYsize() / 2.0, aabb.getZsize() / 2.0), NO_TURN);
        }

        private Vector3d[] axes() {
            return new Vector3d[] {turn.transform(new Vector3d(1, 0, 0)), turn.transform(new Vector3d(0, 1, 0)), turn.transform(new Vector3d(0, 0, 1))};
        }

        /** How far the box reaches along {@code axis} from its middle. */
        private double reach(Vector3d[] axes, Vector3dc axis) {
            return Math.abs(axes[0].dot(axis)) * half.x() + Math.abs(axes[1].dot(axis)) * half.y() + Math.abs(axes[2].dot(axis)) * half.z();
        }

        /** This box {@code by} away. */
        public Box moved(Vec3 by) {
            return new Box(socket, new Vector3d(middle).add(by.x, by.y, by.z), half, turn, speed);
        }

        /** The smallest box along the world's axes that holds this one. */
        public AABB bounds() {
            Vector3d[] axes = axes();
            double x = reach(axes, WORLD_X);
            double y = reach(axes, WORLD_Y);
            double z = reach(axes, WORLD_Z);
            return new AABB(middle.x() - x, middle.y() - y, middle.z() - z, middle.x() + x, middle.y() + y, middle.z() + z);
        }
    }

    /**
     * A tick's move after what stopped it.
     *
     * @param move  how far the body goes this tick
     * @param speed what it keeps: all it wanted, less the part going into what it hit. A hit a little way ahead takes the whole of that
     *              part, not just what was left of the tick, so one crash is one loss of speed
     * @param normals the way out of each thing the move met, unit long, in the order it met them: empty when nothing stopped it
     * @param creased whether a slide off one face back into the one met before went along their crease: without one, the same move with
     *                creases off goes the same way
     */
    public record Moved(Vec3 move, Vec3 speed, List<Vec3> normals, boolean creased) {
        /** A move that met nothing. */
        public Moved(Vec3 move, Vec3 speed) {
            this(move, speed, List.of(), false);
        }

        /** A move that took no crease. */
        public Moved(Vec3 move, Vec3 speed, List<Vec3> normals) {
            this(move, speed, normals, false);
        }

        /**
         * Whether the move came to rest on something it can stand on with {@code up} as up: something it met faces within the angle whose
         * cosine is {@code steepest} of {@code up}, a unit vector. Any up, so a body held to a curved surface or a turned frame asks it of
         * its own (held bodies, plan step 3.1). A body standing still moves nowhere and meets nothing, so to know whether it stands, move
         * it a hair along its down.
         */
        public boolean grounded(Vec3 up, double steepest) {
            for (Vec3 normal : normals) {
                if (normal.dot(up) >= steepest) {
                    return true;
                }
            }
            return false;
        }
    }

    /** One of a body's boxes this tick: the blocks it can reach, and how deep in one of them it started. */
    private record Moving(Box box, List<Box> near, double deepest) {}

    /** The first place a move meets a block: how far through the step, as a fraction, and the axis the move can no longer go along. */
    private record Contact(double time, Vector3d axis, Vector3dc speed) {}

    /** The axes between two turns. A body's boxes share one turn and blocks share none, so this is rarely worked out again. */
    private record Axes(Quaterniondc ourTurn, Quaterniondc theirTurn, Vector3d[] ours, Vector3d[] theirs, List<Vector3d> all) {
        static Axes between(Box moving, Box fixed, @Nullable Axes last) {
            if (last != null && last.ourTurn == moving.turn() && last.theirTurn == fixed.turn()) {
                return last;
            }
            Vector3d[] ours = moving.axes();
            Vector3d[] theirs = fixed.axes();
            return new Axes(moving.turn(), fixed.turn(), ours, theirs, candidates(ours, theirs));
        }
    }

    private BodyBoxes() {}

    /** A body's own axes to the world's, for a body looking along {@code yaw} and {@code pitch}, in Minecraft's degrees. */
    public static Quaterniond turn(float yaw, float pitch) {
        return new Quaterniond().rotationY(Math.toRadians(180.0 - yaw)).rotateX(Math.toRadians(-pitch));
    }

    /** The boxes of the sections {@code fitted} says are there, for a body with its feet at {@code feet}. */
    public static List<Box> place(Chassis chassis, Predicate<String> fitted, Vec3 feet, float yaw, float pitch, double scale) {
        return place(chassis, fitted, feet, turn(yaw, pitch), scale);
    }

    /**
     * {@link #place}, turned by any turn of the body's own axes to the world's, not only a yaw and a pitch: a body rolled, or stood along
     * a frame's up on a wall or a curved surface (held bodies, plan step 3.1).
     */
    public static List<Box> place(Chassis chassis, Predicate<String> fitted, Vec3 feet, Quaterniondc turn, double scale) {
        List<Box> boxes = new ArrayList<>();
        for (Socket socket : chassis.sockets()) {
            if (fitted.test(socket.id())) {
                for (HitBox box : socket.boxes()) {
                    Vector3d middle = turn.transform(new Vector3d(box.at().x, box.at().y, -box.at().z)).mul(scale).add(feet.x, feet.y, feet.z);
                    Vector3d half = new Vector3d(box.size().x, box.size().y, box.size().z).mul(scale / 2.0);
                    boxes.add(new Box(socket.id(), middle, half, turn));
                }
            }
        }
        return boxes;
    }

    /**
     * {@code boxes} turned {@code by} about {@code about}: each middle goes round it, and each box's own axes turn with it. So a body's
     * boxes placed upright can be stood along a frame's up, and a whole body turned as one (held bodies, plan step 3.1).
     */
    public static List<Box> turn(List<Box> boxes, Quaterniondc by, Vec3 about) {
        List<Box> turned = new ArrayList<>(boxes.size());
        for (Box box : boxes) {
            Vector3d middle = by.transform(new Vector3d(box.middle()).sub(about.x, about.y, about.z)).add(about.x, about.y, about.z);
            turned.add(new Box(box.socket(), middle, box.half(), new Quaterniond(by).mul(box.turn()), box.speed()));
        }
        return turned;
    }

    /** The three ways a body meets the world (Colossus PR 3a): a fixed set by design (docs/design/extension-points.md, "Fixed sets"). */
    public enum Kind {
        /** Its vanilla box alone: a body whose sockets have no boxes (the Drone, the Mech). */
        VANILLA,
        /** Its vanilla box, with its boxes beside it: a walker whose sockets have boxes (the Colossus's arms). */
        EXTRA,
        /** Its boxes alone: a big body (the Ship, the Shuttle, the Titan). */
        BOXES
    }

    /**
     * How a body of {@code chassis} meets the world. With no boxes it is {@link Kind#VANILLA}; with boxes it is a big body,
     * {@link Kind#BOXES}, unless it walks ({@code Chassis.walks}): a walker always stands, steps and rides a deck on its vanilla box, so
     * its boxes are {@link Kind#EXTRA}, beside that box, standing upright and turned by its heading's yaw only.
     */
    public static Kind kind(Chassis chassis) {
        // A plain loop, not a stream: every debris rock asks it of each body near its path, each tick (perf-debris-query, 2026-12-16).
        for (Socket socket : chassis.sockets()) {
            if (!socket.boxes().isEmpty()) {
                return chassis.walks() ? Kind.EXTRA : Kind.BOXES;
            }
        }
        return Kind.VANILLA;
    }

    /** How far {@code chassis}'s furthest box reaches from its feet, at scale 1. */
    public static double reach(Chassis chassis) {
        double furthest = 0.0;
        for (Socket socket : chassis.sockets()) {
            for (HitBox box : socket.boxes()) {
                double middle = new Vector3d(box.at().x, box.at().y, box.at().z).length();
                furthest = Math.max(furthest, middle + new Vector3d(box.size().x, box.size().y, box.size().z).length() / 2.0);
            }
        }
        return furthest;
    }

    /** A box's eight corners in the world. The bits of each index pick its side on the box's own axes, as {@code DebugShapes.box} wants. */
    public static List<Vec3> corners(Box box) {
        List<Vec3> corners = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Vector3d local = new Vector3d((i & 1) == 0 ? -box.half().x() : box.half().x(), (i & 2) == 0 ? -box.half().y() : box.half().y(),
                    (i & 4) == 0 ? -box.half().z() : box.half().z());
            box.turn().transform(local).add(box.middle());
            corners.add(new Vec3(local.x, local.y, local.z));
        }
        return corners;
    }

    /**
     * The shortest move that takes {@code moving} out of {@code fixed}, or nothing when they do not overlap. Two boxes are apart when
     * some axis has a gap between them, and only 15 axes need looking at: the three of each box, and the crosses of those.
     */
    public static Optional<Vector3d> push(Box moving, Box fixed) {
        Vector3d out = new Vector3d();
        double depth = depth(moving, NOT_MOVED, fixed, Axes.between(moving, fixed, null), out);
        return depth > 0.0 ? Optional.of(out.mul(depth)) : Optional.empty();
    }

    /** How deep {@code moving}, shifted {@code by}, is in {@code fixed}, with the way out in {@code out}, or 0 if they only touch or are apart. */
    private static double depth(Box moving, Vector3dc by, Box fixed, Axes axes, Vector3d out) {
        double apartX = fixed.middle().x() - moving.middle().x() - by.x();
        double apartY = fixed.middle().y() - moving.middle().y() - by.y();
        double apartZ = fixed.middle().z() - moving.middle().z() - by.z();
        double least = Double.MAX_VALUE;
        for (Vector3d axis : axes.all()) {
            double along = axis.dot(apartX, apartY, apartZ);
            double overlap = moving.reach(axes.ours(), axis) + fixed.reach(axes.theirs(), axis) - Math.abs(along);
            if (overlap <= TOUCHING) {
                return 0.0;
            }
            if (overlap < least) {
                least = overlap;
                out.set(axis).mul(along > 0.0 ? -1.0 : 1.0);
            }
        }
        return least;
    }

    /**
     * How much of {@code velocity} a body can have this tick. The move runs until a box meets a block, loses the part that goes into
     * that block, and carries on with the rest, so the body slides along what it hits. It is never longer than {@code velocity}.
     *
     * <p>A box that starts inside something can go no deeper into anything than it started, however it moves: it can back out, or go
     * along a tunnel narrower than itself, where the next wall block ahead is no deeper than the one beside it. So a body is not
     * trapped by a chassis fitted in a tunnel, and a hair of overlap left by rounding opens no way through a wall.
     *
     * @param body     the body's boxes where it is now
     * @param blocks   all that can stop it, out to the length of {@code velocity} from {@code body}
     * @param velocity what it wants to move this tick, in blocks
     */
    public static Vec3 resolve(List<Box> body, List<Box> blocks, Vec3 velocity) {
        return move(body, blocks, velocity).move();
    }

    /** {@link #resolve}, and what the body keeps of its speed. */
    public static Moved move(List<Box> body, List<Box> blocks, Vec3 velocity) {
        return move(body, blocks, velocity, true);
    }

    /**
     * {@link #move}, where {@code creases} false slides as it did before a slide off one face back into another went along their crease:
     * back and forth between the two until the slides run out. A held body's jam is read that way ({@code TurnedSweep}), as it was
     * measured.
     */
    public static Moved move(List<Box> body, List<Box> blocks, Vec3 velocity, boolean creases) {
        double length = velocity.length();
        if (length <= STILL) {
            return new Moved(velocity, velocity);
        }
        List<Moving> boxes = moving(body, body, blocks, length);
        Vector3d left = new Vector3d(velocity.x, velocity.y, velocity.z);
        Vector3d moved = new Vector3d();
        Vector3d kept = new Vector3d(velocity.x, velocity.y, velocity.z);
        List<Vec3> normals = new ArrayList<>(2);
        // The speed of the thing the last normal came from, so a crease keeps both faces' own speeds.
        Vector3dc beforeSpeed = null;
        boolean creased = false;
        int slides = 0;
        while (slides < SLIDES && left.length() > STILL) {
            Vector3d step = new Vector3d(left);
            if (step.length() > SUB_STEP) {
                step.normalize(SUB_STEP);
            }
            Contact contact = first(boxes, moved, step);
            if (contact == null) {
                moved.add(step);
                left.sub(step);
            } else {
                moved.fma(contact.time(), step);
                left.fma(-contact.time(), step);
                // The axis is the one the move closed: its way out of what it met is against the step.
                double into = step.dot(contact.axis());
                Vec3 before = normals.isEmpty() ? null : normals.get(normals.size() - 1);
                Vector3dc beforeHit = beforeSpeed;
                if (Math.abs(into) > STILL) {
                    double out = -Math.signum(into) / contact.axis().length();
                    normals.add(new Vec3(contact.axis().x * out, contact.axis().y * out, contact.axis().z * out));
                    beforeSpeed = contact.speed();
                }
                left.fma(-left.dot(contact.axis()), contact.axis());
                // Slid off this face back into the one met before (two faces of a wedge): what is left goes along the crease between them,
                // where the groove still lets it, not back and forth until the slides run out (known issue, held-jam-stands, 2026-11-24).
                boolean alongCrease = false;
                if (creases && before != null && left.x * before.x + left.y * before.y + left.z * before.z < -STILL) {
                    Vector3d crease = new Vector3d(before.x, before.y, before.z).cross(contact.axis());
                    if (crease.lengthSquared() > CREASE * CREASE) {
                        crease.normalize();
                        double along = left.dot(crease);
                        left.set(crease).mul(along);
                        alongCrease = true;
                        creased = true;
                        // What it keeps goes along the crease too, with each face's own speed out of it: kept off this face alone, it went
                        // back into the face met before (reviewer, crease-slide, 2026-11-28).
                        Vector3d a = new Vector3d(contact.axis()).normalize();
                        Vector3d b = new Vector3d(before.x, before.y, before.z);
                        double c = a.dot(b);
                        double apart = 1.0 - c * c;
                        double ofA = contact.speed().dot(a);
                        double ofB = beforeHit == null ? 0.0 : beforeHit.dot(b);
                        double alongCreaseKept = kept.dot(crease);
                        kept.set(crease).mul(alongCreaseKept)
                                .fma((ofA - ofB * c) / apart, a)
                                .fma((ofB - ofA * c) / apart, b);
                    }
                }
                if (!alongCrease) {
                    // It keeps what it hit's own speed along the contact: stopped against a moving hull is going as fast as the hull.
                    kept.fma(contact.speed().dot(contact.axis()) - kept.dot(contact.axis()), contact.axis());
                }
                slides++;
            }
        }
        return slides == 0 ? new Moved(velocity, velocity)
                : new Moved(new Vec3(moved.x, moved.y, moved.z), new Vec3(kept.x, kept.y, kept.z), List.copyOf(normals), creased);
    }

    /**
     * {@link #move} with no slide: the body goes along {@code velocity} until it first meets something and stops there, as a step's
     * climb and its drop do. Its speed is none where it was stopped.
     */
    public static Moved straight(List<Box> body, List<Box> blocks, Vec3 velocity) {
        double length = velocity.length();
        if (length <= STILL) {
            return new Moved(velocity, velocity);
        }
        List<Moving> boxes = moving(body, body, blocks, length);
        Vector3d left = new Vector3d(velocity.x, velocity.y, velocity.z);
        Vector3d moved = new Vector3d();
        while (left.length() > STILL) {
            Vector3d step = new Vector3d(left);
            if (step.length() > SUB_STEP) {
                step.normalize(SUB_STEP);
            }
            Contact contact = first(boxes, moved, step);
            if (contact != null) {
                moved.fma(contact.time(), step);
                double into = step.dot(contact.axis());
                double out = Math.abs(into) > STILL ? -Math.signum(into) / contact.axis().length() : 0.0;
                return new Moved(new Vec3(moved.x, moved.y, moved.z), Vec3.ZERO,
                        out == 0.0 ? List.of() : List.of(new Vec3(contact.axis().x * out, contact.axis().y * out, contact.axis().z * out)));
            }
            moved.add(step);
            left.sub(step);
        }
        return new Moved(velocity, velocity);
    }

    /** How deep the deepest of {@code body}'s boxes is in any of {@code blocks}: 0 if none touches. */
    public static double deepest(List<Box> body, List<Box> blocks) {
        double deepest = 0.0;
        Vector3d out = new Vector3d();
        Axes axes = null;
        List<AABB> bounds = blocks.stream().map(Box::bounds).toList();
        for (Box box : body) {
            AABB around = box.bounds();
            for (int i = 0; i < blocks.size(); i++) {
                if (around.intersects(bounds.get(i))) {
                    axes = Axes.between(box, blocks.get(i), axes);
                    deepest = Math.max(deepest, depth(box, NOT_MOVED, blocks.get(i), axes, out));
                }
            }
        }
        return deepest;
    }

    /**
     * A set of blocks asked again and again whether a body is deeper than some depth in any of them, as {@link BoxCollision#nearestClear}
     * asks for each of thousands of spots: the blocks are kept by the cells of the world they reach into, so a box looks only at the blocks in
     * its own cells, and the question ends at the first block it is too deep in. {@code deepest(body, blocks) > margin} asked of
     * {@link #deepest} reads every block for every box (a Ship among 33,000 stone blocks took 16 seconds to find that no spot was clear).
     */
    public static final class Blocks {
        private final List<Box> blocks;
        private final List<AABB> bounds;
        private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<it.unimi.dsi.fastutil.ints.IntArrayList> cells = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();

        public Blocks(List<Box> blocks) {
            this.blocks = blocks;
            this.bounds = blocks.stream().map(Box::bounds).toList();
            for (int i = 0; i < bounds.size(); i++) {
                AABB at = bounds.get(i);
                for (int x = floor(at.minX); x <= floor(at.maxX); x++) {
                    for (int y = floor(at.minY); y <= floor(at.maxY); y++) {
                        for (int z = floor(at.minZ); z <= floor(at.maxZ); z++) {
                            cells.computeIfAbsent(cell(x, y, z), key -> new it.unimi.dsi.fastutil.ints.IntArrayList()).add(i);
                        }
                    }
                }
            }
        }

        private static int floor(double value) {
            return (int) Math.floor(value);
        }

        private static long cell(int x, int y, int z) {
            return net.minecraft.core.BlockPos.asLong(x, y, z);
        }

        /** Whether any of {@code body}'s boxes is more than {@code margin} deep in any of the blocks: {@code deepest(body, blocks) > margin}. */
        public boolean deeperThan(List<Box> body, double margin) {
            Vector3d out = new Vector3d();
            Axes axes = null;
            for (Box box : body) {
                AABB around = box.bounds();
                for (int x = floor(around.minX); x <= floor(around.maxX); x++) {
                    for (int y = floor(around.minY); y <= floor(around.maxY); y++) {
                        for (int z = floor(around.minZ); z <= floor(around.maxZ); z++) {
                            it.unimi.dsi.fastutil.ints.IntArrayList near = cells.get(cell(x, y, z));
                            if (near == null) {
                                continue;
                            }
                            for (int k = 0; k < near.size(); k++) {
                                int i = near.getInt(k);
                                if (around.intersects(bounds.get(i))) {
                                    axes = Axes.between(box, blocks.get(i), axes);
                                    if (depth(box, NOT_MOVED, blocks.get(i), axes, out) > margin) {
                                        return true;
                                    }
                                }
                            }
                        }
                    }
                }
            }
            return false;
        }
    }

    /**
     * Each box of {@code to} with the blocks within {@code reach} of it, and how deep the same box of {@code from} is: {@code from} is
     * where the tick starts, and a move and a turn can both go no deeper than that.
     */
    private static List<Moving> moving(List<Box> from, List<Box> to, List<Box> blocks, double reach) {
        List<AABB> bounds = blocks.stream().map(Box::bounds).toList();
        List<Moving> boxes = new ArrayList<>();
        Vector3d out = new Vector3d();
        Axes axes = null;
        for (int i = 0; i < to.size(); i++) {
            Box start = from.get(i);
            AABB started = start.bounds();
            AABB around = to.get(i).bounds().inflate(reach);
            List<Box> near = new ArrayList<>();
            double deepest = 0.0;
            for (int j = 0; j < blocks.size(); j++) {
                Box block = blocks.get(j);
                if (around.intersects(bounds.get(j))) {
                    near.add(block);
                }
                if (started.intersects(bounds.get(j))) {
                    axes = Axes.between(start, block, axes);
                    deepest = Math.max(deepest, depth(start, NOT_MOVED, block, axes, out));
                }
            }
            if (!near.isEmpty()) {
                boxes.add(new Moving(to.get(i), near, deepest));
            }
        }
        return boxes;
    }

    @Nullable
    private static Contact first(List<Moving> boxes, Vector3dc moved, Vector3dc step) {
        Contact first = null;
        Axes axes = null;
        for (Moving box : boxes) {
            for (Box block : box.near()) {
                axes = Axes.between(box.box(), block, axes);
                Contact contact = sweep(box.box(), moved, step, block, box.deepest(), axes);
                if (contact != null && (first == null || contact.time() < first.time())) {
                    first = contact;
                }
            }
        }
        return first;
    }

    /**
     * When a box, already {@code moved} from where it stands, first goes more than {@code deepest} into {@code fixed} on its way through
     * {@code step}, or null if it does not. They are that deep only while every axis is that deep, so the contact is when the last axis
     * closes, and that axis is the one the move loses. An axis that only touches counts as having a gap of nothing, so if it is not closing
     * it keeps them apart, or a body sliding along a wall would catch on each block, and if it is closing the contact is now.
     */
    /** Where a move first meets a box: how far through the move, as a fraction, and the way from the moving box into the other, unit long. */
    public record Meeting(double time, Vector3dc into) {}

    /**
     * When {@code moving}, going {@code step} in one go, first meets {@code fixed}, as a fraction of the step, and which way it meets it:
     * empty if it doesn't within the step, or if the two already overlap. For the ship layer's sweep of fast ships ({@code ship.motion.ShipSweep}).
     */
    public static Optional<Meeting> firstContact(Box moving, Vector3dc step, Box fixed) {
        return firstContact(moving, step, fixed, 0.0);
    }

    /**
     * The same for a box that may stay {@code deepest} into what it is in already, as {@link #resolve} lets a body: an overlap that deep
     * is no meeting, so a box sliding along a wall it touches meets nothing, and one going deeper meets it at once (time 0).
     */
    public static Optional<Meeting> firstContact(Box moving, Vector3dc step, Box fixed, double deepest) {
        Contact contact = sweep(moving, NOT_MOVED, step, fixed, deepest, Axes.between(moving, fixed, null));
        if (contact == null) {
            return Optional.empty();
        }
        Vector3d into = new Vector3d(contact.axis()).normalize();
        if (into.dot(step) < 0.0) {
            into.negate();
        }
        return Optional.of(new Meeting(contact.time(), into));
    }

    @Nullable
    private static Contact sweep(Box moving, Vector3dc moved, Vector3dc step, Box fixed, double deepest, Axes axes) {
        double apartX = fixed.middle().x() - moving.middle().x() - moved.x();
        double apartY = fixed.middle().y() - moving.middle().y() - moved.y();
        double apartZ = fixed.middle().z() - moving.middle().z() - moved.z();
        double closes = Double.NEGATIVE_INFINITY;
        double opens = Double.POSITIVE_INFINITY;
        Vector3d last = null;
        for (Vector3d axis : axes.all()) {
            double along = axis.dot(apartX, apartY, apartZ);
            double speed = axis.dot(step);
            double room = moving.reach(axes.ours(), axis) + fixed.reach(axes.theirs(), axis) - deepest;
            double gap = Math.abs(along) - room;
            boolean moves = Math.abs(speed) > STILL;
            if (gap >= -TOUCHING) {
                if (!moves || along * speed <= 0.0) {
                    return null;
                }
                double time = Math.max(gap, 0.0) / Math.abs(speed);
                if (time > closes) {
                    closes = time;
                    last = axis;
                }
            }
            if (moves) {
                opens = Math.min(opens, (along + Math.signum(speed) * room) / speed);
            }
            if (closes >= opens || closes >= 1.0) {
                return null;
            }
        }
        return last == null ? null : new Contact(closes, last, fixed.speed());
    }

    /**
     * What it takes for a body to turn: {@link Vec3#ZERO} if nothing is in the way, the push that clears it, or nothing if it can't
     * turn that far. As with {@link #resolve}, a box can go no deeper into anything than it was, so a body already inside something
     * can turn out of it.
     *
     * <p>The pushes are taken one at a time, deepest first, each looking at where the last one left the body. Adding them up at once
     * would count one wall once for every block of it. Two pushes that undo each other mean it is wedged.
     *
     * @param now    the body's boxes where they are
     * @param next   the same boxes, in the same order, at the next heading
     * @param blocks all that can stop it, out to {@link #MOST_PUSH} from {@code next}
     */
    public static Optional<Vec3> turnPush(List<Box> now, List<Box> next, List<Box> blocks) {
        List<Moving> boxes = moving(now, next, blocks, MOST_PUSH);
        Vector3d pushed = new Vector3d();
        for (int i = 0; i <= PUSHES; i++) {
            Vector3d push = deepestPush(boxes, pushed);
            if (push == null) {
                return Optional.of(i == 0 ? Vec3.ZERO : new Vec3(pushed.x, pushed.y, pushed.z));
            }
            if (pushed.dot(push) < OPPOSITE * pushed.length() * push.length()) {
                return Optional.empty();
            }
            pushed.add(push);
            if (pushed.length() > MOST_PUSH) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    /**
     * The way out of {@code blocks} for {@code body}, as far as {@link #MOST_PUSH} goes in a tick: all of the overlap counts, as from nowhere near
     * them, and an overlap too deep to clear at once is worked off over the next ticks instead of being given up on.
     */
    public static Vec3 pushOut(List<Box> body, List<Box> blocks) {
        List<Moving> boxes = moving(body.stream().map(box -> box.moved(FAR_AWAY)).toList(), body, blocks, MOST_PUSH);
        Vector3d pushed = new Vector3d();
        for (int i = 0; i <= PUSHES; i++) {
            Vector3d push = deepestPush(boxes, pushed);
            if (push == null || pushed.dot(push) < OPPOSITE * pushed.length() * push.length()) {
                break;
            }
            pushed.add(push);
        }
        if (pushed.length() > MOST_PUSH) {
            pushed.normalize(MOST_PUSH);
        }
        return new Vec3(pushed.x, pushed.y, pushed.z);
    }

    /** The longest way any box, shifted {@code by}, has to go to be no deeper in a block than it started, or null if none has to. */
    @Nullable
    private static Vector3d deepestPush(List<Moving> boxes, Vector3dc by) {
        Vector3d deepest = null;
        double most = TOUCHING;
        Vector3d out = new Vector3d();
        Axes axes = null;
        for (Moving box : boxes) {
            for (Box block : box.near()) {
                axes = Axes.between(box.box(), block, axes);
                double extra = depth(box.box(), by, block, axes, out) - box.deepest();
                if (extra > most) {
                    most = extra;
                    deepest = new Vector3d(out).mul(extra);
                }
            }
        }
        return deepest;
    }

    private static List<Vector3d> candidates(Vector3d[] ours, Vector3d[] theirs) {
        List<Vector3d> axes = new ArrayList<>(List.of(ours));
        axes.addAll(List.of(theirs));
        for (Vector3d our : ours) {
            for (Vector3d their : theirs) {
                Vector3d cross = our.cross(their, new Vector3d());
                if (cross.lengthSquared() > PARALLEL) {
                    axes.add(cross.normalize());
                }
            }
        }
        return axes;
    }
}
