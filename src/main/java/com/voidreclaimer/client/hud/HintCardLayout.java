package com.voidreclaimer.client.hud;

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

    private HintCardLayout() {}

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

    /** How long a card stays, in milliseconds: its seconds, times the player's Notification Time (Accessibility settings). */
    public static long lastsMs(int seconds, double notificationTime) {
        return Math.round(seconds * 1000.0 * notificationTime);
    }
}
