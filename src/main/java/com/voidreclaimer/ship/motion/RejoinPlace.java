package com.voidreclaimer.ship.motion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.AddSpeedPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaterniond;

/**
 * Puts a guest who logged out flying in a vessel's frame back at their place on it at the rejoin, when the vessel stayed loaded meanwhile
 * and moved on (rejoin-hull-place, the owner's "Build it" on n1213a-idea-rejoin-hull-place; known issue rejoin-hovering-guest-left). The
 * place is written with the guest's line in the crew ledger ({@code CrewAway.Aboard}) at logout: where the body was in the vessel's own
 * (plot) coordinates, which a change of its blocks or its centre of mass does not move, and where it looked, in the hull's own frame.
 *
 * <p>A held body is carried by its saved hold, a seated one by its seat, and one whose vessel was unloaded or is still to be caught up by the
 * orbit catch-up ({@link ShipCatchUp}, its armed crew): none of those is placed here. The rest is the catch-up's carry of an armed guest for
 * one body: a relative teleport (the client keeps its speed), the speed of the hull at that spot less the body's own sent to add, with the
 * hull's frame ({@code ShipFrame.carried}) for their dampener, and the place the server waits for their client to confirm kept on the hull
 * ({@link CarriedResend}), so a resend lands on it.
 *
 * <p>Not at the login itself: a client still loading the world confirms no teleport until it is through, and 20 ticks on the server
 * sends the login's teleport again, absolute, which zeroes the speed sent before it (bh5-kick-resend). So the guest waits ({@link #later})
 * until their client has confirmed where it is, at most {@code ship.catchUpWaitTicks}, as the orbit catch-up waits for its armed crew.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class RejoinPlace {
    /**
     * Where a body was in its vessel as it logged out: {@code plot}, its feet in the vessel's own coordinates, and {@code look}, the way it
     * looked, in the hull's own frame.
     */
    public record Place(Vec3 plot, Vec3 look) {
        public static final Codec<Place> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3.CODEC.fieldOf("plot").forGetter(Place::plot),
                Vec3.CODEC.fieldOf("look").forGetter(Place::look)).apply(instance, Place::new));
    }

    private RejoinPlace() {}

    /**
     * A guest waiting for their client to confirm where it is before {@link #put}: their vessel, their place on it, the tick they came, and
     * whether their client is known to be at rest, and whether they stood on the deck or were held to it before ({@link #afterCrossing}).
     */
    private record Waiting(UUID vessel, Place place, int since, boolean atRest, boolean stood) {}

    /* Side: server, on its thread only (the login event and the server's tick). */
    private static final Map<UUID, Waiting> WAITING = new HashMap<>();
    /** Passengers a crossing gave their vessel's speed, still coasting on it, and that vessel ({@link #followsAgain}). Server thread only. */
    private static final Map<UUID, UUID> CROSSED = new HashMap<>();
    /** Ticks after a crossing before a coast may end early: a client's copy of the arrived hull is off by up to 0.3 blocks for its first ten. */
    static final int CROSSED_SETTLES = 10;
    /** How far the hull's speed may part from the coast's, in blocks a second, before the coast ends: well under the speed a hit harms from. */
    static final double PARTED = 1.0;

    /**
     * Puts {@code player}, just logged in, at {@code place} on the vessel {@code vessel} once their client has confirmed where it is, or once
     * {@code ship.catchUpWaitTicks} have passed ({@link #put}); nothing if they log out again or the vessel is gone or unloaded by then.
     */
    public static void later(ServerPlayer player, UUID vessel, Place place) {
        WAITING.put(player.getUUID(), new Waiting(vessel, place, player.getServer().getTickCount(), false, false));
    }

    /**
     * As {@link #later}, for a passenger a portal crossing has just set down: a client enters another world at rest, so the hull's whole speed
     * is sent. How far the server saw it go is no speed here: a body set down against the hull is pushed clear of it, about a block in one
     * tick, and that push read as a speed was sent back as a kick of 20 blocks a second (hover-crew-crosses, seen in the client on 2026-12-24).
     * One the deck carries again by the time their client answers, as Earth's pull may have it, is given nothing: the speed on top slid them
     * off as the pilot braked (portal-stand-earth). Whoever floats over it gets the speed on Earth too (earth-float-speed, the owner's answer
     * of 2026-12-24): with the frame alone they came out at rest and slid up to three blocks aft, and the coast ends once the ship brakes.
     *
     * <p>{@code stood}: they stood on the deck or were held to it before. Such a one gets the speed only if they fly beyond, on thrusters or
     * with nothing pulling them down. One who walks there, as a Diver or a Mech does on Earth, is on the deck again within a tick or two, but
     * the server knows that only from their client's own moves, which may come after its answer: the deck would carry them and the speed drive
     * them on, at twice its pace. They keep the frame alone, for when they take off.
     */
    public static void afterCrossing(ServerPlayer player, UUID vessel, Place place, boolean stood) {
        WAITING.put(player.getUUID(), new Waiting(vessel, place, player.getServer().getTickCount(), true, stood));
    }

    /** The vessel {@code player} waits to be put back on, and their place on it ({@link #later}): written down for them meanwhile ({@code CrewAway}). */
    public static Optional<Map.Entry<UUID, Place>> waitingFor(UUID player) {
        return Optional.ofNullable(WAITING.get(player)).map(waiting -> Map.entry(waiting.vessel(), waiting.place()));
    }

    /** Whether {@code player} waits to be put back at their place on a vessel ({@link #later}). */
    public static boolean waiting(UUID player) {
        return WAITING.containsKey(player);
    }

    @SubscribeEvent
    static void afterServerTick(ServerTickEvent.Post event) {
        if (!CROSSED.isEmpty()) {
            CROSSED.entrySet().removeIf(entry -> followsAgain(event.getServer().getPlayerList().getPlayer(entry.getKey()), entry.getValue()));
        }
        if (WAITING.isEmpty()) {
            return;
        }
        net.minecraft.server.MinecraftServer server = event.getServer();
        for (Iterator<Map.Entry<UUID, Waiting>> it = WAITING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Waiting> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Waiting waiting = entry.getValue();
            if (player == null || !(Holds.ship(player.level(), waiting.vessel()) instanceof ServerSubLevel ship)) {
                it.remove();
                say(player, waiting, "nothing: the vessel is gone from their world");
                continue;
            }
            if (unconfirmed(player) && server.getTickCount() - waiting.since() < com.voidreclaimer.Config.SHIP_CATCH_UP_WAIT_TICKS.get()) {
                continue;
            }
            it.remove();
            if (waiting.atRest() && dev.ryanhcode.sable.Sable.HELPER.getTrackingSubLevel(player) == ship) {
                // Back on the deck by itself (Earth pulls it down): Sable carries it already, and the hull's speed on top would throw it off.
                say(player, waiting, "nothing: on the deck already, which carries them");
                continue;
            }
            if (waiting.stood() && !com.voidreclaimer.space.ZeroGravity.isZeroG(player) && !com.voidreclaimer.flight.ThrusterFlight.isActive(player)) {
                boolean movable = Jumps.movable(player);
                if (movable) {
                    frameAlone(player, waiting.vessel());
                }
                say(player, waiting, movable ? "the vessel's frame alone: they walk here" : "nothing: something else carries them");
                continue;
            }
            if (!put(player, ship, waiting.place(), waiting.atRest() ? Vec3.ZERO : player.getData(ModAttachments.FLIGHT_TRACKER).motion())) {
                say(player, waiting, "nothing: something else carries them");
            } else if (waiting.atRest()) {
                CROSSED.put(player.getUUID(), waiting.vessel());
            }
        }
    }

    /** Whether {@code player}'s client has not yet answered the last teleport the server sent it. */
    private static boolean unconfirmed(ServerPlayer player) {
        return ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) player.connection).void_reclaimer$awaitingPosition() != null;
    }

    /**
     * One log line on what a crossing's passenger got, the ways {@link #put} does not log itself: a report of someone left behind or thrown
     * off after a portal names its case with it. Nothing for a login ({@link #later}), or once the player is gone.
     */
    private static void say(@org.jetbrains.annotations.Nullable ServerPlayer player, Waiting waiting, String got) {
        if (player != null && waiting.atRest()) {
            VoidReclaimer.LOGGER.info("After the crossing of the vessel {}, its passenger {} got {}{}", waiting.vessel(),
                    player.getGameProfile().getName(), got, Holds.ship(player.level(), waiting.vessel()) instanceof ServerSubLevel ship ? "; " + stance(player, ship) : "");
        }
    }

    /** How far under a passenger's feet {@link #overDeck} looks for the deck, in blocks. */
    private static final int DECK_LOOK = 16;

    /** How {@code player} is aboard {@code ship} as the server has them: flying or walking, and how far over the deck. For the log. */
    public static String stance(ServerPlayer player, SubLevel ship) {
        boolean flies = com.voidreclaimer.space.ZeroGravity.isZeroG(player) || com.voidreclaimer.flight.ThrusterFlight.isActive(player);
        double over = overDeck(player.level(), ship, player.position());
        return (flies ? "they fly" : "they walk") + (Double.isNaN(over) ? ", no deck within " + DECK_LOOK + " blocks under them"
                : String.format(java.util.Locale.ROOT, ", %.1f blocks over the deck", Math.round(over * 10.0) / 10.0));
    }

    /** How far {@code feet}, a place in the world, is over the first block of {@code ship} straight under it, down as the ship has it; NaN for none near. */
    private static double overDeck(net.minecraft.world.level.Level level, SubLevel ship, Vec3 feet) {
        Vec3 at = ship.logicalPose().transformPositionInverse(feet);
        for (int down = 0; down <= DECK_LOOK; down++) {
            net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(at.x, at.y - down, at.z);
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                return at.y - (pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y));
            }
        }
        return Double.NaN;
    }

    private static void frameAlone(ServerPlayer player, UUID vessel) {
        PacketDistributor.sendToPlayer(player, AddSpeedPayload.of(Vec3.ZERO, Optional.of(AddSpeedPayload.Frame.alone(vessel))));
        com.voidreclaimer.flight.ShipFrame.keep(player, vessel);
    }

    /**
     * Whether {@code player}, whom a crossing gave the speed of {@code vessel}, needs no more watching: gone, their coast over, or ended here.
     * A coast holds the hull's speed as it was for three seconds. One whose pilot braked, or that touched the ground, stopped in that time
     * while the passenger's dampener drove them on into its wall at the old speed, and the hits killed them (crossing-coast-ends, a two-player
     * run of 2026-12-24). So once the hull's speed parts from the coast's, the frame reads the hull as it is. Not after an orbit catch-up:
     * there a client's copy of the hull glides for two seconds, and its poses read hundreds of blocks a second. Nor while their client has a
     * teleport to answer: one that stalled takes the coast, its end and vanilla's absolute resend in one go, and needs the coast to catch up
     * with the hull (coast-waits-for-client).
     */
    private static boolean followsAgain(@org.jetbrains.annotations.Nullable ServerPlayer player, UUID vessel) {
        Vec3 coast = player == null ? null : com.voidreclaimer.flight.ShipFrame.coastFor(player, vessel);
        if (coast == null || !(Holds.ship(player.level(), vessel) instanceof ServerSubLevel ship)) {
            return true;
        }
        if (unconfirmed(player) || !parted(com.voidreclaimer.flight.ShipFrame.SETTLE_TICKS - com.voidreclaimer.flight.ShipFrame.coastLeft(player), coast.scale(20.0),
                ShipHistory.pointVelocity(ship, player.position()))) {
            return false;
        }
        frameAlone(player, vessel);
        VoidReclaimer.LOGGER.info("The vessel {} changed speed soon after its crossing: the frame of its passenger {} follows it again", vessel,
                player.getGameProfile().getName());
        return true;
    }

    /** Whether a coast {@code age} ticks old, at {@code coast} blocks a second, has parted from its hull, which goes {@code hull}: pure. */
    static boolean parted(int age, Vec3 coast, Vec3 hull) {
        return age >= CROSSED_SETTLES && coast.distanceToSqr(hull) > PARTED * PARTED;
    }

    /** Forgets every waiting guest as the server stops. */
    @SubscribeEvent
    static void serverStopped(ServerStoppedEvent event) {
        WAITING.clear();
        CROSSED.clear();
    }

    /**
     * {@code player}'s place in {@code vessel} as they log out aboard it, or empty for one another rule carries back: seated (riding
     * anything) or held to a frame (a live hold, saved with the body).
     */
    public static Optional<Place> at(ServerPlayer player, SubLevel vessel) {
        if (player.isPassenger() || Holds.of(player) != null) {
            return Optional.empty();
        }
        return Optional.of(placeOf(player, player.position(), vessel));
    }

    /** {@code player}'s place in {@code vessel}, their feet at {@code at} in the world, whatever carries them. */
    public static Place placeOf(ServerPlayer player, Vec3 at, SubLevel vessel) {
        Pose3dc pose = vessel.logicalPose();
        return new Place(pose.transformPositionInverse(at), ShipKinematics.lookInHull(player.getLookAngle(), pose.orientation()));
    }

    /**
     * Puts {@code player}, just logged in, at {@code place} in {@code ship} as it is posed now, looking the way they looked in it, and gives
     * them the hull's speed there, so they coast on in its frame. Nothing, and false, for a body another rule carries: one riding something,
     * held, or waiting for a saved hold.
     */
    public static boolean put(ServerPlayer player, ServerSubLevel ship, Place place) {
        return put(player, ship, place, player.getData(ModAttachments.FLIGHT_TRACKER).motion());
    }

    /** As {@link #put(ServerPlayer, ServerSubLevel, Place)}, the body's own speed being {@code ownPerTick}, blocks a tick. */
    private static boolean put(ServerPlayer player, ServerSubLevel ship, Place place, Vec3 ownPerTick) {
        if (!Jumps.movable(player) || player.getExistingDataOrNull(ModAttachments.SAVED_HOLD) != null
                || !(ship.getLevel() instanceof ServerLevel level) || player.level() != level) {
            return false;
        }
        UUID id = ship.getUniqueId();
        Pose3dc pose = ship.logicalPose();
        Quaterniond turn = new Quaterniond(pose.orientation());
        Vec3 middle = new Vec3(pose.position().x(), pose.position().y(), pose.position().z());
        Vec3 at = pose.transformPosition(place.plot());
        Vec3 from = player.position();
        float[] look = ShipKinematics.yawPitch(ShipKinematics.lookAtHull(place.look(), turn), player.getYRot());
        Vec3 hull = ShipHistory.pointVelocity(level, id, at);
        Vec3 kick = ShipCatchUp.guestKick(hull, ownPerTick);
        // Relative, as a carry's: the client keeps the speed it has, and the kick after it adds the hull's.
        player.connection.teleport(at.x, at.y, at.z, look[0], look[1], EnumSet.allOf(RelativeMovement.class));
        player.setYHeadRot(look[0]);
        Vec3 perTick = kick.scale(1 / 20.0);
        PacketDistributor.sendToPlayer(player, AddSpeedPayload.of(perTick, Optional.of(new AddSpeedPayload.Frame(id, middle, hull.scale(1 / 20.0)))));
        com.voidreclaimer.flight.AddedSpeed.sent(player, perTick);
        com.voidreclaimer.flight.ShipFrame.carried(player, id, hull.scale(1 / 20.0), middle);
        CarriedResend.carried(player, level, id, ShipKinematics.inHull(at, middle, turn));
        VoidReclaimer.LOGGER.info("The guest {} of the vessel {} ({}) came back to their place on it: {} blocks from where they were, going {} b/s with it; {}",
                player.getGameProfile().getName(), ship.getName(), id, String.format(java.util.Locale.ROOT, "%.1f", at.distanceTo(from)),
                String.format(java.util.Locale.ROOT, "%.1f", hull.length()), stance(player, ship));
        return true;
    }
}
