package com.voidreclaimer.space.hold;

import com.voidreclaimer.body.BodyBoxes;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A held body's move among a ship's blocks when its up is not one of the ship's block directions: a point field's way, which leans off
 * the face that holds it (plan step 3.2). Its box is turned to that up, so the move goes through the turned-box backend
 * ({@link BodyBoxes#move}, plan step 3.1) instead of {@link FrameSweep}'s one axis at a time. Pure, in the ship's own coordinates, so it is
 * unit tested. {@code Holds.sweep} moves a held body by it where its up is off its face's axis (plan step 3.2c), and by {@link FrameSweep}
 * where the up is a face's axis ({@link #onAxis}). A body on its feet climbs a step along its own up ({@link #sweep(Vec3, Vec3, double,
 * double, List, List, Vec3, double, Vec3, boolean)}).
 */
public final class TurnedSweep {
    /**
     * A body stands on what it meets facing within 50 degrees of its up. The face that holds it is the nearest to its up, so the deck
     * under it can lean 45 degrees off it, and a little more inside the face's switching margin.
     */
    public static final double STEEPEST = Math.cos(Math.toRadians(50.0));
    /** An up this close to its face's axis is the axis: the plane field's exact sweep is kept, bit for bit. */
    private static final double ON_AXIS = 1.0E-9;

    private TurnedSweep() {}

    /**
     * Where the move went.
     *
     * @param move      what the box moved, in the ship's coordinates
     * @param speed     what it keeps of its speed, less the part going into what it met
     * @param grounded  it came to rest on something it stands on along its up
     * @param hitUp     something stopped it along its up or its down
     * @param hitAcross something stopped it across its up
     * @param ground    the face it stands on, the way out of what it met nearest its up, a unit vector: null unless {@code grounded}
     */
    public record Swept(Vec3 move, Vec3 speed, boolean grounded, boolean hitUp, boolean hitAcross, @Nullable Vec3 ground) {}

    /** Whether {@code up} is {@code face}'s own axis, so {@link FrameSweep} moves the body. */
    public static boolean onAxis(Vec3 up, Direction face) {
        return up.distanceToSqr(HoldRule.axis(face)) <= ON_AXIS * ON_AXIS;
    }

    /** The turn from a box's own up (+Y) to {@code up}, a unit vector. */
    public static Quaterniond turnTo(Vec3 up) {
        return new Quaterniond().rotationTo(0.0, 1.0, 0.0, up.x, up.y, up.z);
    }

    /** A body's box standing on {@code feet}, {@code height} tall along {@code up} (a unit vector) and {@code width} across it. */
    public static BodyBoxes.Box bodyBox(Vec3 up, Vec3 feet, double width, double height) {
        Vec3 middle = feet.add(up.scale(height / 2.0));
        return new BodyBoxes.Box("body", new Vector3d(middle.x, middle.y, middle.z), new Vector3d(width / 2.0, height / 2.0, width / 2.0), turnTo(up));
    }

    /** Moves the body's box by {@code velocity} among {@code parts}, the ship's blocks out to the length of the move. */
    public static Swept sweep(Vec3 up, Vec3 feet, double width, double height, List<AABB> parts, Vec3 velocity) {
        return sweep(up, feet, width, height, parts, List.of(), velocity);
    }

    /**
     * {@link #sweep(Vec3, Vec3, double, double, List, Vec3)} among {@code more} as well: boxes already in the ship's coordinates, such as
     * the world's blocks turned into them ({@code Holds.worldParts}), all met in the one move.
     */
    public static Swept sweep(Vec3 up, Vec3 feet, double width, double height, List<AABB> parts, List<BodyBoxes.Box> more, Vec3 velocity) {
        return swept(up, List.of(bodyBox(up, feet, width, height)), all(parts, more), velocity);
    }

    /**
     * {@link #sweep(Vec3, Vec3, double, double, List, List, Vec3)} for a body of several boxes, a big body's stood in the frame
     * ({@link BigBoxes#stand}, plan step 6.1): {@code body} is where they are now, and they move as one.
     */
    public static Swept sweep(Vec3 up, List<BodyBoxes.Box> body, List<AABB> parts, List<BodyBoxes.Box> more, Vec3 velocity) {
        return swept(up, body, all(parts, more), velocity);
    }

