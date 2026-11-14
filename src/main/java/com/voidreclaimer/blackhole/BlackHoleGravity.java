package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.flight.FlightStats;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.OrbitMath;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What a black hole pulls a body by each tick, on either side (black holes Phase 2): the change in speed, in blocks a tick, GM over the
 * distance squared toward its middle, out to its reach. The client knows the hole the server last told it of ({@link BlackHoleNearPayload},
 * from 1.5 times its reach in, so before the pull); the server works it out. Inside the edge it pulls no more, as for vessels
 * ({@link BlackHolePull}): what crosses the edge is the edge's, a later PR. An entity another mod carries is left alone, as thrusters are.
 */
public final class BlackHoleGravity {
    /** The black hole the client was last told of; installed by the client entrypoint. Common code, so no client class is named here. */
    public static volatile Supplier<BlackHoleNearPayload> clientHole = () -> BlackHoleNearPayload.NONE;

    private BlackHoleGravity() {}

    /** The change in speed a black hole gives {@code entity} this tick, in blocks a tick, at the middle of its box; none outside deep space. */
    public static Vec3 perTick(Entity entity) {
        if (!ModDimensions.isDeepSpace(entity.level()) || CarriedEntities.isCarried(entity)) {
            return Vec3.ZERO;
        }
        Vec3 at = entity.getBoundingBox().getCenter();
        if (entity.level() instanceof ServerLevel level) {
            BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
            return hole == null ? Vec3.ZERO : perTick(hole.centre(), hole.edge(), hole.strength(), hole.reach(), at);
        }
        BlackHoleNearPayload hole = clientHole.get();
        return hole.near() ? perTick(new Vec3(hole.x(), hole.y(), hole.z()), hole.edge(), hole.strength(), hole.reach(), at) : Vec3.ZERO;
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
