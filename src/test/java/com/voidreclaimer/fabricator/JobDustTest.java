package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.replicator.DustCost;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What of a job's dust the blocks paid, once the players' shares are taken off ({@link JobDust#blocksPart}): the rest goes back into a block. */
class JobDustTest {
    private static final UUID ANA = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BO = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private static DustCost metallic(float amount) {
        return DustCost.builder().add(DustKinds.METALLIC, amount).build();
    }

    @Test
    void aJobNoPlayerPaidForIsPaidByTheBlocksWhole() {
        DustCost dust = DustCost.of(5, 2, 0, 0);
        assertSame(dust, JobDust.blocksPart(dust, Map.of()));
    }

    @Test
    void whatPlayersPaidIsTakenOffWhatIsLeftIsTheBlocks() {
        DustCost dust = DustCost.of(5, 2, 0, 0);
        Map<UUID, DustCost> shares = Map.of(ANA, metallic(2), BO, DustCost.of(1, 2, 0, 0));
        DustCost blocks = JobDust.blocksPart(dust, shares);
        assertEquals(2f, blocks.get(DustKinds.METALLIC), 1e-6f, "5 less 2 and 1");
        assertEquals(0f, blocks.get(DustKinds.SILICATE), "all the silicate was a player's, so none is left to put in a block");
        assertTrue(!blocks.amounts().containsKey(DustKinds.SILICATE), "and the kind is not kept at zero");
    }

    @Test
    void everythingPaidByPlayersLeavesNothingForTheBlocks() {
        DustCost dust = DustCost.of(5, 0, 0, 0);
        assertTrue(JobDust.blocksPart(dust, Map.of(ANA, metallic(3), BO, metallic(2))).isFree());
    }

    @Test
    void aShareLargerThanTheDustNeverMakesAKindNegative() {
        DustCost dust = metallic(2);
        DustCost blocks = JobDust.blocksPart(dust, Map.of(ANA, metallic(5)));
        assertTrue(blocks.isFree(), "a save that says more than the job holds leaves the blocks nothing, not a debt: " + blocks);
    }

    @Test
    void aSliverOfFloatRoundingIsNoDust() {
        // 0.3 less 0.1 and 0.2 is a few billionths in floats: not worth a tank's room.
        DustCost blocks = JobDust.blocksPart(metallic(0.3f), Map.of(ANA, metallic(0.1f), BO, metallic(0.2f)));
        assertTrue(blocks.isFree(), "left " + blocks);
    }

    @Test
    void aShareOfAKindTheJobDidNotTakeIsIgnored() {
        DustCost blocks = JobDust.blocksPart(metallic(4), Map.of(ANA, DustCost.of(1, 0, 3, 0)));
        assertEquals(3f, blocks.get(DustKinds.METALLIC), 1e-6f);
        assertEquals(1, blocks.amounts().size(), "no ice appears from a share");
    }
}
