package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import org.junit.jupiter.api.Test;

/** Dust that waits in a body: what goes into a reserve and what stays, with nothing lost and nothing over the limit ({@link LeftDust}). */
class LeftDustTest {
    @Test
    void aSmallerReserveKeepsWhatItCanHoldAndTheRestIsOver() {
        DustData all = DustData.of(500f, 200f, 0f, 200.5f);
        DustData kept = all.upTo(200f);
        DustData rest = all.over(200f);
        assertEquals(DustData.of(200f, 200f, 0f, 200f), kept);
        assertEquals(DustData.of(300f, 0f, 0f, 0.5f), rest);
        assertEquals(all, kept.plus(rest));
        assertTrue(all.over(500f).amounts().isEmpty(), "dust left over with room for all of it");
    }

    @Test
    void waitingDustPoursInOnlyAsFarAsThereIsRoomKindByKind() {
        LeftDust.Poured poured = LeftDust.pour(DustData.of(150f, 0f, 200f, 0f), DustData.of(100f, 30f, 40f, 0f), 200f);
        assertEquals(DustData.of(200f, 30f, 200f, 0f), poured.reserve());
        assertEquals(DustData.of(50f, 0f, 40f, 0f), poured.left());
    }

    /** A reserve already over its limit (a compressor taken off) is not cut down by a pour. */
    @Test
    void aReserveOverItsLimitStaysAsItIs() {
        LeftDust.Poured poured = LeftDust.pour(DustData.of(900f, 0f, 0f, 0f), DustData.of(10f, 10f, 0f, 0f), 200f);
        assertEquals(DustData.of(900f, 10f, 0f, 0f), poured.reserve());
        assertEquals(DustData.of(10f, 0f, 0f, 0f), poured.left());
        assertEquals(910f, poured.reserve().get(DustKinds.METALLIC) + poured.left().get(DustKinds.METALLIC));
    }
}
