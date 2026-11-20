package com.voidreclaimer.client;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The one place client state that belongs to a world is cleared when the player leaves it (i102, 2026-11-12). A client class that keeps
 * something between frames (a cache, a mark, a toggle) registers it here from its static initializer, with a name, a count of what it
 * holds and how to empty it; leaving the world empties them all, and {@code /vrclient statics} lists the counts, so a leak from one
 * world into the next shows in the headless client. A list the server sends ({@link #registerSent}) is marked so, and kept out of the
 * leak count, since it arrives on joining (the owner's ideas n1119i-statics-sent and n1119f-statics-no-list). No game classes, so it is
 * unit-tested; {@link ClientResetEvents} wires it up.
 */
public final class ClientResets {
    private ClientResets() {}

    /** {@code waiting} is null for state this client keeps itself; for a list the server sends, it gives why there is none to go by yet. */
    private record Entry(String name, IntSupplier held, Runnable reset, Supplier<String> waiting) {
        boolean sent() {
            return waiting != null;
        }

        String line() {
            if (!sent()) {
                return name + ": " + held.getAsInt();
            }
            String why = waiting.get();
            return name + ": " + (why != null ? why : String.valueOf(held.getAsInt())) + " (" + SENT + ")";
        }
    }

    /** How a list the server sends is marked in {@link #lines}. */
    public static final String SENT = "sent by the server";

    private static final List<Entry> ENTRIES = new CopyOnWriteArrayList<>();

    /**
     * Registers a piece of per-world client state. {@code held} counts what it holds now (0 when empty; 1 or 0 for a single value).
     * A name registered again replaces the old entry.
     */
    public static void register(String name, IntSupplier held, Runnable reset) {
        add(new Entry(name, held, reset, null));
    }

    /**
     * Registers a list the server sends, which arrives on joining, so a count straight after joining is no leak: its line is marked
     * {@link #SENT} and {@link #held} leaves it out ({@link #sentHeld} counts it). {@code waiting} gives why there is no list to go by yet
     * ("no list yet", which an empty list would otherwise read the same as), or null once one has come.
     */
    public static void registerSent(String name, IntSupplier held, Supplier<String> waiting, Runnable reset) {
        add(new Entry(name, held, reset, waiting));
    }

    private static void add(Entry entry) {
        ENTRIES.removeIf(old -> old.name().equals(entry.name()));
        ENTRIES.add(entry);
    }

    /** Empties everything registered; one that throws does not stop the rest. Returns the names that threw. */
    public static List<String> resetAll() {
        List<String> failed = new ArrayList<>();
        for (Entry entry : ENTRIES) {
            try {
                entry.reset().run();
            } catch (RuntimeException e) {
                failed.add(entry.name());
            }
        }
        return failed;
    }

    /**
     * One line per registered state, by name: "name: N"; a list the server sends reads "name: N (sent by the server)", or
     * "name: no list yet (sent by the server)" before one comes.
     */
    public static List<String> lines() {
        return ENTRIES.stream().map(Entry::line).sorted().toList();
    }

    /** How many things are held in all, less the lists the server sends: what a leak from the last world would show as. */
    public static int held() {
        return ENTRIES.stream().filter(entry -> !entry.sent()).mapToInt(entry -> entry.held().getAsInt()).sum();
    }

    /**
     * The first line of {@code /vrclient statics}: "Client state kept for this world: K kinds, N held", and the lists the server sends
     * apart: "N held, and S in the lists the server sends".
     */
    public static String heading(int kinds) {
        int sent = sentHeld();
        return "Client state kept for this world: " + kinds + " kinds, " + held() + " held"
                + (ENTRIES.stream().anyMatch(Entry::sent) ? ", and " + sent + " in the lists the server sends" : "");
    }

    /** How many things the lists the server sends hold. */
    public static int sentHeld() {
        return ENTRIES.stream().filter(Entry::sent).mapToInt(entry -> entry.held().getAsInt()).sum();
    }
}
