package com.voidreclaimer.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/**
 * Keeps every chunk ticket of one type that a level gains or loses, with the game tick and the chunk, so a test can assert on a ticket
 * that lives a tick or less. The GameTest server finishes chunk loads between ticks, so a look at the level's tickets each tick missed the
 * Helm seat's login ticket (hold-login-load, 2026-12-11). Read-only: it only watches ({@code GameTestTicketRecordMixin}, on
 * {@code DistanceManager}'s add, remove and time-out of a ticket), and with no recording open the mixin does nothing but read an empty list.
 * <pre>
 * try (TestTickets.Recording seen = TestTickets.record(level, TicketType.PORTAL)) { ...; seen.events() }
 * </pre>
 */
public final class TestTickets {
    private TestTickets() {}

    /** The recordings open now, on any level. */
    private static final List<Recording> OPEN = new CopyOnWriteArrayList<>();

    /** Why a ticket went: removed by its owner, or timed out (its type's lifespan ran out). */
    public enum Change { ADDED, REMOVED, TIMED_OUT }

    /** One ticket gained or lost: in {@code gameTick} (the level's game time), on {@code chunk}, at the ticket's level, with its key as text. */
    public record Event(Change change, long gameTick, ChunkPos chunk, int ticketLevel, String key) {
        @Override
        public String toString() {
            return change + " " + chunk + " level " + ticketLevel + " key " + key + " in game tick " + gameTick;
        }
    }

    /** Starts keeping {@code type}'s tickets on {@code level}, from now until {@link Recording#close}. */
    public static Recording record(ServerLevel level, TicketType<?> type) {
        Recording recording = new Recording(level, level.getChunkSource().chunkMap.getDistanceManager(), type);
        OPEN.add(recording);
        return recording;
    }

    /** Whether any recording is open: the mixin's only cost when none is. */
    public static boolean watching() {
        return !OPEN.isEmpty();
    }

    /** From the mixin: {@code ticket} on chunk {@code chunk} of {@code manager} has just changed so. */
    public static void seen(DistanceManager manager, long chunk, Ticket<?> ticket, Change change) {
        for (Recording recording : OPEN) {
            if (recording.manager == manager && recording.type == ticket.getType()) {
                recording.add(new Event(change, recording.level.getGameTime(), new ChunkPos(chunk), ticket.getTicketLevel(), keyOf(ticket)));
            }
        }
    }

    /** A ticket's key as text: {@code Ticket.toString} is "Ticket[type level (key)] at tick force ticks b". */
    static String keyOf(Ticket<?> ticket) {
        String said = ticket.toString();
        int open = said.indexOf(" ("), close = said.lastIndexOf(")]");
        return open < 0 || close < open ? said : said.substring(open + 2, close);
    }

    /** What one {@link #record} keeps. Close it when the test ends, also on a failure (try-with-resources or the test's tidy-up). */
    public static final class Recording implements AutoCloseable {
        private final ServerLevel level;
        private final DistanceManager manager;
        private final TicketType<?> type;
        private final List<Event> events = new ArrayList<>();

        private Recording(ServerLevel level, DistanceManager manager, TicketType<?> type) {
            this.level = level;
            this.manager = manager;
            this.type = type;
        }

        private synchronized void add(Event event) {
            events.add(event);
        }

        /** Every change seen so far, in order. */
        public synchronized List<Event> events() {
            return List.copyOf(events);
        }

        /** The changes seen on {@code chunk}, in order. */
        public synchronized List<Event> on(ChunkPos chunk) {
            return events.stream().filter(event -> event.chunk().equals(chunk)).toList();
        }

        @Override
        public void close() {
            OPEN.remove(this);
        }
    }
}