    /** {@code body} moved by {@code by}, every box of it. */
    public static List<BodyBoxes.Box> shifted(List<BodyBoxes.Box> body, Vec3 by) {
        return body.stream().map(box -> box.moved(by)).toList();
    }

    private static List<BodyBoxes.Box> all(List<AABB> parts, List<BodyBoxes.Box> more) {
        List<BodyBoxes.Box> all = blocks(parts);
        if (!more.isEmpty()) {
            all = new java.util.ArrayList<>(all);
            all.addAll(more);
        }
        return all;
    }

    private static Swept swept(Vec3 up, BodyBoxes.Moved moved) {
        boolean hitUp = false;
        boolean hitAcross = false;
        Vec3 ground = null;
        for (Vec3 normal : moved.normals()) {
            if (Math.abs(normal.dot(up)) >= STEEPEST) {
                hitUp = true;
            } else {
                hitAcross = true;
            }
            if (normal.dot(up) >= STEEPEST && (ground == null || normal.dot(up) > ground.dot(up))) {
                ground = normal;
            }
        }
        return new Swept(moved.move(), moved.speed(), ground != null, hitUp, hitAcross, ground);
    }

    /** How far down its up a box that met something too steep to stand on is tried from where its move left it. */
    static final double JAM_PROBE = 0.05;
    /**
     * A try that got no further down than this share of {@link #JAM_PROBE} was stopped whole: the box is jammed. A real jam goes nowhere; a try
     * begun a thousandth short of contact, as the replay's feet were read, goes 2.3% (the T14's measure). Down one face too steep to
     * stand on a slide goes 59% or more, and down the steepest crease of two block faces 17% (measured in review).
     */
    static final double JAM_SHARE = 0.06;

    /**
     * {@code body} moved by {@code wanted} among {@code all}, with a jam counted as ground: a box going down that ends its move
     * against faces too steep to stand on, and from there cannot go {@link #JAM_PROBE} straight down its up either (a leaning box
     * between the two walls of a slot one block wide, as a Mech on a rock was in the replay of 2026-11-24), rests there, on its own
     * up, and keeps no speed downward. It was "in the air" for good before, where a held body cannot walk, and nothing it pressed
     * moved it.
     *
     * <p>The try is the same length whatever the move was, so a weak pull and a strong one, the client's move and the server's
     * standing probe, all ask the same thing of the same place. A box on one steep face slides down it in the try (six tenths of
     * the way on the steepest that is not ground), so a slide is no jam, nor is a box pushed up a face that leans away: the try
     * from where it got to goes back down.
     */
    private static Swept swept(Vec3 up, List<BodyBoxes.Box> body, List<BodyBoxes.Box> all, Vec3 wanted) {
        return swept(up, body, all, wanted, BodyBoxes.move(body, all, wanted));
    }

    /** {@link #swept(Vec3, List, List, Vec3)} for a move already made, {@code moved}. */
    private static Swept swept(Vec3 up, List<BodyBoxes.Box> body, List<BodyBoxes.Box> all, Vec3 wanted, BodyBoxes.Moved moved) {
        Swept swept = swept(up, moved);
        if (swept.grounded() || !swept.hitAcross() || wanted.dot(up) >= 0.0) {
            return swept;
        }
        // The jam is read as it was measured, before a slide back into a face met before went along their crease (BodyBoxes.move): the
        // move and the try straight down both slide with no crease. With one, a box leaning between a slot's two walls slid on down the
        // groove one wall makes with its own turned faces, so it never rested (HeldJamTest, crease-slide, 2026-11-28). A move that took no
        // crease went as it would have with none, so it is not made again.
        Swept flat = moved.creased() ? swept(up, BodyBoxes.move(body, all, wanted, false)) : swept;
        if (flat.grounded() || !flat.hitAcross()) {
            return swept;
        }
        Swept probe = swept(up, BodyBoxes.move(shifted(body, flat.move()), all, up.scale(-JAM_PROBE), false));
        if (probe.grounded() || -probe.move().dot(up) > JAM_SHARE * JAM_PROBE) {
            return swept;
        }
        Vec3 speed = flat.speed();
        double falling = Math.min(0.0, speed.dot(up));
        return new Swept(flat.move(), speed.subtract(up.scale(falling)), true, true, true, up);
    }

    /** A step's gain across the up smaller than this is none: the plain move stands. */
    private static final double SHORT = 1.0E-7;

    /** A face met in a move is a step's riser, not ground, where its way out looks back along the move by more than this (a cosine). */
    private static final double RISER = 0.3;

