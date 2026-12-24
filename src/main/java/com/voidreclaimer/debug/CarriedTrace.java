package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Locale;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * A per-tick log of a body carried back aboard by an orbit catch-up (rejoin-drift-cause, 2026-12-13), or up from a Helm or another seat
 * aboard (carried-trace-seat, 2026-12-23): for {@link #TICKS} ticks after each, each side writes a {@code [carried-trace]} line a tick to its log, the client from its flight step (the frame, the ship's fall it
 * took off, the pull felt, whether the dampener held it, the speed in and out, where the body and this side's copy of the ship are) and the
 * server from the frame's tick (where the body is to its hull, and Sable's own speed and spin of the hull). Only with
 * {@code -Dvoid_reclaimer.record=true}, which {@code tools/client-test/mp.sh} passes to the server and its clients, or, for the client's
 * lines alone, after {@code /vrclient carriedtrace on} in any game (carried-trace-switch, 2026-12-14), which also sums each trace up
 * ({@link CarriedTraceSummary}) for {@code /vrclient carriedtrace} and a last {@code [carried-trace] summary} line. Read only.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class CarriedTrace {
    private CarriedTrace() {}

    /** How many ticks after a carry each side writes. */
    public static final int TICKS = 1200;

    private static final boolean ON = Boolean.getBoolean(PlaytestRecorder.PROPERTY);

    /* Side: client, set by /vrclient carriedtrace on|off; the server's lines still need -D. */
    private static volatile boolean clientOn;

    /* Side: client, the local player's current or last trace, summed. */
    private static volatile CarriedTraceSummary last;

    /** Whether the client traces carries without {@code -D} ({@code /vrclient carriedtrace on}). */
    public static boolean clientOn() {
        return clientOn;
    }

    public static void setClientOn(boolean on) {
        clientOn = on;
    }

    /** The client's current or last trace summed up, or null before any. */
    public static CarriedTraceSummary last() {
        return last;
    }

    /** Ticks left of {@code player}'s trace, 0 when none runs. */
    public static int left(Player player) {
        Integer left = LEFT.get(player);
        return left == null ? 0 : Math.max(0, left);
    }

    /** Forgets the client's last trace (leaving a world). */
    public static void clearClient() {
        last = null;
    }

    private static boolean on(Player player) {
        return ON || clientOn && player.level().isClientSide;
    }

    /* Side: both, keyed by each side's own player object, so a singleplayer host's two sides keep their own counts. */
    private static final java.util.Map<Player, Integer> LEFT = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** A carry of {@code player}: its trace starts. */
    public static void carried(Player player) {
        if (on(player)) {
            LEFT.put(player, TICKS);
            if (player.level().isClientSide) {
                last = new CarriedTraceSummary();
            }
        }
    }

    /** {@code player} sat aboard {@code seat} last tick, or nowhere (null): up since, its trace starts, as at a carry (carried-trace-seat, 2026-12-23). */
    public static void seat(Player player, @javax.annotation.Nullable java.util.UUID seat) {
        if (startsAtSeat(on(player), seat != null, player.isPassenger())) {
            carried(player);
            VoidReclaimer.LOGGER.info("[carried-trace] {} got up from a seat: the {}'s trace starts", player.getGameProfile().getName(),
                    player.level().isClientSide ? "client" : "server");
        }
    }

    /** Whether a trace starts at the tick a body that {@code sat} aboard a ship is looked at: once it no longer rides. */
    static boolean startsAtSeat(boolean on, boolean sat, boolean rides) {
        return on && sat && !rides;
    }

    /**
     * A guest back and armed at their login ({@link com.voidreclaimer.blackhole.CrewAway#armed}): the server's trace starts there, so the
     * hold before their carry shows in its {@code P} lines (where the server's copy is, its speed and its gravity); the carry starts it
     * again (trace-from-login, 2026-12-20, for the known issue rejoin-server-gravity-between-packets). Lowest, so after the ledger's own
     * login handler has armed them.
     */
    @net.neoforged.bus.api.SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (startsAtLogin(ON, !player.level().isClientSide && com.voidreclaimer.blackhole.CrewAway.armed(player.getUUID()))) {
            LEFT.put(player, TICKS);
            VoidReclaimer.LOGGER.info("[carried-trace] {} is back and armed: the server's trace starts at the login", player.getGameProfile().getName());
        }
    }

    /** Whether the server's trace starts at a login: only with {@code -D} ({@code on}) and for a guest back and armed. */
    static boolean startsAtLogin(boolean on, boolean armed) {
        return on && armed;
    }

    /** Whether {@code player}'s trace runs this tick. */
    public static boolean running(Player player) {
        Integer left = on(player) ? LEFT.get(player) : null;
        return left != null && left > 0;
    }

    /** The client's flight step of {@code player}: what it judged by and what it gave. */
    public static void step(Player player, Vec3 frame, Vec3 falls, Vec3 pull, boolean held, Vec3 in, Vec3 out, int coastLeft) {
        if (!running(player) || !player.level().isClientSide) {
            return;
        }
        int left = LEFT.merge(player, -1, Integer::sum);
        SubLevel ship = com.voidreclaimer.flight.ShipFrame.ship(player);
        Vec3 middle = ship == null ? null : middle(ship);
        CarriedTraceSummary sum = last;
        if (sum != null) {
            Vec3 rel = middle == null ? null : player.position().subtract(middle);
            sum.add(rel == null ? null : new double[] {rel.x, rel.y, rel.z}, coastLeft > 0, frame.length() * 20);
            if (left <= 0) {
                VoidReclaimer.LOGGER.info("[carried-trace] summary {}", sum.line());
            }
        }
        Vec3 spin = ship == null ? Vec3.ZERO : com.voidreclaimer.body.ShipMotion.spin(player.level(), ship);
        VoidReclaimer.LOGGER.info("[carried-trace] C gt={} coast={} ship={} pos={} mid={} rel={} frame={} falls={} pull={} held={} in={} out={} carry={} spin={} dist={}",
                player.level().getGameTime(), coastLeft, ship == null ? "-" : String.valueOf(ship.getName()), v(player.position()), v(middle),
                middle == null ? "-" : v(player.position().subtract(middle)), v(frame.scale(20)), v(falls.scale(400)), v(pull.scale(400)), held,
                v(in.scale(20)), v(out.scale(20)), v(com.voidreclaimer.flight.ShipFrame.coastCarry(player).scale(20)), v(spin), ship == null ? "-" : String.format(Locale.ROOT, "%.2f",
                        com.voidreclaimer.ship.Aboard.distance(ship.boundingBox(), player.position())));
    }

    /** Where {@code player} was and what it carried as its travel began: {@link #travelEnd} writes it with the end. Side: client. */
    private record Start(Vec3 pos, Vec3 speed, Vec3 inherited, Vec3 middle, boolean served) {}

    /* Side: client, written and read only by the local player's travel (a singleplayer host's server player never travels through it). */
    private static final java.util.Map<Player, Start> STARTS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** {@code player}'s client travel begins: its place, speed, Sable's inherited speed and its copy's middle, before anything moves it. */
    public static void travelStart(Player player) {
        if (!running(player) || !player.level().isClientSide) {
            return;
        }
        SubLevel ship = com.voidreclaimer.flight.ShipFrame.ship(player);
        Vector3d inherited = ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension) player)
                .sable$getInheritedVelocity();
        STARTS.put(player, new Start(player.position(), player.getDeltaMovement(), new Vec3(inherited.x, inherited.y, inherited.z),
                ship == null ? null : middle(ship), com.voidreclaimer.flight.ThrusterFlight.movedByServer(player)));
    }

    /**
     * {@code player}'s client travel ends: an {@code M} line with where it began and ended, its speed then and now (a move that hit
     * something zeroes an axis), the collision flags of its last move, whether Sable tracks it and to what, and its copy's middle then and
     * now, so a move by something other than the body's own travel (Sable's tracking, a server correction) shows between two lines.
     */
    public static void travelEnd(Player player) {
        Start start = STARTS.remove(player);
        if (start == null || !player.level().isClientSide) {
            return;
        }
        SubLevel ship = com.voidreclaimer.flight.ShipFrame.ship(player);
        SubLevel track = dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(player);
        VoidReclaimer.LOGGER.info("[carried-trace] M gt={} start={} end={} speed0={} speed1={} inherited={} ground={} hcol={} vcol={} below={} track={} same={} mid0={} mid1={} served={} plot={} touch={}",
                player.level().getGameTime(), v(start.pos()), v(player.position()), v(start.speed().scale(20)), v(player.getDeltaMovement().scale(20)),
                v(start.inherited().scale(20)), player.onGround(), player.horizontalCollision, player.verticalCollision, player.verticalCollisionBelow,
                track == null ? "-" : String.valueOf(track.getName()), track != null && ship != null && track.getUniqueId().equals(ship.getUniqueId()),
                v(start.middle()), v(ship == null ? null : middle(ship)), start.served(),
                ship == null ? "-" : v(ship.logicalPose().transformPositionInverse(player.position())), ship == null ? "-" : touching(player, ship));
    }

    /** The server's frame tick of {@code player}. */
    public static void serverTick(Player player, Vec3 frame, int coastLeft) {
        if (!running(player) || player.level().isClientSide) {
            return;
        }
        LEFT.merge(player, -1, Integer::sum);
        SubLevel ship = com.voidreclaimer.flight.ShipFrame.ship(player);
        Vec3 middle = ship == null ? null : middle(ship);
        String speed = "-";
        String spin = "-";
        if (ship instanceof ServerSubLevel server && !server.isRemoved()) {
            RigidBodyHandle handle = RigidBodyHandle.of(server);
            speed = v(of(handle.getLinearVelocity(new Vector3d())));
            spin = v(of(handle.getAngularVelocity(new Vector3d())));
        }
        VoidReclaimer.LOGGER.info("[carried-trace] S gt={} coast={} ship={} pos={} mid={} rel={} frame={} hull={} hullspin={} dist={}",
                player.level().getGameTime(), coastLeft, ship == null ? "-" : String.valueOf(ship.getName()), v(player.position()), v(middle),
                middle == null ? "-" : v(player.position().subtract(middle)), v(frame.scale(20)), speed, spin, ship == null ? "-"
                        : String.format(Locale.ROOT, "%.2f", com.voidreclaimer.ship.Aboard.distance(ship.boundingBox(), player.position())));
    }

    /**
     * The ship's blocks whose collision shapes come within 0.05 of {@code player}'s box, the box taken into the ship's plot unturned: each
     * as its block's name, its place less the body's block, and {@code in} where the box is inside the shape, not only touching it.
     */
    private static String touching(Player player, SubLevel ship) {
        Vec3 feet = ship.logicalPose().transformPositionInverse(player.position());
        net.minecraft.world.phys.AABB box = player.getDimensions(player.getPose()).makeBoundingBox(feet);
        net.minecraft.world.phys.AABB near = box.inflate(0.05);
        net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(feet);
        StringBuilder found = new StringBuilder();
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.core.BlockPos.containing(near.minX, near.minY, near.minZ),
                net.minecraft.core.BlockPos.containing(near.maxX, near.maxY, near.maxZ))) {
            var state = player.level().getBlockState(pos);
            var shape = state.getCollisionShape(player.level(), pos);
            if (shape.isEmpty()) {
                continue;
            }
            boolean close = false;
            boolean in = false;
            for (net.minecraft.world.phys.AABB part : shape.toAabbs()) {
                net.minecraft.world.phys.AABB placed = part.move(pos);
                close |= placed.intersects(near);
                in |= placed.intersects(box.deflate(0.01));
            }
            if (close) {
                found.append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()).append('@')
                        .append(pos.getX() - at.getX()).append(',').append(pos.getY() - at.getY()).append(',').append(pos.getZ() - at.getZ())
                        .append(in ? ":in " : " ");
            }
        }
        return found.length() == 0 ? "none" : "[" + found.toString().trim() + "]";
    }

    /**
     * The server's player tick of a traced body ends: a {@code P} line with where it is, its speed, whether it stands on something and the
     * ship Sable tracks it to, so a move the server made in the tick (its own travel, Sable's tracking) shows against the {@code S} line.
     */
    @net.neoforged.bus.api.SubscribeEvent
    static void onPlayerTickEnd(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Integer left = ON ? LEFT.get(player) : null;
        if (left == null || left <= 0 || player.level().isClientSide) {
            return;
        }
        SubLevel track = dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(player);
        VoidReclaimer.LOGGER.info("[carried-trace] P gt={} pos={} speed={} ground={} hcol={} vcol={} track={} passenger={} gravity={}", player.level().getGameTime(),
                v(player.position()), v(player.getDeltaMovement().scale(20)), player.onGround(), player.horizontalCollision, player.verticalCollision,
                track == null ? "-" : String.valueOf(track.getName()), player.isPassenger(), player.getGravity());
    }

    private static Vec3 middle(SubLevel ship) {
        return of(ship.logicalPose().position());
    }

    private static Vec3 of(org.joml.Vector3dc v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    private static String v(Vec3 v) {
        return v == null ? "-" : String.format(Locale.ROOT, "(%.3f,%.3f,%.3f)", v.x, v.y, v.z);
    }
}
