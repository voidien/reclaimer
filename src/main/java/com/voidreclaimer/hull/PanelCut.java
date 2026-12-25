package com.voidreclaimer.hull;

/**
 * Cuts one flat side of a sliding panel off at the frame its door slides into, so an open door shows nothing past its own opening (the
 * owner's ask of 2026-12-25). Pure: no world and no renderer. A side is four corners in order round it, each with how far along the
 * slide it is, in blocks from its own block's edge away from the frame (0) to the one toward it (1), and its place on the texture.
 */
public final class PanelCut {
    private static final float SAME = 1e-4f;

    private PanelCut() {}

    /**
     * How much of a panel is still in its door's opening: from its trailing edge, in blocks along the slide. 1 or more is all of it, 0 or
     * less none.
     *
     * @param beyond how many blocks of its door lie between it and the frame
     * @param slid how far it has slid, in blocks
     */
    public static float left(int beyond, float slid) {
        return beyond + 1 - slid;
    }

    /**
     * Cuts a side at {@code left}, changing the arrays in place: corners past it come back to it, their texture with them. A side wholly
     * past it goes, but for the panel's leading end, which closes the cut.
     *
     * @param leading whether the side faces the way the panel slides
     * @return whether anything of the side is left to draw
     */
    public static boolean cut(float[] along, float[] u, float[] v, float left, boolean leading) {
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (float at : along) {
            low = Math.min(low, at);
            high = Math.max(high, at);
        }
        if (high <= left + SAME) {
            return true;
        }
        if (high - low < SAME) {
            // Across the slide: nothing of it to shorten.
            java.util.Arrays.fill(along, left);
            return leading;
        }
        if (low >= left - SAME) {
            return false;
        }
        float share = (left - low) / (high - low);
        float[] wasAlong = along.clone();
        float[] wasU = u.clone();
        float[] wasV = v.clone();
        for (int i = 0; i < along.length; i++) {
            if (wasAlong[i] <= left) {
                continue;
            }
            // The corner across the slide from it: the neighbour round the side that is not as far along.
            int before = (i + along.length - 1) % along.length;
            int after = (i + 1) % along.length;
            int across = wasAlong[before] < wasAlong[after] ? before : after;
            along[i] = left;
            u[i] = wasU[across] + (wasU[i] - wasU[across]) * share;
            v[i] = wasV[across] + (wasV[i] - wasV[across]) * share;
        }
        return true;
    }
}
