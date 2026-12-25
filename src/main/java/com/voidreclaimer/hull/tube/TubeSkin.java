package com.voidreclaimer.hull.tube;

/** What a side of a tube's piece is painted with. */
public enum TubeSkin {
    /** The outside. */
    PLATE,
    /** The ribs round it, at each joint. */
    RIB,
    /** Where it was cut: an open end, or a side that shows when the piece beside it is gone. */
    END,
    /** The inside. */
    LINING,
    GLASS,
    /** A Docking Collar's band, and the box on the block of it that does its work. */
    BRASS,
    /** Its latches. */
    LATCH
}
