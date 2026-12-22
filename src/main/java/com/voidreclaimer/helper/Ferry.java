package com.voidreclaimer.helper;

/**
 * The ferry job's phases, pure: a drone flies to its source, loads, flies to its destination, unloads, and goes back;
 * with nothing to take or no room to give it waits a while and tries again. Without both links it idles.
 */
public final class Ferry {
    public enum Phase { IDLE, TO_SOURCE, TO_DESTINATION, WAITING }

    public enum Action { NONE, LOAD, UNLOAD }

    private Ferry() {}

    /** What to do this tick: load on arriving at the source, unload on arriving at the destination. */
    public static Action actionOn(Phase phase, boolean arrived) {
        if (!arrived) {
            return Action.NONE;
        }
        return switch (phase) {
            case TO_SOURCE -> Action.LOAD;
            case TO_DESTINATION -> Action.UNLOAD;
            default -> Action.NONE;
        };
    }

    /**
     * The phase after this tick, given what was done ({@code action}), whether both links are set, whether the drone
     * carries anything now, and whether a wait has run out.
     */
    public static Phase after(Phase phase, Action action, boolean linked, boolean carrying, boolean waitOver) {
        if (!linked) {
            return Phase.IDLE;
        }
        return switch (phase) {
            case IDLE -> carrying ? Phase.TO_DESTINATION : Phase.TO_SOURCE;
            case TO_SOURCE -> action == Action.LOAD ? (carrying ? Phase.TO_DESTINATION : Phase.WAITING) : Phase.TO_SOURCE;
            case TO_DESTINATION -> action == Action.UNLOAD ? (carrying ? Phase.WAITING : Phase.TO_SOURCE) : Phase.TO_DESTINATION;
            case WAITING -> waitOver ? (carrying ? Phase.TO_DESTINATION : Phase.TO_SOURCE) : Phase.WAITING;
        };
    }

    /**
     * Whether a load at the source takes fluid (the owner's answers of 2026-12-21, rows n1221d-ferry-fluid-*): items come first, and a trip
     * carries one kind, so only a load that took no items and has nothing aboard; never with {@code helper.fluidCarry} at 0, nor for a
     * destination known to take none of it (one in a chunk not loaded is not known, and is tried).
     */
    public static boolean takesFluid(boolean tookItems, boolean aboard, int fluidCarry, boolean destinationRefuses) {
        return !tookItems && !aboard && fluidCarry > 0 && !destinationRefuses;
    }

    /** Whether the drone is flying somewhere in this phase (the thrust animation). */
    public static boolean moving(Phase phase) {
        return phase == Phase.TO_SOURCE || phase == Phase.TO_DESTINATION;
    }

    /**
     * Whether a drone in this phase has a load, for a client, which knows the phase and not the load: {@code before} is what it had in the
     * phase before, which a wait keeps, for it waits for room with its load and for stock without.
     */
    public static boolean carrying(Phase phase, boolean before) {
        return phase == Phase.TO_DESTINATION || phase == Phase.WAITING && before;
    }
}
