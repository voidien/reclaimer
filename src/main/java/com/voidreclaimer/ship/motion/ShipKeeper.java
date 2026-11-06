package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipKeepMovingEvent;
import com.voidreclaimer.api.event.ShipRestedEvent;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.Pose3d;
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
 * Keeps slow ships moving (config {@code ships.keepMoving}, the owner's answer of 2026-11-05: every slow ship, asteroid fragments too), a
 * step of {@link ShipLayer}. Sable puts a ship to sleep, its speeds to exactly nothing, when it has moved slower than about a tenth of a
 * block or a radian a second for two seconds: a gently spinning ring or a drifting rock stops dead. A ship that was going steadily, slowly,
 * and is suddenly still was put to sleep, so it gets its speed back; one that slowed down first, or was stopped by a hit, stays stopped.
 * Sable can't be asked whether a ship sleeps, so code that stops a ship on purpose says so ({@link #letRest}): a Helm holding its ship
 * still, the debug speed command. An addon can let a ship rest too ({@link ShipKeepMovingEvent}). A moving ship that goes exactly still and
 * isn't set going again has come to rest ({@link ShipRestedEvent}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipKeeper {
    /** Above these, in blocks and radians a second, Sable never puts a ship to sleep (measured: about 0.1), so no ship needs keeping. */
    static final double SLOW_LINEAR = 0.25;
    static final double SLOW_ANGULAR = 0.25;
    /** Below these a ship isn't going anywhere: one resting against a wall jitters about this little. */
    static final double LEAST_LINEAR = 0.005;
    static final double LEAST_ANGULAR = 0.001;
    /**
     * Steady: its speeds changed by under this share a second (0.1% a step at Sable's default two steps a tick), for this long before it
     * went still. Sable waits two seconds. In seconds, so it holds whatever Sable's steps a tick.
     */
    static final double STEADY_RATE = 0.04;
    static final double STEADY_SECONDS = 1.5;
    /** No tick: nothing has asked the ship to rest. */
    private static final long NEVER = -1L;

    /** What the keeper knows of a ship: its speeds last step, how long they held, and how often it was kept. */
    public static final class Keep {
        /** For the overlay: how long its speeds have held, and whether its drift or spin is let rest at tick {@code now}. */
        public String facts(long now) {
            return String.format(java.util.Locale.ROOT, "steady %.2f s", steadySeconds) + (resting(restLinear, now) ? ", drift let rest" : "") + (resting(restAngular, now) ? ", spin let rest" : "");
        }

        Vec3 linear = Vec3.ZERO;
        Vec3 angular = Vec3.ZERO;
        double steadySeconds;
        public long kept;
        /** The last game tick something asked for the ship's drift, or its spin, to stop: neither is given back for a tick after. */
        long restLinear = NEVER;
        long restAngular = NEVER;
    }

    private static final Map<LevelAccessor, Map<UUID, Keep>> LEVELS = new ConcurrentHashMap<>();

    private ShipKeeper() {}

    /**
     * One physics step of {@code seconds} for {@code ship} (from {@link ShipLayer}, after the precision corrector): a ship Sable put to
     * sleep while it went steadily and slowly gets its speeds back, and the step it lost.
     */
    static void keep(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        Map<UUID, Keep> keeps = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        // Followed with keeping off too, so a ship still comes to rest.
        boolean keeping = Config.SHIP_KEEP_MOVING.get();
        Keep keep = keeps.computeIfAbsent(ship.getUniqueId(), id -> new Keep());
        var l = handle.getLinearVelocity();
        var a = handle.getAngularVelocity();
        Vec3 linear = new Vec3(l.x(), l.y(), l.z());
        Vec3 angular = new Vec3(a.x(), a.y(), a.z());
        boolean still = linear.lengthSqr() == 0.0 && angular.lengthSqr() == 0.0;
        if (keeping && still && keep.steadySeconds >= STEADY_SECONDS && keep.linear.length() < SLOW_LINEAR && keep.angular.length() < SLOW_ANGULAR) {
            long now = level.getGameTime();
            Vec3 backLinear = resting(keep.restLinear, now) ? Vec3.ZERO : keep.linear;
            Vec3 backAngular = resting(keep.restAngular, now) ? Vec3.ZERO : keep.angular;
            boolean moving = backLinear.length() > LEAST_LINEAR || backAngular.length() > LEAST_ANGULAR;
            ShipKeepMovingEvent event = null;
            if (moving) {
                // A handler that threw, or gave a speed that isn't a number, may have left anything in the event: the ship gets its own back.
                event = ShipEvents.ask(new ShipKeepMovingEvent(level, ship.getUniqueId(), backLinear, backAngular), "the ship gets its own speeds back");
                if (event == null) {
                    event = new ShipKeepMovingEvent(level, ship.getUniqueId(), backLinear, backAngular);
                }
            }
            if (event != null && !event.isCanceled()) {
                Vec3 givenLinear = event.getLinear();
                Vec3 givenAngular = event.getAngular();
                handle.addLinearAndAngularVelocity(new Vector3d(givenLinear.x, givenLinear.y, givenLinear.z),
                        new Vector3d(givenAngular.x, givenAngular.y, givenAngular.z));
                catchUp(level, ship, handle, givenLinear, givenAngular, seconds);
                keep.kept++;
                // Sable needs two seconds to put it to sleep again: whatever stops it before then, a wall or another mod, isn't sleep.
                keep.steadySeconds = 0.0;
                return;
            }
        }
        // Moving the step before, exactly still now, and not set going again: it has come to rest, once until it moves again.
        if (still && (keep.linear.lengthSqr() > 0.0 || keep.angular.lengthSqr() > 0.0)) {
            ShipEvents.ask(new ShipRestedEvent(level, ship.getUniqueId(), keep.linear, keep.angular), "the ship rests all the same");
        }
        boolean steady = close(linear, keep.linear, LEAST_LINEAR, seconds) && close(angular, keep.angular, LEAST_ANGULAR, seconds);
        keep.steadySeconds = steady ? keep.steadySeconds + seconds : 0.0;
        keep.linear = linear;
        keep.angular = angular;
    }

    /**
     * Sable stopped the ship for the whole step it put it to sleep in (measured: a spin kept this way came out one step short at each
     * sleep), so it is moved and turned by that step of the speeds it gets back, and the corrector's true place goes with it. Sable turns
     * a ship about its centre of mass (a lopsided deck's stays put, {@code ShipKeeperGameTests.aTiltedSpinIsKeptExactly}), so only the
     * drift moves it.
     */
    private static void catchUp(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, Vec3 linear, Vec3 angular, double seconds) {
        Pose3d pose = new Pose3d(ship.logicalPose());
        double spin = angular.length();
        if (spin > 0.0) {
            new Quaterniond().fromAxisAngleRad(angular.x / spin, angular.y / spin, angular.z / spin, spin * seconds).mul(pose.orientation(), pose.orientation());
        }
        Vec3 drift = linear.scale(seconds);
        pose.position().add(drift.x, drift.y, drift.z);
        handle.teleport(new Vector3d(pose.position()), new Quaterniond(pose.orientation()));
        ShipPrecision.moved(level, ship, drift);
    }

    /**
     * Says that {@code ship}'s drift ({@code linear}), its spin ({@code angular}) or both are being stopped on purpose this tick, so if
     * Sable puts it to sleep now that part stays stopped. Called every tick while it holds: by a Helm whose dampener or turn hold is on and
     * whose pilot holds no key on it, by the debug speed command, and by anything else that wants a ship still.
     */
    public static void letRest(ServerSubLevel ship, boolean linear, boolean angular) {
        if (!(ship.getLevel() instanceof ServerLevel level) || !(linear || angular)) {
            return;
        }
        Keep keep = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).computeIfAbsent(ship.getUniqueId(), id -> new Keep());
        long now = level.getGameTime();
        if (linear) {
            keep.restLinear = now;
        }
        if (angular) {
            keep.restAngular = now;
        }
    }

    /** Asked to rest this tick or the one before: a Helm asks in its block tick, and the physics steps may come before or after it. */
    private static boolean resting(long asked, long now) {
        return asked != NEVER && now - asked <= 1;
    }

    private static boolean close(Vec3 now, Vec3 before, double least, double seconds) {
        return now.subtract(before).length() <= STEADY_RATE * seconds * Math.max(before.length(), least) + 1.0E-12;
    }

    /** What the keeper knows of {@code ship}, or null. */
    @Nullable
    public static Keep keep(ServerSubLevel ship) {
        Map<UUID, Keep> keeps = LEVELS.get(ship.getLevel());
        return keeps == null ? null : keeps.get(ship.getUniqueId());
    }

    /** Forgets the ships of {@code level} that are no longer there. */
    static void keepOnly(ServerLevel level, Set<UUID> here) {
        Map<UUID, Keep> keeps = LEVELS.get(level);
        if (keeps != null) {
            keeps.keySet().retainAll(here);
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
