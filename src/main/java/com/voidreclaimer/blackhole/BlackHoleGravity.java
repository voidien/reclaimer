package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.dust.DustBend;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * What a black hole pulls a body by each tick, on either side (black holes Phase 2): the change in speed, in blocks a tick, GM over the
 * distance squared toward its middle, out to its reach. The client knows the hole the server last told it of ({@link BlackHoleNearPayload},
 * from 1.5 times its reach in, so before the pull); the server works it out. Inside the edge it pulls no more, as for vessels
 * ({@link BlackHolePull}): what crosses the edge is the edge's, a later PR. An entity another mod carries is left alone, as thrusters are.
 */
public final class BlackHoleGravity {
    /** The black hole the client was last told of; installed by the client entrypoint. Common code, so no client class is named here. */
    public static volatile Supplier<BlackHoleNearPayload> clientHole = () -> BlackHoleNearPayload.NONE;
    /**
     * Whether that hole is the debug command's made-up one ({@code /vrphoto blackhole}), which the server knows nothing of: its pull still
     * draws the client's flight, but its fall is held to the top speed ({@link #escape(Entity)} gives none), so the speed check lets it be.
     */
    public static volatile BooleanSupplier clientHoleMadeUp = () -> false;

    private BlackHoleGravity() {}

    /**
     * Where a side finds the black hole that bends the dust at a point ({@code DustField.of}): the server, the nearest black hole of deep
     * space, found as for the pull; the client, the one it was last told of, but not the made-up one, which the server knows nothing of.
     * Either only within the hole's reach. The server's level is looked up at each call, so a field kept across worlds holds no level.
     * The client's answers hang on the hole it was told of alone, which its {@link DustBend.Source#state} gives; the server's state is the
     * default, so nothing worked out from it is kept.
     */
    public static DustBend.Source bendSource(boolean client) {
        if (client) {
            return new DustBend.Source() {
                @Override
                public DustBend.Hole at(Vec3 at) {
                    BlackHoleNearPayload hole = clientHole.get();
                    return hole.near() && !clientHoleMadeUp.getAsBoolean() ? bend(new Vec3(hole.x(), hole.y(), hole.z()), hole.reach(), at) : null;
                }

                // The hole at() gives within its reach, or NONE while it gives none anywhere.
                @Override
                public Object state() {
                    BlackHoleNearPayload hole = clientHole.get();
                    return hole.near() && !clientHoleMadeUp.getAsBoolean() && hole.reach() > 0.0
                            ? new DustBend.Hole(new Vec3(hole.x(), hole.y(), hole.z()), hole.reach()) : DustBend.Source.NONE;
                }
            };
        }
        return at -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            ServerLevel level = server == null ? null : server.getLevel(ModDimensions.DEEP_SPACE);
            BlackHoles.Hole hole = level == null ? null : BlackHolePull.nearest(level, at.x, at.z);
            return hole == null ? null : bend(hole.centre(), hole.reach(), at);
        };
    }

    @Nullable
    private static DustBend.Hole bend(Vec3 centre, double reach, Vec3 at) {
        return reach > 0.0 && at.distanceTo(centre) < reach ? new DustBend.Hole(centre, reach) : null;
    }

    /** The change in speed a black hole gives {@code entity} this tick, in blocks a tick, at the middle of its box; none outside deep space. */
    public static Vec3 perTick(Entity entity) {
        if (!ModDimensions.isDeepSpace(entity.level()) || CarriedEntities.isCarried(entity)) {
            return Vec3.ZERO;
        }
        return perTickAt(entity.level(), entity.getBoundingBox().getCenter());
    }

    /**
     * The change in speed the nearest black hole gives something at {@code at} in {@code level} over one tick, in blocks a tick: the
     * server's own black holes, or on a client the one the server last told of ({@link #clientHole}). None outside deep space.
     */
    public static Vec3 perTickAt(net.minecraft.world.level.Level level, Vec3 at) {
        if (!ModDimensions.isDeepSpace(level)) {
            return Vec3.ZERO;
        }
        if (level instanceof ServerLevel server) {
            BlackHoles.Hole hole = BlackHolePull.nearest(server, at.x, at.z);
            return hole == null ? Vec3.ZERO : perTick(hole.centre(), hole.edge(), hole.strength(), hole.reach(), at);
        }
        BlackHoleNearPayload hole = clientHole.get();
        return hole.near() ? perTick(new Vec3(hole.x(), hole.y(), hole.z()), hole.edge(), hole.strength(), hole.reach(), at) : Vec3.ZERO;
    }

    /**
     * How fast a fall from far off would come by {@code entity} into the black hole that pulls it ({@link #perTick(Entity)}), blocks a tick:
     * the most its flight may fall past its top speed ({@code FlightPhysics.fallingTop}). None where nothing pulls it, and none for the
     * client's made-up black hole ({@link #clientHoleMadeUp}).
     */
    public static double escape(Entity entity) {
        if (!ModDimensions.isDeepSpace(entity.level()) || CarriedEntities.isCarried(entity)) {
            return 0.0;
        }
        Vec3 at = entity.getBoundingBox().getCenter();
        if (entity.level() instanceof ServerLevel level) {
            BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
            return hole == null ? 0.0 : escape(hole.centre(), hole.edge(), hole.strength(), hole.reach(), at);
        }
        BlackHoleNearPayload hole = clientHole.get();
        return hole.near() && !clientHoleMadeUp.getAsBoolean()
                ? escape(new Vec3(hole.x(), hole.y(), hole.z()), hole.edge(), hole.strength(), hole.reach(), at) : 0.0;
    }

    /**
     * How fast a fall from far off into a black hole (middle {@code centre}, edge {@code edge}, strength {@code gm}, reach {@code reach})
     * comes by {@code at}, blocks a tick: {@link #mostFall(Vec3, double, double, double, Vec3, Vec3)} at that one place. None beyond the
     * reach or inside the edge, where it pulls no more ({@link #perTick(Vec3, double, double, double, Vec3)}). Pure, for unit tests.
     */
    public static double escape(Vec3 centre, double edge, double gm, double reach, Vec3 at) {
        return at.distanceTo(centre) <= edge ? 0.0 : mostFall(centre, edge, gm, reach, at, at);
    }

    /**
     * One tick of a black hole's pull on {@code entity}, if it is one of the loose things {@code #void_reclaimer:pulled_by_black_holes} names
     * (items, XP, falling blocks and storm rocks: the owner's answer of 2026-11-08), so they fall in and the edge takes them
     * ({@link BlackHoleLoose}). On either side, as a Gravity Generator pulls items, since both sides move them; a living thing a pack adds is
     * pulled on the server alone, which moves it. A player flies by its own pull ({@link #perTick}, in its flight), a body's mirror stays
     * where it is, and one aboard a vessel or in a ship's plot falls with its vessel, which the pull already takes ({@link BlackHolePull}).
     */
    public static void pullLoose(Entity entity) {
        if (entity instanceof Player || !entity.getType().is(ModTags.PULLED_BY_BLACK_HOLES)
                || entity instanceof LivingEntity && entity.level().isClientSide()
                || entity instanceof BodyHost host && host.role() == HostRole.MIRROR) {
            return;
        }
        Vec3 pull = perTick(entity);
        if (pull.lengthSqr() == 0.0 || BlackHoleShips.aboard(entity) || Ships.shipAt(entity.level(), entity.blockPosition()) != null) {
            return;
        }
        entity.addDeltaMovement(pull);
    }

    /**
     * How much faster than its top speed a fall into a black hole can carry a body while it moves from {@code from} to {@code to} in
     * deep space, in blocks a tick, for the server's speed check: the fall is not capped at the top speed (the owner's answer of
     * 2026-11-14, {@link com.voidreclaimer.flight.FlightPhysics#fallingTop}). The most of the black holes nearest either end
     * ({@link #mostFall(Vec3, double, double, double, Vec3, Vec3)}); none outside deep space, or for a carried entity, which is not pulled.
     */
    public static double mostFall(ServerPlayer player, Vec3 from, Vec3 to) {
        if (!ModDimensions.isDeepSpace(player.level()) || CarriedEntities.isCarried(player)) {
            return 0.0;
        }
        ServerLevel level = player.serverLevel();
        double most = 0.0;
        for (Vec3 end : new Vec3[] {from, to}) {
            BlackHoles.Hole hole = BlackHolePull.nearest(level, end.x, end.z);
            if (hole != null) {
                most = Math.max(most, mostFall(hole.centre(), hole.edge(), hole.strength(), hole.reach(), from, to));
            }
        }
        return most;
    }

    /**
     * The speed, in blocks a tick, of a fall from far off into a black hole (middle {@code centre}, edge {@code edge}, strength {@code gm}
     * in blocks cubed a second squared, reach {@code reach}) as far from its middle as the straight line from {@code from} to {@code to}
     * comes, and no nearer than its edge: the square root of 2 GM over that distance. No fall that starts within the reach is faster, and
     * the pull bends a body's path toward the middle, so the straight line between two places on it passes nearer than the path did.
     * None when that line keeps beyond the reach. Pure, for unit tests.
     */
    public static double mostFall(Vec3 centre, double edge, double gm, double reach, Vec3 from, Vec3 to) {
        double nearest = Math.max(edge, nearestOnLine(centre, from, to));
        if (nearest > reach || gm <= 0.0 || !Double.isFinite(nearest)) {
            return 0.0;
        }
        double speed = Math.sqrt(2.0 * gm / nearest) / FlightStats.TICKS_PER_SECOND;
        return Double.isFinite(speed) ? speed : 0.0;
    }

    /** How near the straight line from {@code from} to {@code to} comes to {@code point}. */
    static double nearestOnLine(Vec3 point, Vec3 from, Vec3 to) {
        Vec3 line = to.subtract(from);
        double length = line.lengthSqr();
        double along = length == 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, point.subtract(from).dot(line) / length));
        return from.add(line.scale(along)).distanceTo(point);
    }

    /**
     * The change in speed, in blocks a tick, that a black hole with its middle at {@code centre}, edge {@code edge}, strength {@code gm}
     * (blocks cubed a second squared) and reach {@code reach} gives something at {@code at} over one tick: none inside the edge or beyond
     * the reach. Pure, for unit tests.
     */
    public static Vec3 perTick(Vec3 centre, double edge, double gm, double reach, Vec3 at) {
        if (at.distanceTo(centre) <= edge) {
            return Vec3.ZERO;
        }
        double tick = 1.0 / FlightStats.TICKS_PER_SECOND;
        return OrbitMath.pull(centre, at, gm, reach, tick).scale(tick);
    }
}
