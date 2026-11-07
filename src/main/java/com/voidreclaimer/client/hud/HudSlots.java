package com.voidreclaimer.client.hud;

/**
 * Where the HUD's stacking slots sit (docs/design/ui.md, "HUD slots"). A slot holds pieces in a fixed order, each placed against the one
 * before it, so two never overlap however many show, and each is cut to the room the slot has. Plain numbers, so the overlap test
 * ({@code HudSlotsTest}) needs no game.
 */
public final class HudSlots {
    /** Half the vanilla hotbar's width: it is drawn from the screen's middle less this. */
    public static final int HOTBAR_HALF = 91;
    /** The hotbar's height, up from the bottom of the screen. */
    public static final int HOTBAR_HEIGHT = 22;
    /** Between the hotbar's right end and the stack beside it. */
    public static final int BESIDE_HOTBAR = 5;
    /** Kept clear along the screen's edge. */
    public static final int EDGE = 2;
    /** The top of the stack at the top centre when no boss bar shows. */
    public static final int TOP = 4;
    /** A vanilla boss bar's width and height (its name is over it). */
    public static final int BOSS_WIDTH = 182;
    public static final int BOSS_BAR = 5;
    /** Between the last boss bar and the stack at the top centre. */
    public static final int UNDER_BOSS = 3;
    /** Between the stack at the top centre and the dust meter at the top left. */
    public static final int BESIDE_METER = 4;

    private HudSlots() {}

    /** The left edge of the stack right of the hotbar. */
    public static int rightOfHotbarX(int guiWidth) {
        return guiWidth / 2 + HOTBAR_HALF + BESIDE_HOTBAR;
    }

    /** How wide a piece right of the hotbar may be, to the screen's edge: a longer line is cut. */
    public static int rightOfHotbarRoom(int guiWidth) {
        return Math.max(0, guiWidth - EDGE - rightOfHotbarX(guiWidth));
    }

    /** The tops of pieces {@code heights} tall, stacked upward in order from {@code bottom}: the first is the lowest. */
    public static int[] up(int bottom, int... heights) {
        int[] tops = new int[heights.length];
        int edge = bottom;
        for (int i = 0; i < heights.length; i++) {
            edge -= heights[i];
            tops[i] = edge;
        }
        return tops;
    }

    /** The top of the stack at the top centre, under the boss bars when they show ({@code bossBottom} 0 when none). */
    public static int topCentreTop(int bossBottom) {
        return Math.max(TOP, bossBottom + UNDER_BOSS);
    }

    /** Where the stack at the top centre goes across: from x {@code left}, {@code room} wide, its pieces centred in it. */
    public record Band(int left, int room) {
        public int centre() {
            return left + room / 2;
        }
    }

    /**
     * The band the stack at the top centre goes in, for its widest piece {@code widest}: centred on the screen, moved right just enough to
     * clear the dust meter at the top left ({@code meterRight}, 0 when it isn't shown), and as wide as it can be on both sides of its centre
     * within the screen less its edges. A piece wider than the band is cut.
     */
    public static Band topCentreBand(int guiWidth, int widest, int meterRight) {
        int left = meterRight > 0 ? meterRight + BESIDE_METER : EDGE;
        int right = guiWidth - EDGE;
        int centre = Math.min(Math.max(guiWidth / 2, left + (widest + 1) / 2), (left + right) / 2);
        int half = Math.max(0, Math.min(centre - left, right - centre));
        return new Band(centre - half, 2 * half);
    }

    /** The tops of pieces {@code heights} tall, stacked downward in order from {@code top}: the first is the highest. */
    public static int[] down(int top, int... heights) {
        int[] tops = new int[heights.length];
        int edge = top;
        for (int i = 0; i < heights.length; i++) {
            tops[i] = edge;
            edge += heights[i];
        }
        return tops;
    }
}
