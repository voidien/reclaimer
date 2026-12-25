package com.voidreclaimer.hull;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * How a Hangar Door folds ({@link DoorFold}). Pure. A door is seen from the side, in two measures in blocks: how far a point is from the
 * frame the door opens toward, and how far it stands out of the door's plane. Shut, every point is as far from the frame as it was built and
 * stands out by no more than half a leaf's thickness. Open, nothing of the door is left in its opening or stands in front of it: the zigzag
 * has gone past the frame, into the wall, and the two halves lie one on the other, flat on the wall beside the opening.
 */
public final class Folding {
    /** How thick a leaf is, in blocks. */
    public static final float THICK = 1 / 16f;
    /** How long a leaf of the zigzag is, in blocks: a block of the door is two leaves. */
    public static final float LEAF = 0.5f;
    /** How far out of the door's plane the wall beside it reaches, in blocks. */
    public static final float WALL = 0.5f;
    /** How far open a door is when its first half's hinge has come out to the front of the wall. */
    private static final float HINGE_OUT = 0.6f;

    private Folding() {}

    /**
     * Where a leaf is: turned by {@code turn} about the point of it that is {@code pivot} from the frame when shut, which now is at
     * {@code from} from the frame and {@code out} of the door's plane.
     */
    public record Leaf(float pivot, float from, float out, float turn) {
        /** How far from the frame a point now is that was {@code shut} from it, {@code side} out of the door's plane. */
        public float fromFrame(float shut, float side) {
            return from + (shut - pivot) * (float) Math.cos(turn) - side * (float) Math.sin(turn);
        }

        /** How far out of the door's plane that point now is. */
        public float outOf(float shut, float side) {
            return out + (shut - pivot) * (float) Math.sin(turn) + side * (float) Math.cos(turn);
        }
    }

    /** How much of a leaf's length a zigzag takes along the door: all of it shut, its thickness open, when the leaves lie flat on each other. */
    static float pitch(float openness) {
        return 1f - openness * (1f - THICK / LEAF);
    }

    /** The zigzag's leaf {@code at}, counted from the frame, in a door {@code width} blocks long: each hinged to the next, every other one turned the other way. */
    public static Leaf zigzag(int at, int width, float openness) {
        float pitch = pitch(openness);
        // What the folded leaves still take, and half a leaf's thickness, goes past the frame, evenly as the door opens.
        float sunk = width * (pitch - (1f - openness)) + openness * THICK / 2f;
        float turn = (float) Math.acos(Math.clamp(pitch, 0f, 1f));
        float middle = (at + 0.5f) * LEAF;
        return new Leaf(middle, middle * pitch - sunk, 0f, (at & 1) == 0 ? turn : -turn);
    }

    /**
     * One of two halves of a door {@code width} long: the one at the frame, or the one that hangs from it. They fold out in front with the door's
     * free end going to the frame, and swing on past square until both lie flat on the wall, the second half on the first.
     */
    public static Leaf half(boolean atFrame, int width, float openness) {
        float half = width / 2f;
        float left = 1f - openness;
        // The first half's hinge comes out of the door's plane to just in front of the wall, so that the half can lie on it.
        float hinge = (WALL + THICK / 2f + 1 / 64f) * Math.min(1f, openness / HINGE_OUT);
        // The line from that hinge to the door's free end swings from along the door to straight out, mostly once the opening is nearly clear.
        float swing = (float) Math.PI / 2f * openness * openness * openness;
        float bend = (float) Math.acos(Math.clamp(left, 0f, 1f));
        float turn = swing + bend;
        if (atFrame) {
            return new Leaf(0f, 0f, hinge, turn);
        }
        float along = (float) Math.cos(turn);
        float out = (float) Math.sin(turn);
        // The second half lies beside the first, on the side away from the wall, by a leaf's thickness once they are together.
        float beside = THICK * openness;
        return new Leaf(half, half * along + beside * out, hinge + half * out - beside * along, swing - bend);
    }

    /**
     * The blocks in front of a door and of the wall past its frame that its two halves pass through on their way: {@code fromFrame}, below 0 for a
     * block past the frame, and {@code out} from 1, the row in front of the door. As pairs, for each column of the door.
     */
    public static List<int[]> swept(int width) {
        BitSet seen = new BitSet();
        List<int[]> cells = new ArrayList<>();
        int steps = 24 * width;
        for (int step = 0; step <= steps; step++) {
            float openness = (float) step / steps;
            for (int half = 0; half < 2; half++) {
                Leaf leaf = half(half == 0, width, openness);
                for (int i = 0; i <= 8 * width; i++) {
                    float shut = leaf.pivot() + i / 16f;
                    // Its middle, not its skin: a half that only brushes a block's face is not in its way.
                    int from = (int) Math.floor(leaf.fromFrame(shut, 0f));
                    int out = (int) Math.floor(leaf.outOf(shut, 0f) + WALL - 1e-3f);
                    int key = (from + width) * 64 + out;
                    if (out >= 1 && from >= -width && !seen.get(key)) {
                        seen.set(key);
                        cells.add(new int[] {from, out});
                    }
                }
            }
        }
        return cells;
    }

    /**
     * A flat side with everything on one side of a plane cut off: corners of {@code stride} numbers each, in order round it, kept where the number
     * {@code by} of a corner is at least {@code at} (at most, if not {@code above}); a new corner on the plane has every number in between.
     */
    public static float[] cut(float[] corners, int stride, int by, float at, boolean above) {
        int count = corners.length / stride;
        float[] out = new float[(count + 2) * stride];
        int made = 0;
        for (int i = 0; i < count; i++) {
            int a = i * stride;
            int b = (i + 1) % count * stride;
            float from = above ? corners[a + by] - at : at - corners[a + by];
            float to = above ? corners[b + by] - at : at - corners[b + by];
            if (from >= 0f) {
                System.arraycopy(corners, a, out, made++ * stride, stride);
            }
            if (from > 0f && to < 0f || from < 0f && to > 0f) {
                float share = from / (from - to);
                for (int k = 0; k < stride; k++) {
                    out[made * stride + k] = corners[a + k] + (corners[b + k] - corners[a + k]) * share;
                }
                made++;
            }
        }
        return made < 3 ? new float[0] : java.util.Arrays.copyOf(out, made * stride);
    }
}
