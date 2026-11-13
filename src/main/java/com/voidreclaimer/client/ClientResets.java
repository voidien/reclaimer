package com.voidreclaimer.client;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntSupplier;

/**
 * The one place client state that belongs to a world is cleared when the player leaves it (i102, 2026-11-12). A client class that keeps
 * something between frames (a cache, a mark, a toggle) registers it here from its static initializer, with a name, a count of what it
 * holds and how to empty it; leaving the world empties them all, and {@code /vrclient statics} lists the counts, so a leak from one
 * world into the next shows in the headless client. No game classes, so it is unit-tested; {@link ClientResetEvents} wires it up.
 */
public final class ClientResets {
    private ClientResets() {}

    private record Entry(String name, IntSupplier held, Runnable reset) {}

    private static final List<Entry> ENTRIES = new CopyOnWriteArrayList<>();

    /**
     * Registers a piece of per-world client state. {@code held} counts what it holds now (0 when empty; 1 or 0 for a single value).
     * A name registered again replaces the old entry.
     */
    public static void register(String name, IntSupplier held, Runnable reset) {
        ENTRIES.removeIf(entry -> entry.name().equals(name));
        ENTRIES.add(new Entry(name, held, reset));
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

    /** One line per registered state, by name: "name: N". */
    public static List<String> lines() {
        return ENTRIES.stream().map(entry -> entry.name() + ": " + entry.held().getAsInt()).sorted().toList();
    }

    /** How many things are held in all. */
    public static int held() {
        return ENTRIES.stream().mapToInt(entry -> entry.held().getAsInt()).sum();
    }
}
