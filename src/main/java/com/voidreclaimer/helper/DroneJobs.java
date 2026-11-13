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
 * a link in a chunk that is not loaded is refused as no inventory, or no rock, there.
 */
public final class DroneJobs {
    private DroneJobs() {}

    /** The kind of job these links are, as a script reads it: {@code ferry}, {@code mine}, {@code collect}, or {@code none} for a drone with no link at all. */
    public static String job(HelperLinks links) {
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

    /** A ferry: it takes from the inventory at {@code source} to the one at {@code destination}. */
    public static Optional<String> ferry(ServerLevel level, HelperDrone drone, BlockPos source, BlockPos destination) {
        Optional<String> no = busy(drone).or(() -> notInventory(level, source, "source")).or(() -> notInventory(level, destination, "destination"));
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
        Optional<String> no = busy(drone);
        if (no.isEmpty() && !level.isInWorldBounds(at)) {
            no = Optional.of("no collect point at " + at.toShortString() + ": outside the world");
        }
        if (no.isEmpty()) {
            drone.assign(HelperLinks.EMPTY.withCollect(at));
        }
        return no;
    }

    /** Takes the drone's job away: it stays where it is, with what it carries. Always possible. */
    public static void clear(HelperDrone drone) {
        drone.assign(HelperLinks.EMPTY);
    }

    /** A drone that carries something, or holds dust, keeps its job until it has delivered it, or has it cleared: a new job would strand the load. */
    private static Optional<String> busy(HelperDrone drone) {
        boolean loaded = !drone.carried().isEmpty() || drone.unreadCargo().isPresent() || drone.tank().total() > 0f;
        return loaded ? Optional.of("the drone is carrying something: let it deliver first, or clear its job") : Optional.empty();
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
