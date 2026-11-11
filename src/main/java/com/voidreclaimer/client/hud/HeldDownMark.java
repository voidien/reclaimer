package com.voidreclaimer.client.hud;

import org.joml.Vector3dc;

/**
 * Where a held body's down lies from the camera (held bodies plan, step 2.7): across the screen as an arrow, or, when down points nearly
 * into the screen (looking at the floor) or out of it (looking up, the floor behind the camera), a mark for each. Pure, so it is unit
 * tested; {@link HeldDownLayer} draws it.
 */
public final class HeldDownMark {
    /** Under this share of down lying across the screen, an arrow would point nowhere useful: down is ahead or behind instead. */
    static final double ACROSS_FROM = 0.25;

    public enum Kind {
        /** Down lies across the screen, the way {@link Mark#x()} and {@link Mark#y()} point. */
        ARROW,
        /** Down is straight ahead: the camera looks at the floor. */
        AHEAD,
        /** Down is straight behind: the camera looks away from the floor. */
        BEHIND
    }

    /**
     * @param x      for an arrow, its way right on the screen, as a share of one (with {@code y}, a unit vector)
     * @param y      for an arrow, its way down on the screen (GUI y grows downwards)
     * @param across how much of down lies across the screen, from 0 (straight into or out of it) to 1 (in the screen's plane)
     */
    public record Mark(Kind kind, double x, double y, double across) {}

    private HeldDownMark() {}

    /**
     * The mark for {@code down}, a unit vector in the world, seen by a camera whose look, up and left are {@code forward}, {@code up} and
     * {@code left} (vanilla's {@code Camera} vectors, which carry its roll).
     */
    public static Mark of(Vector3dc down, Vector3dc forward, Vector3dc up, Vector3dc left) {
        double right = -down.dot(left);
        double screenDown = -down.dot(up);
        double ahead = down.dot(forward);
        double across = Math.sqrt(right * right + screenDown * screenDown);
        if (across < ACROSS_FROM) {
            return new Mark(ahead >= 0.0 ? Kind.AHEAD : Kind.BEHIND, 0.0, 0.0, across);
        }
        return new Mark(Kind.ARROW, right / across, screenDown / across, Math.min(1.0, across));
    }

    /** The arrow's length in pixels for a mark whose share across the screen is {@code across}, up to {@code longest}: never under 4. */
    static int length(double across, int longest) {
        return Math.max(4, (int) Math.round(across * longest));
    }

    /** The label over the box: its lang key and colour. */
    public record Label(String key, int colour) {}

    /** What stands over the box: "BOOTS", bright, while the body's Mag Boots are what holds it; "DOWN", dim, otherwise. */
    public static Label label(boolean boots) {
        return boots ? new Label("hud.void_reclaimer.held_boots", com.voidreclaimer.client.screen.Kit.ACCENT)
                : new Label("hud.void_reclaimer.held_down", com.voidreclaimer.client.screen.Kit.DIM);
    }
}
