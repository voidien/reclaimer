package com.voidreclaimer.client.hud;

import javax.annotation.Nullable;

/** Where the hint card goes and how long it stays (docs/design/ui.md, "Hints"). Plain numbers, so a unit test can check them. */
public final class HintCardLayout {
    /** The widest card; on a narrow screen it keeps a gutter each side instead. */
    public static final int MAX_WIDTH = 240;
    public static final int GUTTER = 8;
    /** Text starts here, right of the card's cyan bar, and stops this far from its right edge. */
    public static final int TEXT_X = 8;
    public static final int TEXT_RIGHT = 6;
    public static final int TOP = 6;
    public static final int LINE = 10;
    /**
     * The card's bottom edge sits this far above the bottom of the screen: clear of the hotbar, the health and energy bars, the held
     * item's name (59 up), the falling warning (62 up) and the action bar, whose text starts 72 up.
     */
    public static final int ABOVE = 76;
    /**
     * The widest card while something beside the hotbar rises as high as the card's bottom (the stack right of it at a Helm, the attitude
     * rows left of it on a ship): the hotbar and the gap to the stack right of it, less a pixel, on each side of the middle.
     */
    public static final int BESIDE_WIDTH = 2 * (HudSlots.HOTBAR_HALF + HudSlots.BESIDE_HOTBAR - 1);

    /** Half the crosshair's 15 px box, rounded up, and the gap a card keeps from it. */
    public static final int CROSSHAIR_HALF = 8;
    public static final int CROSSHAIR_GAP = 2;

    private HintCardLayout() {}

    /** Where the card goes: its left edge, its width and its bottom edge. */
    public record Place(int x, int width, int bottom) {}

    /**
     * The action bar line as drawn this frame, its backdrop included, ends exclusive ({@link ActionBarClearance#drawn}): one row in
     * vanilla's place, or up to {@link HudSlots#ACTION_BAR_ROWS} wrapped rows rising from it, or over the crosshair.
     */
    public record Line(int left, int top, int right, int bottom) {
        boolean meets(int x, int top, int width, int bottom) {
            return left < x + width && right > x && this.top < bottom && this.bottom > top;
        }
    }

    /** Between a card raised over the action bar line and the line's backdrop. */
    public static final int LINE_GAP = 2;

    /** {@link #place(int, int, int, Line, java.util.function.IntUnaryOperator)} with no action bar line showing. */
    public static Place place(int guiWidth, int guiHeight, int besideTop, java.util.function.IntUnaryOperator heightFor) {
        return place(guiWidth, guiHeight, besideTop, null, heightFor);
    }

    /**
     * Centred above the hotbar, or, where a centred card would reach the crosshair, right of it, at the same bottom, from just right of
     * the crosshair to the gutter (2026-11-21: on a GUI 240 to about 270 px tall, the default window and 1280 x 720 or 1366 x 768 at their
     * usual scale, the first hints lay across the crosshair). {@code heightFor} gives the card's height at a width, since a narrower
     * card has more lines. While the stacks beside the hotbar reach its height (at a Helm) it stays centred between them. While an
     * action bar {@code line} shows that would meet the card, wrapped onto rows rising past the card's bottom, the card stands
     * {@link #LINE_GAP} over the line's top ({@link #bottom}; 2026-12-03, the T14 saw the card over a red three-row line at 427 x 240), and
     * where that lifts a centred card into the crosshair it goes right of it.
     */
    public static Place place(int guiWidth, int guiHeight, int besideTop, @Nullable Line line, java.util.function.IntUnaryOperator heightFor) {
        int width = width(guiWidth, guiHeight, besideTop);
        int centredX = (guiWidth - width) / 2;
        int height = heightFor.applyAsInt(width);
        int bottom = bottom(guiHeight, line, centredX, width, height);
        if (besideTop < guiHeight - ABOVE || !reachesCrosshair(guiHeight, bottom - height)) {
            return new Place(centredX, width, bottom);
        }
        int x = guiWidth / 2 + CROSSHAIR_HALF + CROSSHAIR_GAP;
        int rightWidth = Math.min(MAX_WIDTH, guiWidth - GUTTER - x);
        return new Place(x, rightWidth, bottom(guiHeight, line, x, rightWidth, heightFor.applyAsInt(rightWidth)));
    }

