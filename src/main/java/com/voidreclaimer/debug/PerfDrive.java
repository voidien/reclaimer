package com.voidreclaimer.debug;

import com.voidreclaimer.debug.TestScenes.Scene;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Drives the ships of the {@code perf_collide} and {@code perf_flyby} scenes ({@link PerfScenes}), a step of the ship layer after the
 * scripted orbit burn: each physics step it moves a ship's speed toward the speed its part of the scene wants, by no more than its push
 * allows, and damps its spin, the same speed change a black hole's pull or the orbit burn makes. What a ship does comes from its name and
 * where it is, so nothing is kept: a scene put back by a restart drives on. A ship of no such name is left alone.
 * <ul>
 * <li>{@code Perf collide: pusher N}: pushed east into the scene's bedrock wall, sliding north and south along it, {@link #SLIDE} blocks
 * each way of its lane at {@link #SLIDE_SPEED}, so the contact never rests (a still ship is put to sleep, and its contact with it).</li>
 * <li>{@code Perf collide: pair west} and {@code pair east}: pushed into each other, the west one sliding up and down against the other.</li>
 * <li>{@code Perf collide: crate N}: not driven; they rest touching each other.</li>
 * <li>{@code Perf flyby: cruiser}: flies east and west along its line at {@link #FLYBY_SPEED}, turning back past each end at
 * {@link #FLYBY_PUSH}, held to the line.</li>
 * </ul>
 * Every push is far under a crash's {@code crash.safeSpeed} (5 b/s) and the blocks' {@code blockWear.gLimit} (5 g), so no block breaks or
 * wears: the scenes measure contact and motion, not the crash code.
 */
public final class PerfDrive {
    /** How fast a pusher closes on what it pushes, blocks a second, at most: a gentle lean, never a hit. */
    public static final double PRESS = 1.5;
    /**
     * The push of a collide scene's ship, blocks a second squared: across (sliding, held to its lane) about 0.4 g; into what it leans on
     * a quarter of that, so the slide beats the friction the lean makes (with one push for both, a pusher stuck fast and was put to sleep).
     */
    public static final double PUSH = 4.0;
    public static final double LEAN = 1.0;
    /** How far each way of its lane a pusher slides along the wall, and how fast. */
    public static final double SLIDE = 3.0;
    public static final double SLIDE_SPEED = 1.0;
    /** The fly-by's cruise along its line, blocks a second, and its push turning back, blocks a second squared (under 1 g). */
    public static final double FLYBY_SPEED = 12.0;
    public static final double FLYBY_PUSH = 8.0;
    /** How hard a driven ship is held to its line: blocks a second toward it per block off, at most {@link #HOLD_MOST}. */
    private static final double HOLD_GAIN = 0.5;
    private static final double HOLD_MOST = 2.0;
    /** Of a driven ship's spin, the share taken away each second. */
    private static final double SPIN_DAMP = 4.0;

    private PerfDrive() {}

    /** A step of the ship layer: drives {@code ship} when it is one of the two scenes' driven ships. */
    public static void drive(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        String name = ship.getName();
        if (name == null || !name.startsWith("Perf ") || !ModDimensions.isDeepSpace(level)) {
            return;
        }
        Vector3d at = ship.logicalPose().position();
        Vec3 now = new Vec3(at.x, at.y, at.z);
        Vector3d speed = handle.getLinearVelocity(new Vector3d());
        Vec3 going = new Vec3(speed.x, speed.y, speed.z);
        Vec3 wanted = wanted(name, now, going);
        if (wanted == null) {
            return;
        }
        Vec3 most = (name.startsWith(PerfScenes.prefix(Scene.PERF_FLYBY)) ? new Vec3(FLYBY_PUSH, FLYBY_PUSH, FLYBY_PUSH) : new Vec3(LEAN, PUSH, PUSH)).scale(seconds);
        Vec3 change = step(going, wanted, most);
        Vector3d spin = handle.getAngularVelocity(new Vector3d());
        Vector3d unspin = spin.mul(-Math.min(1.0, SPIN_DAMP * seconds), new Vector3d());
        handle.addLinearAndAngularVelocity(new Vector3d(change.x, change.y, change.z), unspin);
    }

    /**
     * The speed the ship named {@code name}, at {@code at} and going {@code going}, wants now, or null for a ship that is not driven. A pusher
     * held against what it pushes wants {@link #PRESS} into it, which its push keeps asking for, so it leans with all of it.
     */
    public static Vec3 wanted(String name, Vec3 at, Vec3 going) {
        String collide = PerfScenes.prefix(Scene.PERF_COLLIDE);
        if (name.startsWith(collide)) {
            String what = name.substring(collide.length());
            BlockPos origin = PerfScenes.origin(Scene.PERF_COLLIDE);
            if (what.startsWith("pusher ")) {
                int lane = Integer.parseInt(what.substring("pusher ".length()).trim());
                double laneZ = origin.getZ() + PerfScenes.pusherLaneZ(lane) + 0.5;
                double laneY = origin.getY() + PerfScenes.PUSHER_SIDE / 2.0;
                return new Vec3(PRESS, hold(laneY - at.y), slide(at.z - laneZ, going.z));
            }
            double pairY = origin.getY() + PerfScenes.PUSHER_SIDE / 2.0;
            double pairZ = origin.getZ() + PerfScenes.PAIR_Z + 0.5;
            if (what.equals("pair west")) {
                return new Vec3(PRESS, slide(at.y - pairY, going.y), hold(pairZ - at.z));
            }
            if (what.equals("pair east")) {
                return new Vec3(-PRESS, hold(pairY - at.y), hold(pairZ - at.z));
            }
            return null;
        }
        if (name.equals(PerfScenes.prefix(Scene.PERF_FLYBY) + PerfScenes.CRUISER)) {
            BlockPos origin = PerfScenes.origin(Scene.PERF_FLYBY);
            double lineY = origin.getY() + PerfScenes.HULL_Y / 2.0;
            double lineZ = origin.getZ() + 0.5;
            return new Vec3(FLYBY_SPEED * way(at.x - (origin.getX() + 0.5), PerfScenes.RUN, going.x), hold(lineY - at.y), hold(lineZ - at.z));
        }
        return null;
    }

    /**
     * Which way along a run of {@code reach} each side of its middle to go, from {@code off} the middle and the speed {@code along} it:
     * back toward the middle once past an end, on as it goes inside, and from rest toward the far end.
     */
    public static double way(double off, double reach, double along) {
        if (off > reach) {
            return -1.0;
        }
        if (off < -reach) {
            return 1.0;
        }
        if (Math.abs(along) > 0.5) {
            return Math.signum(along);
        }
        return off < 0 ? 1.0 : -1.0;
    }

    /** The slide's speed along a lane, {@code off} its middle and going {@code along}: {@link #SLIDE_SPEED}, turning back past {@link #SLIDE}. */
    public static double slide(double off, double along) {
        return SLIDE_SPEED * way(off, SLIDE, along * 4.0);
    }

    /** A speed back toward a line {@code off} blocks away (positive: the line is that way). */
    public static double hold(double off) {
        return Math.max(-HOLD_MOST, Math.min(HOLD_MOST, off * HOLD_GAIN));
    }

    /** The change from {@code going} toward {@code wanted}, along each axis no more than {@code most} along it. */
    public static Vec3 step(Vec3 going, Vec3 wanted, Vec3 most) {
        Vec3 change = wanted.subtract(going);
        return new Vec3(clamp(change.x, most.x), clamp(change.y, most.y), clamp(change.z, most.z));
    }

    private static double clamp(double value, double most) {
        return Math.max(-most, Math.min(most, value));
    }
}
