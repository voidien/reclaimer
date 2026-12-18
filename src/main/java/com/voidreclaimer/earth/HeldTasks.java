package com.voidreclaimer.earth;

import java.util.ArrayList;
import java.util.List;

/**
 * Tasks to run at a server tick, counted in ticks: a {@code TickTask}'s tick is no delay (the server runs one as soon as it has spare
 * time, or once it is three ticks late), so {@link SettleHold} keeps a held settle here. The server thread's own.
 */
final class HeldTasks {
    private record Held(long due, Runnable task) {}

    private final List<Held> held = new ArrayList<>();

    /** Runs {@code task} at the first {@link #runDue} at or after tick {@code due}. */
    void add(long due, Runnable task) {
        held.add(new Held(due, task));
    }

    /**
     * Runs every task due by tick {@code now}, in the order they were added, and drops them; a task added while they run waits for the next
     * call. One that throws is logged and the rest still run, as the server's own task queue does with a {@code TickTask}. Returns how many ran.
     */
    int runDue(long now) {
        List<Held> due = new ArrayList<>();
        held.removeIf(one -> one.due() <= now && due.add(one));
        for (Held one : due) {
            try {
                one.task().run();
            } catch (RuntimeException e) {
                com.voidreclaimer.VoidReclaimer.LOGGER.error("A held task due at tick {} failed", one.due(), e);
            }
        }
        return due.size();
    }

    /** How many tasks wait. */
    int waiting() {
        return held.size();
    }

    /** Drops every waiting task unrun. */
    void clear() {
        held.clear();
    }
}