    /**
     * The bottom edge of a card {@code width} wide and {@code height} tall from {@code x}: {@link #ABOVE} over the screen's bottom, or,
     * where the action bar {@code line} would meet it there, {@link #LINE_GAP} over the line's top.
     */
    public static int bottom(int guiHeight, @Nullable Line line, int x, int width, int height) {
        int bottom = guiHeight - ABOVE;
        if (line == null || !line.meets(x, bottom - height, width, bottom)) {
            return bottom;
        }
        return Math.min(bottom, line.top() - LINE_GAP);
    }

    /** Whether a centred card {@code height} tall would reach the crosshair, or the gap kept under it. */
    public static boolean coversCrosshair(int guiHeight, int height) {
        return reachesCrosshair(guiHeight, y(guiHeight, height));
    }

    /** Whether a card whose top edge is {@code top} reaches the crosshair, or the gap kept under it. */
    static boolean reachesCrosshair(int guiHeight, int top) {
        return top < guiHeight / 2 + CROSSHAIR_HALF + CROSSHAIR_GAP;
    }

    /**
     * The card's width: {@link #MAX_WIDTH}, or {@link #BESIDE_WIDTH} while what stands beside the hotbar reaches above the card's bottom
     * ({@code besideTop}, the highest top there), keeping a gutter each side on a narrow screen.
     */
    public static int width(int guiWidth, int guiHeight, int besideTop) {
        int widest = besideTop < guiHeight - ABOVE ? BESIDE_WIDTH : MAX_WIDTH;
        return Math.min(widest, guiWidth - 2 * GUTTER);
    }

    public static int textWidth(int width) {
        return width - TEXT_X - TEXT_RIGHT;
    }

    /** The card's height for so many lines of title and text, as the milestone toast is laid out. */
    public static int height(int titleLines, int textLines) {
        return TOP + LINE * titleLines + 2 + LINE * textLines + 3;
    }

    /** The card's top edge, centred above the hotbar. */
    public static int y(int guiHeight, int height) {
        return guiHeight - ABOVE - height;
    }

    /**
     * Whether a card {@code height} tall would reach up into a block centred over it whose bottom edge is {@code blockBottom}, as the
     * docking readout under the crosshair does on a screen under about 360 GUI px tall. The card then waits until the block goes.
     */
    public static boolean reaches(int guiHeight, int height, int blockBottom) {
        return y(guiHeight, height) < blockBottom;
    }

    /**
     * Whether the card, its top edge at {@code top}, waits, its time held, and shows once it can: while the docking readout shows and the
     * card would reach it ({@link #reaches}), or where standing over a wrapped action bar line would lift it past the screen's top (a long
     * hint on a short screen over tall stacks).
     */
    public static boolean waits(int guiHeight, int top, boolean docking) {
        return top < 0 || docking && top < DockingLayer.bottom(guiHeight);
    }

    /**
     * Whether a card shown {@code shownMs} ago, {@code heldMs} of that spent waiting behind the docking readout, is still up: its time
     * ({@link #lastsMs}) counts only while it could show. Once it is not, a hint with an {@code until} folds under the pinned objective.
     */
    public static boolean up(long shownMs, long heldMs, int seconds, double notificationTime) {
        return shownMs - heldMs < lastsMs(seconds, notificationTime);
    }

    /** How long a card stays, in milliseconds: its seconds, times the player's Notification Time (Accessibility settings). */
    public static long lastsMs(int seconds, double notificationTime) {
        return Math.round(seconds * 1000.0 * notificationTime);
    }
}
