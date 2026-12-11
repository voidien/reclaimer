package com.voidreclaimer.client.hud;

import java.util.ArrayList;
import java.util.List;

/**
 * The size of the HUD's corner pieces (docs/design/ui.md, "Config"): the client config's {@code hud.hudScale} draws the top left (the pinned
 * objective; the dust meter left it for the body's cluster in the UI redo) and the top right (the signal bars and map) as if the GUI scale were {@code drawn}, so the pose scales by
 * {@code drawn / gui} and every GUI pixel stays a whole number of screen pixels (the style guide's pixel grid). 0 follows the GUI scale.
 * The other pieces keep the GUI scale. Pure, so {@code HudScaleTest} and {@code HudSlotsTest} can check it; {@link HudCorners} sets the
 * pose.
 *
 * <p>Each cluster may have its own size ({@code hud.clusterScales}, the owner's answer n1211b-q-cluster-scale): entries {@code "cluster=size"}
 * for {@link #TOP_LEFT}, {@link #TOP_RIGHT}, {@link #BOTTOM_LEFT} (the body's cluster) and {@link #BOTTOM_RIGHT} (the vessel's). None, or 0,
 * and the top corners follow {@code hud.hudScale} while the bottom clusters keep the GUI scale. A bottom cluster grows only as far as its room
 * beside the hotbar, and the screen's height, stay as big in its frame as on the smallest screen ({@link #CLUSTER_GAP}), so it never reaches
 * the hotbar.
 *
 * <p>A corner piece measures in its own frame, the GUI's pixels divided by the factor. The methods turn an edge between that frame and the
 * GUI's, rounding outwards where something keeps clear of the edge, so nothing meets by a pixel.
 */
public record HudScale(int drawn, int gui) {
    /** The largest GUI scale the corners are drawn at: the top of ClientConfig's range. */
    public static final int MAX = 6;
    /** The corners at the GUI scale. */
    public static final HudScale NONE = new HudScale(1, 1);
    /** The top left corner's size in its frame: the pinned objective's width, and its foot where it sits highest. */
    static final int TOP_LEFT_WIDTH = PinnedObjectiveLayout.X + PinnedObjectiveLayout.WIDTH;
    static final int TOP_LEFT_HEIGHT = PinnedObjectiveLayout.y(0, Integer.MAX_VALUE) + PinnedObjectiveLayout.HEIGHT;

    /** The clusters' names in {@code hud.clusterScales}. */
    public static final String TOP_LEFT = "top_left";
    public static final String TOP_RIGHT = "top_right";
    public static final String BOTTOM_LEFT = "bottom_left";
    public static final String BOTTOM_RIGHT = "bottom_right";
    /**
     * The least a bottom cluster's frame keeps, so its layout holds as on the smallest screen (320 x 240, {@code HudSlotsTest}): the gap from
     * the screen's side to the hotbar, and the screen's height.
     */
    static final int CLUSTER_GAP = 320 / 2 - HudSlots.HOTBAR_HALF;
    static final int CLUSTER_HEIGHT = 240;

    /**
     * The size set for {@code cluster} in {@code entries} ({@code "cluster=size"}, the last one counting), or {@code fallback} when it has
     * none, 0, or one that is not a whole number from 0 to {@link #MAX}.
     */
    public static int clusterSetting(List<? extends String> entries, String cluster, int fallback) {
        int found = 0;
        for (String entry : entries) {
            int eq = entry.indexOf('=');
            if (eq < 0 || !entry.substring(0, eq).trim().equals(cluster)) {
                continue;
            }
            try {
                int size = Integer.parseInt(entry.substring(eq + 1).trim());
                found = size >= 0 && size <= MAX ? size : 0;
            } catch (NumberFormatException e) {
                found = 0;
            }
        }
        return found > 0 ? found : fallback;
    }

    /** {@code entries} with {@code cluster}'s size set to {@code size}: its old entries gone, and none for 0. The others keep their order. */
    public static List<String> withCluster(List<? extends String> entries, String cluster, int size) {
        List<String> out = new ArrayList<>(entries.size() + 1);
        for (String entry : entries) {
            int eq = entry.indexOf('=');
            if (eq < 0 || !entry.substring(0, eq).trim().equals(cluster)) {
                out.add(entry);
            }
        }
        if (size > 0) {
            out.add(cluster + "=" + Math.min(size, MAX));
        }
        return out;
    }

    /** The setting after {@code setting}, as the HUD Settings screen's corner size steps it: 0 (following the GUI scale), then 1 to {@link #MAX}, then 0 again. */
    public static int next(int setting) {
        return setting < 0 || setting >= MAX ? 0 : setting + 1;
    }

