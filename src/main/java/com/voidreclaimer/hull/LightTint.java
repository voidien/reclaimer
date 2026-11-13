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

    private static int channel(int packed, boolean lit) {
        int value = packed & 255;
        return lit ? (int) Math.round(value + (255 - value) * LIT_WHITE) : value;
    }
}
