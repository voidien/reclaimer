package com.voidreclaimer.helper;

/**
 * The repair job's phases, pure (block wear PR 7, the owner's answers of 2026-11-18): a drone linked to a Charging Pad flies to the pad and
 * waits there; the work on the vessels round it comes next (PR 7b). With no pad where its link says (broken, or its chunk not loaded) it holds
 * still. The phase is not saved: a drone loaded again starts the job over, as it carries nothing for it.
 */
public final class Repairing {
    public enum Phase { IDLE, TO_PAD, AT_PAD, NO_PAD }

    private Repairing() {}

    /** The phase after this tick: {@code linked} a pad to repair round, {@code padThere} a Charging Pad is there now, {@code arrived} the drone reached it. */
    public static Phase after(boolean linked, boolean padThere, boolean arrived) {
        if (!linked) {
            return Phase.IDLE;
        }
        if (!padThere) {
            return Phase.NO_PAD;
        }
        return arrived ? Phase.AT_PAD : Phase.TO_PAD;
    }

    /** Whether the drone is flying somewhere in this phase (the thrust animation). */
    public static boolean moving(Phase phase) {
        return phase == Phase.TO_PAD;
    }

    /** Whether the drone is waiting in this phase, which its mark says. */
    public static boolean waiting(Phase phase) {
        return phase == Phase.AT_PAD || phase == Phase.NO_PAD;
    }
}
