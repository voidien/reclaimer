package com.voidreclaimer.nanite;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class GhostPrintTest {
    private static final List<AABB> BODY = List.of(new AABB(10.2, 64.0, 20.2, 11.4, 66.0, 20.8));

    @Test
    void everyCellFromTheFeetUpWaits() {
        assertTrue(GhostPrint.overBody(new BlockPos(10, 64, 20), BODY));
        assertTrue(GhostPrint.overBody(new BlockPos(10, 90, 20), BODY), "the way out goes on to the top");
        assertTrue(GhostPrint.overBody(new BlockPos(11, 70, 20), BODY), "a wide body stands in two columns");
    }

    @Test
    void theRestPrints() {
        assertFalse(GhostPrint.overBody(new BlockPos(10, 63, 20), BODY), "under the feet");
        assertFalse(GhostPrint.overBody(new BlockPos(12, 64, 20), BODY), "beside it");
        assertFalse(GhostPrint.overBody(new BlockPos(10, 64, 21), BODY), "beside it");
    }

    @Test
    void everyBoxOfABigBodyCounts() {
        List<AABB> big = List.of(new AABB(0, 0, 0, 1, 1, 1), new AABB(30, 40, 30, 31, 41, 31));
        assertTrue(GhostPrint.overBody(new BlockPos(30, 50, 30), big));
    }
}
