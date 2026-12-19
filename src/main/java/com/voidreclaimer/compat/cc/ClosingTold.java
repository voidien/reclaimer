package com.voidreclaimer.compat.cc;

import com.voidreclaimer.ship.ClosingMath;

/**
 * What a vessel's Helms were last told by {@code vr_ship_closing} (crash damage PR 5), so the event comes only on a change, never every
 * look: something comes into the look ahead or leaves it, it starts or stops being hard enough to break blocks, and under three seconds
 * each time the whole seconds left go down. A computer's queue holds 256 events; one a look would push the others out.
 */
record ClosingTold(boolean near, boolean breaks, int seconds) {
    /** Nothing ahead. */
    static final ClosingTold NONE = new ClosingTold(false, false, 0);

    /** What a look of {@code seconds} to impact (NaN for nothing ahead) that would or would not break blocks is told as. */
    static ClosingTold of(double seconds, boolean breaks) {
        if (Double.isNaN(seconds)) {
            return NONE;
        }
        return new ClosingTold(true, breaks, ClosingMath.alarms(seconds) ? (int) Math.ceil(seconds) : 0);
    }

    /** What the Helm's {@code getCollisionWarning} gives for a look. */
    static java.util.Map<String, Object> table(com.voidreclaimer.ship.ClosingWarning.Closing closing) {
        java.util.Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("timeToImpact", closing.seconds());
        out.put("closing", closing.closing());
        out.put("breakSpeed", closing.breakSpeed());
        out.put("willBreak", closing.closing() > closing.breakSpeed());
        out.put("block", closing.met());
        return out;
    }

    /** Whether going from {@code last} to this is told. */
    boolean tellsAfter(ClosingTold last) {
        return !equals(last);
    }
}
