package com.voidreclaimer.hull;

import javax.annotation.Nullable;

/**
 * The place a landing circle's marking has in its circle: {@code wide} blocks across, this one at {@code across} and {@code down} from the circle's top
 * left. Markings that fill a square become one circle as the last is put on ({@link #square}). One taken off leaves the others as they are, as paint
 * would be, and one put back in the gap makes the circle whole.
 */
public record MarkRing(int wide, int across, int down) {
    public static final MarkRing ALONE = new MarkRing(1, 0, 0);
    /** The most blocks across: {@code tools/art/markings/make_markings.py} has a picture for each width. */
    public static final int WIDEST = 9;

    /** What the place {@code across} and {@code down} from the one asked about has: null where no landing circle's marking is. */
    @FunctionalInterface
    public interface Places {
        @Nullable
        MarkRing at(int across, int down);
    }

    /** A place saved wrong is a circle of its own. */
    public static MarkRing of(int wide, int across, int down) {
        return wide >= 1 && wide <= WIDEST && across >= 0 && across < wide && down >= 0 && down < wide ? new MarkRing(wide, across, down) : ALONE;
    }

    /**
     * The place that the one at 0, 0 takes in the widest square of markings round it that cuts through no wider circle than one block; null when there
     * is none wider than the circle it is in.
     */
    @Nullable
    public static MarkRing square(Places places) {
        MarkRing own = places.at(0, 0);
        if (own == null) {
            return null;
        }
        int reach = WIDEST - 1;
        MarkRing[][] there = new MarkRing[2 * reach + 1][2 * reach + 1];
        for (int down = -reach; down <= reach; down++) {
            for (int across = -reach; across <= reach; across++) {
                there[down + reach][across + reach] = places.at(across, down);
            }
        }
        for (int wide = WIDEST; wide > own.wide; wide--) {
            for (int top = 0; top < wide; top++) {
                for (int left = 0; left < wide; left++) {
                    if (whole(there, reach - left, reach - top, wide)) {
                        return new MarkRing(wide, left, top);
                    }
                }
            }
        }
        return null;
    }

    /** Whether the square from column {@code left} and row {@code top} is full, and every circle in it lies wholly in it. */
    private static boolean whole(MarkRing[][] there, int left, int top, int wide) {
        for (int y = top; y < top + wide; y++) {
            for (int x = left; x < left + wide; x++) {
                MarkRing at = there[y][x];
                if (at == null || x - at.across < left || y - at.down < top || x - at.across + at.wide > left + wide || y - at.down + at.wide > top + wide) {
                    return false;
                }
            }
        }
        return true;
    }
}
