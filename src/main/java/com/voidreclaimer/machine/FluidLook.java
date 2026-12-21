package com.voidreclaimer.machine;

/**
 * How our fluids poured into the world are tinted (the owner's answer of 2026-12-21, n1221h-fluid-look: water's textures tinted, as in
 * tanks; the gases see-through and shimmering). A liquid keeps its tint as it is. A gas (a fluid type lighter than air) is drawn faint, at
 * {@link #GAS_ALPHA}, and each block of it is lightened toward white by its own share of up to {@link #SHIMMER_PERCENT}%, so a cloud of gas
 * blocks is speckled rather than one flat colour; water's still texture moves under it, and the blocks give off glints
 * ({@link PouredFluid}). Pure, for the client's fluid extension and the glints. Tanks and pipes are not drawn through here: they keep the fluid's plain tint.
 */
public final class FluidLook {
    /** A gas block's opacity, out of 255: about three-eighths, where water's own tint is fully opaque and its texture's alpha sets its look. */
    public static final int GAS_ALPHA = 0x60;
    /** The most a gas block is lightened toward white, in percent; each block gets its own share, 0 to this, from its position. */
    public static final int SHIMMER_PERCENT = 35;

    private FluidLook() {}

    /** The ARGB tint for a block of a fluid whose plain tint is {@code tint}, at x, y, z; {@code gas} for a fluid lighter than air. */
    public static int worldTint(int tint, boolean gas, int x, int y, int z) {
        if (!gas) {
            return tint;
        }
        int share = SHIMMER_PERCENT * speckle(x, y, z) / 255;
        int r = lighten(tint >> 16 & 0xFF, share);
        int g = lighten(tint >> 8 & 0xFF, share);
        int b = lighten(tint & 0xFF, share);
        return GAS_ALPHA << 24 | r << 16 | g << 8 | b;
    }

    /** A gas glint's colour, red, green and blue from 0 to 1: the fluid's own colour, lightened by the most a block is. */
    public static float[] glintColour(int tint) {
        return new float[] {
            lighten(tint >> 16 & 0xFF, SHIMMER_PERCENT) / 255f,
            lighten(tint >> 8 & 0xFF, SHIMMER_PERCENT) / 255f,
            lighten(tint & 0xFF, SHIMMER_PERCENT) / 255f};
    }

    private static int lighten(int channel, int percent) {
        return channel + (255 - channel) * percent / 100;
    }

    /** A steady 0..255 from a block position: the same block always gets the same speckle, neighbours rarely the same. */
    static int speckle(int x, int y, int z) {
        int h = x * 0x27D4EB2D ^ y * 0x165667B1 ^ z * 0x9E3779B9;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        return h >>> 24;
    }
}
