package com.voidreclaimer.shipcam;

/**
 * The Hull Camera's numbers, with no config and no game in them (unit-tested in {@code CameraRulesTest}): the next id the world gives
 * a camera, and the range a camera sees to. The config's numbers ({@code hullCamera.cameraDefaultRange} and
 * {@code hullCamera.cameraRangeLimit}) are passed in by {@link HullCameraBlockEntity}.
 */
public final class CameraRules {
    /** The shortest range a camera takes, in blocks: a script asking for less, or for none, gets this. */
    public static final int MIN_RANGE = 1;
    /** What a camera that has not been given an id yet holds; never an id. */
    public static final int NO_ID = 0;

    private CameraRules() {}

    /** The id after {@code last}, the last one the world gave: ids start at 1 and count up, so none is given twice. */
    public static int nextId(int last) {
        return Math.max(last, NO_ID) + 1;
    }

    /**
     * The counter after a camera with id {@code seen} turned up (loaded from disk, copied in by a structure): at least {@code seen}, so
     * the next id given is past every id already in the world, whatever was saved when (the counter is written with the level, a
     * camera's chunk as soon as it unloads). An id past {@link #MOST_RAISED} (an edited or corrupt save) raises it only to that, so the
     * counter keeps room to count up and never wraps round to ids already given.
     */
    public static int raised(int last, int seen) {
        return Math.max(Math.max(last, NO_ID), Math.min(seen, MOST_RAISED));
    }

    /** The highest a camera already in the world can raise the counter to ({@link #raised}): half the int range, left to count up in. */
    public static final int MOST_RAISED = 1_000_000_000;

    /**
     * The range a script's {@code asked} becomes: at least {@link #MIN_RANGE} and at most {@code limit} (itself at least
     * {@link #MIN_RANGE}).
     */
    public static int clampRange(int asked, int limit) {
        return Math.max(MIN_RANGE, Math.min(asked, Math.max(MIN_RANGE, limit)));
    }

    /**
     * The range a camera sees to now: the one set on it ({@code set}; 0 when none was), else {@code fallback}, the config's default,
     * clamped to {@code limit} either way, so lowering the limit shortens every camera set above it.
     */
    public static int range(int set, int fallback, int limit) {
        return clampRange(set > 0 ? set : fallback, limit);
    }

    /** What a Feed Card says when used on a camera: it had no link, it was linked to another camera, or to this one already. */
    public static final String LINKED = "linked", RELINKED = "relinked", SAME = "same";

    /**
     * Which of {@link #LINKED}, {@link #RELINKED} and {@link #SAME} a Feed Card linked to camera {@code had} ({@link #NO_ID} for none)
     * gives when used on camera {@code id}. The card holds {@code id} afterwards in every case.
     */
    public static String cardLink(int had, int id) {
        if (had == NO_ID) {
            return LINKED;
        }
        return had == id ? SAME : RELINKED;
    }
}
