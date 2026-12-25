package com.voidreclaimer.hull;

/** How much an Intake scoops: pure, so it is tested without a world. */
final class IntakeScoop {
    /** A way longer than this between two looks, in blocks, is a jump or a portal and not flown. */
    static final double FARTHEST = 512;

    private IntakeScoop() {}

    /**
     * Dust scooped between two looks.
     *
     * @param moved    blocks moved, whichever way
     * @param ahead    how much of it was the way its mouth looks, negative when it flew the other way
     * @param density  the cloud's, 0 to 1
     * @param perBlock dust a block at full density
     */
    static float dust(double moved, double ahead, double density, double perBlock) {
        return ahead > 0 && moved <= FARTHEST ? (float) (ahead * density * perBlock) : 0f;
    }
}
