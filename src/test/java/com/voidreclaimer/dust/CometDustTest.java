package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Comet Dust (docs/design/world-and-dust.md, "Exploration"): a built-in kind no generated cloud has, shown on the meter only once held. */
class CometDustTest {
    private static final List<DustKinds.Entry> ALL = DustKinds.builtinEntries();
    private static final List<DustKinds.Entry> WITHOUT_COMET = ALL.stream().filter(e -> !e.id().equals(DustKinds.COMET)).toList();

    @Test
    void cometDustIsBuiltInLastAndInNoGeneratedCloud() {
        assertEquals(5, ALL.size(), "the built-in kinds: " + ALL);
        assertEquals(DustKinds.COMET, ALL.get(4).id(), "Comet Dust sorts after the four cloud kinds");
        assertEquals(0.0, ALL.get(4).kind().cloudWeight());
        assertEquals(0, DustKinds.oneCloudIn(ALL, DustKinds.COMET));
        for (int i = 0; i < 1000; i++) {
            assertNotEquals(DustKinds.COMET, DustKinds.pick(ALL, i / 1000.0), "a roll of " + i / 1000.0 + " picked Comet Dust");
        }
    }

    @Test
    void existingWorldsKeepEveryCloudTheyHad() {
        for (long seed : new long[] {1234L, 99L, -5L}) {
            DustField with = new DustField(seed, null, ALL);
            DustField without = new DustField(seed, null, WITHOUT_COMET);
            int clouds = 0;
            for (int x = -6; x <= 6; x++) {
                for (int y = -2; y <= 2; y++) {
                    for (int z = -6; z <= 6; z++) {
                        assertEquals(without.cloudInCell(x, y, z), with.cloudInCell(x, y, z), "seed " + seed + ", cell " + x + " " + y + " " + z);
                        clouds += with.cloudInCell(x, y, z).isPresent() ? 1 : 0;
                    }
                }
            }
            assertTrue(clouds > 0, "seed " + seed + " made no cloud to compare");
        }
    }

    @Test
    void theMeterShowsCometDustOnlyWhileSomeIsHeld() {
        List<DustKinds.Entry> none = DustKinds.shown(ALL, DustData.EMPTY);
        assertEquals(WITHOUT_COMET, none, "with no Comet Dust held its row is left out");
        List<DustKinds.Entry> some = DustKinds.shown(ALL, DustData.EMPTY.with(DustKinds.COMET, 0.1f));
        assertEquals(ALL, some, "with some held every row shows, in order");
        assertSame(ALL, some, "nothing left out gives the same list");
        assertSame(WITHOUT_COMET, DustKinds.shown(WITHOUT_COMET, DustData.EMPTY), "cloud kinds always show, even with none held");
    }
}
