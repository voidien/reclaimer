package com.voidreclaimer.space.hold;

import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A player walking in a ship's frame, with vanilla's own numbers, so walking on a wall feels like walking on the ground: the same pace,
 * the same slide, the same jump. Everything is in the ship's coordinates, where {@code up} is the frame's. One tick is {@link #step}:
 * the walk's push, the move, then friction across up and the pull and drag along it, in vanilla's order. Pure, so it is unit tested.
 */
public final class HeldWalk {
    /** Vanilla's ground push is the walk speed times this over the block's friction cubed, so a walk settles at about the same pace on any block. */
    public static final double GROUND_PUSH = 0.21600002;
    /** Vanilla's slowing across up each tick in the air, and on the ground times the block's friction. */
    public static final double AIR_FRICTION = 0.91;
    /** Vanilla's drag along up each tick. */
    public static final double UP_DRAG = 0.98;
    /** A sprinting jump's push forward, as vanilla's. */
    public static final double SPRINT_JUMP = 0.2;

    private HeldWalk() {}

    /** Below this length a direction laid flat on the floor is too short to walk by. */
    private static final double SHORTEST = 0.1;
    /** A view whose right-hand side has more than this along up is rolled on the floor (more than 30°): an upright view on a wall. */
    private static final double ROLLED = 0.5;

    /**
     * The way to walk, a unit vector across {@code up}, from the view's {@code look} and its {@code cameraUp} (the top of the screen).
     * With the view upright on the frame's floor this is vanilla's way exactly, the way the head turns, at any pitch:
     * {@code (cameraUp·up)·flat(look) − (look·up)·flat(cameraUp)}, which looking straight down is the top of the screen and looking
     * straight up the bottom. A view rolled on the floor (an upright view on a wall, until the view follows the frame) walks by the look
     * laid flat, then by the top of the screen. {@code lastForward} stands in when nothing does; null when nothing gives a way.
     */
    public static Vec3 forward(Vec3 look, Vec3 cameraUp, Vec3 up, Vec3 lastForward) {
        Vec3 flatLook = flat(look, up);
        Vec3 flatUp = flat(cameraUp, up);
        Vec3 last = lastForward == null ? Vec3.ZERO : flat(lastForward, up);
        boolean rolled = Math.abs(look.cross(cameraUp).dot(up)) > ROLLED;
        Vec3 upright = flatLook.scale(cameraUp.dot(up)).subtract(flatUp.scale(look.dot(up)));
        for (Vec3 way : rolled ? new Vec3[] {flatLook, flatUp, last} : new Vec3[] {upright, flatLook, flatUp, last}) {
            if (way.length() > SHORTEST) {
                return way.normalize();
            }
        }
        return null;
    }

    private static Vec3 flat(Vec3 vector, Vec3 up) {
        return vector.subtract(up.scale(vector.dot(up)));
    }

    /**
     * The walk asked for this tick, across up: {@code forwardImpulse} along {@code forward} and {@code leftImpulse} to its left (vanilla's
     * {@code zza} and {@code xxa}, sneaking and item use already in them), no longer than one, as vanilla's {@code moveRelative} has it.
     */
    public static Vec3 wish(Vec3 forward, Vec3 up, double forwardImpulse, double leftImpulse) {
        if (forward == null) {
            return Vec3.ZERO;
        }
        Vec3 left = up.cross(forward);
        Vec3 wish = forward.scale(forwardImpulse).add(left.scale(leftImpulse));
        return wish.lengthSqr() > 1.0 ? wish.normalize() : wish;
    }

    /**
     * The speed going into this tick's move: the walk's push ({@code speed} on the ground, over the friction of the block under the feet
     * cubed, or {@code airSpeed} in the air) and nothing else; a jump is {@link #jump}.
     */
    public static Vec3 accelerate(Vec3 velocity, Vec3 wish, boolean grounded, double blockFriction, double speed, double airSpeed) {
        double push = grounded ? speed * (GROUND_PUSH / (blockFriction * blockFriction * blockFriction)) : airSpeed;
        return velocity.add(wish.scale(push));
    }

    /**
     * One tick of walking, in vanilla's order: the walk's push, the move ({@code sweep}, which returns the speed the body keeps), then
     * friction and the pull. Both the push and the friction go by whether the body stood before the move ({@code grounded}), as vanilla
     * picks them before moving: the tick it leaves the ground still slows as on the ground, and the tick it lands as in the air.
     */
    public static Vec3 step(Vec3 velocity, Vec3 wish, Vec3 up, boolean grounded, double blockFriction, double speed, double airSpeed, double pull,
            UnaryOperator<Vec3> sweep) {
        Vec3 kept = sweep.apply(accelerate(velocity, wish, grounded, blockFriction, speed, airSpeed));
        return afterMove(kept, up, grounded, blockFriction, pull);
    }

    /**
     * A jump from the ground, as vanilla's: the speed along up becomes {@code power}, and a sprinting jump adds a push forward. Off the
     * ground, or with no power, it does nothing.
     */
    public static Vec3 jump(Vec3 velocity, Vec3 up, boolean grounded, double power, Vec3 forward, boolean sprinting) {
        if (!grounded || power <= 1.0E-5) {
            return velocity;
        }
        double along = velocity.dot(up);
        Vec3 jumped = velocity.add(up.scale(power - along));
        return sprinting && forward != null ? jumped.add(forward.scale(SPRINT_JUMP)) : jumped;
    }

    /** Vanilla's cap on a climber's speed across up and down along it. */
    public static final double CLIMB_CAP = 0.15f;
    /** Vanilla's speed up a ladder for a climber pushing into it or jumping. */
    public static final double CLIMB_SPEED = 0.2;

    /**
     * Whether a ladder facing {@code facing} (null for a climbable block with no facing, such as vines) can be climbed in a frame whose up
     * is {@code up}: only one standing square to up, so it runs along up. One facing along up lies flat on the floor or the ceiling.
     */
    public static boolean climbsAlong(@Nullable Direction facing, Direction up) {
        return facing == null || facing.getAxis() != up.getAxis();
    }

    /**
     * A climber's speed going into the move, as vanilla's {@code handleOnClimbable} along the frame's up: each axis across up capped at
     * {@link #CLIMB_CAP}, down along up no faster than that, and none at all while it holds on ({@code holdOn}, sneaking).
     */
    public static Vec3 climb(Vec3 velocity, Vec3 up, boolean holdOn) {
        double along = velocity.dot(up);
        Vec3 across = velocity.subtract(up.scale(along));
        across = new Vec3(Mth.clamp(across.x, -CLIMB_CAP, CLIMB_CAP), Mth.clamp(across.y, -CLIMB_CAP, CLIMB_CAP),
                Mth.clamp(across.z, -CLIMB_CAP, CLIMB_CAP));
        along = Math.max(along, -CLIMB_CAP);
        if (holdOn && along < 0.0) {
            along = 0.0;
        }
        return across.add(up.scale(along));
    }

    /** After a climber's move, pushing into something or jumping: its speed along up becomes {@link #CLIMB_SPEED}, as vanilla's. */
    public static Vec3 climbUp(Vec3 velocity, Vec3 up) {
        return velocity.add(up.scale(CLIMB_SPEED - velocity.dot(up)));
    }

    /**
     * Below this speed across up, in blocks a tick, a held mob standing on its floor stops, as vanilla stops a mob whose speed on an axis
     * is under 0.003: else ground friction only ever shrinks it, and a parked body's rest ({@code RestSweep}) broke every tick for a minute
     * or more while its last drift died away (the idea row n1210p-idea-held-snap-drift, the owner's Build it).
     */
    public static final double STOP = 0.003;

    /**
     * A held mob standing on its floor: across up its speed slows by the ground's friction ({@link Holds#GROUND_FRICTION}) and stops
     * once under {@link #STOP}; along up it is kept.
     */
    public static Vec3 groundFriction(Vec3 velocity, Vec3 up) {
        Vec3 normal = up.scale(velocity.dot(up));
        Vec3 across = velocity.subtract(normal).scale(Holds.GROUND_FRICTION);
        return across.lengthSqr() < STOP * STOP ? normal : normal.add(across);
    }

    /**
     * After the move: across up the speed slows by the ground's friction or the air's ({@code grounded} being whether it stood before the
     * move), and along up the pull adds and drag slows it.
     */
    public static Vec3 afterMove(Vec3 velocity, Vec3 up, boolean grounded, double blockFriction, double pull) {
        double along = velocity.dot(up);
        Vec3 across = velocity.subtract(up.scale(along));
        double friction = grounded ? blockFriction * AIR_FRICTION : AIR_FRICTION;
        return across.scale(friction).add(up.scale((along - pull) * UP_DRAG));
    }
}