    /** The corners' scale for the setting {@code setting} (0 to {@link #MAX}, 0 following it) at the GUI scale {@code guiScale}. */
    public static HudScale of(int guiScale, int setting) {
        if (setting <= 0 || guiScale <= 0 || setting == guiScale) {
            return NONE;
        }
        return new HudScale(Math.min(setting, MAX), guiScale);
    }

    /** The top left corner's scale (the pinned objective) on a GUI {@code guiWidth} by {@code guiHeight}: see {@link #fitted}. */
    public static HudScale topLeft(int guiScale, int setting, int guiWidth, int guiHeight) {
        return fitted(guiScale, setting, TOP_LEFT_WIDTH, TOP_LEFT_HEIGHT, guiWidth / 2, guiHeight / 2);
    }

    /** The top right corner's scale (the signal bars and the map under them): see {@link #fitted}. */
    public static HudScale topRight(int guiScale, int setting, int guiWidth, int guiHeight) {
        return fitted(guiScale, setting, SignalMapperLayer.WIDTH, SignalMapperLayer.HEIGHT, guiWidth / 2, guiHeight / 2);
    }

    /** The gap from the screen's left edge to the hotbar, in GUI px. */
    public static int leftGap(int guiWidth) {
        return guiWidth / 2 - HudSlots.HOTBAR_HALF;
    }

    /** The gap from the hotbar to the screen's right edge, in GUI px. */
    public static int rightGap(int guiWidth) {
        return guiWidth - guiWidth / 2 - HudSlots.HOTBAR_HALF;
    }

    /** The body's cluster at the bottom left: as big as {@code setting} while its frame keeps {@link #CLUSTER_GAP} left of the hotbar and {@link #CLUSTER_HEIGHT}. */
    public static HudScale bottomLeft(int guiScale, int setting, int guiWidth, int guiHeight) {
        return fitted(guiScale, setting, CLUSTER_GAP, CLUSTER_HEIGHT, leftGap(guiWidth), guiHeight);
    }

    /** The vessel's cluster at the bottom right: as {@link #bottomLeft}, right of the hotbar. */
    public static HudScale bottomRight(int guiScale, int setting, int guiWidth, int guiHeight) {
        return fitted(guiScale, setting, CLUSTER_GAP, CLUSTER_HEIGHT, rightGap(guiWidth), guiHeight);
    }

    /**
     * The scale for a corner {@code width} by {@code height} in its frame: as {@link #of}, but one bigger than the GUI scale grows only as far
     * as it stays within {@code roomWidth} by {@code roomHeight}: a quarter of the screen for a top corner, so the two corners never meet each
     * other or the pieces at the bottom; the gap to the hotbar and the screen's height for a bottom cluster. It never shrinks below the GUI scale to fit: the GUI scale's own layout is checked by {@code HudSlotsTest}.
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

    /*
     * A cluster scaled about the screen's bottom (or right edge) keeps measuring from the GUI's height (or width), as the top right corner
     * does: the pose moves it by {@link #rightShift} of that size, so the GUI's bottom lands on the screen's. A GUI edge {@code d} px from
     * the bottom stands {@code d * gui / drawn} px from it in the frame.
     */

    /** The frame's y of the GUI's {@code guiY} on a screen {@code guiHeight} tall, rounded up the screen, so what keeps above it (a bottom edge) still does. */
    public int frameAbove(int guiHeight, int guiY) {
        return guiHeight - frameFar(guiHeight - guiY);
    }

    /** As {@link #frameAbove}, rounded down the screen, so what keeps under it (a ceiling) still does. */
    public int frameBelow(int guiHeight, int guiY) {
        return guiHeight - frameNear(guiHeight - guiY);
    }

    /** The GUI's y of a top edge at {@code frameY}, rounded up the screen, so what keeps above it still does. */
    public int guiTop(int guiHeight, int frameY) {
        return guiHeight - guiFar(guiHeight - frameY);
    }

    /** The GUI's x of a left edge at {@code frameX} in a cluster scaled about the screen's right edge, rounded left, so what keeps left of it still does. */
    public int guiLeft(int guiWidth, int frameX) {
        return guiWidth - guiFar(guiWidth - frameX);
    }

    /**
     * How wide a bottom cluster's piece may be in its frame, the gap to the hotbar {@code guiGap} GUI px ({@link #leftGap}, {@link #rightGap}):
     * the gap in the frame less the space beside the hotbar and at the screen's edge, as {@link HudSlots#leftOfHotbarRoom} has it.
     */
    public int clusterRoom(int guiGap) {
        return Math.max(0, frameNear(guiGap) - HudSlots.BESIDE_HOTBAR - HudSlots.EDGE);
    }
}
