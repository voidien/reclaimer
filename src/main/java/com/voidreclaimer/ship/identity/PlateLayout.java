package com.voidreclaimer.ship.identity;

import javax.annotation.Nullable;

/**
 * How plates that join share one name ({@link RegistryPlateBlock}). Pure. Rows of plates one above the other that begin and end at the same
 * columns are one plate, whose top left one draws the letters over all of it; a row that sticks out begins another. So however plates are
 * laid, each belongs to one rectangle and no two names lie over each other.
 */
public final class PlateLayout {
    /** The most plates counted along a row, and rows counted down. */
    public static final int MOST = 32;
    /** The room round the letters, in blocks: inside the rim. */
    private static final float MARGIN = 0.125f;
    /** The number's height as a share of the letters' room, and the gap over it. */
    private static final float NUMBER_SHARE = 0.26f, GAP_SHARE = 0.08f;

    /** Whether a plate that joins is {@code across} columns to a reader's right of the one asked about and {@code down} rows below it. */
    @FunctionalInterface
    public interface Plates {
        boolean at(int across, int down);
    }

    /** A joined plate's size, in blocks. */
    public record Size(int wide, int high) {}

    /** A line of letters: its middle, in blocks right of and up from the joined plate's middle, and how many blocks one of the font's pixels is. */
    public record Line(float up, float scale) {}

    private PlateLayout() {}

    /** The size of the joined plate whose top left one is at 0, 0, or null when that one is not the top left of one. */
    @Nullable
    public static Size size(Plates plates) {
        if (plates.at(-1, 0)) {
            return null;
        }
        int wide = 1;
        while (wide < MOST && plates.at(wide, 0)) {
            wide++;
        }
        if (spans(plates, wide, -1)) {
            return null;
        }
        int high = 1;
        while (high < MOST && spans(plates, wide, high)) {
            high++;
        }
        return new Size(wide, high);
    }

    /** Whether the row {@code down} has plates from column 0 to {@code wide}, and none either side of them. */
    private static boolean spans(Plates plates, int wide, int down) {
        for (int across = 0; across < wide; across++) {
            if (!plates.at(across, down)) {
                return false;
            }
        }
        return !plates.at(-1, down) && (wide == MOST || !plates.at(wide, down));
    }

    /** The name on a plate of {@code size}: as large as its width in the font ({@code pixels}) and the room over the number let it be. */
    public static Line name(Size size, int pixels, int lineHeight, boolean number) {
        float room = size.high() - 2 * MARGIN;
        float high = number ? room * (1 - NUMBER_SHARE - GAP_SHARE) : room;
        return new Line(size.high() / 2f - MARGIN - high / 2, scale(size, pixels, lineHeight, high));
    }

    /** The number under it, or in the middle of a plate whose vessel has no name. */
    public static Line number(Size size, int pixels, int lineHeight, boolean named) {
        float room = size.high() - 2 * MARGIN;
        float high = named ? room * NUMBER_SHARE : room;
        return new Line(-size.high() / 2f + MARGIN + high / 2, scale(size, pixels, lineHeight, high));
    }

    private static float scale(Size size, int pixels, int lineHeight, float high) {
        return Math.min(high / lineHeight, (size.wide() - 2 * MARGIN) / Math.max(1, pixels));
    }
}
