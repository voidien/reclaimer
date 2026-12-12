package com.voidreclaimer.debug;

import java.util.List;

/**
 * Where the look world's stops stand along its row ({@link LookWorld}, the owner's "Build it" on n1212b-idea-look-world): each stop is
 * built round an anchor of its own, and reaches from {@code min} to {@code max} blocks east of it. Pure, so the row is unit-tested.
 */
public final class LookWorldLayout {
    /** Empty blocks between one stop's east end and the next one's west end. */
    public static final int GAP = 16;

    /** How far a stop reaches east and west of its anchor, in blocks: {@code min <= 0 <= max} for anything built round it. */
    public record Extent(int min, int max) {
        public Extent {
            if (max < min) {
                throw new IllegalArgumentException("a stop reaches from " + min + " to " + max);
            }
        }
    }

    private LookWorldLayout() {}

    /**
     * The anchor of each stop, in blocks east of the row's start, in the order given: the first stop's west end at 0, and each next one's
     * west end {@code gap} blocks past the last one's east end, so no two stops touch however far each reaches.
     */
    public static int[] anchors(List<Extent> extents, int gap) {
        int[] anchors = new int[extents.size()];
        int west = 0;
        for (int stop = 0; stop < extents.size(); stop++) {
            Extent extent = extents.get(stop);
            anchors[stop] = west - extent.min();
            west = anchors[stop] + extent.max() + 1 + gap;
        }
        return anchors;
    }
}
