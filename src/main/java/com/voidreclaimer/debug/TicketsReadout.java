package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.core.AwayLedger;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.station.KeptDrones;
import com.voidreclaimer.station.StationChunks;
import com.voidreclaimer.station.StationHeart;
import com.voidreclaimer.station.StationList;
import com.voidreclaimer.station.Stations;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * {@code /void_reclaimer debug tickets} (the owner's Build it on {@code n1221f-idea-debug-tickets}, 2026-12-21): what this mod keeps loaded
 * in the level you are in, and whether whatever took each hold still owns it. Read only: it loads nothing, forces nothing and lets nothing go.
 *
 * <p>Two kinds: the station chunk tickets ({@code void_reclaimer:station}, {@link StationChunks}, saved by NeoForge), each station's chunks
 * and whether a loaded Station Core with its id keeps them (a station no loaded core has is let go after {@link StationChunks#MISSES}
 * checks), with how many of its helper drones it keeps working and which did not fit under the cap; and Sable's holds on ships ({@code void_reclaimer:hold}, {@link ShipTickets}, saved by Sable), each ship and who holds it: a
 * station heart, a Relay (on the relay list; standing or not), the Uplink Seat of a player's link (online, or away in the ledger), or
 * nobody known (a gone block's id, or a test's).
 */
public final class TicketsReadout {
    private TicketsReadout() {}

    public static List<String> lines(ServerLevel level) {
        List<String> lines = new ArrayList<>();
        String dimension = level.dimension().location().toString();
        List<UUID> stations = new ArrayList<>(StationChunks.stations(level));
        stations.sort(Comparator.naturalOrder());
        int chunks = stations.stream().mapToInt(station -> StationChunks.held(level, station).size()).sum();
        lines.add("Station chunk tickets in " + dimension + ": " + count(stations.size(), "station") + ", " + count(chunks, "chunk"));
        for (UUID station : stations) {
            lines.add("  " + stationLine(level, station));
            dronesLine(level, station).ifPresent(line -> lines.add("    " + line));
        }
        List<ShipTickets.Held> ships = new ArrayList<>(ShipTickets.all(level));
        ships.sort(Comparator.comparing(ShipTickets.Held::ship));
        lines.add("Ships held in " + dimension + ": " + count(ships.size(), "ship"));
        for (ShipTickets.Held held : ships) {
            String holders = held.holders().stream().map(holder -> holderWords(level, holder)).collect(Collectors.joining("; "));
            lines.add("  " + (held.name() == null ? "a ship with no name" : held.name()) + " (" + shortId(held.ship()) + "): held by " + holders);
        }
        return lines;
    }

    /** One station's tickets: its name or id, its chunks, and whether a loaded heart with its id keeps them. */
    private static String stationLine(ServerLevel level, UUID station) {
        LongSet held = StationChunks.held(level, station);
        String where = held.longStream().sorted().mapToObj(chunk -> ChunkPos.getX(chunk) + " " + ChunkPos.getZ(chunk)).collect(Collectors.joining(", "));
        Optional<StationHeart> heart = heart(level, station);
        String name = heart.map(StationHeart::stationName).or(() -> listed(level, station).map(StationList.Entry::name)).orElse("a station");
        String owner = heart.map(found -> "kept by its loaded heart at " + spot(found))
                .orElse("no loaded Station Core has this id: missed " + StationChunks.missedChecks(level, station) + " of " + StationChunks.MISSES
                        + " checks before it is let go");
        return name + " (" + shortId(station) + "): " + count(held.size(), "chunk") + " (" + where + "); " + owner;
    }

    /** How many of its helper drones a station keeps working, and which did not fit under the cap; empty for a station with none. */
    private static Optional<String> dronesLine(ServerLevel level, UUID station) {
        int kept = StationChunks.keptDrones(level, station).size();
        List<KeptDrones.Drone> leftOut = StationChunks.leftOut(level, station);
        if (kept + leftOut.size() == 0) {
            return Optional.empty();
        }
        String line = "keeps " + kept + " of " + count(kept + leftOut.size(), "drone") + " working, cap " + Config.STATION_LOADED_CHUNKS.get()
                + " (station.loadedChunks)";
        if (leftOut.isEmpty()) {
            return Optional.of(line);
        }
        return Optional.of(line + "; left out: " + leftOut.stream().sorted(Comparator.comparing((KeptDrones.Drone drone) -> drone.id().toString()))
                .map(drone -> shortId(drone.id()) + " (needs " + count(drone.cost(), "chunk") + ")").collect(Collectors.joining(", ")));
    }

    /** Who {@code holder} is, as far as the server knows now: a station heart, a Relay, a linked Uplink Seat, or nobody known. */
    static String holderWords(ServerLevel level, UUID holder) {
        Optional<StationHeart> heart = heart(level, holder);
        if (heart.isPresent()) {
            return "the loaded heart of " + heart.get().stationName() + " at " + spot(heart.get());
        }
        Optional<StationList.Entry> listed = listed(level, holder);
        if (listed.isPresent()) {
            return "station " + listed.get().name() + " (" + shortId(holder) + "), whose heart is not loaded";
        }
        Optional<Relays.Seen> relay = Relays.find(level.getServer(), holder);
        if (relay.isPresent()) {
            BlockPos block = relay.get().entry().block();
            ServerLevel at = level.getServer().getLevel(relay.get().dimension());
            String state;
            if (at == null || !at.isLoaded(block)) {
                state = "its chunk not loaded";
            } else {
                BlockEntity entity = at.getBlockEntity(block);
                state = entity instanceof RelayBlockEntity standing && standing.id().equals(holder) ? "standing" : "on the relay list, but no Relay with this id stands there";
            }
            return "a Relay at " + block.toShortString() + " in " + relay.get().dimension().location() + " (" + state + ")";
        }
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (Links.state(player).link().flatMap(link -> link.seat()).filter(holder::equals).isPresent()) {
                return "the Uplink Seat of " + player.getGameProfile().getName() + "'s link";
            }
        }
        boolean away = AwayLedger.seats(level.getServer()).away().values().stream().anyMatch(line -> line.seat().equals(holder));
        if (away) {
            return "the Uplink Seat of an away player's link (" + shortId(holder) + ")";
        }
        return "nobody known (" + shortId(holder) + "): no station heart, Relay on the list or linked Uplink Seat has this id";
    }

    private static Optional<StationHeart> heart(ServerLevel level, UUID id) {
        return Stations.hearts(level).stream().filter(heart -> heart.id().equals(id)).findFirst();
    }

    private static Optional<StationList.Entry> listed(ServerLevel level, UUID id) {
        return level.getData(ModAttachments.STATIONS).stations().stream().filter(entry -> entry.id().equals(id)).findFirst();
    }

    private static String spot(StationHeart heart) {
        return heart instanceof BlockEntity entity ? entity.getBlockPos().toShortString() : "?";
    }

    static String shortId(UUID id) {
        return id.toString().substring(0, 8);
    }

    static String count(int n, String what) {
        return n + " " + what + (n == 1 ? "" : "s");
    }
}
