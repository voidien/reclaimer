package com.voidreclaimer.helper;

/**
 * What a helper drone's mark says over it while a Helper Drone item is held: one word for what it is doing, worked out on the server
 * each tick and synced, because the client knows neither the drone's route nor its trip to charge. A fixed set by design: each is a
 * word over the drone, not content. A byte from an unknown future value reads as {@link #IDLE}.
 */
public enum HelperStatus {
    /** Its links are not complete: it stays where it is. */
    IDLE,
    /** On its way or at work. */
    WORKING,
    /** Nothing to take, no room to give, no rock in reach, or its owner out of reach: it tries again soon. */
    WAITING,
    /** No way to its target: it holds still and looks again. */
    BLOCKED,
    /** Low, flying off to charge. */
    GOING_HOME,
    /** At a place that charges it, until it can work again. */
    CHARGING;

    private static final HelperStatus[] VALUES = values();

    /** The status for a drone: a blocked way comes first, then a trip to charge, then the job. */
    public static HelperStatus of(boolean complete, boolean waiting, boolean blocked, boolean goingHome, boolean atHome) {
        if (blocked) {
            return BLOCKED;
        }
        if (goingHome) {
            return atHome ? CHARGING : GOING_HOME;
        }
        if (!complete) {
            return IDLE;
        }
        return waiting ? WAITING : WORKING;
    }

    /** Whether the drone has left its job to charge, flying there or charging: all the client knows of the trip. */
    public boolean onTripToCharge() {
        return this == GOING_HOME || this == CHARGING;
    }

    /** The status a synced byte names; an unknown one is {@link #IDLE}. */
    public static HelperStatus byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : IDLE;
    }

    /** The lang key of its word over the drone. */
    public String key() {
        return "hud.void_reclaimer.helper.mark." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
