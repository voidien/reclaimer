package com.voidreclaimer.client.hud;

/**
 * A bearing at the screen's edge: a point the projection put anywhere on the screen, pushed out along its way from the screen's middle to
 * the border, and that way as an angle, so an arrow there can point along it. Pure, for tests.
 */
public final class EdgeBearing {
    private EdgeBearing() {}

    /**
     * @param x     GUI x at the border
     * @param y     GUI y at the border
     * @param angle the way out from the middle, in radians, as {@code atan2(dy, dx)} with GUI y growing downwards
     */
    public record Bearing(int x, int y, double angle) {}

    /**
     * Where the point ({@code px}, {@code py}) lands on a {@code width} by {@code height} screen's border, keeping {@code margin} from the
     * top and sides and {@code bottomMargin} from the bottom, as {@link ScreenProjection} does; a point in the very middle goes to the top.
     */
    public static Bearing of(int px, int py, int width, int height, int margin, int bottomMargin) {
        double cx = width / 2.0;
        double cy = height / 2.0;
        double dx = px - cx;
        double dy = py - cy;
        if (Math.abs(dx) < 1.0 && Math.abs(dy) < 1.0) {
            dx = 0.0;
            dy = -1.0;
        }
        double halfW = Math.max(cx - margin, 0.0);
        double halfH = Math.max(dy > 0 ? (height - bottomMargin) - cy : cy - margin, 0.0);
        double scale = Math.min(halfW / Math.max(Math.abs(dx), 1.0E-6), halfH / Math.max(Math.abs(dy), 1.0E-6));
        int x = (int) Math.round(Math.min(Math.max(cx + dx * scale, margin), width - margin));
        int y = (int) Math.round(Math.min(Math.max(cy + dy * scale, margin), height - bottomMargin));
        return new Bearing(x, y, Math.atan2(dy, dx));
    }
}
