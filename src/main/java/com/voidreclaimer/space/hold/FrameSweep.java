package com.voidreclaimer.space.hold;

import com.voidreclaimer.body.BodyBoxes;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * A held body's move among a ship's blocks, in the ship's own coordinates. A plane field's up is a block direction there, and the ship's
 * blocks are square to it, so the body's box is an ordinary box too and the sweep is exact, one axis at a time as vanilla moves an
 * entity: along up first, then the two axes across it, the longer move first. Pure, so it is unit tested. A box never passes through a
 * block, however far it moves in one tick, because each axis is cut at the first block ahead of it.
 */
public final class FrameSweep {
    /** A move is blocked on an axis when it comes up this much short. */
    private static final double SHORT = 1.0E-7;
    /** Boxes that only touch on a face don't overlap. */
    private static final double TOUCH = 1.0E-7;

    private FrameSweep() {}

    /**
     * Where the move went.
     *
     * @param move     what the box moved, in the ship's coordinates
     * @param grounded it was moving down (against up) and something stopped it: it stands on a surface
     * @param hitUp    something stopped it along up or down
     * @param hitAcross something stopped it across up
     * @param stepped  it climbed a step to get where it went
     */
    public record Swept(Vec3 move, boolean grounded, boolean hitUp, boolean hitAcross, boolean stepped) {}

