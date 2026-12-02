package com.voidreclaimer.space.hold;

/**
 * Every chunk section counts how often its blocks changed (mixed into {@code LevelChunkSection} by {@code LevelChunkSectionChangesMixin}):
 * a parked big body at rest is answered from its last sweep only while the sections that sweep read keep their counts ({@link RestSweep}).
 */
public interface SectionChanges {
    /** How many times a block of this section was set to another state, or the section was read anew from the server, since it was made. */
    int void_reclaimer$changes();
}
