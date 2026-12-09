package com.voidreclaimer.relic;

/**
 * Which way a wreck that watches something turns (relic-stories-minds): the quarter turns about y that point a design's north end, its
 * template's first row, the nearest way toward a target. Config-free, so the unit tests reach it.
 */
public final class RelicFacing {
    /** How far a watching design looks for a black hole: in the black holes' own regions, its own and the ring round it. */
    public static final int RINGS = 1;

    private RelicFacing() {}

    /**
     * The quarter turns, as {@code Rotation.values()} counts them (none, clockwise, half, counter-clockwise), that point north toward a
     * target {@code dx} blocks east and {@code dz} blocks south: north stays north, a clockwise turn points it east, a half turn south and a
     * counter-clockwise turn west. The longer of the two offsets wins; a tie goes to east or west.
     */
    public static int turnsToward(double dx, double dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? 1 : 3;
        }
        return dz < 0 ? 0 : 2;
    }
}
