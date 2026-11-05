package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Vector3d;

/**
 * The fastest any ship goes, a step of {@link ShipLayer}: config {@code ships.speedLimit}, the owner's 200 blocks a second. Sable checks
 * for contacts once a step, and a ship moving more than about a block a step can pass straight through a one-block wall (measured,
 * `shipSpeedLimitBench`: at Sable's default two steps a tick, 75 to 200 blocks a second got through half the time). The sweep of fast
 * ships ({@link ShipSweeper}) stops that; with it off, a ship is held to {@link #SAFE_STEP} of a block a step instead. A ship's speed over
 * the limit is cut back to it after each physics step, its direction and spin kept. Every ship, flown or not.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipSpeedLimit {
    /** The furthest a ship goes in one physics step, in blocks: one block hitting a one-block wall was never let through at this. */
    public static final double SAFE_STEP = 5.0 / 6.0;

    private static final Map<LevelAccessor, Map<UUID, long[]>> LEVELS = new ConcurrentHashMap<>();
    /** Each level's limit when it was last held under the config's by Sable's steps, so the warning is logged once. */
    private static final Map<LevelAccessor, Double> WARNED = new ConcurrentHashMap<>();

    private ShipSpeedLimit() {}

    /**
     * The speed limit in {@code level} now, in blocks a second: config {@code ships.speedLimit}, or, with the sweep of fast ships off,
     * less where Sable's steps a tick make that unsafe. Before the first whole tick has been counted, the config's.
     */
    public static double limit(ServerLevel level) {
        double configured = Config.SHIP_SPEED_LIMIT.get();
        int steps = ShipLayer.stepsPerTick(level);
        return steps <= 0 || Config.SHIP_SWEEP.get() ? configured : Math.min(configured, safeSpeed(steps));
    }

    /** The fastest a ship can go with {@code steps} physics steps a tick and not pass through a thin wall, in blocks a second. */
    public static double safeSpeed(int steps) {
        return SAFE_STEP * steps * 20.0;
    }

    /** For {@code shipSpeedLimitBench} only: off while it measures what passes through a wall with no limit. */
    public static volatile boolean measuring;

    /** One physics step for {@code ship}: over the limit, its speed is cut back to it. */
    static void limit(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle) {
        if (measuring) {
            return;
        }
        double limit = limit(level);
        warnIfHeldDown(level, limit);
        Vector3d velocity = handle.getLinearVelocity(new Vector3d());
        double speed = velocity.length();
        if (speed <= limit) {
            return;
        }
        handle.addLinearAndAngularVelocity(velocity.mul(limit / speed - 1.0), new Vector3d());
        LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).computeIfAbsent(ship.getUniqueId(), id -> new long[1])[0]++;
    }

    private static void warnIfHeldDown(ServerLevel level, double limit) {
        double configured = Config.SHIP_SPEED_LIMIT.get();
        if (limit < configured && !Double.valueOf(limit).equals(WARNED.get(level))) {
            WARNED.put(level, limit);
            int needed = (int) Math.ceil(configured / (SAFE_STEP * 20.0));
            VoidReclaimer.LOGGER.warn("Ships in {} are held to {} blocks a second, under ships.speedLimit's {}: Sable makes {} physics steps a tick, and a ship"
                    + " faster than {} of a block a step can pass through a thin wall. Turn ships.sweepFastShips on, or set sub_level_substeps_per_tick = {} in config/sable-server.toml.",
                    level.dimension().location(), String.format(java.util.Locale.ROOT, "%.1f", limit), configured, ShipLayer.stepsPerTick(level),
                    String.format(java.util.Locale.ROOT, "%.2f", SAFE_STEP), needed);
        }
    }

    /** How many physics steps {@code ship} was cut back to the limit, for the readout. */
    public static long limited(ServerSubLevel ship) {
        Map<UUID, long[]> ships = LEVELS.get(ship.getLevel());
        long[] count = ships == null ? null : ships.get(ship.getUniqueId());
        return count == null ? 0 : count[0];
    }

    static void keepOnly(ServerLevel level, Set<UUID> here) {
        Map<UUID, long[]> ships = LEVELS.get(level);
        if (ships != null) {
            ships.keySet().retainAll(here);
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
        WARNED.remove(event.getLevel());
    }
}
