package com.voidreclaimer.monolith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.monolith.MonolithShape;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class MonolithShapeTest {
    private static final MonolithShape BUILT_IN = new MonolithShape(ResourceLocation.fromNamespaceAndPath("test", "stone"),
            List.of(new MonolithShape.Layer(16, 2), new MonolithShape.Layer(6, 1), new MonolithShape.Layer(2, 0)));

    @Test
    void theBuiltInShapeIsFiveByFiveAndTwentyFourTall() {
        assertEquals(24, BUILT_IN.height());
        assertEquals(2, BUILT_IN.half());
        assertEquals(455, BUILT_IN.cells().size());
    }

    @Test
    void theMonolithsOwnBlockIsNotACell() {
        assertFalse(BUILT_IN.cells().contains(BlockPos.ZERO));
    }

    @Test
    void anOpenCellIsNotOneToFill() {
        BlockPos tunnel = new BlockPos(1, 0, 0);
        MonolithShape shape = new MonolithShape(ResourceLocation.fromNamespaceAndPath("test", "stone"), List.of(new MonolithShape.Layer(1, 1)), List.of(tunnel));
        assertFalse(shape.cells().contains(tunnel));
        assertFalse(shape.holds(tunnel));
        assertEquals(7, shape.cells().size());
    }

    @Test
    void theSkinIsTheOutsideOfEachLayer() {
        assertTrue(BUILT_IN.surface(new BlockPos(2, 0, 1)));
        assertFalse(BUILT_IN.surface(new BlockPos(1, 0, 1)), "inside the wide layers");
        assertTrue(BUILT_IN.surface(new BlockPos(1, 20, 0)), "the same place is outside a narrower layer");
    }

    @Test
    void holdsSaysTheSameAsTheCells() {
        List<BlockPos> cells = BUILT_IN.cells();
        for (int x = -4; x <= 4; x++) {
            for (int y = -1; y <= 25; y++) {
                for (int z = -4; z <= 4; z++) {
                    BlockPos cell = new BlockPos(x, y, z);
                    assertEquals(cells.contains(cell), BUILT_IN.holds(cell), "at " + cell);
                }
            }
        }
    }

    @Test
    void cellsRunFromTheBottomUp() {
        List<BlockPos> cells = BUILT_IN.cells();
        for (int i = 1; i < cells.size(); i++) {
            assertTrue(cells.get(i).getY() >= cells.get(i - 1).getY(), "cell " + i + " went down");
        }
        assertEquals(23, cells.get(cells.size() - 1).getY());
    }
}
