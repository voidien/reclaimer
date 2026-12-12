package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustField;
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
 * Dust clouds slow ships and asteroid fragments as they slow a body (the owner's answer of 2026-11-05), a step of {@link ShipLayer}: after
 * each physics step a ship whose centre of mass is in a cloud loses the share of its speed and spin a body would (config {@code dust.drag}
 * a tick at full density), times config {@code ships.cloudDrag}. So a fragment drifting into a cloud slows and comes to rest there, and one
 * outside drifts on forever. Measured at the centre of mass: a ship half in a cloud is slowed by the density there.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipDustDrag {
    /** Each ship's cloud density at its last physics step, for the readout. */
    private static final Map<LevelAccessor, Map<UUID, Double>> LEVELS = new ConcurrentHashMap<>();

    private ShipDustDrag() {}

    /** One physics step of {@code seconds} for {@code ship}: in a cloud, its speed and spin are slowed. */
    static void drag(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        double scale = Config.SHIP_CLOUD_DRAG.get();
        DustField field = scale > 0.0 ? DustField.of(level) : null;
        double density = field == null ? 0.0 : field.sample(ShipHistory.centreOfMass(ship)).density();
        Map<UUID, Double> ships = LEVELS.computeIfAbsent(level, key -> new ConcurrentHashMap<>());
        if (density <= 0.0) {
            ships.remove(ship.getUniqueId());
            return;
        }
        ships.put(ship.getUniqueId(), density);
        if (sceneDeck(ship)) {
            return;
        }
        double keep = keep(Config.CLOUD_DRAG.get() * scale, density, seconds);
        Vector3d linear = handle.getLinearVelocity(new Vector3d());
        Vector3d angular = handle.getAngularVelocity(new Vector3d());
        handle.addLinearAndAngularVelocity(linear.mul(keep - 1.0), angular.mul(keep - 1.0));
    }

    /**
     * Whether {@code ship} is a deck of an orbit test scene ({@code debug/OrbitScene}: {@code scene orbit}, {@code scene orbit hole},
     * {@code scene orbit launch}, {@code scene orbit rock aboard}), by the name the scene gives it: those feel no cloud drag, so a scene's orbits hold where a cloud lies
     * over them (known issue client-looks-1202: a cloud over the test-hole scene took its decks out of orbit in seconds). Its density is
     * still read for the readout.
     */
    static boolean sceneDeck(ServerSubLevel ship) {
        String name = ship.getName();
        return name != null && (name.startsWith(com.voidreclaimer.debug.OrbitScene.PREFIX) || name.startsWith(com.voidreclaimer.debug.OrbitScene.HOLE_PREFIX)
                || name.startsWith(com.voidreclaimer.debug.OrbitScene.LAUNCH_PREFIX) || name.startsWith(com.voidreclaimer.debug.OrbitScene.ROCK_PREFIX));
    }

    /**
     * The share of its speed a ship keeps over a physics step of {@code seconds}, losing {@code dragPerTick} of it a tick at full density,
     * as a body does at {@code density} (0 to 1). Pure.
     */
    public static double keep(double dragPerTick, double density, double seconds) {
        double perTick = 1.0 - Math.min(1.0, dragPerTick * Math.max(0.0, Math.min(1.0, density)));
        return Math.pow(perTick, seconds * ShipKinematics.TICKS_PER_SECOND);
    }

    /** The cloud's density where {@code ship}'s centre of mass was at its last physics step; 0 outside clouds. */
    public static double density(ServerSubLevel ship) {
        Map<UUID, Double> ships = LEVELS.get(ship.getLevel());
        Double density = ships == null ? null : ships.get(ship.getUniqueId());
        return density == null ? 0.0 : density;
    }

    static void keepOnly(ServerLevel level, Set<UUID> here) {
        Map<UUID, Double> ships = LEVELS.get(level);
        if (ships != null) {
            ships.keySet().retainAll(here);
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
