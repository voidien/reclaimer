package com.voidreclaimer.earth;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.FlightAttitude;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.helper.ShipLink;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Crossings;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.railgun.CargoCrate;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * What is loose aboard a ship that goes through the Atmospheric Portal ({@link ShipPortalTravel}), and goes with it to its spot on the deck,
 * as a jump takes it: the parked bodies (shells) and Helper Drones (the owner's answer {@code n1221k-q-portal-shells-drones}), the wrecks, and
 * the items, crates, animals and carts ({@code n1221r-q-portal-rest-aboard}). Each is made again on the far side, a body with an owner by
 * {@link Crossings} and the rest by {@link PortalLoads}, so a crash leaves it there or here, once.
 */
final class PortalRiders {
    /** How far, in blocks, round a ship's world box its riders are looked for: {@link ShipPortalTravel#HELD_NEAR} along each of a turned ship's axes. */
    static final double LOOK = 2.0 * ShipPortalTravel.HELD_NEAR;

    private PortalRiders() {}

    /** What is aboard a ship about to cross: those that go with it, and those that stay ({@link #stays}). */
    record Aboard(List<Entity> going, List<Entity> staying) {}

    /**
     * One rider as it stood aboard, let go of its hold and read before the ship went.
     *
     * @param entity  it, in the level the ship left
     * @param local   its feet in the old ship's coordinates, where a let-go set it
     * @param heldUp  the ship's face it was held on, or null for one not held
     * @param carried whether the ship carried it: held, or tracked by Sable
     * @param speed   its own speed in the world, blocks a tick
     * @param linked  the places of its links that are blocks of the ship; empty for all but a drone
     * @param vehicle what it rode, which goes too, or null
     * @param knot    the ship's fence its lead is tied to, or null
     */
    record Rider(Entity entity, Vec3 local, @Nullable Direction heldUp, boolean carried, Vec3 speed, Set<BlockPos> linked, @Nullable UUID vehicle,
            @Nullable BlockPos knot) {}

    /** A rider on the far side, and what it was. */
    record Landed(Entity entity, Rider was) {}

    /** What a crossing of {@code ship} to {@code to} takes, and what it leaves. What rides something that goes comes after it, and goes too. */
    static Aboard aboard(ServerLevel from, ServerSubLevel ship, ServerLevel to) {
        List<Entity> going = new ArrayList<>();
        List<Entity> staying = new ArrayList<>();
        BoundingBox3dc box = ship.boundingBox();
        if (box != null) {
            AABB near = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).inflate(LOOK);
            for (Entity entity : from.getEntities((Entity) null, near, entity -> on(entity, ship))) {
                if (stays(from, entity) || isLoad(entity) && !CommonHooks.onTravelToDimension(entity, to.dimension())) {
                    staying.add(entity);
                    continue;
                }
                going.add(entity);
                for (Entity rider : entity.getIndirectPassengers()) {
                    if (isLoad(rider)) {
                        going.add(rider);
                    }
                }
            }
        }
        staying.addAll(seated(from, ship));
        return new Aboard(going, staying);
    }

    /**
     * Who sits in a seat of {@code ship}, no player: a seat goes as a block and is made anew there, so its sitter is put off and stays. One in a
     * cart or a boat goes with it.
     */
    private static List<Entity> seated(ServerLevel level, ServerSubLevel ship) {
        var blocks = ship.getPlot().getBoundingBox();
        if (blocks == null) {
            return List.of();
        }
        AABB plot = new AABB(blocks.minX(), blocks.minY(), blocks.minZ(), blocks.maxX() + 1.0, blocks.maxY() + 1.0, blocks.maxZ() + 1.0).inflate(1.0);
        return level.getEntities((Entity) null, plot, seat -> seat.isVehicle() && seat.getType().is(ModTags.JUMP_IGNORES) && Sable.HELPER.getContaining(seat) == ship)
                .stream().flatMap(Entity::getSelfAndPassengers).filter(entity -> !entity.getType().is(ModTags.JUMP_IGNORES)).filter(entity -> !(entity instanceof Player)).toList();
    }

    /**
     * Whether {@code entity} is one of these aboard {@code ship}: held in its frame near its blocks
     * ({@link ShipPortalTravel#heldOn}, a crew member's rule), or loose, on no other ship, and within {@link Jumps#CARRY_MARGIN} of the box
     * of its blocks in its own frame, as a jump takes it, {@link ShipPortalTravel#HELD_NEAR} for one Sable tracks to it, {@link #droneNear} for a drone.
     */
    static boolean on(Entity entity, ServerSubLevel ship) {
        if (!(entity instanceof HelperDrone) && !(entity instanceof BodyHost body && body.role() != HostRole.MIRROR) && !isLoad(entity)) {
            return false;
        }
        if (Holds.of(entity) != null) {
            return entity.isAlive() && !entity.isPassenger() && ShipPortalTravel.heldOn(entity, ship);
        }
        SubLevel tracked = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
        return Jumps.movable(entity) && (tracked == null || tracked == ship)
                && ShipPortalTravel.offBlocks(entity, ship) <= (entity instanceof HelperDrone ? droneNear()
                        : tracked == null ? Jumps.CARRY_MARGIN : ShipPortalTravel.HELD_NEAR);
    }

    /**
     * Whether {@code entity} is a loose thing with no owner's file to be kept in, which {@link PortalLoads} takes: anything a chunk saves that is
     * no player, no part of another entity, no drone, and no body but a wreck nobody owns.
     */
    static boolean isLoad(Entity entity) {
        return !(entity instanceof Player) && !(entity instanceof PartEntity<?>) && !(entity instanceof HelperDrone)
                && !(entity instanceof BodyHost body && (body.role() != HostRole.WRECK || body.owner() != null)) && entity.getType().canSerialize();
    }

    /** How far off a ship's blocks a drone is still aboard: as far as it hovers from the chest it works on, however high on the hull that stands. */
    static double droneNear() {
        return Math.min(LOOK, HelperDrone.HOVER + Config.HELPER_REACH.get());
    }

    /**
     * Whether {@code entity}, aboard, does not go: too big for the way down, its record can't be moved now ({@link Crossings#may}), or of a kind
     * that never leaves its level. A crate and a wreck say that of a portal they drift into alone, not of the ship they lie on.
     */
    static boolean stays(ServerLevel from, Entity entity) {
        if (!isLoad(entity)) {
            return PortalTravel.staysInOrbit(from, entity) || !Crossings.may(entity);
        }
        ServerLevel to = from.getServer().getLevel(RuinedEarth.is(from) ? ModDimensions.DEEP_SPACE : RuinedEarth.DIMENSION);
        return !(entity instanceof CargoCrate) && !(entity instanceof BodyHost) && !entity.canChangeDimensions(from, to == null ? from : to);
    }

    /** The lowest feet of {@code going} as they are set down, in whole blocks from {@code ship}'s centre block; {@link Integer#MAX_VALUE} for none. */
    static int lowestFeet(ServerSubLevel ship, List<Entity> going, BlockPos centreBlock) {
        int lowest = Integer.MAX_VALUE;
        for (Entity entity : going) {
            Vec3 local = ship.logicalPose().transformPositionInverse(Holds.clearSpot(entity));
            lowest = Math.min(lowest, (int) Math.floor(local.y - centreBlock.getY()));
        }
        return lowest;
    }

    /** Reads {@code going} as they stand on {@code ship} and lets go of the held, each to the clear spot a crossing sets it down by. The ship is still there. */
    static List<Rider> letGo(ServerLevel from, ServerSubLevel ship, List<Entity> going) {
        List<Rider> riders = new ArrayList<>(going.size());
        // All are read before any is taken: what rides a cart is thrown off as the cart goes.
        for (Entity entity : going) {
            Hold hold = Holds.of(entity);
            Direction up = hold == null ? null : hold.up;
            boolean carried = hold != null || Sable.HELPER.getTrackingOrVehicleSubLevel(entity) == ship;
            Vec3 local = ship.logicalPose().transformPositionInverse(Holds.clearSpot(entity));
            if (hold != null) {
                Holds.release(entity);
            }
            riders.add(new Rider(entity, local, up, carried, entity.getDeltaMovement(),
                    entity instanceof HelperDrone drone ? linksAboard(from, ship, drone) : Set.of(),
                    entity.getVehicle() == null ? null : entity.getVehicle().getUUID(), knotAboard(from, ship, entity)));
        }
        return riders;
    }

    /** The fence of {@code ship} that {@code entity}'s lead is tied to, or null. */
    @Nullable
    private static BlockPos knotAboard(ServerLevel level, ServerSubLevel ship, Entity entity) {
        return entity instanceof Leashable leashed && leashed.getLeashHolder() instanceof LeashFenceKnotEntity knot
                && Ships.shipAt(level, knot.getPos()) == ship ? knot.getPos() : null;
    }

    /**
     * The places of {@code drone}'s links that are blocks of {@code ship}: in its plot, and the drone's own ship by its kept id. One with no id
     * kept is this ship's only for links made in this level: links made elsewhere name another level's plots.
     */
    private static Set<BlockPos> linksAboard(ServerLevel level, ServerSubLevel ship, HelperDrone drone) {
        HelperLinks links = drone.linksWithShips();
        Set<BlockPos> aboard = new HashSet<>();
        for (BlockPos pos : links.places()) {
            UUID kept = links.ships().get(pos);
            boolean its = kept == null ? links.fitDimension(level.dimension()) : ShipLink.sameShip(kept, ship.getUniqueId());
            if (its && Ships.shipAt(level, pos) == ship) {
                aboard.add(pos);
            }
        }
        return aboard;
    }

    /**
     * Takes {@code riders} to {@code to}, each to its spot by the blocks as they were set down in the world ({@code world}), looking the way it
     * did aboard ({@code setDown}, as a crew member's look), a drone's links on the ship now being at {@code plot}'s places of
     * {@code arrived}, on which it keeps its spot while a link of its is left behind ({@link HelperDrone.Ride}). {@code arrived} is null for a hull that came out as loose blocks, and {@code plot} is the world then.
     */
    static List<Landed> land(ServerLevel from, ServerLevel to, List<Rider> riders, @Nullable ServerSubLevel arrived, Relaid world, Relaid plot,
            Quaterniondc setDown) {
        List<Landed> landed = new ArrayList<>(riders.size());
        Optional<UUID> ship = Optional.ofNullable(arrived).map(ServerSubLevel::getUniqueId);
        for (Rider rider : riders) {
            Entity entity = rider.entity();
            FlightAttitude look = FlightAttitude.level(entity.getYRot(), entity.getXRot()).levelTurnedBy(setDown);
            LinkState.Place at = new LinkState.Place(to.dimension(), world.point(rider.local()), look.yaw(), look.pitch());
            Optional<? extends Entity> there = entity instanceof HelperDrone drone
                    ? Crossings.take(drone, to, at, drone.linksWithShips().crossed(rider.linked()::contains, plot::block, ship, from.dimension(), to.dimension()),
                            ship.map(id -> new HelperDrone.Ride(id, plot.point(rider.local()))).orElse(null))
                    : isLoad(entity) ? PortalLoads.take(entity, to, at, rider.knot() == null ? null : plot.block(rider.knot())) : Crossings.take((BodyHost) entity, to, at);
            there.ifPresent(now -> landed.add(new Landed(now, rider)));
        }
        for (Landed one : landed) {
            if (one.was().vehicle() != null) {
                landed.stream().map(Landed::entity).filter(entity -> entity.getUUID().equals(one.was().vehicle())).findFirst()
                        .ifPresent(vehicle -> one.entity().startRiding(vehicle, true));
            }
        }
        return landed;
    }

    /**
     * Turns the {@code landed} with their hull as it is turned from {@code before} to {@code after}, about the same middle
     * ({@link ShipPortalTravel#turnCrew}, for a crew), and gives them its motion ({@code moving} blocks and {@code spinning} radians a
     * second): one that was held stands on its face again where something holds it there ({@link Holds#standOn}); else one the ship carried
     * is carried on, as Sable carries what stands on a ship; a loose one keeps its own speed, turned by {@code gate}. One taken over, gone
     * or held again since is left alone.
     */
    static void settle(ServerLevel to, List<Landed> landed, ServerSubLevel ship, Relaid plot, Pose3dc before, Pose3dc after, Quaterniondc gate,
            Vector3dc moving, Vector3dc spinning) {
        Quaterniondc turning = ShipGate.between(before.orientation(), after.orientation());
        for (Landed one : landed) {
            Entity entity = one.entity();
            if (entity.isRemoved() || !entity.isAlive() || entity.level() != to || entity.isPassenger() || Holds.of(entity) != null) {
                continue;
            }
            // Turned with a hull in one tick, one far out on it would read the move as a crash and be broken by it (a busy server turns it late, once its speed is read).
            GForceMeter.carried(entity);
            Vec3 at = after.transformPosition(before.transformPositionInverse(entity.position()));
            FlightAttitude look = FlightAttitude.level(entity.getYRot(), entity.getXRot()).levelTurnedBy(turning);
            entity.moveTo(at.x, at.y, at.z, look.yaw(), look.pitch());
            if (entity instanceof LivingEntity living) {
                living.setYBodyRot(look.yaw());
                living.setYHeadRot(look.yaw());
            }
            Rider was = one.was();
            if (was.heldUp() != null && stands(entity, ship, plot.face(was.heldUp()), speedAt(after, at, moving, spinning))) {
                continue;
            }
            if (was.carried()) {
                entity.setDeltaMovement(Vec3.ZERO);
                ((EntityMovementExtension) entity).sable$setTrackingSubLevel(ship);
            } else {
                Vector3d own = gate.transform(new Vector3d(was.speed().x, was.speed().y, was.speed().z));
                entity.setDeltaMovement(own.x, own.y, own.z);
            }
        }
    }

    /** Stands {@code entity} on {@code ship}'s face {@code up} at rest on it, or false where nothing holds it there; an addon's listener that throws counts as one that refuses. */
    private static boolean stands(Entity entity, ServerSubLevel ship, Direction up, Vec3 shipSpeed) {
        entity.setDeltaMovement(shipSpeed);
        try {
            return Holds.standOn(entity, ship, up);
        } catch (RuntimeException e) {
            VoidReclaimer.LOGGER.error("A hold listener threw as {} was stood on its ship past the portal", entity.getUUID(), e);
            return false;
        }
    }

    /** How far the spot {@code at} on a ship lying as {@code pose} goes in a tick, the ship moving at {@code moving} and turning at {@code spinning}. */
    static Vec3 speedAt(Pose3dc pose, Vec3 at, Vector3dc moving, Vector3dc spinning) {
        Vector3d arm = new Vector3d(at.x, at.y, at.z).sub(pose.position());
        Vector3d speed = new Vector3d(spinning).cross(arm).add(moving).div(20.0);
        return new Vec3(speed.x, speed.y, speed.z);
    }

    /** Tells the {@code crew}, and the owners in the game, that the {@code staying} did not go with the ship. */
    static void tellStaying(ServerLevel from, List<Entity> staying, List<ServerPlayer> crew) {
        if (staying.isEmpty()) {
            return;
        }
        Set<ServerPlayer> told = new LinkedHashSet<>(crew);
        for (Entity entity : staying) {
            UUID owner = entity instanceof HelperDrone drone ? drone.owner() : entity instanceof BodyHost body ? body.owner() : null;
            ServerPlayer player = owner == null ? null : from.getServer().getPlayerList().getPlayer(owner);
            if (player != null) {
                told.add(player);
            }
        }
        Component line = (staying.size() == 1 ? Component.translatable("message.void_reclaimer.ship_portal.left_aboard_one")
                : Component.translatable("message.void_reclaimer.ship_portal.left_aboard", staying.size())).withStyle(ChatFormatting.GOLD);
        told.forEach(player -> player.displayClientMessage(line, false));
    }
}
