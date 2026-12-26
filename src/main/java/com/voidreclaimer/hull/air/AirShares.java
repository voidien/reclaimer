package com.voidreclaimer.hull.air;

/**
 * The sums of a room's air, of which each Air Vent in it holds a share: what goes in goes to one share, what comes out comes out of the shares,
 * and no sum makes gas or loses any. Pure, so it can be unit tested.
 */
final class AirShares {
    private AirShares() {}

    /** The most air a room of {@code blocks} holds, in millibuckets. */
    static int full(int blocks, int perBlock) {
        return (int) Math.min(Integer.MAX_VALUE, (long) blocks * perBlock);
    }

    /** How much of {@code offered} a room holding {@code held} takes. Nothing where it holds more than its fill, as after a wall made it smaller. */
    static int taken(int offered, long held, int full) {
        return (int) Math.clamp(full - held, 0, Math.max(0, offered));
    }

    /**
     * How much of {@code offered} to take in when the room has room for {@code free} of it and {@code promised} was promised this tick: a promise
     * is kept even past the brim. A pipe asks every vent, takes the sum of what they promised out of its tank and only then fills them, so two
     * vents that both promised the last of the room would otherwise lose what the second is brought.
     */
    static int kept(int offered, int free, int promised) {
        return Math.max(Math.min(offered, free), Math.min(offered, promised));
    }

    /** What to take from each share for {@code wanted} in all: from the first as far as it goes, then the next. Never more than a share holds. */
    static int[] out(int wanted, int[] shares) {
        int[] out = new int[shares.length];
        int left = Math.max(0, wanted);
        for (int i = 0; i < shares.length && left > 0; i++) {
            out[i] = Math.min(left, shares[i]);
            left -= out[i];
        }
        return out;
    }

    static long total(int[] shares) {
        long total = 0;
        for (int share : shares) {
            total += share;
        }
        return total;
    }

    /** {@code held} and {@code more} in one share. */
    static int joined(int held, int more) {
        return (int) Math.min(Integer.MAX_VALUE, (long) held + more);
    }
}
