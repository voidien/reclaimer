package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.screen.Kit;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The gravity circle (the UI redo, docs/design/ui.md, "Redo (2026-12)"; the 12-02 audit: Space Engineers' "circle at bottom right: empty in
 * zero-g; in planetary gravity it fills partially from the 'down' side"): a small ring before the gravity felt's numbers, filled from the
 * side the pull points to on the screen, the more the stronger the pull, the whole disc from 1 g. Where the pull points nearly into or out of
 * the screen ({@link HeldDownMark.Kind#AHEAD}, {@link HeldDownMark.Kind#BEHIND}), the fill grows from the middle instead, dim when the pull
 * points behind the camera. Which pixels fill is pure ({@link #filled}), so {@code GravityCircleTest} checks it.
 */
final class GravityCircle {
    /** The circle's width and height, in a text row's height so the stack's steps stay even. */
    static final int DIAMETER = 9;
    /** The circle and the gap after it, before the numbers. */
    static final int ROOM = DIAMETER + 3;
    private static final double RADIUS = DIAMETER / 2.0;
    /** Under this share of normal gravity the circle still fills its edge, so a weak pull still shows its way. */
    static final double LEAST = 0.15;
    /**
     * The share that fills while a frame holds the body (the held row, {@link GravityHudLine}): half, from the frame's floor side, so the
     * filled half reads as the floor and the empty half as the room over it whatever the pull, which a full circle could not show.
     */
    static final double HELD = 0.5;
    private static final int RING = Kit.DIM;
    private static final int FILL = Kit.ACCENT;
    private static final int FILL_BEHIND = Kit.DIM;

    private GravityCircle() {}

    /** The share of the circle's width that fills for a pull of {@code g} times normal gravity: at least {@link #LEAST}, all from 1 g. */
    static double fill(double g) {
        return g <= 0 ? 0 : Math.max(LEAST, Math.min(1.0, g));
    }

    /** Whether the pixel {@code px}, {@code py} (from the circle's top left) lies in the circle. */
    static boolean inside(int px, int py) {
        double dx = px + 0.5 - RADIUS;
        double dy = py + 0.5 - RADIUS;
        return dx * dx + dy * dy <= RADIUS * RADIUS;
    }

    /**
     * Whether the pixel {@code px}, {@code py} fills for a pull seen as {@code mark} at {@code fill} of the circle ({@link #fill}): across
     * the screen, the pixels whose place along the pull's way is within {@code fill} of the circle's width from its far side; ahead or
     * behind, a disc in the middle whose area is {@code fill} of the circle's.
     */
    static boolean filled(int px, int py, HeldDownMark.Mark mark, double fill) {
        if (fill <= 0 || !inside(px, py)) {
            return false;
        }
        double dx = (px + 0.5 - RADIUS) / RADIUS;
        double dy = (py + 0.5 - RADIUS) / RADIUS;
        if (mark.kind() == HeldDownMark.Kind.ARROW) {
            // Along the pull's way, from -1 (the near side) to 1 (the side it points to).
            double along = dx * mark.x() + dy * mark.y();
            return along >= 1.0 - 2.0 * fill - 1.0e-9;
        }
        return dx * dx + dy * dy <= fill + 1.0e-9;
    }

    /** Draws the circle with its top left at {@code x}, {@code y}: the fill, then the ring's pixels that did not fill. */
    static void draw(GuiGraphics graphics, int x, int y, HeldDownMark.Mark mark, double g) {
        drawShare(graphics, x, y, mark, fill(g));
    }

    /** Draws the circle with {@code fill} of it filled ({@link #filled}), as {@link #draw} does for a pull. */
    static void drawShare(GuiGraphics graphics, int x, int y, HeldDownMark.Mark mark, double fill) {
        int colour = mark.kind() == HeldDownMark.Kind.BEHIND ? FILL_BEHIND : FILL;
        for (int py = 0; py < DIAMETER; py++) {
            for (int px = 0; px < DIAMETER; px++) {
                if (filled(px, py, mark, fill)) {
                    graphics.fill(x + px, y + py, x + px + 1, y + py + 1, colour);
                } else if (edge(px, py)) {
                    graphics.fill(x + px, y + py, x + px + 1, y + py + 1, RING);
                }
            }
        }
    }

    /** Whether the pixel is on the ring: in the circle with a neighbour outside it. */
    static boolean edge(int px, int py) {
        return inside(px, py) && (!inside(px - 1, py) || !inside(px + 1, py) || !inside(px, py - 1) || !inside(px, py + 1));
    }
}
