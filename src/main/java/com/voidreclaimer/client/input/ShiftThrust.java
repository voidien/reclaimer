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
 * The ticks between Shift and the key going down cannot be told from a descent's start, so a chord's first few ticks still thrust.
 *
 * @param thrustTicks how many ticks this Shift press has thrust down so far, counted to one past {@link #CHORD_TICKS}
 * @param chord whether this Shift press is a Shift+key chord's, and keeps from thrusting until Shift is let go
 * @param down whether Shift thrusts down this tick
 */
public record ShiftThrust(int thrustTicks, boolean chord, boolean down) {
    /** At most this many ticks of thrust before the key went down, and Shift was pressed for the key (half a second). */
    public static final int CHORD_TICKS = 10;
    /** Shift not held. */
    public static final ShiftThrust IDLE = new ShiftThrust(0, false, false);

    /** The next tick's state, from whether Shift is held and whether a Shift+key binding's key is down. */
    public ShiftThrust next(boolean shift, boolean shiftKeyBindingDown) {
        if (!shift) {
            return IDLE;
        }
        if (shiftKeyBindingDown) {
            return new ShiftThrust(thrustTicks, chord || thrustTicks <= CHORD_TICKS, false);
        }
        if (chord) {
            return new ShiftThrust(thrustTicks, true, false);
        }
        return new ShiftThrust(Math.min(thrustTicks + 1, CHORD_TICKS + 1), false, true);
    }
}
