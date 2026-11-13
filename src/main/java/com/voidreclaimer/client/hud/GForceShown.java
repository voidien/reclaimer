package com.voidreclaimer.client.hud;

/**
 * When the HUD's G-force meter shows, and what it shows (G-force, step 4; docs/design/ui.md, "G-force meter"), from the server's words
 * once a client tick. It shows while the reading it holds or the held load is at {@link #SHOW_FROM} or more; the reading it holds is the
 * highest for up to {@link #HOLD_TICKS} after it came, so a crash's one-tick spike stays up long enough to read. Pure, so it is unit tested.
 */
public final class GForceShown {
    /** The meter shows from this, in g (the owner's answer of 2026-11-05: a meter above 5 g). */
    public static final double SHOW_FROM = 5.0;
    /** How long a reading stays up after it was the highest, in client ticks: 2 s. */
    public static final int HOLD_TICKS = 40;

    private double held;
    private int heldAge;
    private double load;

    /** One client tick: {@code highest} is the highest reading the server told since the last tick, or its last word; {@code load} its held load. */
    public void tick(double highest, double load) {
        double reading = sane(highest);
        if (reading >= held || ++heldAge > HOLD_TICKS) {
            held = reading;
            heldAge = 0;
        }
        this.load = sane(load);
    }

    /** Back to nothing shown, as at joining a world. */
    public void reset() {
        held = 0.0;
        heldAge = 0;
        load = 0.0;
    }

    /** Whether the meter shows now. */
    public boolean shows() {
        return held >= SHOW_FROM || load >= SHOW_FROM;
    }

    /** The reading it shows, in g: the highest for up to {@link #HOLD_TICKS} after it came. */
    public double reading() {
        return held;
    }

    /** The held load, in g. */
    public double load() {
        return load;
    }

    /** How full the load bar is, 0 to 1: the load over the held limit, or 0 when no limit is known. */
    public static double fill(double load, double heldLimit) {
        if (!(heldLimit > 0.0) || !Double.isFinite(heldLimit)) {
            return 0.0;
        }
        return Math.min(1.0, sane(load) / heldLimit);
    }

    /** {@code g}, or 0 for one that is not a finite number over 0. */
    private static double sane(double g) {
        return Double.isFinite(g) && g > 0.0 ? g : 0.0;
    }
}
