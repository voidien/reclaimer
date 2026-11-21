package com.voidreclaimer.ship.jump;

import javax.annotation.Nullable;

/**
 * Whether a vessel may start a jump, or go on spooling for one (jump drive PR 4): pure, from facts the server gathers ({@link Jumps}), the
 * first rule broken in a fixed order. The Jump Drive page's rows {@code n1119l-jump-*}: deep space only; refused while a Mag Clamp or a tug
 * holds another vessel; range capped by the Dyson tier; no target in a black hole's pull and no spooling inside one; the charge pooled.
 */
public final class JumpRules {
    private JumpRules() {}

    /**
     * What the server knows about a vessel and a place when it asks.
     *
     * @param deepSpace   the vessel is in deep space
     * @param sameLevel   the place is in the vessel's level
     * @param spooling    the vessel is spooling for a jump already (left false when asking again for that very spool)
     * @param resting     the vessel's last spool was cancelled less than a spool's length ago (row {@code n1120v-jump-spool-loader})
     * @param drives      Jump Drives aboard
     * @param distance    blocks from the vessel's middle to the place
     * @param range       how far a jump may go now
     * @param holding     a Mag Clamp or a tug aboard holds something
     * @param inPull      the vessel's middle is inside a black hole's pull
     * @param targetInPull the place is inside a black hole's pull
     * @param stored      FE the drives aboard hold together
     * @param cost        FE the jump costs
     */
    public record Facts(boolean deepSpace, boolean sameLevel, boolean spooling, boolean resting, int drives, double distance, double range, boolean holding,
                        boolean inPull, boolean targetInPull, long stored, long cost) {}

    /** The first rule {@code facts} breaks, or null when the vessel may jump. */
    @Nullable
    public static JumpRefusal refusal(Facts facts) {
        if (!facts.deepSpace()) {
            return JumpRefusal.NOT_DEEP_SPACE;
        }
        if (facts.drives() <= 0) {
            return JumpRefusal.NO_DRIVE;
        }
        if (facts.spooling()) {
            return JumpRefusal.SPOOLING;
        }
        if (facts.resting()) {
            return JumpRefusal.RESTING;
        }
        if (!facts.sameLevel()) {
            return JumpRefusal.OTHER_DIMENSION;
        }
        if (!(facts.distance() <= facts.range())) {
            return JumpRefusal.TOO_FAR;
        }
        if (facts.holding()) {
            return JumpRefusal.HOLDING;
        }
        if (facts.inPull()) {
            return JumpRefusal.IN_PULL;
        }
        if (facts.targetInPull()) {
            return JumpRefusal.TARGET_IN_PULL;
        }
        if (facts.stored() < facts.cost()) {
            return JumpRefusal.NOT_CHARGED;
        }
        return null;
    }
}