    /** A body's box standing on {@code feet} with its height along {@code up}. */
    public static AABB bodyBox(Direction up, Vec3 feet, double width, double height) {
        double half = width / 2.0;
        double[] min = {feet.x - half, feet.y - half, feet.z - half};
        double[] max = {feet.x + half, feet.y + half, feet.z + half};
        int axis = up.getAxis().ordinal();
        double base = component(feet, up.getAxis());
        if (up.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
            min[axis] = base;
            max[axis] = base + height;
        } else {
            min[axis] = base - height;
            max[axis] = base;
        }
        return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    /** The feet of a box standing along {@code up}: the middle of its face toward down. */
    public static Vec3 feetOf(AABB box, Direction up) {
        Vec3 middle = box.getCenter();
        double base = up.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.min(up.getAxis()) : box.max(up.getAxis());
        return with(middle, up.getAxis(), base);
    }

    /** Moves {@code box} by {@code move} among {@code parts}, climbing a step up to {@code step} high along {@code up} where it is blocked across. */
    public static Swept sweep(AABB box, List<AABB> parts, Vec3 move, Direction up, double step) {
        Direction.Axis upAxis = up.getAxis();
        double upSign = up.getAxisDirection().getStep();
        Direction.Axis[] across = across(upAxis, move);
        double wantUp = component(move, upAxis);
        double wantA = component(move, across[0]);
        double wantB = component(move, across[1]);

        AABB moved = box;
        double gotUp = collide(upAxis, moved, parts, wantUp);
        moved = moved.move(vector(upAxis, gotUp));
        double gotA = collide(across[0], moved, parts, wantA);
        moved = moved.move(vector(across[0], gotA));
        double gotB = collide(across[1], moved, parts, wantB);
        moved = moved.move(vector(across[1], gotB));

        boolean hitUp = Math.abs(gotUp - wantUp) > SHORT;
        boolean downward = wantUp * upSign < 0.0;
        boolean grounded = downward && hitUp;
        boolean hitAcross = Math.abs(gotA - wantA) > SHORT || Math.abs(gotB - wantB) > SHORT;

        // Only a body on its feet steps, as vanilla's does: one falling past an edge slides down it instead.
        if (hitAcross && step > 0.0 && grounded) {
            // Up by a step, across, then back down as far as the step and the move's own fall: vanilla's step, along this frame's up.
            AABB stepped = box;
            double rise = collide(upAxis, stepped, parts, upSign * step);
            stepped = stepped.move(vector(upAxis, rise));
            double stepA = collide(across[0], stepped, parts, wantA);
            stepped = stepped.move(vector(across[0], stepA));
            double stepB = collide(across[1], stepped, parts, wantB);
            stepped = stepped.move(vector(across[1], stepB));
            double drop = collide(upAxis, stepped, parts, -rise + Math.min(0.0, wantUp * upSign) * upSign);
            stepped = stepped.move(vector(upAxis, drop));
            if (stepA * stepA + stepB * stepB > gotA * gotA + gotB * gotB + SHORT) {
                Vec3 total = vector(upAxis, rise + drop).add(vector(across[0], stepA)).add(vector(across[1], stepB));
                boolean stillAcross = Math.abs(stepA - wantA) > SHORT || Math.abs(stepB - wantB) > SHORT;
                return new Swept(total, true, true, stillAcross, true);
            }
        }
        Vec3 total = vector(upAxis, gotUp).add(vector(across[0], gotA)).add(vector(across[1], gotB));
        return new Swept(total, grounded, hitUp, hitAcross, false);
    }

    /** How much a sneak's back-off takes off a move across up at a time, as vanilla's. */
    public static final double BACK_OFF = 0.05;
    /** The floor under a sneaking body is looked for a hair deeper than a step, as vanilla's. */
    private static final double BELOW = 1.0E-5;

    /**
     * A sneaking body's move cut short of an edge, as vanilla's {@code Player.maybeBackOffFromEdge} along this frame's up: each axis
     * across up, then both together, loses {@link #BACK_OFF} at a time (to nothing once inside that) while the box moved that far would
     * have nothing under it within {@code step}. A move up along up, or a body neither on the ground ({@code grounded}) nor within a step
     * of it, is left alone, and the move along up always is.
     */
    public static Vec3 backOff(AABB box, List<AABB> parts, Vec3 move, Direction up, double step, boolean grounded) {
        return backOff(box, parts, List.of(), move, up, step, grounded);
    }

    /**
     * {@link #backOff(AABB, List, Vec3, Direction, double, boolean)} where {@code more} is floor as well as {@code parts}: the blocks near
     * the body that are not its frame's own, in the frame's coordinates, each turned as it is there. Only a face of one that a body stands on
     * is floor ({@link TurnedSweep#STEEPEST}): the side of a leaning block looks out from under its top's edge, and holds nobody.
     */
    public static Vec3 backOff(AABB box, List<AABB> parts, List<BodyBoxes.Box> more, Vec3 move, Direction up, double step, boolean grounded) {
        Direction.Axis upAxis = up.getAxis();
        if (component(move, upAxis) * up.getAxisDirection().getStep() > 0.0 || !grounded && canFall(box, parts, more, up, 0.0, 0.0, step)) {
            return move;
        }
        Direction.Axis[] across = across(upAxis, Vec3.ZERO);
        double a = component(move, across[0]);
        double b = component(move, across[1]);
        double stepA = Math.signum(a) * BACK_OFF;
        double stepB = Math.signum(b) * BACK_OFF;
        while (a != 0.0 && canFall(box, parts, more, up, a, 0.0, step)) {
            if (Math.abs(a) <= BACK_OFF) {
                a = 0.0;
                break;
            }
            a -= stepA;
        }
        while (b != 0.0 && canFall(box, parts, more, up, 0.0, b, step)) {
            if (Math.abs(b) <= BACK_OFF) {
                b = 0.0;
                break;
            }
            b -= stepB;
        }
        while (a != 0.0 && b != 0.0 && canFall(box, parts, more, up, a, b, step)) {
            a = Math.abs(a) <= BACK_OFF ? 0.0 : a - stepA;
            b = Math.abs(b) <= BACK_OFF ? 0.0 : b - stepB;
        }
        return vector(upAxis, component(move, upAxis)).add(vector(across[0], a)).add(vector(across[1], b));
    }

    /** Whether {@code box} has no floor within {@code step} under its feet, as {@link #backOff} looks for it. */
    static boolean overNothing(AABB box, List<AABB> parts, List<BodyBoxes.Box> more, Direction up, double step) {
        return canFall(box, parts, more, up, 0.0, 0.0, step);
    }

    /** How thick a turned block's face is taken to be where it is looked for as floor. */
    private static final double FACE = 1.0E-4;

    /** Whether a face of {@code block} that a body stands on along {@code up} reaches into {@code slab}. */
    private static boolean floorIn(BodyBoxes.Box slab, BodyBoxes.Box block, Direction up) {
        for (Direction side : Direction.values()) {
            Vector3d out = block.turn().transform(new Vector3d(side.getStepX(), side.getStepY(), side.getStepZ()));
            if (out.dot(up.getStepX(), up.getStepY(), up.getStepZ()) < TurnedSweep.STEEPEST) {
                continue;
            }
            Vector3d half = new Vector3d(block.half());
            int axis = side.getAxis().ordinal();
            double reach = half.get(axis);
            half.setComponent(axis, Math.min(reach, FACE / 2.0));
            Vector3d middle = new Vector3d(block.middle()).fma(reach - half.get(axis), out);
            if (BodyBoxes.push(slab, new BodyBoxes.Box("", middle, half, block.turn())).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code box}, moved {@code a} and {@code b} across up, has nothing in the slab {@code depth} deep under its feet. */
    private static boolean canFall(AABB box, List<AABB> parts, List<BodyBoxes.Box> more, Direction up, double a, double b, double depth) {
        Direction.Axis upAxis = up.getAxis();
        Direction.Axis[] across = across(upAxis, Vec3.ZERO);
        AABB moved = box.move(vector(across[0], a).add(vector(across[1], b)));
        double deep = depth + BELOW;
        AABB slab = up.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? withRange(moved, upAxis, moved.min(upAxis) - deep, moved.min(upAxis))
                : withRange(moved, upAxis, moved.max(upAxis), moved.max(upAxis) + deep);
        for (AABB part : parts) {
            if (part.intersects(slab)) {
                return false;
            }
        }
        if (!more.isEmpty()) {
            BodyBoxes.Box under = BodyBoxes.Box.of(slab);
            for (BodyBoxes.Box other : more) {
                if (floorIn(under, other, up)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static AABB withRange(AABB box, Direction.Axis axis, double min, double max) {
        return switch (axis) {
            case X -> new AABB(min, box.minY, box.minZ, max, box.maxY, box.maxZ);
            case Y -> new AABB(box.minX, min, box.minZ, box.maxX, max, box.maxZ);
            case Z -> new AABB(box.minX, box.minY, min, box.maxX, box.maxY, max);
        };
    }

    /** How far {@code box} can go along {@code axis}, up to {@code wanted}, before the first part in its way. */
    public static double collide(Direction.Axis axis, AABB box, List<AABB> parts, double wanted) {
        if (wanted == 0.0) {
            return 0.0;
        }
        double got = wanted;
        for (AABB part : parts) {
            if (!overlapsAcross(axis, box, part)) {
                continue;
            }
            if (got > 0.0 && part.min(axis) >= box.max(axis) - TOUCH) {
                got = Math.min(got, part.min(axis) - box.max(axis));
            } else if (got < 0.0 && part.max(axis) <= box.min(axis) + TOUCH) {
                got = Math.max(got, part.max(axis) - box.min(axis));
            }
        }
        return got;
    }

    /** Whether two boxes overlap on the two axes other than {@code axis}, so a move along it would meet. */
    private static boolean overlapsAcross(Direction.Axis axis, AABB box, AABB part) {
        for (Direction.Axis other : Direction.Axis.values()) {
            if (other != axis && (part.max(other) <= box.min(other) + TOUCH || part.min(other) >= box.max(other) - TOUCH)) {
                return false;
            }
        }
        return true;
    }

    /** The two axes across {@code up}, the one with the longer move first, as vanilla takes the longer horizontal axis first. */
    private static Direction.Axis[] across(Direction.Axis up, Vec3 move) {
        Direction.Axis a = null;
        Direction.Axis b = null;
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == up) {
                continue;
            }
            if (a == null) {
                a = axis;
            } else {
                b = axis;
            }
        }
        return Math.abs(component(move, b)) > Math.abs(component(move, a)) ? new Direction.Axis[] {b, a} : new Direction.Axis[] {a, b};
    }

    public static double component(Vec3 v, Direction.Axis axis) {
        return switch (axis) {
            case X -> v.x;
            case Y -> v.y;
            case Z -> v.z;
        };
    }

    public static Vec3 vector(Direction.Axis axis, double length) {
        return switch (axis) {
            case X -> new Vec3(length, 0.0, 0.0);
            case Y -> new Vec3(0.0, length, 0.0);
            case Z -> new Vec3(0.0, 0.0, length);
        };
    }

    private static Vec3 with(Vec3 v, Direction.Axis axis, double value) {
        return switch (axis) {
            case X -> new Vec3(value, v.y, v.z);
            case Y -> new Vec3(v.x, value, v.z);
            case Z -> new Vec3(v.x, v.y, value);
        };
    }
}
