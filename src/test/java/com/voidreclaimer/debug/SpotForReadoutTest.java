package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SpotForReadoutTest {
    private static final BlockPos ORIGIN = new BlockPos(10, 80, 10);

    @Test
    void aSpotThatFitsGivesItsPlaceSideAndDistance() {
        assertEquals("  void_reclaimer:mech (scale 1.20, 0.72 x 2.16): 10, 80, 9, north, 1.0 blocks off",
                SpotForReadout.line("void_reclaimer:mech", 1.2, 0.72f, 2.16f, ORIGIN, ORIGIN.north(), true));
    }

    @Test
    void aFallbackSpotSaysNoneFitsTheBody() {
        assertEquals("  void_reclaimer:titan (scale 8.00, 4.80 x 14.40): none fits it; the two-block spot 10, 81, 10, above, 1.0 blocks off",
                SpotForReadout.line("void_reclaimer:titan", 8.0, 4.8f, 14.4f, ORIGIN, ORIGIN.above(), false));
    }

    @Test
    void noSpotSaysSo() {
        assertEquals("  void_reclaimer:drone (scale 0.40, 0.24 x 0.72): none free beside the block",
                SpotForReadout.line("void_reclaimer:drone", 0.4, 0.24f, 0.72f, ORIGIN, null, false));
    }

    @Test
    void eachSideIsNamed() {
        assertEquals("below", SpotForReadout.side(ORIGIN, ORIGIN.below(3)));
        assertEquals("south", SpotForReadout.side(ORIGIN, ORIGIN.south()));
        assertEquals("east", SpotForReadout.side(ORIGIN, ORIGIN.east()));
        assertEquals("west", SpotForReadout.side(ORIGIN, ORIGIN.west()));
    }
}
