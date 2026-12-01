package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * When a new hold keeps what the last one brought in ({@link BroughtIn.Ended#most}; known issue L62, the owner's answer
 * {@code n1201c-ki-ledge-drive}): on the same frame within two seconds of the last hold's end, and never on another frame or later.
 */
class BroughtInTest {
    private static final UUID SHIP = new UUID(1L, 1L);
    private static final UUID OTHER = new UUID(2L, 2L);

    @Test
    void theSameShipWithinTwoSecondsKeepsWhatTheLastHoldBroughtIn() {
        BroughtIn.Ended ended = new BroughtIn.Ended(SHIP, 0.25, 1_000L);
        assertEquals(0.25, ended.most(SHIP, 1_000L), "taken again on the tick it was let go");
        assertEquals(0.25, ended.most(SHIP, 1_000L + BroughtIn.KEPT_TICKS), "taken again at the two seconds");
        assertEquals(0.0, new BroughtIn.Ended(SHIP, 0.0, 1_000L).most(SHIP, 1_004L), "a body that had stood brings in nothing across a gap");
    }

    @Test
    void anotherShipOrALaterHoldCountsWhatItBrings() {
        BroughtIn.Ended ended = new BroughtIn.Ended(SHIP, 0.25, 1_000L);
        assertEquals(Double.POSITIVE_INFINITY, ended.most(SHIP, 1_000L + BroughtIn.KEPT_TICKS + 1), "past the two seconds");
        assertEquals(Double.POSITIVE_INFINITY, ended.most(OTHER, 1_001L), "a jump to another ship");
        assertEquals(Double.POSITIVE_INFINITY, ended.most(SHIP, 999L), "a time before the end, as a level's clock that went back");
    }

    @Test
    void twoSecondsAreFortyTicks() {
        assertEquals(40L, BroughtIn.KEPT_TICKS);
    }
}