    /**
     * The blocks a move of {@code velocity} with a step of {@code step} can meet, for a body whose box's bounds are {@code box}: every
     * leg of a step lies within its step height and the move's own length of where it began, whichever way up it tries. Whoever
     * gathers blocks for {@link #sweep(Vec3, Vec3, double, double, List, List, Vec3, double, Vec3, boolean)} gathers this much: a leg
     * outside it would pass through blocks nobody listed.
     */
    public static AABB reach(AABB box, Vec3 velocity, double step) {
        return box.inflate((step > 0.0 ? step + velocity.length() : 0.0) + 0.1).expandTowards(velocity);
    }

    /**
     * {@link #sweep(Vec3, Vec3, double, double, List, List, Vec3)}, climbing a step up to {@code step} high where the body, on its feet
     * (on {@code stood} before the move, or landing in it), is stopped across its up: straight up by the step, across, then straight
     * back down as far as it rose and the move's own fall, vanilla's step as {@link FrameSweep}'s is along an axis. The box stays turned
     * to {@code up} throughout, and neither the climb nor the drop slides: on a face that leans off the up a sliding drop would run back
     * off the step.
     *
     * <p>A leaning box has two ways up, and each fails where the other works. Out from the face it stands on, a box leaning toward the
     * step comes down with its side on the step's edge; along its own up, a box leaning away from the step is carried back off it. So
     * both are tried, and the step taken is the one that lands on its feet furthest the move's own way, if that is further than the
     * plain move. Its climb is no speed.
     *
     * <p>{@code claim} is for a move already made, which the server measures ({@code Holds.acceptMove}): {@code velocity} is then the
     * whole of it, a step's climb included, and a straight sweep of that would catch on the step's own corner. So a claim that rises no
     * more than a step is walked both ways a step goes, up, across and back down to the height it claims, with no ground needed under
     * it, and the nearest to the claim is taken if it is nearer than the plain move.
     *
     * @param stood the face the body stood on before the move, the way out of it, a unit vector: null if it stood on none
     */
    public static Swept sweep(Vec3 up, Vec3 feet, double width, double height, List<AABB> parts, List<BodyBoxes.Box> more, Vec3 velocity,
            double step, @Nullable Vec3 stood, boolean claim) {
        // Built from the feet each time, so a leg of a step starts from the same numbers it always has, to the last bit.
        return sweep(up, by -> List.of(bodyBox(up, feet.add(by), width, height)), parts, more, velocity, step, stood, claim);
    }

    /**
     * {@link #sweep(Vec3, Vec3, double, double, List, List, Vec3, double, Vec3, boolean)} for a body of several boxes, a big body's
     * stood in the frame ({@link BigBoxes#stand}, plan step 6.1): {@code body} is where they are now, they move and step as one, and
     * {@code up} is the up they stand along.
     */
    public static Swept sweep(Vec3 up, List<BodyBoxes.Box> body, List<AABB> parts, List<BodyBoxes.Box> more, Vec3 velocity, double step,
            @Nullable Vec3 stood, boolean claim) {
        return sweep(up, by -> shifted(body, by), parts, more, velocity, step, stood, claim);
    }

