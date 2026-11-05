package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.HashSet;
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
 * Keeps ships at their exact place far from the world's origin (config {@code ships.precisionCorrection}). Sable's physics keeps a ship's
 * place in single precision in the world's coordinates, so far out each physics step's move is rounded to a coarse grid and a slow ship's
 * is lost (measured: 315,000 blocks out nothing under 8 blocks a second moved). The speeds it works out are exact. So after each physics
 * step, on the server thread, the true place of each ship's centre of mass is carried on in double precision from the speed Sable gives
 * it, as Sable's own integrator does, and the ship is put there with Sable's public {@code teleport}, its turn as it is. Contacts and
 * pushes reach the ship through its speed, so they are kept. A ship found much further from its true place than rounding could put it
 * (a teleport, a split, a command) starts again from where it is.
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

    @SubscribeEvent
    static void afterPhysicsStep(ForgeSablePostPhysicsTickEvent event) {
        if (!Config.SHIP_PRECISION.get()) {
            LEVELS.clear();
            return;
        }
        ServerLevel level = levelOf(event.getPhysicsSystem());
        if (level != null) {
            step(level, event.getTimeStep());
        }
    }

    @Nullable
    private static ServerLevel levelOf(SubLevelPhysicsSystem system) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || system == null) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (SubLevelPhysicsSystem.get(level) == system) {
                return level;
            }
        }
        return null;
    }

    /** One physics step of {@code seconds} in {@code level}: each ship's true place carried on, and the ship put there. */
    static void step(ServerLevel level, double seconds) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        Map<UUID, Watch> watches = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        Set<UUID> here = new HashSet<>();
        for (SubLevel any : container.getAllSubLevels()) {
            if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid()) {
                continue;
            }
            here.add(ship.getUniqueId());
            Vec3 centre = ShipHistory.centreOfMass(ship);
            Watch watch = watches.get(ship.getUniqueId());
            if (watch == null) {
                watches.put(ship.getUniqueId(), new Watch(centre));
                continue;
            }
            var speed = handle.getLinearVelocity();
            Vec3 expected = watch.truth.add(speed.x() * seconds, speed.y() * seconds, speed.z() * seconds);
            Vec3 gap = centre.subtract(expected);
            double far = Math.max(Math.abs(gap.x), Math.max(Math.abs(gap.y), Math.abs(gap.z)));
            if (far > ROUNDING_STEPS * ShipKinematics.roundingStep(centre) + ROUNDING_SLACK) {
                // Moved by something other than its speed: from here on, where it is is the truth.
                watch.truth = centre;
                watch.restarts++;
                continue;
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
        watches.keySet().retainAll(here);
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
