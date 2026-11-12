package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Keeps ships at their exact place far from the world's origin (config {@code ships.precisionCorrection}), a step of {@link ShipLayer}. Sable's physics keeps a ship's
 * place in single precision in the world's coordinates, so far out each physics step's move is rounded to a coarse grid and a slow ship's
 * is lost (measured: 315,000 blocks out nothing under 8 blocks a second moved). The speeds it works out are exact. So after each physics
 * step, on the server thread, the true place of each ship's centre of mass is carried on in double precision from the speed Sable gives
 * it, as Sable's own integrator does, and the ship is put there with Sable's public {@code teleport}, its turn as it is. Contacts and
 * pushes reach the ship through its speed, so they are kept. A ship found much further from its true place than rounding could put it
 * (a teleport, a split, a command) starts again from where it is. A nearly still ship (under {@link ShipKinematics#HELD_SPEED} and
 * {@link ShipKinematics#HELD_SPIN}) is left alone: what holds it would be taken for rounding (i119).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipPrecision {
    /** Sable's rounding, measured, is up to about 18 float steps at the ship's coordinates a physics step: a gap this many is rounding. */
    static final double ROUNDING_STEPS = 32.0;
    /** And a little beside, near the origin: past both, the gap is a move of its own and stands. */
    static final double ROUNDING_SLACK = 0.01;
    /** A gap smaller than this is no gap: the ship is left as it is. */
    static final double NOTHING = 1.0E-9;

    /** A ship's true centre of mass, and what the corrector has done with it, for the readout. */
    public static final class Watch {
        Vec3 truth;
        public long corrections;
        public long restarts;
        public double lastGap;

        Watch(Vec3 truth) {
            this.truth = truth;
        }
    }

    private static final Map<LevelAccessor, Map<UUID, Watch>> LEVELS = new ConcurrentHashMap<>();

    private ShipPrecision() {}

    /**
     * One physics step of {@code seconds} for {@code ship} (from {@link ShipLayer}): its true place carried on, and the ship put there. Off
     * with config {@code ships.precisionCorrection}, when it forgets what it knew.
     */
    static void correct(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        Map<UUID, Watch> watches = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        if (!Config.SHIP_PRECISION.get()) {
            watches.clear();
            return;
        }
        Vec3 centre = ShipHistory.centreOfMass(ship);
        Watch watch = watches.get(ship.getUniqueId());
        if (watch == null) {
            watches.put(ship.getUniqueId(), new Watch(centre));
            return;
        }
        var speed = handle.getLinearVelocity();
        if (speed.lengthSquared() < ShipKinematics.HELD_SPEED * ShipKinematics.HELD_SPEED
                && handle.getAngularVelocity().lengthSquared() < ShipKinematics.HELD_SPIN * ShipKinematics.HELD_SPIN) {
            // Nearly still: what holds it (the ground under gravity) would be taken for rounding and the ship put back into it every step,
            // which keeps it awake for good (i119). Where it is is the truth.
            watch.truth = centre;
            return;
        }
        Vec3 expected = watch.truth.add(speed.x() * seconds, speed.y() * seconds, speed.z() * seconds);
        Vec3 gap = centre.subtract(expected);
        double far = Math.max(Math.abs(gap.x), Math.max(Math.abs(gap.y), Math.abs(gap.z)));
        if (far > ROUNDING_STEPS * ShipKinematics.roundingStep(centre) + ROUNDING_SLACK) {
            // Moved by something other than its speed: from here on, where it is is the truth.
            watch.truth = centre;
            watch.restarts++;
            return;
        }
        watch.truth = expected;
        if (far > NOTHING) {
            var pose = ship.logicalPose();
            var at = pose.position();
            handle.teleport(new Vector3d(at.x() - gap.x, at.y() - gap.y, at.z() - gap.z), new Quaterniond(pose.orientation()));
            watch.corrections++;
            watch.lastGap = gap.length();
        }
    }

    /** {@code ship} was moved by {@code by} on purpose, by a later step of the ship layer: its true place goes with it. */
    static void moved(ServerLevel level, ServerSubLevel ship, Vec3 by) {
        Map<UUID, Watch> watches = LEVELS.get(level);
        Watch watch = watches == null ? null : watches.get(ship.getUniqueId());
        if (watch != null) {
            watch.truth = watch.truth.add(by);
        }
    }

    /** Forgets the ships of {@code level} that are no longer there. */
    static void keepOnly(ServerLevel level, Set<UUID> here) {
        Map<UUID, Watch> watches = LEVELS.get(level);
        if (watches != null) {
            watches.keySet().retainAll(here);
        }
    }

    /** What the corrector has done with {@code ship}, or null when it isn't watching it. */
    @Nullable
    public static Watch watch(ServerSubLevel ship) {
        Map<UUID, Watch> watches = LEVELS.get(ship.getLevel());
        return watches == null ? null : watches.get(ship.getUniqueId());
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
