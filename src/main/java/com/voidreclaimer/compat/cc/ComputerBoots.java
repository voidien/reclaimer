package com.voidreclaimer.compat.cc;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How many times each computer has started or stopped, by its id, so a hold a computer set can tell it rebooted. CC's reboot detaches and
 * attaches the same peripheral wrapper between two ticks (1.120.2's {@code ComputerExecutor}), so a wrapper that answers as attached may
 * belong to a computer that has started again and knows nothing of what it set; {@link AttachedComputer} takes the count when a computer
 * calls and counts the computer gone once it has moved. Bumped by {@link ComputerBootWatch}, a per-computer API, whose {@code startup} and
 * {@code shutdown} CC calls on the computer's own thread; read on the server thread. Kept for the run, not saved, like the holds it
 * guards. Two computers given the same id (a copied one) share a count, and so a reboot of either lets the other's holds go: the safe
 * way. A GameTest's stand-in computer answers to id -1
 * ({@code CCPeripheralGameTests.TestComputer.STAND_IN_ID}), which CC gives no computer that runs: on 0 it shared the count of the first
 * computer CC numbered in a fresh world, whose start ended the stand-in's Helm script (a red main on ab9169a4c).
 */
public final class ComputerBoots {
    private static final Map<Integer, Long> BOOTS = new ConcurrentHashMap<>();

    private ComputerBoots() {}

    /** The count for the computer with this id: 0 until it first starts. */
    public static long of(int id) {
        return BOOTS.getOrDefault(id, 0L);
    }

    /** Counts a start or a stop of the computer with this id. */
    public static void bump(int id) {
        BOOTS.merge(id, 1L, Long::sum);
    }

    /** Whether the computer with this id is still in the boot it was in when {@link #of} gave {@code taken}: no start or stop since. */
    public static boolean sameBoot(int id, long taken) {
        return of(id) == taken;
    }
}
