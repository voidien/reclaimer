package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.terraform.SpireList;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class PlanetMarksTest {
    private static BlockPos in(int sector) {
        return new BlockPos(Sectors.minX(sector) + 10, 100, Sectors.minZ(sector) + 10);
    }

    @Test
    void aTowerAtWorkOverARuinedSectorIsInProgress() {
        SpireList spires = SpireList.EMPTY.with(new SpireList.Entry(in(4), 4, true)).with(new SpireList.Entry(in(6), 6, false));
        PlanetMarks marks = PlanetMarks.of(spires, MonolithList.EMPTY, SectorMap.NONE);
        assertTrue(marks.isWorking(4));
        assertFalse(marks.isWorking(6), "a tower standing idle is not progress");
        assertEquals(1, marks.inProgress());
        assertTrue(marks.hasTower(4) && marks.hasTower(6));
    }

    @Test
    void aRestoredSectorIsNeverInProgress() {
        SpireList spires = SpireList.EMPTY.with(new SpireList.Entry(in(4), 4, true));
        PlanetMarks marks = PlanetMarks.of(spires, MonolithList.EMPTY, SectorMap.NONE.with(4));
        assertFalse(marks.isWorking(4));
        assertEquals(0, marks.inProgress());
        assertTrue(marks.hasTower(4), "the tower still stands there");
    }

    @Test
    void onlyARaisedMonolithIsMarked() {
        MonolithList monoliths = MonolithList.EMPTY.with(new MonolithList.Entry(in(2), true, true)).with(new MonolithList.Entry(in(3), true, false));
        PlanetMarks marks = PlanetMarks.of(SpireList.EMPTY, monoliths, SectorMap.NONE);
        assertTrue(marks.hasMonolith(2));
        assertFalse(marks.hasMonolith(3));
    }

    @Test
    void bitsPastTheGridAreDropped() {
        PlanetMarks marks = new PlanetMarks(-1, -1, -1);
        assertEquals(Sectors.COUNT, marks.inProgress());
        assertFalse(marks.isWorking(Sectors.COUNT));
        assertFalse(marks.isWorking(Sectors.NONE));
    }
}
