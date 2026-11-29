package com.voidreclaimer.client.render;

/**
 * How much of the black hole look this client draws: the client option {@code blackHoles.quality} (the owner's answer of 2026-11-28,
 * {@code n1128q-bh4-config}: an on/off for the full look and quality levels; the levels' numbers are the page's row
 * {@code n1128r-bh4-quality-levels}). Each level sets how many black holes may show the full look at once, how much of its detail
 * by size it may reach, and what share of the motes the Particles option allows it draws. {@link #HIGH} is the look as designed, and the
 * default. A fixed set by design (`docs/design/extension-points.md`, "Fixed sets").
 */
public enum BlackHoleQuality {
    /** One full look at a time, always at its least detail (64 segments, 6 bands), and no motes. */
    LOW(1, 0.0, 0.0),
    /** Two full looks at a time, up to half the detail (96 segments, 8 bands), and half the motes. */
    MEDIUM(2, 0.5, 0.5),
    /** As designed: four at a time, all the detail its size calls for, and every mote the Particles option allows. */
    HIGH(BlackHoleShape.FULL_LOOKS, 1.0, 1.0);

    private final int fullLooks;
    private final double detail;
    private final double motes;

    BlackHoleQuality(int fullLooks, double detail, double motes) {
        this.fullLooks = fullLooks;
        this.detail = detail;
        this.motes = motes;
    }

    /** The client option's level now. */
    public static BlackHoleQuality current() {
        return com.voidreclaimer.ClientConfig.BLACK_HOLE_QUALITY.get();
    }

    /** How many black holes, the biggest on screen, may show the full look at once: none while the full look is off. */
    public int fullLooks(boolean fullLook) {
        return fullLook ? fullLooks : 0;
    }

    /** The most of the detail between the least and the most a full look may reach, 0 to 1 ({@link BlackHoleShape#fullSegments}). */
    public double detail() {
        return detail;
    }

    /** Of the {@code allowed} motes the Particles option gives a black hole, how many are drawn. */
    public int motes(int allowed) {
        return (int) Math.round(allowed * motes);
    }
}
