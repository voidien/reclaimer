package com.voidreclaimer.helper;

/**
 * What a helper drone's mark says over it while a Helper Drone item is held: one word for what it is doing, worked out on the server
 * each tick and synced, because the client knows neither the drone's route nor its trip to charge. A fixed set by design: each is a
 * word over the drone, not content. A byte from an unknown future value reads as {@link #IDLE}; a new value goes at the end, so the
 * synced bytes keep their meaning.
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
    CHARGING,
    /** At work, but low enough to go and charge, with nowhere in reach to do it (i165, 2026-11-12). */
    WORKING_LOW,
    /** Its next stop is a chest on a ship that is not loaded or has gone: it holds still until the ship is back. */
    SHIP_GONE,
    /** Its next stop is a chest on a ship going faster than {@code helper.vesselSpeed}: it holds still until the ship slows. */
    SHIP_FAST,
    /** Its links are in another dimension (its ship took it through the Atmospheric Portal): it holds still until it is back there. */
    LINKS_AWAY;

    private static final HelperStatus[] VALUES = values();

    /**
     * The status for a drone: a blocked way comes first, then a trip to charge, then the job. {@code low} is whether its battery is
     * under the level it leaves to charge at; it shows only on a drone at work, which has found nowhere to go.
     */
    public static HelperStatus of(boolean complete, boolean waiting, boolean blocked, boolean goingHome, boolean atHome, boolean low) {
        return of(complete, waiting, blocked, goingHome, atHome, low, ShipLink.Reach.WORLD);
    }

    /** As above, with how its next stop can be reached: a chest on a ship it cannot fly to comes after the trip to charge, before the job. */
    public static HelperStatus of(boolean complete, boolean waiting, boolean blocked, boolean goingHome, boolean atHome, boolean low, ShipLink.Reach next) {
        if (blocked) {
            return BLOCKED;
        }
        if (goingHome) {
            return atHome ? CHARGING : GOING_HOME;
        }
        if (!complete) {
            return IDLE;
        }
        if (next == ShipLink.Reach.GONE) {
            return SHIP_GONE;
        }
        if (next == ShipLink.Reach.TOO_FAST) {
            return SHIP_FAST;
        }
        if (next == ShipLink.Reach.ELSEWHERE) {
            return LINKS_AWAY;
        }
        return waiting ? WAITING : low ? WORKING_LOW : WORKING;
    }

    /** Whether the drone has left its job to charge, flying there or charging: all the client knows of the trip. */
    public boolean onTripToCharge() {
        return this == GOING_HOME || this == CHARGING;
    }

    /**
     * Whether the drone is holding still for a ship (its next stop is a chest on one it cannot fly to, or a ship took it away from the
     * dimension its links are in): not flying, whatever its phase says.
     */
    public boolean holdsForShip() {
        return this == SHIP_GONE || this == SHIP_FAST || this == LINKS_AWAY;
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
