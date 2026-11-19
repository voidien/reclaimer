package com.voidreclaimer.ship.motion;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.ship.ShipSample;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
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
 * places, which far from the origin Sable keeps only in coarse steps. Addons read it through {@code api.ship.ShipMotion}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipHistory {
    /** How many ticks back each ship is kept. */
    public static final int KEPT = 40;

    private static final Map<LevelAccessor, Map<UUID, ArrayDeque<ShipSample>>> LEVELS = new ConcurrentHashMap<>();

    private ShipHistory() {}

    @SubscribeEvent
    static void afterLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            record(level);
            ShipG.step(level);
        }
    }

    /** Takes this tick's sample of every ship in {@code level}, and forgets ships that are gone. Public for tests. */
    public static void record(ServerLevel level) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        Map<UUID, ArrayDeque<ShipSample>> ships = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        Set<UUID> here = new HashSet<>();
        long tick = level.getGameTime();
        for (SubLevel any : container.getAllSubLevels()) {
            if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            ShipSample sample = sample(ship, tick);
            if (sample == null) {
                continue;
            }
            here.add(ship.getUniqueId());
            ArrayDeque<ShipSample> samples = ships.computeIfAbsent(ship.getUniqueId(), key -> new ArrayDeque<>());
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
    private static ShipSample sample(ServerSubLevel ship, long tick) {
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle == null || !handle.isValid()) {
            return null;
        }
        var pose = ship.logicalPose();
        var at = pose.position();
        var linear = handle.getLinearVelocity();
        var angular = handle.getAngularVelocity();
        return new ShipSample(tick, new Vec3(at.x(), at.y(), at.z()), new Quaterniond(pose.orientation()), centreOfMass(ship),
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
    public static ShipSample latest(ServerSubLevel ship) {
        return ago(ship, 0);
    }

    /** The sample {@code ticksAgo} ticks before the latest, or null if the history doesn't reach that far. */
    @Nullable
    public static ShipSample ago(ServerSubLevel ship, int ticksAgo) {
        return ship.getLevel() instanceof ServerLevel level ? ago(level, ship.getUniqueId(), ticksAgo) : null;
    }

    /** The sample of the ship with Sable's id {@code ship} in {@code level}, {@code ticksAgo} before its latest, or null. */
    @Nullable
    public static ShipSample ago(ServerLevel level, UUID ship, int ticksAgo) {
        ArrayDeque<ShipSample> samples = samples(level, ship);
        if (samples == null || ticksAgo < 0 || ticksAgo >= samples.size()) {
            return null;
        }
        return samples.stream().skip(samples.size() - 1L - ticksAgo).findFirst().orElse(null);
    }

    /** All of a ship's kept samples, oldest first. */
    public static List<ShipSample> all(ServerLevel level, UUID ship) {
        ArrayDeque<ShipSample> samples = samples(level, ship);
        return samples == null ? List.of() : List.copyOf(samples);
    }

    /** How many ticks of {@code ship} are kept now. */
    public static int size(ServerSubLevel ship) {
        ArrayDeque<ShipSample> samples = ship.getLevel() instanceof ServerLevel level ? samples(level, ship.getUniqueId()) : null;
        return samples == null ? 0 : samples.size();
    }

    /** How fast {@code point}, a place in the world on {@code ship}, goes now, in blocks a second; zero before the first sample. */
    public static Vec3 pointVelocity(ServerSubLevel ship, Vec3 point) {
        return ship.getLevel() instanceof ServerLevel level ? pointVelocity(level, ship.getUniqueId(), point) : Vec3.ZERO;
    }

    /** The same for the ship with Sable's id {@code ship} in {@code level}. */
    public static Vec3 pointVelocity(ServerLevel level, UUID ship, Vec3 point) {
        ShipSample latest = ago(level, ship, 0);
        return latest == null ? Vec3.ZERO : ShipKinematics.pointVelocity(latest.linear(), latest.angular(), latest.centreOfMass(), point);
    }

    /** How fast {@code ship}'s speed changed over the last tick, in blocks a second squared; zero without two samples. */
    public static Vec3 acceleration(ServerSubLevel ship) {
        return ship.getLevel() instanceof ServerLevel level ? acceleration(level, ship.getUniqueId()) : Vec3.ZERO;
    }

    /** The same for the ship with Sable's id {@code ship} in {@code level}. */
    public static Vec3 acceleration(ServerLevel level, UUID ship) {
        ShipSample now = ago(level, ship, 0);
        ShipSample before = ago(level, ship, 1);
        if (now == null || before == null || now.tick() == before.tick()) {
            return Vec3.ZERO;
        }
        double seconds = (now.tick() - before.tick()) / ShipKinematics.TICKS_PER_SECOND;
        return now.linear().subtract(before.linear()).scale(1.0 / seconds);
    }

    @Nullable
    private static ArrayDeque<ShipSample> samples(ServerLevel level, UUID ship) {
        Map<UUID, ArrayDeque<ShipSample>> ships = LEVELS.get(level);
        return ships == null ? null : ships.get(ship);
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
        ShipG.forget(event.getLevel());
    }
}
