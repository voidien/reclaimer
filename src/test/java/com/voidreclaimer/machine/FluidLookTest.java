package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Our poured fluids' tint in the world: liquids as they are, gases faint and speckled (n1221h-fluid-look). */
class FluidLookTest {
    private static final int OXYGEN = 0xFFB4C8FF;
    private static final int COOLANT = 0xFF78DCE6;

    @Test
    void aLiquidKeepsItsTintWherever() {
        for (int x = -40; x < 40; x += 7) {
            assertEquals(COOLANT, FluidLook.worldTint(COOLANT, false, x, 64, -x));
        }
    }

    @Test
    void aGasIsDrawnFaint() {
        for (int x = -40; x < 40; x += 7) {
            int tint = FluidLook.worldTint(OXYGEN, true, x, 64, 3 * x);
            assertEquals(FluidLook.GAS_ALPHA, tint >>> 24, "a gas block's alpha at x " + x);
        }
        assertTrue(FluidLook.GAS_ALPHA < 0x80, "a gas is not see-through at alpha " + FluidLook.GAS_ALPHA);
    }

    @Test
    void aGasIsSpeckledBlockByBlockAndSteadyInEach() {
        Set<Integer> tints = new HashSet<>();
        for (int x = 0; x < 4; x++) {
            for (int z = 0; z < 4; z++) {
                int tint = FluidLook.worldTint(OXYGEN, true, x, 70, z);
                assertEquals(tint, FluidLook.worldTint(OXYGEN, true, x, 70, z), "a block's tint changed between two asks");
                tints.add(tint);
            }
        }
        assertTrue(tints.size() >= 8, "16 gas blocks in a square had only " + tints.size() + " tints: not a shimmer");
    }

    @Test
    void aGasIsOnlyLightenedNeverDarkenedOrRecoloured() {
        for (int x = -20; x < 20; x++) {
            int tint = FluidLook.worldTint(OXYGEN, true, x, 5, x * x);
            int r = tint >> 16 & 0xFF;
            int g = tint >> 8 & 0xFF;
            int b = tint & 0xFF;
            assertTrue(r >= 0xB4 && g >= 0xC8 && b == 0xFF, "x " + x + ": " + Integer.toHexString(tint));
            int most = 0xB4 + (0xFF - 0xB4) * FluidLook.SHIMMER_PERCENT / 100;
            assertTrue(r <= most, "x " + x + " lightened past " + FluidLook.SHIMMER_PERCENT + "%: " + Integer.toHexString(tint));
        }
    }

    @Test
    void aGlintIsTheGasColourAtItsLightest() {
        float[] glint = FluidLook.glintColour(OXYGEN);
        assertEquals((0xB4 + (0xFF - 0xB4) * FluidLook.SHIMMER_PERCENT / 100) / 255f, glint[0], 1e-6);
        assertEquals(1f, glint[2], 1e-6);
    }
}
