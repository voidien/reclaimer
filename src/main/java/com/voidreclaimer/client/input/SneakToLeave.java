package com.voidreclaimer.client.input;

/**
 * Getting up by sneaking, for one in a vessel's chair who does not fly, where Shift heaves nothing: a short press gets up as it is let go, a
 * long one after {@link ShiftThrust#CHORD_TICKS}. Not at once, or a Shift+key binding (the Ore Prospector's Shift+K) would throw them out of
 * the chair; and not by a Shift held since they flew or sat down, which was pressed for something else.
 *
 * @param held   ticks this press has been held
 * @param spent  whether this press is something else's, until Shift is let go
 * @param leaves whether they get up now
 */
record SneakToLeave(int held, boolean spent, boolean leaves) {
    static final SneakToLeave IDLE = new SneakToLeave(0, false, false);
    /** While they fly, or sit in no chair: a Shift held on from then is no sneak. */
    static final SneakToLeave SPENT = new SneakToLeave(0, true, false);

    /** The next tick, from whether Shift is held and whether a Shift+key binding's key is down with it. */
    SneakToLeave next(boolean shift, boolean chord) {
        if (!shift) {
            return held > 0 && !spent ? new SneakToLeave(0, false, true) : IDLE;
        }
        if (spent || chord) {
            return SPENT;
        }
        return held + 1 >= ShiftThrust.CHORD_TICKS ? new SneakToLeave(0, true, true) : new SneakToLeave(held + 1, false, false);
    }
}
