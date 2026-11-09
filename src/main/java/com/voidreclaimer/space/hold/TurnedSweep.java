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
 * where the up is a face's axis ({@link #onAxis}). No step-up here yet.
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
        List<BodyBoxes.Box> all = blocks(parts);
        if (!more.isEmpty()) {
            all = new java.util.ArrayList<>(all);
            all.addAll(more);
        }
        BodyBoxes.Moved moved = BodyBoxes.move(List.of(bodyBox(up, feet, width, height)), all, velocity);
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

    /** Whether the body stands on something: a move of {@code probe} along its down is stopped by something it stands on. */
    public static boolean stands(Vec3 up, Vec3 feet, double width, double height, List<AABB> parts, double probe) {
        return sweep(up, feet, width, height, parts, up.scale(-probe)).grounded();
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
