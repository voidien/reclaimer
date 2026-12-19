package com.voidreclaimer.station;

/**
 * The rules of a Repair Bay's work (crash plan PR 8, bay-work), pure so they are unit tested ({@code BayWorkRulesTest}): what a block costs
 * in Forge Energy for a bay of a size, and the pace of the work. The level side is {@link BayWork}.
 */
public final class BayWorkRules {
    /** Up to this many blocks on the box's longest side a block costs the base; past it, in step with the side. */
    public static final int STEP_SIDE = 32;

    private BayWorkRules() {}

    /**
     * The Forge Energy a block costs a bay whose box is {@code longestSide} blocks on its longest side: {@code base} up to {@link #STEP_SIDE},
     * then in step with the side (8 times the base at 256; the plan's default, taken alone: 200 FE a block, 1,600 at 256).
     */
    public static int fePerBlock(int base, int longestSide) {
        double scale = Math.max(1.0, longestSide / (double) STEP_SIDE);
        return (int) Math.min(Integer.MAX_VALUE, Math.round(base * scale));
    }

    /**
     * The pace of the work: each tick owes a twentieth of the blocks a second, and a block worked takes one. What a tick could not spend
     * (nothing to do, or nothing to pay with) is kept up to one block, so a bay that waited does not then rush.
     */
    public static final class Pace {
        private double owed;

        /** A new tick, at {@code perSecond} blocks a second. */
        public void tick(double perSecond) {
            owed = Math.min(owed, 1.0) + perSecond / 20.0;
        }

        /** Whether a block is owed now. */
        public boolean ready() {
            return owed >= 1.0;
        }

        /** One block worked (or tried). */
        public void take() {
            owed -= 1.0;
        }

        public double owed() {
            return owed;
        }
    }
}
