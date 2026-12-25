package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;

class LightTintTest {
    private static final int RED = 0xB02E26;

    @Test
    void aDarkLightShowsItsDyeAsItIs() {
        assertEquals(RED, LightTint.of(RED, false), "a dark light's face is its dye's colour, which on the dim texture reads as a dim light of that colour");
    }

    @Test
    void aDyesAlphaIsIgnoredBecauseABlockTintIsPlainRgb() {
        assertEquals(RED, LightTint.of(0xFF000000 | RED, false));
        assertEquals(LightTint.of(RED, true), LightTint.of(0xFF000000 | RED, true));
    }

    @Test
    void aLitLightIsBrighterInEveryChannelAndKeepsItsHue() {
        int lit = LightTint.of(RED, true);
        for (int shift : new int[] {16, 8, 0}) {
            assertTrue(((lit >> shift) & 255) > ((RED >> shift) & 255), "channel at " + shift + " should be brighter: " + Integer.toHexString(lit));
        }
        assertTrue(((lit >> 16) & 255) > ((lit >> 8) & 255) && ((lit >> 16) & 255) > (lit & 255), "red stays the strongest channel of a lit red light");
    }

    @Test
    void whiteStaysWhiteLitOrNotAndBlackStaysDarkUnlit() {
        assertEquals(0xFFFFFF, LightTint.of(0xFFFFFF, true));
        assertEquals(0xFFFFFF, LightTint.of(0xFFFFFF, false));
        assertEquals(0x000000, LightTint.of(0x000000, false));
    }

    @Test
    void theWhiteDyeIsPureWhiteSoAPlainLightIsDrawnAsItAlwaysWas() {
        assertEquals(0xFFFFFF, LightTint.of(DyeColor.WHITE, false), "white dye's own colour is 0xF9FFFE, which would dim every light a little");
        assertEquals(0xFFFFFF, LightTint.of(DyeColor.WHITE, true));
    }

    @Test
    void everyOtherDyeTintsWithItsOwnColourAndAShiningOneIsNeverDarker() {
        for (DyeColor dye : DyeColor.values()) {
            if (dye == DyeColor.WHITE) {
                continue;
            }
            assertEquals(dye.getTextureDiffuseColor() & 0xFFFFFF, LightTint.of(dye, false), dye + " dark");
            for (int shift : new int[] {16, 8, 0}) {
                assertTrue(((LightTint.of(dye, true) >> shift) & 255) >= ((LightTint.of(dye, false) >> shift) & 255), dye + " lit is darker in the channel at " + shift);
            }
        }
    }

    @Test
    void noChannelLeavesTheRangeForAnyDyeAndALitOneIsNeverDimmer() {
        for (int channel = 0; channel <= 255; channel++) {
            int dye = channel << 16 | (255 - channel) << 8 | channel;
            int lit = LightTint.of(dye, true);
            assertTrue(lit >= 0 && lit <= 0xFFFFFF, "out of range: " + Integer.toHexString(lit));
            for (int shift : new int[] {16, 8, 0}) {
                int was = (dye >> shift) & 255;
                int now = (lit >> shift) & 255;
                assertTrue(now >= was && now <= 255, "channel " + shift + " of " + Integer.toHexString(dye) + " went to " + now);
            }
        }
    }

    @Test
    void theMixIsTheStatedShareOfWhite() {
        assertEquals(0x000000 + Math.round(255 * (float) LightTint.LIT_WHITE) * 0x010101, LightTint.of(0x000000, true), "black lit is the share of white, in every channel");
    }

    /** Red to port and green to starboard have to tell apart: a lit lens keeps its dye's hue, as bright as it goes; the plain one is white. */
    @Test
    void aLitLensIsItsDyeAtFullBrightness() {
        assertEquals(0xFFFFFF, LightTint.lens(DyeColor.WHITE, true));
        for (DyeColor dye : DyeColor.values()) {
            int lit = LightTint.lens(dye, true);
            assertEquals(255, Math.max(lit >> 16 & 255, Math.max(lit >> 8 & 255, lit & 255)), dye + " lit is not as bright as it goes");
            assertEquals(LightTint.of(dye, false), LightTint.lens(dye, false), dye + " dark");
        }
        int red = LightTint.lens(DyeColor.RED, true);
        assertTrue((red >> 16 & 255) > 2 * (red >> 8 & 255) && (red >> 16 & 255) > 2 * (red & 255), "red is " + Integer.toHexString(red));
        int green = LightTint.lens(DyeColor.GREEN, true);
        assertTrue((green >> 8 & 255) > 2 * (green >> 16 & 255) && (green >> 8 & 255) > 2 * (green & 255), "green is " + Integer.toHexString(green) + ": green dye itself is an olive, which brightened is lime");
    }
}
