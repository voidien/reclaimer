package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class CrashFxTest {
    @Test
    void severityRunsFromTheSafeSpeedToTheMorePastSpeed() {
        assertEquals(0.0, CrashFx.severity(4, 5, 150), 1e-9);
        assertEquals(0.0, CrashFx.severity(5, 5, 150), 1e-9);
        assertEquals(0.5, CrashFx.severity(77.5, 5, 150), 1e-9);
        assertEquals(1.0, CrashFx.severity(150, 5, 150), 1e-9);
        assertEquals(1.0, CrashFx.severity(400, 5, 150), 1e-9);
    }

    @Test
    void aHarderHitIsLouderAndDeeper() {
        assertTrue(CrashFx.volume(1) > CrashFx.volume(0));
        assertTrue(CrashFx.pitch(1) < CrashFx.pitch(0));
        assertEquals(0.5f, CrashFx.volume(0), 1e-6);
        assertEquals(1.1f, CrashFx.pitch(0), 1e-6);
    }

    @Test
    void aHarderHitThrowsMoreDebris() {
        assertEquals(3, CrashFx.debris(0));
        assertEquals(12, CrashFx.debris(1));
    }

    @Test
    void theBudgetIsNeverOverspent() {
        assertEquals(10, CrashFx.fits(10, 0, 240));
        assertEquals(4, CrashFx.fits(10, 236, 240));
        assertEquals(0, CrashFx.fits(10, 240, 240));
        assertEquals(0, CrashFx.fits(10, 300, 240));
    }

    @Test
    void neighbouringBlocksShareACrunchAndFarOnesDoNot() {
        assertEquals(CrashFx.cell(new BlockPos(0, 0, 0)), CrashFx.cell(new BlockPos(7, 7, 7)));
        assertNotEquals(CrashFx.cell(new BlockPos(0, 0, 0)), CrashFx.cell(new BlockPos(8, 0, 0)));
        assertNotEquals(CrashFx.cell(new BlockPos(-1, 0, 0)), CrashFx.cell(new BlockPos(0, 0, 0)));
    }
}
