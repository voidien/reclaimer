package com.voidreclaimer.hull.tube;

/** What a part of a station tube is. A fixed set: each is a shape made in {@link TubePart}. */
public enum TubeKind {
    /** One block of straight tube. */
    SECTION,
    /** The same with a window in the middle of each of its four flat sides. */
    WINDOW,
    /** The end of a tube, closed and narrowing. Its middle can be taken out for a hatch. */
    CAP,
    /** Four tubes that meet in one plane. */
    CROSSING,
    /** An eighth of a turn, from a straight end to a slanting one. */
    BEND,
    /** The same, half a step longer: what ends a slanting run that a {@link #BEND} began, so the two make a quarter. Placed by the bend's item. */
    LONG_BEND,
    /** A step of slanting tube between two bends. Placed by the section's item. */
    DIAGONAL,
    /** The ring of a Docking Collar, in the narrow width alone: one block of tube with latches round its open end ({@code station.DockingCollarBlock}). */
    COLLAR
}
