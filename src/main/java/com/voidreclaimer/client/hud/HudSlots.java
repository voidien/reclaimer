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
}
