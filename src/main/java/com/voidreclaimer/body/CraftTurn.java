package com.voidreclaimer.body;

/**
 * The mouse turning a big body itself, as a ship in Space Engineers (the owner's answer of 2026-11-09): mouse movement asks the view to
 * turn, the view turns no faster than the body can, and what the mouse asks past that is dropped, not remembered, so a heavy body needs
 * long sweeps. The view then never leaves the heading far behind, and the body follows it with no easing ({@link BodyTurning#turn}).
 * Pure, so it can be unit tested; the client applies it ({@code client/input/ClientFlightRoll}).
 */
public final class CraftTurn {
    /** A tick, in nanoseconds. */
    public static final long NANOS_PER_TICK = 50_000_000L;
    /** The longest gap between two mouse turns that counts, in ticks: a mouse that rested does not save its turn up. */
    static final double MOST_TICKS = 2.0;
    /** How far the view may get ahead of the heading, in ticks of the body's turn: room for the tick the heading waits and uneven frames. */
    static final double LEAD_TICKS = 3.0;

    private CraftTurn() {}

    /** How far the view may turn now, in degrees: the body's rate for the time since the mouse last turned it. */
    public static double allowed(double degreesPerTick, long nanosSinceLast) {
        double ticks = Math.clamp((double) nanosSinceLast / NANOS_PER_TICK, 0.0, MOST_TICKS);
        return degreesPerTick * ticks;
    }

    /**
     * The body's turn rate left for the mouse while the roll keys turn the view {@code rollPerTick} degrees a tick (the owner's answer of
     * 2026-11-28, n1128o-roll-and-mouse-lead): the two share the body's rate as the sides of a right triangle share its long side, so a
     * roll at the body's whole rate leaves the mouse nothing and half of it leaves the mouse 87%, and together the view never outruns
     * the body. The whole rate with the keys up.
     */
    public static double mouseRate(double degreesPerTick, double rollPerTick) {
        if (rollPerTick <= 0.0 || Double.isInfinite(degreesPerTick)) {
            return degreesPerTick;
        }
        return Math.sqrt(Math.max(0.0, degreesPerTick * degreesPerTick - rollPerTick * rollPerTick));
    }

    /** How much of a mouse turn of {@code yaw} and {@code pitch} degrees fits in {@code allowed} degrees, 0 to 1. */
    public static double scale(double yaw, double pitch, double allowed) {
        double asked = Math.hypot(yaw, pitch);
        return asked <= allowed ? 1.0 : Math.max(0.0, allowed) / asked;
    }

    /**
     * Whether a turn is refused because the body is not keeping up, held back by a block or a ship it would turn into: it would take the
     * view from {@code before} to {@code after} degrees off the heading, further than the body turns in {@link #LEAD_TICKS}. A turn back
     * toward the heading always goes ahead.
     */
    public static boolean tooFarAhead(double before, double after, double degreesPerTick) {
        return after > before && after > LEAD_TICKS * degreesPerTick;
    }
}
