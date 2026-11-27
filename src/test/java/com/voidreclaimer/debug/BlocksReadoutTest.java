package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The words of {@code debug blocks}. */
class BlocksReadoutTest {
    private static final BlockPos FROM = new BlockPos(1721, -281, -3748);
    private static final BlockPos TO = new BlockPos(1731, -276, -3744);

    @Test
    void aBlockReadsAsItsPlaceItsIdItsStateAndItsSpeed() {
        assertEquals("1728 -279 -3746 create:belt [part=middle,slope=horizontal] speed -16.0",
                BlocksReadout.line(new BlocksReadout.Found(new BlockPos(1728, -279, -3746), "create:belt", "part=middle,slope=horizontal", -16f)));
        assertEquals("1723 -276 -3746 void_reclaimer:asteroid_metallic", BlocksReadout.line(new BlocksReadout.Found(new BlockPos(1723, -276, -3746), "void_reclaimer:asteroid_metallic", "", null)));
    }

    @Test
    void anOverstressedBlockSaysSoWithItsStressOfItsCapacityInPlaceOfTheSpeedItSaved() {
        assertEquals("1723 -277 -3746 create:mechanical_mixer overstressed, 352 of 230.4 SU", BlocksReadout.line(new BlocksReadout.Found(
                new BlockPos(1723, -277, -3746), "create:mechanical_mixer", "", 32f, new BlocksReadout.Stress(352f, 230.4f))));
    }

    @Test
    void aFewBlocksAreListedUnderAHeadLine() {
        List<String> lines = BlocksReadout.lines(FROM, TO, 330, List.of(new BlocksReadout.Found(new BlockPos(1723, -279, -3746), "create:basin", "facing=down", null)));
        assertEquals(List.of("1 block in 1721 -281 -3748 to 1731 -276 -3744 (330 cells):", "1723 -279 -3746 create:basin [facing=down]"), lines);
    }

    @Test
    void anEmptyBoxSaysSo() {
        assertEquals(List.of("No block but air in 1721 -281 -3748 to 1731 -276 -3744 (330 cells)"), BlocksReadout.lines(FROM, TO, 330, List.of()));
    }

    @Test
    void tooManyBlocksAreCountedByBlockMostFirst() {
        List<BlocksReadout.Found> found = new ArrayList<>();
        for (int i = 0; i < BlocksReadout.MOST_LINES; i++) {
            found.add(new BlocksReadout.Found(new BlockPos(i, 0, 0), "minecraft:stone", "", null));
        }
        found.add(new BlocksReadout.Found(new BlockPos(0, 1, 0), "create:shaft", "axis=x", 16f));
        List<String> lines = BlocksReadout.lines(FROM, TO, 330, found);
        assertTrue(lines.get(0).startsWith("151 blocks in ") && lines.get(0).endsWith("too many to list one a line: by block"), lines.get(0));
        assertEquals(List.of("150 minecraft:stone", "1 create:shaft"), lines.subList(1, lines.size()));
    }
}
