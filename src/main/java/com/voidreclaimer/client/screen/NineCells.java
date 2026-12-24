package com.voidreclaimer.client.screen;

import java.util.ArrayList;
import java.util.List;

/**
 * A nine-slice sprite as at most nine pieces ({@link Kit#frame}): the corners at their own size, the edges stretched along the side and the
 * middle both ways. Vanilla repeats the edges and the middle as tiles of the sprite's own middle, one draw each. No game classes.
 */
final class NineCells {
    private NineCells() {}

    /** A piece at {@code x, y} in the area drawn, {@code width} x {@code height}, showing the part of the sprite at {@code u, v}. */
    record Cell(int x, int y, int width, int height, int u, int v, int uWidth, int vHeight) {}

    /**
     * The pieces of an area {@code width} x {@code height} for a sprite {@code spriteWidth} x {@code spriteHeight} with these borders, which
     * are cut to half the area where it is too small for them, as vanilla does. A piece of no size is left out.
     */
    static List<Cell> of(int width, int height, int spriteWidth, int spriteHeight, int left, int top, int right, int bottom) {
        int l = Math.min(left, width / 2);
        int r = Math.min(right, width / 2);
        int t = Math.min(top, height / 2);
        int b = Math.min(bottom, height / 2);
        int[] xs = {0, l, width - r, width};
        int[] ys = {0, t, height - b, height};
        int[][] us = {{0, l}, {l, spriteWidth - r}, {spriteWidth - r, spriteWidth}};
        int[][] vs = {{0, t}, {t, spriteHeight - b}, {spriteHeight - b, spriteHeight}};
        List<Cell> cells = new ArrayList<>(9);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                int w = xs[column + 1] - xs[column];
                int h = ys[row + 1] - ys[row];
                if (w > 0 && h > 0) {
                    cells.add(new Cell(xs[column], ys[row], w, h, us[column][0], vs[row][0], us[column][1] - us[column][0],
                            vs[row][1] - vs[row][0]));
                }
            }
        }
        return cells;
    }
}
