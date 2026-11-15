package com.voidreclaimer.client.hud;

/**
 * The size of the HUD's corner pieces (docs/design/ui.md, "Config"): the client config's {@code hud.hudScale} draws the top left (the dust
 * meter and the pinned objective) and the top right (the signal bars and map) as if the GUI scale were {@code drawn}, so the pose scales by
 * {@code drawn / gui} and every GUI pixel stays a whole number of screen pixels (the style guide's pixel grid). 0 follows the GUI scale.
 * The other pieces keep the GUI scale. Pure, so {@code HudScaleTest} and {@code HudSlotsTest} can check it; {@link HudCorners} sets the
 * pose.
 *
 * <p>A corner piece measures in its own frame, the GUI's pixels divided by the factor. The methods turn an edge between that frame and the
 * GUI's, rounding outwards where something keeps clear of the edge, so nothing meets by a pixel.
 */
public record HudScale(int drawn, int gui) {
    /** The largest GUI scale the corners are drawn at: the top of ClientConfig's range. */
    public static final int MAX = 6;
    /** The corners at the GUI scale. */
    public static final HudScale NONE = new HudScale(1, 1);
    /** The dust meter's rows with the built-in dust kinds; a datapack can add more. */
    static final int BUILT_IN_KINDS = 4;
    /** The top left corner's size in its frame: the pinned objective's width, and the dust meter's built-in rows with it under them. */
    static final int TOP_LEFT_WIDTH = PinnedObjectiveLayout.X + PinnedObjectiveLayout.WIDTH;
    static final int TOP_LEFT_HEIGHT = topLeftHeight(BUILT_IN_KINDS);

    /** The top left corner's height in its frame with {@code kinds} rows in the dust meter and the pinned objective under them. */
    static int topLeftHeight(int kinds) {
        return DustMeterLayer.bottom(Math.max(0, kinds)) + PinnedObjectiveLayout.GAP + PinnedObjectiveLayout.HEIGHT;
    }

    /** The corners' scale for the setting {@code setting} (0 to {@link #MAX}, 0 following it) at the GUI scale {@code guiScale}. */
    public static HudScale of(int guiScale, int setting) {
        if (setting <= 0 || guiScale <= 0 || setting == guiScale) {
            return NONE;
        }
        return new HudScale(Math.min(setting, MAX), guiScale);
    }

    /**
     * The top left corner's scale (the dust meter and the pinned objective) on a GUI {@code guiWidth} by {@code guiHeight}: see
     * {@link #fitted}.
     */
    public static HudScale topLeft(int guiScale, int setting, int guiWidth, int guiHeight) {
        return topLeft(guiScale, setting, guiWidth, guiHeight, BUILT_IN_KINDS);
    }

    /**
     * {@link #topLeft(int, int, int, int)} with {@code kinds} rows in the dust meter: a datapack's extra dust kinds make the meter
     * taller, so it grows less to stay in its quarter.
     */
    public static HudScale topLeft(int guiScale, int setting, int guiWidth, int guiHeight, int kinds) {
        return fitted(guiScale, setting, TOP_LEFT_WIDTH, topLeftHeight(kinds), guiWidth / 2, guiHeight / 2);
    }

    /** The top right corner's scale (the signal bars and the map under them): see {@link #fitted}. */
    public static HudScale topRight(int guiScale, int setting, int guiWidth, int guiHeight) {
        return fitted(guiScale, setting, SignalMapperLayer.WIDTH, SignalMapperLayer.HEIGHT, guiWidth / 2, guiHeight / 2);
    }

    /**
     * The scale for a corner {@code width} by {@code height} in its frame: as {@link #of}, but one bigger than the GUI scale grows only as far
     * as it stays within {@code roomWidth} by {@code roomHeight}, a quarter of the screen, so the two corners never meet each other or the
     * pieces at the bottom. It never shrinks below the GUI scale to fit: the GUI scale's own layout is checked by {@code HudSlotsTest}.
     */
    static HudScale fitted(int guiScale, int setting, int width, int height, int roomWidth, int roomHeight) {
        HudScale wanted = of(guiScale, setting);
        if (wanted.drawn <= wanted.gui) {
            return wanted;
        }
        int fits = Math.min(roomWidth * guiScale / width, roomHeight * guiScale / height);
        return of(guiScale, Math.max(guiScale, Math.min(wanted.drawn, fits)));
    }

    /** Whether the corners are drawn at the GUI scale. */
    public boolean none() {
        return drawn == gui;
    }

    /** What the pose scales by. */
    public float factor() {
        return (float) drawn / gui;
    }

    /** A GUI width or x in the corner's frame, rounded down: a screen's width, or a left edge something keeps left of. */
    public int frameNear(int guiPx) {
        return Math.floorDiv(guiPx * gui, drawn);
    }

    /** A GUI bottom or right edge in the corner's frame, rounded up, so what keeps under or right of it still does. */
    public int frameFar(int guiPx) {
        return Math.ceilDiv(guiPx * gui, drawn);
    }

    /** A bottom or right edge in the corner's frame in GUI pixels, rounded up, so what keeps under or right of it still does. */
    public int guiFar(int framePx) {
        return Math.ceilDiv(framePx * drawn, gui);
    }

    /**
     * How far right the top right corner's frame starts, in GUI pixels, for a screen {@code guiWidth} wide: its right edge, at its frame's
     * width, lands on the screen's. A whole number of screen pixels.
     */
    public float rightShift(int guiWidth) {
        return (float) (guiWidth * (gui - drawn)) / gui;
    }
}
