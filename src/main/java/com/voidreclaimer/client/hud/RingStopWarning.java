package com.voidreclaimer.client.hud;

/**
 * When the HUD warns that a spinning ring is about to let the body go (IDEA-003, the owner's answer in chat of 2026-12-07: "warn as a
 * ring slows", so there is time to switch the thrusters off and stand on Mag Boots): while the ship's spin holds the body, its pull has
 * fallen over the last {@link #TREND_TICKS} ticks and is within {@link #NEAR} times the pull under which the hold lets go (the hold's
 * keep: {@code HoldRule.SPIN_KEEP} of config {@code gravity.spinHoldShare}). A steady or rising pull never warns, nor one far above the
 * release. Reads only the hold's pull as the server last told the client. Pure but for its short memory, so it is unit tested.
 */
public final class RingStopWarning {
    /** How far back the trend looks, ticks: two seconds, longer than the gaps between the server's words on a slowly falling pull. */
    public static final int TREND_TICKS = 40;
    /** The warning shows from this many times the release pull down to the release: twice, so 0.4 g for the default quarter g hold. */
    public static final double NEAR = 2.0;

    private final double[] pulls = new double[TREND_TICKS];
    private int filled;
    private int next;

    /**
     * Whether a body the spin holds ({@code bySpin}) with pull {@code pull} now and {@code before} {@link #TREND_TICKS} ticks ago is
     * warned, the hold letting go under {@code releaseAt}: falling, still held, and near.
     */
    public static boolean shows(boolean bySpin, double pull, double before, double releaseAt) {
        return bySpin && releaseAt > 0.0 && pull < before && pull <= releaseAt * NEAR;
    }

    /** Forgets the trend: a world left, or the body let go. */
    public void reset() {
        filled = 0;
        next = 0;
    }

    /** How many ticks of the trend it keeps now, for {@code /vrclient statics}. */
    public int held() {
        return filled;
    }

    /**
     * One client tick: the hold's pull now, or {@code bySpin} false when the spin does not hold the body (which forgets the trend).
     * Returns whether the warning shows this tick.
     */
    public boolean tick(boolean bySpin, double pull, double releaseAt) {
        if (!bySpin) {
            reset();
            return false;
        }
        double before = filled < TREND_TICKS ? (filled == 0 ? pull : pulls[0]) : pulls[next];
        pulls[next] = pull;
        next = (next + 1) % TREND_TICKS;
        filled = Math.min(TREND_TICKS, filled + 1);
        return shows(true, pull, before, releaseAt);
    }
}
