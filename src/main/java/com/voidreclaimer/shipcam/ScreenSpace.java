package com.voidreclaimer.shipcam;

import javax.annotation.Nullable;

/**
 * Where a program's objects fall on a joined Video Screen (ship cameras PR 11, {@code cam-screen-display}): every place and size in the
 * screen's own pixels, {@link #PIXELS} to a block, from the joined face's top-left corner as a viewer sees it, x to the right and y down,
 * as a monitor's cells and a GUI count. A layer in {@code "0..1"} gives shares of the whole joined screen's width (x) or height (y),
 * turned into pixels here, its offset and its objects alike; a text's size and a line's width are shares of the height. What falls off
 * the face is cut away ({@link #clip}, {@link #clipLine}). Pure: the renderer and the tests share it.
 */
public final class ScreenSpace {
    /** The screen's pixels to a block: a 1 by 1 screen is 32 by 32, the biggest joined one, 8 by 6, 256 by 192. */
    public static final int PIXELS = 32;
    /** The font's own line, in pixels: a text or gauge with no size given is this high. */
    public static final float LINE = 9;
    /** A line with no width given is one pixel wide. */
    public static final float THIN = 1;

    private ScreenSpace() {}

    /** The joined screen's width in pixels, {@code wide} screens across. */
    public static int width(int wide) {
        return wide * PIXELS;
    }

    /** The joined screen's height in pixels, {@code high} screens up. */
    public static int height(int high) {
        return high * PIXELS;
    }

    /** A place or size along x in a layer of {@code share} units, in pixels of a joined screen {@code wide} screens across. */
    public static float x(boolean share, float value, int wide) {
        return share ? value * width(wide) : value;
    }

    /** A place or size along y (a text's size, a line's width too) in a layer of {@code share} units, in pixels of a screen {@code high} up. */
    public static float y(boolean share, float value, int high) {
        return share ? value * height(high) : value;
    }

    /** A box in pixels: from its top-left corner, {@code w} across and {@code h} down. */
    public record Box(float x, float y, float w, float h) {}

    /** {@code box} cut to the joined face {@code width} by {@code height} pixels; null when none of it is on the face. */
    public static @Nullable Box clip(Box box, float width, float height) {
        float left = Math.max(0, Math.min(box.x(), box.x() + box.w())), right = Math.min(width, Math.max(box.x(), box.x() + box.w()));
        float top = Math.max(0, Math.min(box.y(), box.y() + box.h())), bottom = Math.min(height, Math.max(box.y(), box.y() + box.h()));
        return right > left && bottom > top ? new Box(left, top, right - left, bottom - top) : null;
    }

    /**
     * The four edges of a rectangle's outline {@code thick} pixels wide, inside it: top, bottom, left and right, the sides between the top
     * and the bottom so no corner is drawn twice; a rectangle no bigger than two edges is filled whole.
     */
    public static Box[] edges(Box box, float thick) {
        if (box.w() <= 2 * thick || box.h() <= 2 * thick) {
            return new Box[] {box};
        }
        return new Box[] {new Box(box.x(), box.y(), box.w(), thick), new Box(box.x(), box.y() + box.h() - thick, box.w(), thick),
                new Box(box.x(), box.y() + thick, thick, box.h() - 2 * thick), new Box(box.x() + box.w() - thick, box.y() + thick, thick, box.h() - 2 * thick)};
    }

    /** A line's ends, in pixels. */
    public record Segment(float x, float y, float x2, float y2) {}

    /**
     * {@code line} cut to the joined face {@code width} by {@code height} pixels (Liang and Barsky's way); null when none of it is on the
     * face. A line of no length on the face is kept as it is.
     */
    public static @Nullable Segment clipLine(Segment line, float width, float height) {
        float dx = line.x2() - line.x(), dy = line.y2() - line.y();
        float[] p = {-dx, dx, -dy, dy};
        float[] q = {line.x(), width - line.x(), line.y(), height - line.y()};
        float from = 0, to = 1;
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) {
                    return null;
                }
                continue;
            }
            float t = q[i] / p[i];
            if (p[i] < 0) {
                from = Math.max(from, t);
            } else {
                to = Math.min(to, t);
            }
        }
        if (from > to) {
            return null;
        }
        return new Segment(line.x() + from * dx, line.y() + from * dy, line.x() + to * dx, line.y() + to * dy);
    }

    /**
     * The four corners of {@code line} drawn {@code thick} wide on a face {@code width} by {@code height} pixels, as x, y pairs in order
     * round the quad: the width is held to the face's shorter side and every corner is kept on the face, so a wide line, or a line of no
     * length drawn as a square, never reaches past the screen (cam-screen-display's review: a width of 1,024 drew a band 1,024 blocks
     * tall over the world). {@code line} is already cut to the face ({@link #clipLine}).
     */
    public static float[] lineCorners(Segment line, float thick, float width, float height) {
        float half = Math.min(thick, Math.min(width, height)) / 2;
        float dx = line.x2() - line.x(), dy = line.y2() - line.y();
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        float nx, ny, ex, ey;
        if (length < 1e-4f) {
            nx = half;
            ny = 0;
            ex = 0;
            ey = half;
        } else {
            nx = -dy / length * half;
            ny = dx / length * half;
            ex = 0;
            ey = 0;
        }
        float[] corners = {line.x() + nx - ex, line.y() + ny - ey, line.x() - nx - ex, line.y() - ny - ey,
                line.x2() - nx + ex, line.y2() - ny + ey, line.x2() + nx + ex, line.y2() + ny + ey};
        for (int i = 0; i < corners.length; i += 2) {
            corners[i] = Math.clamp(corners[i], 0, width);
            corners[i + 1] = Math.clamp(corners[i + 1], 0, height);
        }
        return corners;
    }

    /** Whether a text line from {@code y}, {@code size} high, stands wholly on a face {@code height} high, and starts on it ({@code x}). */
    public static boolean textFits(float x, float y, float size, float width, float height) {
        return x >= 0 && x < width && y >= 0 && y + size <= height;
    }
}
