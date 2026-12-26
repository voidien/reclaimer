package com.voidreclaimer.helper;

import com.voidreclaimer.registry.ModBlocks;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * What a computer at a Charging Pad may do to the drones in reach of it (CC track, item 8): give one a job and take it away, as a player does
 * with sneak-use on the drone's item ({@link HelperDroneItem}), with the same rules for what a link may point at. Each method answers with
 * the reason it refused, or nothing when it did it, so a script reads why. A drone never loads a chunk to look ({@code helper/CLAUDE.md}):
 * a link in a chunk that is not loaded is refused as no inventory, or no rock, there. A computer directs only the drones of the pad's owner
 * ({@link #notYours}).
 */
public final class DroneJobs {
    private DroneJobs() {}

    /**
     * The kind of job these links are, as a script reads it: {@code ferry}, {@code mine}, {@code collect}, {@code repair} (block wear PR 7),
     * {@code watch} (the watch drone, 2026-11-19), or {@code none} for a drone with no link at all.
     */
    public static String job(HelperLinks links) {
        if (links.watching()) {
            return "watch";
        }
        if (links.repairing()) {
            return "repair";
        }
        if (links.collecting()) {
            return "collect";
        }
        if (links.mining()) {
            return "mine";
        }
        return links.source().isPresent() || links.destination().isPresent() ? "ferry" : "none";
    }

    /** The drone in reach of the pad with this id (its UUID as text), or empty. */
    public static Optional<HelperDrone> find(ServerLevel level, ChargingPadBlockEntity pad, String id) {
        UUID uuid;
        try {
            uuid = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        return pad.dronesInReach(level).stream().filter(drone -> drone.getUUID().equals(uuid)).findFirst();
    }

    /**
     * Why a computer at {@code pad} may not direct {@code drone}, or empty when it may (the owner's answer of 2026-11-14, "a per-owner rule"): a
     * drone with an owner takes jobs only from a pad its owner placed; a drone with no owner is no one's, and any pad may direct it. A pad with
     * no owner (placed by a machine, or before pads had owners) directs only those.
     */
    public static Optional<String> notYours(ChargingPadBlockEntity pad, HelperDrone drone) {
        UUID owner = drone.owner();
        if (owner == null || pad.owner().equals(Optional.of(owner))) {
            return Optional.empty();
        }
        return pad.owner().isEmpty()
                ? Optional.of("the pad has no owner, so it directs only drones with none: break it and place it again to direct your own")
                : Optional.of("the drone belongs to another player: only its owner's pads give it jobs");
    }

    /**
     * A ferry: it takes items from the inventory at {@code source} to the one at {@code destination}, or fluid between two blocks that hold
     * fluid, a Dust Tank's dust with it.
     */
    public static Optional<String> ferry(ServerLevel level, HelperDrone drone, BlockPos source, BlockPos destination) {
        Optional<String> no = busy(drone).or(() -> holdsNothing(Goods.from(level, source), source, "source"))
                .or(() -> holdsNothing(Goods.at(level, destination), destination, "destination"))
                .or(() -> Goods.from(level, source).shares(Goods.at(level, destination)) ? Optional.empty()
                        : Optional.of("nothing can move from " + source.toShortString() + " to " + destination.toShortString() + ": one holds items, the other fluid or dust"));
        if (no.isEmpty()) {
            drone.assign(new HelperLinks(Optional.of(source.immutable()), Optional.of(destination.immutable())));
        }
        return no;
    }

    /** A miner: it digs the asteroid rock at {@code mine} and brings what it digs to the inventory at {@code destination}. */
    public static Optional<String> mine(ServerLevel level, HelperDrone drone, BlockPos mine, BlockPos destination) {
        Optional<String> no = busy(drone).or(() -> notRock(level, mine)).or(() -> notInventory(level, destination, "destination"));
        if (no.isEmpty()) {
            drone.assign(new HelperLinks(Optional.empty(), Optional.of(destination.immutable()), Optional.of(mine.immutable())));
        }
        return no;
    }

    /** A collector: it gathers cloud dust at {@code at} and brings it to its owner. */
    public static Optional<String> collect(ServerLevel level, HelperDrone drone, BlockPos at) {
        return collect(level, drone, at, Optional.empty());
    }

    /**
     * A collector: it gathers cloud dust at {@code at} and brings it to the Dust Tank at {@code tank} (drone-tank), or to its owner with none
     * given. A tank position must hold a loaded Dust Tank (any block offering {@code DustSources.BLOCK}) when the job is given.
     */
    public static Optional<String> collect(ServerLevel level, HelperDrone drone, BlockPos at, Optional<BlockPos> tank) {
        Optional<String> no = busy(drone);
        if (no.isEmpty() && !level.isInWorldBounds(at)) {
            no = Optional.of("no collect point at " + at.toShortString() + ": outside the world");
        }
        if (no.isEmpty() && tank.isPresent() && HelperDrone.dustTankAt(level, tank.get()) == null) {
            no = Optional.of("no Dust Tank at " + tank.get().toShortString() + " (or its chunk is not loaded)");
        }
        if (no.isEmpty()) {
            HelperLinks links = HelperLinks.EMPTY.withCollect(at);
            drone.assign(tank.map(pos -> links.withDestination(pos)).orElse(links));
        }
        return no;
    }

    /**
     * A repair drone (block wear PR 7): it mends and refills the vessels within {@code helper.homeRange} of the Charging Pad at {@code pad}, paid
     * from that pad's storage. A computer at a pad gives its own pad.
     */
    public static Optional<String> repair(ServerLevel level, HelperDrone drone, BlockPos pad) {
        Optional<String> no = busy(drone);
        if (no.isEmpty() && !(level.isLoaded(pad) && level.getBlockEntity(pad) instanceof ChargingPadBlockEntity)) {
            no = Optional.of("no Charging Pad at " + pad.toShortString() + " (or its chunk is not loaded)");
        }
        if (no.isEmpty()) {
            drone.assign(HelperLinks.EMPTY.withRepair(pad));
        }
        return no;
    }

    /**
     * A watch drone (2026-11-19, the Watch Drone Calls page): it flies to the Charging Pad at {@code pad} and watches round it from there. A
     * computer at a pad gives its own pad.
     */
    public static Optional<String> watch(ServerLevel level, HelperDrone drone, BlockPos pad) {
        Optional<String> no = busy(drone);
        if (no.isEmpty() && !(level.isLoaded(pad) && level.getBlockEntity(pad) instanceof ChargingPadBlockEntity)) {
            no = Optional.of("no Charging Pad at " + pad.toShortString() + " (or its chunk is not loaded)");
        }
        if (no.isEmpty()) {
            drone.assign(HelperLinks.EMPTY.withWatch(pad));
        }
        return no;
    }

    /** Takes the drone's job away: it stays where it is, with what it carries. Always possible. */
    public static void clear(HelperDrone drone) {
        drone.assign(HelperLinks.EMPTY);
    }

    /** A drone that carries something, or holds dust, keeps its job until it has delivered it, or has it cleared: a new job would strand the load. */
    private static Optional<String> busy(HelperDrone drone) {
        boolean loaded = !drone.carried().isEmpty() || drone.unreadCargo().isPresent() || drone.fluidTag() != null || drone.tank().total() > 0f;
        return loaded ? Optional.of("the drone is carrying something: let it deliver first, or clear its job") : Optional.empty();
    }

    private static Optional<String> holdsNothing(Goods goods, BlockPos pos, String what) {
        return goods.none()
                ? Optional.of("no inventory or tank at the " + what + " " + pos.toShortString() + " (or its chunk is not loaded)") : Optional.empty();
    }

    private static Optional<String> notInventory(ServerLevel level, BlockPos pos, String what) {
        return HelperDrone.inventoryAt(level, pos) == null
                ? Optional.of("no inventory at the " + what + " " + pos.toShortString() + " (or its chunk is not loaded)") : Optional.empty();
    }

    private static Optional<String> notRock(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).is(ModBlocks.ASTEROID_BLOCKS)
                ? Optional.empty() : Optional.of("no asteroid rock at the mine point " + pos.toShortString() + " (or its chunk is not loaded)");
    }
}
