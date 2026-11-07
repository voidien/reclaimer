package com.voidreclaimer.terraform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.earth.Sectors;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SpireListTest {
    private static BlockPos in(int sector) {
        return new BlockPos(Sectors.minX(sector) + 10, 100, Sectors.minZ(sector) + 10);
    }

    @Test
    void towersAndWorkAreOneBitPerSector() {
        SpireList list = SpireList.EMPTY
                .with(new SpireList.Entry(in(2), 2, false))
                .with(new SpireList.Entry(in(5), 5, true))
                .with(new SpireList.Entry(in(5).east(40), 5, false));
        assertEquals(1 << 2 | 1 << 5, list.towers());
        assertEquals(1 << 5, list.working(), "one tower at work is enough for its sector");
    }

    @Test
    void aRowOffThePlanetMarksNothing() {
        SpireList list = SpireList.EMPTY.with(new SpireList.Entry(BlockPos.ZERO, Sectors.NONE, true));
        assertEquals(0, list.towers());
        assertEquals(0, list.working());
    }

    @Test
    void aNewRowReplacesTheOldOneForTheSameBlock() {
        SpireList list = SpireList.EMPTY.with(new SpireList.Entry(in(3), 3, false)).with(new SpireList.Entry(in(3), 3, true));
        assertEquals(List.of(new SpireList.Entry(in(3), 3, true)), list.spires());
        assertTrue(list.without(in(3)).spires().isEmpty());
    }
}
