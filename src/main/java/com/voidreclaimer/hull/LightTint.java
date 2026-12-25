package com.voidreclaimer.hull;

import net.minecraft.world.item.DyeColor;

/**
 * The tint of a dyed ship light's face, as pure maths so it is tested without the game. A dye's own colour is dark (red is 0xB02E26), and a
 * light that shines should read bright, so a lit light's tint is the dye's with {@link #LIT_WHITE} of white mixed in; a dark light shows
 * the dye as it is, which on its dim texture reads as a dim light of that colour. White dye is the plain light.
 */
public final class LightTint {
    /** How much of a lit light's tint is white, 0 to 1. */
    static final double LIT_WHITE = 0.4;

    /** How much of a lit lens's tint is white. */
    static final double LENS_WHITE = 0.2;

    private LightTint() {}

    /** The 0xRRGGBB a ship light's face is tinted with: {@code dye} is a dye's texture colour (any alpha is ignored), {@code lit} whether the light shines. */
    public static int of(int dye, boolean lit) {
        int red = channel(dye >> 16, lit);
        int green = channel(dye >> 8, lit);
        int blue = channel(dye, lit);
        return red << 16 | green << 8 | blue;
    }

    /** The tint for {@code dye}: white is the plain light, so it tints with pure white and not white dye's own 0xF9FFFE, which would dim every light a little. */
    public static int of(DyeColor dye, boolean lit) {
        return of(dye == DyeColor.WHITE ? 0xFFFFFF : dye.getTextureDiffuseColor(), lit);
    }

    /**
     * The tint of a Nav Light's lens: lit, the colour the dye gives a sign's text, as bright as it goes with only {@link #LENS_WHITE} of white, so red
     * and green tell apart from afar. Green dye's own colour is an olive, which brightened is lime; black has no brighter text colour, so it keeps its own.
     */
    public static int lens(DyeColor dye, boolean lit) {
        if (!lit) {
            return of(dye, false);
        }
        int colour = dye == DyeColor.BLACK ? of(dye, false) : dye.getTextColor();
        int top = Math.max(1, Math.max(colour >> 16 & 255, Math.max(colour >> 8 & 255, colour & 255)));
        int out = 0;
        for (int shift : new int[] {16, 8, 0}) {
            out |= (int) Math.round((colour >> shift & 255) * 255.0 / top * (1 - LENS_WHITE) + 255 * LENS_WHITE) << shift;
        }
        return out;
    }

    private static int channel(int packed, boolean lit) {
        int value = packed & 255;
        return lit ? (int) Math.round(value + (255 - value) * LIT_WHITE) : value;
    }
}
