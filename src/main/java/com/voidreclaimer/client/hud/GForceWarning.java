package com.voidreclaimer.client.hud;

/**
 * How near a limit the body is, for the HUD's G-force warning (G-force, step 4c; docs/design/ui.md, "G-force meter"): the share of the
 * nearer limit, the held load against the held limit or the reading against the instant limit. From {@link #CAUTION_FROM} of either (the
 * plan's 70%) the meter turns amber, the screen's edge shows and a tone sounds; from {@link #CRITICAL_FROM}, at a limit, all three are red
 * and the tone sounds again, higher. A tone sounds once as its level is reached and not again until the share has fallen back under
 * {@link #CAUTION_AGAIN} or {@link #CRITICAL_AGAIN}, so a body riding the line does not chime every tick. Pure, so it is unit tested.
 */
public final class GForceWarning {
    /** Nothing near a limit. */
    public static final int NONE = 0;
    /** Near a limit: amber, ▲. */
    public static final int CAUTION = 1;
    /** At or over a limit: red, ■. */
    public static final int CRITICAL = 2;
    /** The share of a limit that warns (the plan's 70%). */
    public static final double CAUTION_FROM = 0.7;
    /** The share of a limit that is critical: the limit itself. */
    public static final double CRITICAL_FROM = 1.0;
    /** Under these shares the caution's and the critical's tones may sound again. */
    static final double CAUTION_AGAIN = 0.6;
    static final double CRITICAL_AGAIN = 0.9;
    /** How strong the screen's edge is at {@link #CAUTION_FROM}; it grows to full at {@link #CRITICAL_FROM}. */
    static final double EDGE_LEAST = 0.35;

    /** The highest level whose tone has sounded and not yet been re-armed. */
    private int sounded = NONE;

    /** The share of the nearer limit: the held load over the held limit, or the reading over the instant limit; a limit of 0 or none counts for nothing. */
    public static double share(double load, double heldLimit, double reading, double instantLimit) {
        return Math.max(over(load, heldLimit), over(reading, instantLimit));
    }

    /** {@link #NONE}, {@link #CAUTION} or {@link #CRITICAL} for a share of a limit. */
    public static int level(double share) {
        return share >= CRITICAL_FROM ? CRITICAL : share >= CAUTION_FROM ? CAUTION : NONE;
    }

    /** How strong the screen's edge is, 0 to 1: nothing under {@link #CAUTION_FROM}, then {@link #EDGE_LEAST} growing to full at {@link #CRITICAL_FROM}. */
    public static double edge(double share) {
        if (!(share >= CAUTION_FROM)) {
            return 0.0;
        }
        return Math.min(1.0, EDGE_LEAST + (1.0 - EDGE_LEAST) * (share - CAUTION_FROM) / (CRITICAL_FROM - CAUTION_FROM));
    }

    /** One client tick at {@code share}: the level whose tone should sound now, or {@link #NONE}. */
    public int note(double share) {
        if (!(share >= CAUTION_AGAIN)) {
            sounded = NONE;
        } else if (share < CRITICAL_AGAIN && sounded > CAUTION) {
            sounded = CAUTION;
        }
        int level = level(share);
        if (level > sounded) {
            sounded = level;
            return level;
        }
        return NONE;
    }

    /** The highest level whose tone has sounded and is not yet re-armed. */
    public int sounded() {
        return sounded;
    }

    /** Back to silence, as at joining a world. */
    public void reset() {
        sounded = NONE;
    }

    private static double over(double g, double limit) {
        if (!(limit > 0.0) || !Double.isFinite(limit) || !(g > 0.0) || !Double.isFinite(g)) {
            return 0.0;
        }
        return g / limit;
    }
}
