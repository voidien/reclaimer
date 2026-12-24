package com.voidreclaimer.client.input;

/**
 * Whether Shift is thrust down this flight tick, or the modifier of a Shift+key binding such as the Ore Prospector's Shift+K
 * (n1202k-ui-prospector-key; c1 of the 12-03 audit: each ore pick nudged the body down). Pure: one step a flight tick, from whether Shift
 * is held and whether a bound key mapping whose modifier is Shift has its key down (n1203s-da-prospector-shift-thrust).
 * <ul>
 *   <li>While such a key is down, Shift is never thrust.</li>
 *   <li>A chord, Shift pressed at most {@link #CHORD_TICKS} ticks before the key, keeps Shift from thrusting until Shift itself is let go,
 *       so the ticks between letting go of K and of Shift do not nudge the body either.</li>
 *   <li>Shift held longer than that before the key went down was a descent: it thrusts again once the key is let go.</li>
 * </ul>
 * Shift pressed while the body aims at a block with an item whose sneaking use on a block is its own (the Plate Carver, whose sneaking click
 * fills), or with an empty hand at a block made for a sneaking click (the Station Anchor, 2026-12-23), is the sneak and no thrust until it is let go, aimed away or not: the key that fills never drives the body off its work (2026-12-23,
 * play finding of 12-23e). A press that began as thrust stays thrust.
 *
 * <p>The ticks between Shift and the key going down cannot be told from a descent's start, so a chord's first few ticks still thrust.
 *
 * @param thrustTicks how many ticks this Shift press has thrust down so far, counted to one past {@link #CHORD_TICKS}
 * @param chord whether this Shift press is a Shift+key chord's, and keeps from thrusting until Shift is let go
 * @param down whether Shift thrusts down this tick
 * @param sneak whether this Shift press is the sneak of the item in hand, and does not thrust until Shift is let go
 */
public record ShiftThrust(int thrustTicks, boolean chord, boolean down, boolean sneak) {
    /** At most this many ticks of thrust before the key went down, and Shift was pressed for the key (half a second). */
    public static final int CHORD_TICKS = 10;
    /** Shift not held. */
    public static final ShiftThrust IDLE = new ShiftThrust(0, false, false, false);
    /** Shift held for something done already, such as getting up from a seat: no thrust until it is let go. */
    public static final ShiftThrust SPENT = new ShiftThrust(0, true, false, false);

    /** The state while the body sits in a seat, where Shift is the key that gets it up: that press is spent once it is out of the seat. */
    public static ShiftThrust seated(boolean shift) {
        return shift ? SPENT : IDLE;
    }

    /** The next tick's state where Shift is never an item's sneak, as at a Helm. */
    public ShiftThrust next(boolean shift, boolean shiftKeyBindingDown) {
        return next(shift, shiftKeyBindingDown, false);
    }

    /**
     * The next tick's state, from whether Shift is held, whether a Shift+key binding's key is down, and whether the body aims at a block with an
     * item in hand that has a sneaking use of its own or an empty one at a block that has ({@code #void_reclaimer:sneak_use}), which only a new press asks.
     */
    public ShiftThrust next(boolean shift, boolean shiftKeyBindingDown, boolean aimsToSneakUse) {
        if (!shift) {
            return IDLE;
        }
        if (sneak || aimsToSneakUse && !shiftKeyBindingDown && equals(IDLE)) {
            return new ShiftThrust(0, false, false, true);
        }
        if (shiftKeyBindingDown) {
            return new ShiftThrust(thrustTicks, chord || thrustTicks <= CHORD_TICKS, false, false);
        }
        if (chord) {
            return new ShiftThrust(thrustTicks, true, false, false);
        }
        return new ShiftThrust(Math.min(thrustTicks + 1, CHORD_TICKS + 1), false, true, false);
    }
}
