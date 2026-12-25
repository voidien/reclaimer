package com.voidreclaimer.hull;

/** How the pieces of a Strapped Fuel Tank share what is in it, in millibuckets. */
final class TankShares {
    private TankShares() {}

    /** {@code total} over {@code pieces}, as evenly as it goes: the first ones hold the one over. */
    static int[] even(int total, int pieces) {
        int[] out = new int[pieces];
        for (int i = 0; i < pieces; i++) {
            out[i] = total / pieces + (i < total % pieces ? 1 : 0);
        }
        return out;
    }

    /**
     * What a piece that is broken out hands to the row on either side of it: half each, and to the other what the one has no room for. What
     * neither has room for is lost.
     */
    static int[] handOver(int amount, int lowRoom, int highRoom) {
        int low = Math.min(lowRoom, amount - Math.min(highRoom, amount / 2));
        return new int[] {low, Math.min(highRoom, amount - low)};
    }
}
