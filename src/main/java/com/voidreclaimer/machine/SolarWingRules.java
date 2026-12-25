package com.voidreclaimer.machine;

/** The numbers of a Folded Solar Wing that its block, its renderer and its tests share. */
public final class SolarWingRules {
    /** How many blocks it reaches out from its root, each one Solar Panel's worth of sheet. */
    public static final int LENGTH = 8;
    /** Ticks it takes to unfold or to fold. */
    public static final int TICKS = 50;
    /** How many sheets it folds into: two a block, each hinged to the next. */
    public static final int SHEETS = LENGTH * 2;
    /** How far a sheet leans from the flat when the wing is out, and when it is folded, in degrees. */
    private static final double OUT = 20;
    private static final double FOLDED = 87;
    /** Where the first sheet is hinged, from the wall the root is on: half a block, and the folded sheets fill the other half. */
    public static final double HINGE = 0.5;
    /** A sheet's length: out, they reach the end of the last block but for a sixteenth. */
    public static final double SHEET = (LENGTH + 1 - HINGE - 1 / 16.0) / (SHEETS * Math.cos(Math.toRadians(OUT)));

    private SolarWingRules() {}

    /** How far a sheet leans from the flat, in radians, with the wing {@code open} of the way out, 0 to 1: the wing's reach grows evenly. */
    public static double lean(double open) {
        double folded = Math.cos(Math.toRadians(FOLDED));
        double out = Math.cos(Math.toRadians(OUT));
        return Math.acos(folded + (out - folded) * Math.max(0, Math.min(1, open)));
    }

    /** How far from the wall the wing's end is, in blocks. */
    public static double reach(double open) {
        return HINGE + SHEETS * SHEET * Math.cos(lean(open));
    }
}
