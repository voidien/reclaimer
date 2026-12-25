package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.debug.RedstoneLinksReadout.Facts;
import com.voidreclaimer.debug.RedstoneLinksReadout.Other;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The words of {@code debug redstonelinks}. */
class RedstoneLinksReadoutTest {
    private static final Other OWN = new Other("void_reclaimer:hull_link", new BlockPos(1, 2, 3), null, 0, true, 0);

    @Test
    void eachOtherSaysWhereItIsAndWhetherItIsInReach() {
        List<Other> others = List.of(new Other("create:redstone_link", new BlockPos(9, 2, 3), null, 8, false, 15),
                new Other("void_reclaimer:hull_link", new BlockPos(4, 5, 6), "Ferry", 300, false, 7),
                new Other("void_reclaimer:hull_link", new BlockPos(7, 8, 9), null, -1, true, 0));
        assertEquals(List.of("void_reclaimer:hull_link at 1, 2, 3, on a + b",
                "  receives 0; links reach 256 blocks",
                "  others on its two items: 3, 1 of them sending in reach",
                "  - create:redstone_link at 9, 2, 3: sends 15, 8.0 blocks away, in reach",
                "  - void_reclaimer:hull_link at 4, 5, 6 aboard Ferry: sends 7, 300.0 blocks away, OUT OF REACH",
                "  - void_reclaimer:hull_link at 7, 8, 9: receives 0, its vessel is not loaded"), RedstoneLinksReadout.lines(new Facts(OWN, "a + b", 256, others)));
    }

    @Test
    void aLongListIsCut() {
        List<String> lines = RedstoneLinksReadout.lines(new Facts(OWN, "a + b", 256, Collections.nCopies(RedstoneLinksReadout.SHOWN + 3, OWN)));
        assertEquals(3 + RedstoneLinksReadout.SHOWN + 1, lines.size());
        assertEquals("  and 3 further off", lines.getLast());
        assertEquals("  others on its two items: none loaded", RedstoneLinksReadout.lines(new Facts(OWN, "a + b", 256, List.of())).getLast());
    }
}
