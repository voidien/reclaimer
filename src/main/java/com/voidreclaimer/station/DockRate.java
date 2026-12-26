package com.voidreclaimer.station;

/** How much went across in a second of the game's time, of fluid or of power: this second's count or the one before it, whichever is more. */
final class DockRate {
    private static final int SECOND = 20;

    private long second;
    private long inSecond;
    private long inLastSecond;

    void add(long now, long moved) {
        roll(now);
        inSecond += moved;
    }

    long perSecond(long now) {
        roll(now);
        return Math.max(inSecond, inLastSecond);
    }

    void clear() {
        inSecond = inLastSecond = 0;
    }

    private void roll(long now) {
        long at = now / SECOND;
        if (at != second) {
            inLastSecond = at == second + 1 ? inSecond : 0;
            inSecond = 0;
            second = at;
        }
    }
}