    /** The sweep itself: {@code at} gives the body's boxes moved by a way from where they are now. */
    private static Swept sweep(Vec3 up, java.util.function.Function<Vec3, List<BodyBoxes.Box>> at, List<AABB> parts, List<BodyBoxes.Box> more,
            Vec3 velocity, double step, @Nullable Vec3 stood, boolean claim) {
        List<BodyBoxes.Box> all = all(parts, more);
        BodyBoxes.Moved moved = BodyBoxes.move(at.apply(Vec3.ZERO), all, velocity);
        Swept plain = swept(up, at.apply(Vec3.ZERO), all, velocity, moved);
        if (step <= 0.0) {
            return plain;
        }
        // The face it stood on before the move says what is level; one landing in this move goes by the face it landed on.
        Vec3 face = stood != null ? stood : plain.ground();
        if (face == null && !claim) {
            // Only a body on its feet steps, as vanilla's does: one falling past an edge slides down it instead.
            return plain;
        }
        // How far a move got is measured along the ground, so a climb counts neither for it nor against it.
        Vec3 level = face != null ? face : up;
        double rising = velocity.dot(level);
        Vec3 flat = velocity.subtract(level.scale(rising));
        // Leaning 40 degrees and more away from a step, its riser is within the steepest face a body stands on, so the plain move counts
        // it with the ground and not as met across: a face met that looks back along the move stops the body across as a wall does.
        boolean riser = false;
        for (Vec3 normal : moved.normals()) {
            riser |= normal.dot(flat) < -RISER * flat.length();
        }
        if (!plain.hitAcross() && !riser) {
            return plain;
        }
        if (!claim && rising > SHORT) {
            // A jump keeps its rise: a body going up off its face slides up what it meets, as on a face's axis (FrameSweep steps only
            // a body that is on its feet and not rising).
            return plain;
        }
        Swept best = plain;
        Vec3 way = face;
        for (int tries = 0; tries < 2; tries++, way = up) {
            if (way == null || tries == 1 && face != null && face.distanceToSqr(up) <= ON_AXIS * ON_AXIS) {
                continue;
            }
            Swept stepped = step(up, at, all, velocity, step, way, claim);
            if (stepped == null) {
                continue;
            }
            if (claim ? stepped.move().distanceToSqr(velocity) < best.move().distanceToSqr(velocity) - SHORT
                    : stepped.grounded() && stepped.move().dot(flat) > best.move().dot(flat) + SHORT) {
                best = stepped;
            }
        }
        return best;
    }

    /**
     * {@code velocity} made level and then straight down, neither rising nor sliding down what it lands on, for a body at an edge
     * ({@link EdgeStop}): null where nothing of it is across {@code up}.
     */
    @Nullable
    static Swept level(Vec3 up, Vec3 feet, double width, double height, List<AABB> parts, List<BodyBoxes.Box> more, Vec3 velocity) {
        return step(up, by -> List.of(bodyBox(up, feet.add(by), width, height)), all(parts, more), velocity, 0.0, up, false);
    }

    /** One way up a step, {@code way}: null where the move has nothing across it or rises more than a step. */
    @Nullable
    private static Swept step(Vec3 up, java.util.function.Function<Vec3, List<BodyBoxes.Box>> at, List<BodyBoxes.Box> all, Vec3 velocity,
            double step, Vec3 way, boolean claim) {
        double along = velocity.dot(way);
        Vec3 across = velocity.subtract(way.scale(along));
        if (across.lengthSqr() <= SHORT * SHORT || along > step + SHORT) {
            return null;
        }
        Vec3 rise = BodyBoxes.straight(at.apply(Vec3.ZERO), all, way.scale(step)).move();
        Swept over = swept(up, BodyBoxes.move(at.apply(rise), all, across));
        Vec3 top = rise.add(over.move());
        Swept drop = swept(up, BodyBoxes.straight(at.apply(top), all,
                way.scale(-rise.dot(way) + (claim ? along : Math.min(0.0, along)))));
        Vec3 speed = over.speed().subtract(way.scale(over.speed().dot(way)));
        return new Swept(top.add(drop.move()), speed, drop.grounded(), true, over.hitAcross(), drop.ground());
    }

    /** Whether the body stands on something: a move of {@code probe} along its down is stopped by something it stands on. */
    public static boolean stands(Vec3 up, Vec3 feet, double width, double height, List<AABB> parts, double probe) {
        return sweep(up, feet, width, height, parts, up.scale(-probe)).grounded();
    }

    /** {@link #stands(Vec3, Vec3, double, double, List, double)} for a body of several boxes: any one of them resting is the body resting. */
    public static boolean stands(Vec3 up, List<BodyBoxes.Box> body, List<AABB> parts, double probe) {
        return sweep(up, body, parts, List.of(), up.scale(-probe)).grounded();
    }

    /**
     * What it takes for the body to turn its up from {@code from} to {@code to} where it stands: {@link Vec3#ZERO} if nothing is in the way,
     * the push that clears it ({@link BodyBoxes#turnPush}), or nothing if it can't turn that far here.
     */
    public static Optional<Vec3> turnPush(Vec3 from, Vec3 to, Vec3 feet, double width, double height, List<AABB> parts) {
        return BodyBoxes.turnPush(List.of(bodyBox(from, feet, width, height)), List.of(bodyBox(to, feet, width, height)), blocks(parts));
    }

    private static List<BodyBoxes.Box> blocks(List<AABB> parts) {
        return parts.stream().map(BodyBoxes.Box::of).toList();
    }
}
