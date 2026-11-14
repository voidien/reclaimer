package com.voidreclaimer.client.hud;

import com.voidreclaimer.display.HoloMapImage;

/**
 * Where a mark goes on a {@link HoloMapImage} picture (black holes Phase 3 PR 1b, the Signal Map's found black holes): where it lies when
 * a whole {@link #SIZE}-pixel mark fits there, else on the map's rim in its direction, so a black hole off the map still shows its bearing.
 * Pure, so it is unit-tested.
 */
public final class MapMarks {
    /** How wide a mark is, in the map's pixels ({@code MarkerShape.BLACK_HOLE}'s five). */
    public static final int SIZE = 5;
    private static final int HALF = SIZE / 2;

    /** A mark's middle in the map's pixels, from its top left; {@code rim} when it stands for something past the map's edge. */
    public record Spot(int x, int y, boolean rim) {}

    private MapMarks() {}

    /** The spot of something {@code east} and {@code south} blocks from the middle of a map reaching {@code radius} blocks each way. */
    public static Spot place(double east, double south, int radius) {
        int x = HoloMapImage.pixel(east, radius);
        int y = HoloMapImage.pixel(south, radius);
        if (fits(x) && fits(y)) {
            return new Spot(x, y, false);
        }
        double far = Math.max(Math.abs(east), Math.abs(south));
        double middle = HoloMapImage.SIZE / 2.0;
        // From the map's middle (a pixel boundary) to the middle of the last pixel a whole mark's middle can take, the same both ways.
        double reach = middle - HALF - 0.5;
        return new Spot(clamp((int) Math.floor(middle + east / far * reach)), clamp((int) Math.floor(middle + south / far * reach)), true);
    }

    private static boolean fits(int pixel) {
        return pixel >= HALF && pixel < HoloMapImage.SIZE - HALF;
    }

    private static int clamp(int pixel) {
        return Math.max(HALF, Math.min(HoloMapImage.SIZE - HALF - 1, pixel));
    }
}
