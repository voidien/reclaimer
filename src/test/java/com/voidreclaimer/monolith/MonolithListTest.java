package com.voidreclaimer.monolith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.earth.Sectors;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class MonolithListTest {
    private static BlockPos in(int sector) {
        return new BlockPos(Sectors.minX(sector) + 10, 100, Sectors.minZ(sector) + 10);
    }

    @Test
    void aSectorFindsItsOwnMonolith() {
        MonolithList list = MonolithList.EMPTY.with(new MonolithList.Entry(in(3), false, false)).with(new MonolithList.Entry(in(7), true, true));
        assertEquals(in(7), list.in(7).orElseThrow().pos());
        assertFalse(list.in(4).isPresent());
    }

    @Test
    void aNewRowReplacesTheOldOneForTheSameBlock() {
        MonolithList list = MonolithList.EMPTY.with(new MonolithList.Entry(in(3), false, false)).with(new MonolithList.Entry(in(3), true, true));
        assertEquals(List.of(new MonolithList.Entry(in(3), true, true)), list.monoliths());
    }

    @Test
    void goneMeansGone() {
        assertTrue(MonolithList.EMPTY.with(new MonolithList.Entry(in(3), false, false)).without(in(3)).monoliths().isEmpty());
    }
}
