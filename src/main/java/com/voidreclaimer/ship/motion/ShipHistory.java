package com.voidreclaimer.ship.motion;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayDeque;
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
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Quaterniond;

/**
 * Each ship's exact motion, every tick, on the server: its place and turn, its centre of mass in the world, and the speeds Sable's physics
 * gives it, read through Sable's public API after the tick's physics. The base of the ship layer ({@code ship.motion}): the precision
 * corrector, keeping slow ships moving, G-force, rewinding clicks on fast ships and spin gravity read it, rather than working speeds out from
 * places, which far from the origin Sable keeps only in coarse steps.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipHistory {
    /** How many ticks back each ship is kept. */
    public static final int KEPT = 40;

    /** One tick of a ship. Speeds in blocks and radians a second, as Sable gives them. */
    public record Sample(long tick, Vec3 position, Quaterniond orientation, Vec3 centreOfMass, Vec3 linear, Vec3 angular) {
        /** Neither moving nor turning at all: how Sable leaves a ship it has put to sleep. */
        public boolean still() {
            return linear.lengthSqr() == 0.0 && angular.lengthSqr() == 0.0;
        }
    }

    private static final Map<LevelAccessor, Map<UUID, ArrayDeque<Sample>>> LEVELS = new ConcurrentHashMap<>();

    private ShipHistory() {}

    @SubscribeEvent
    static void afterLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            record(level);
        }
    }

    /** Takes this tick's sample of every ship in {@code level}, and forgets ships that are gone. Public for tests. */
    public static void record(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        Map<UUID, ArrayDeque<Sample>> ships = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        Set<UUID> here = new HashSet<>();
        long tick = level.getGameTime();
        for (SubLevel any : container.getAllSubLevels()) {
            if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            Sample sample = sample(ship, tick);
            if (sample == null) {
                continue;
            }
            here.add(ship.getUniqueId());
            ArrayDeque<Sample> samples = ships.computeIfAbsent(ship.getUniqueId(), key -> new ArrayDeque<>());
            if (!samples.isEmpty() && samples.peekLast().tick() == tick) {
                samples.removeLast();
            }
            samples.addLast(sample);
            while (samples.size() > KEPT) {
                samples.removeFirst();
            }
        }
        ships.keySet().retainAll(here);
    }

    @Nullable
    private static Sample sample(ServerSubLevel ship, long tick) {
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle == null || !handle.isValid()) {
            return null;
        }
        var pose = ship.logicalPose();
        var at = pose.position();
        var linear = handle.getLinearVelocity();
        var angular = handle.getAngularVelocity();
        return new Sample(tick, new Vec3(at.x(), at.y(), at.z()), new Quaterniond(pose.orientation()), centreOfMass(ship),
                new Vec3(linear.x(), linear.y(), linear.z()), new Vec3(angular.x(), angular.y(), angular.z()));
    }

    /** Where {@code ship}'s centre of mass is in the world now: its middle when it has no mass worked out yet. */
    public static Vec3 centreOfMass(ServerSubLevel ship) {
        var pose = ship.logicalPose();
        var tracker = ship.getMassTracker();
        if (tracker == null) {
            var at = pose.position();
            return new Vec3(at.x(), at.y(), at.z());
        }
        var local = tracker.getCenterOfMass();
        return pose.transformPosition(new Vec3(local.x(), local.y(), local.z()));
    }

    /** The latest sample of {@code ship}, or null if none has been taken. */
    @Nullable
    public static Sample latest(ServerSubLevel ship) {
        ArrayDeque<Sample> samples = samples(ship);
        return samples == null || samples.isEmpty() ? null : samples.peekLast();
    }

    /** The sample {@code ticksAgo} ticks before the latest, or null if the history doesn't reach that far. */
    @Nullable
    public static Sample ago(ServerSubLevel ship, int ticksAgo) {
        ArrayDeque<Sample> samples = samples(ship);
        if (samples == null || ticksAgo < 0 || ticksAgo >= samples.size()) {
            return null;
        }
        return samples.stream().skip(samples.size() - 1L - ticksAgo).findFirst().orElse(null);
    }

    /** How many ticks of {@code ship} are kept now. */
    public static int size(ServerSubLevel ship) {
        ArrayDeque<Sample> samples = samples(ship);
        return samples == null ? 0 : samples.size();
    }

    /** How fast {@code point}, a place in the world on {@code ship}, goes now, in blocks a second; zero before the first sample. */
    public static Vec3 pointVelocity(ServerSubLevel ship, Vec3 point) {
        Sample latest = latest(ship);
        return latest == null ? Vec3.ZERO : ShipKinematics.pointVelocity(latest.linear(), latest.angular(), latest.centreOfMass(), point);
    }

    /** How fast {@code ship}'s speed changed over the last tick, in blocks a second squared; zero without two samples. */
    public static Vec3 acceleration(ServerSubLevel ship) {
        Sample now = latest(ship);
        Sample before = ago(ship, 1);
        if (now == null || before == null || now.tick() == before.tick()) {
            return Vec3.ZERO;
        }
        double seconds = (now.tick() - before.tick()) / ShipKinematics.TICKS_PER_SECOND;
        return now.linear().subtract(before.linear()).scale(1.0 / seconds);
    }

    @Nullable
    private static ArrayDeque<Sample> samples(ServerSubLevel ship) {
        Map<UUID, ArrayDeque<Sample>> ships = LEVELS.get(ship.getLevel());
        return ships == null ? null : ships.get(ship.getUniqueId());
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
