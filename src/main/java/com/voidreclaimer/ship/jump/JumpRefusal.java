package com.voidreclaimer.ship.jump;

import java.util.Locale;

/**
 * Why a jump is refused or stopped (jump drive PR 4; the Jump Drive page, rows {@code n1119l-jump-*}). A fixed set by design: each is a
 * rule of the jump itself, and an addon refuses one through {@link com.voidreclaimer.api.event.ShipJumpEvent.Pre}, which reads
 * {@link #CANCELLED}. Its lower-case name is what a computer reads and the end of its lang key, {@code message.void_reclaimer.jump.<name>}.
 */
public enum JumpRefusal {
    /** Jumps are made in deep space only. */
    NOT_DEEP_SPACE,
    /** The player is aboard no vessel, or the vessel is gone. */
    NO_VESSEL,
    /** A pilot starts a jump only seated at a Helm of the vessel. */
    NOT_SEATED,
    /** The player knows no place by that name. */
    UNKNOWN_PLACE,
    /** The vessel carries no Jump Drive. */
    NO_DRIVE,
    /** The vessel is spooling for a jump already. */
    SPOOLING,
    /**
     * The vessel's last spool was cancelled less than a spool's length ago: a start and a cancel over and over would keep a far end loaded
     * for free (the owner's answer of 2026-11-21, row {@code n1120v-jump-spool-loader}).
     */
    RESTING,
    /**
     * The vessel woke behind and an orbit catch-up has not caught it up yet ({@code ShipCatchUp.isBehind}): a jump in the catch-up's short
     * wait would carry an arriving guest more than a hold's most move, which disarms them, and the catch-up would then move the vessel
     * without them (known issue catch-up-jump-leaves-guest; the owner's "Build it" on row {@code n1212c-idea-jumps-wait-while-behind}).
     * It lasts a few seconds at most, so the pilot tries again.
     */
    CATCHING_UP,
    /** The place is in another dimension. */
    OTHER_DIMENSION,
    /** The place is farther than the vessel's range at the Dyson tier reached. */
    TOO_FAR,
    /** A Mag Clamp, a tug or a Docking Clamp aboard holds another vessel or a rock, or one aboard another vessel holds this one; the same of any hull joined to it. */
    HOLDING,
    /**
     * A joint of Simulated's aboard the vessel, or aboard a hull joined to it, ends on something a jump can't take along: a block of the
     * world, or a hull that is not loaded ({@link JoinedHulls#tied}). A joint whose hulls are all here goes with the jump. One that ends on a block
     * of the world is broken, and the jump made, when the pilot chooses the place again soon after ({@link JumpAsk}), or when a computer
     * says {@code force}.
     */
    TIED,
    /**
     * The vessel, with what is joined to it, reaches further from its middle than the far end is held loaded ({@link Jumps#MOST_FAR_CHUNKS}):
     * its end would land where nothing ticks.
     */
    TOO_LONG,
    /** The vessel is inside a black hole's pull. */
    IN_PULL,
    /** The place is inside a black hole's pull. */
    TARGET_IN_PULL,
    /** The drives aboard hold less than the jump costs. */
    NOT_CHARGED,
    /**
     * A station would go along, or is the vessel itself, and nobody said it should: a pilot is asked twice ({@link JumpAsk}), a computer
     * says {@code station}. Also when one is joined to the vessel while it spools.
     */
    STATION,
    /** No clear spot for the vessel was found near the place. */
    NO_CLEAR_SPOT,
    /** The far end did not load in time. */
    FAR_END_NOT_LOADED,
    /** An addon's {@code ShipJumpEvent.Pre}, or a cancel by the pilot or a computer. */
    CANCELLED;

    /** What a computer reads, and the end of the lang key. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
