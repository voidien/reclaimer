package com.voidreclaimer.monolith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.earth.Sectors;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class HouseSitesTest {
    private static final int WIDEST = 7;

    @Test
    void noTwoSitesOverlapAndNoneTouchesTheMonolith() {
        List<int[]> taken = new ArrayList<>();
        taken.add(new int[] {-3, -3, 6, 6});
        Set<BlockPos> seen = new HashSet<>();
        for (int site = 0; site < HouseSites.count(); site++) {
            BlockPos offset = HouseSites.offset(site);
            assertTrue(seen.add(offset), "site " + site + " repeats " + offset);
            int x = offset.getX() - WIDEST / 2;
            int z = offset.getZ() - WIDEST / 2;
            assertTrue(HouseSites.clear(x, z, WIDEST, WIDEST, taken), "site " + site + " at " + offset + " overlaps another");
            taken.add(new int[] {x, z, WIDEST, WIDEST});
        }
    }

    @Test
    void aHouseStaysInItsSector() {
        int x = Sectors.minX(5) + 40;
        int z = Sectors.minZ(5) + 40;
        assertTrue(HouseSites.inSector(5, x, z, WIDEST, WIDEST));
        assertFalse(HouseSites.inSector(5, Sectors.minX(5) - 2, z, WIDEST, WIDEST), "over the sector's edge");
        assertFalse(HouseSites.inSector(5, Sectors.minX(5) + Sectors.SIZE - 3, z, WIDEST, WIDEST), "over the far edge");
        assertEquals(24, HouseSites.count());
    }
}
