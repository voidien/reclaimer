package com.voidreclaimer.ship.jump;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * Whether a vessel may start a jump, or go on spooling for one (jump drive PR 4): pure, from facts the server gathers ({@link Jumps}), the
 * first rule broken in a fixed order. The Jump Drive page's rows {@code n1119l-jump-*}: deep space only; refused while a Mag Clamp or a tug
 * holds another vessel; range capped by the Dyson tier; no target in a black hole's pull and no spooling inside one; the charge pooled; no station taken unasked; none while an orbit catch-up has the vessel behind.
 */
public final class JumpRules {
    private JumpRules() {}

    /**
     * What the server knows about a vessel and a place when it asks.
     *
     * @param deepSpace   the vessel is in deep space
     * @param sameLevel   the place is in the vessel's level
     * @param spooling    the vessel, or a hull joined to it, is spooling for a jump already (left false when asking again for that very spool)
     * @param resting     the vessel's last spool was cancelled less than a spool's length ago (row {@code n1120v-jump-spool-loader})
     * @param behind      the vessel, or a hull joined to it, woke behind and an orbit catch-up has not caught it up yet ({@code ShipCatchUp.isBehind})
     * @param drives      Jump Drives aboard
     * @param distance    blocks from the vessel's middle to the place
     * @param range       how far a jump may go now
     * @param holding     a Mag Clamp or a tug aboard holds something, or one aboard a hull joined to it ({@link JoinedHulls})
     * @param tied        a joint aboard ends on something a jump can't take along ({@link JoinedHulls#tied}), and nobody said to break it
     * @param tooLong     the vessel, with what is joined to it, reaches past the chunks a jump can hold loaded round its far end
     * @param inPull      the vessel's middle, or that of a hull joined to it, is inside a black hole's pull
     * @param targetInPull the place is inside a black hole's pull
     * @param stored      FE the drives aboard hold together
     * @param cost        FE the jump costs
     * @param station     a station would go along, or is the vessel, and nobody said it should
     */
    public record Facts(boolean deepSpace, boolean sameLevel, boolean spooling, boolean resting, boolean behind, int drives, double distance, double range, boolean holding,
                        boolean tied, boolean tooLong, boolean inPull, boolean targetInPull, long stored, long cost, boolean station) {}

    /** Every rule {@link #refusal} asks, in the order it asks them: the first one broken is the one said ({@code debug jumpcheck} lists them all). */
    public static final List<JumpRefusal> RULES = List.of(JumpRefusal.NOT_DEEP_SPACE, JumpRefusal.NO_DRIVE, JumpRefusal.SPOOLING, JumpRefusal.RESTING,
            JumpRefusal.CATCHING_UP, JumpRefusal.OTHER_DIMENSION, JumpRefusal.TOO_FAR, JumpRefusal.HOLDING, JumpRefusal.TIED, JumpRefusal.TOO_LONG, JumpRefusal.IN_PULL,
            JumpRefusal.TARGET_IN_PULL, JumpRefusal.NOT_CHARGED, JumpRefusal.STATION);

    /** The first rule {@code facts} breaks, or null when the vessel may jump. */
    @Nullable
    public static JumpRefusal refusal(Facts facts) {
        for (JumpRefusal rule : RULES) {
            if (breaks(rule, facts)) {
                return rule;
            }
        }
        return null;
    }

    /** Every rule {@code facts} breaks, in the order {@link #RULES} asks them; empty when the vessel may jump. */
    public static List<JumpRefusal> broken(Facts facts) {
        List<JumpRefusal> out = new ArrayList<>();
        for (JumpRefusal rule : RULES) {
            if (breaks(rule, facts)) {
                out.add(rule);
            }
        }
        return out;
    }

    /** Whether {@code facts} break {@code rule}, one of {@link #RULES}. */
    public static boolean breaks(JumpRefusal rule, Facts facts) {
        return switch (rule) {
            case NOT_DEEP_SPACE -> !facts.deepSpace();
            case NO_DRIVE -> facts.drives() <= 0;
            case SPOOLING -> facts.spooling();
            case RESTING -> facts.resting();
            case CATCHING_UP -> facts.behind();
            case OTHER_DIMENSION -> !facts.sameLevel();
            case TOO_FAR -> !(facts.distance() <= facts.range());
            case HOLDING -> facts.holding();
            case TIED -> facts.tied();
            case TOO_LONG -> facts.tooLong();
            case IN_PULL -> facts.inPull();
            case TARGET_IN_PULL -> facts.targetInPull();
            case NOT_CHARGED -> facts.stored() < facts.cost();
            case STATION -> facts.station();
            default -> throw new IllegalArgumentException(rule + " is no rule of a jump's start");
        };
    }
}
