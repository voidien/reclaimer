package com.voidreclaimer.helper;

/**
 * The repair job's phases, pure (block wear PR 7, the owner's answers of 2026-11-18): a drone linked to a Charging Pad waits at the pad until
 * there is work on a vessel round it that the pad's storage can pay for ({@link RepairWork}), flies to it, works on it, and goes on to the
 * next, or back to the pad when there is none. With no pad where its link says (broken, or its chunk not loaded) it holds still. The phase
 * is not saved: a drone loaded again starts the job over, as it carries nothing for it.
 */
public final class Repairing {
    public enum Phase { IDLE, TO_PAD, AT_PAD, NO_PAD, TO_WORK, WORKING }

    private Repairing() {}

    /**
     * The phase after this tick: {@code linked} a pad to repair round, {@code padThere} a Charging Pad is there now, {@code job} the drone has
     * work to go to, {@code atJob} it reached the work's spot, {@code atPad} it reached the pad (with no work).
     */
    public static Phase after(boolean linked, boolean padThere, boolean job, boolean atJob, boolean atPad) {
        if (!linked) {
            return Phase.IDLE;
        }
        if (!padThere) {
            return Phase.NO_PAD;
        }
        if (job) {
            return atJob ? Phase.WORKING : Phase.TO_WORK;
        }
        return atPad ? Phase.AT_PAD : Phase.TO_PAD;
    }

    /** Whether the drone is flying somewhere in this phase (the thrust animation). */
    public static boolean moving(Phase phase) {
        return phase == Phase.TO_PAD || phase == Phase.TO_WORK;
    }

    /** Whether the drone is waiting in this phase, which its mark says. */
    public static boolean waiting(Phase phase) {
        return phase == Phase.AT_PAD || phase == Phase.NO_PAD;
    }
}
