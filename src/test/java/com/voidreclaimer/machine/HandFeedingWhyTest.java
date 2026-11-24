package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** What a fluid container's click that moved nothing says ({@code HandFeeding.why}, row n1123l-bucket-no-room). */
class HandFeedingWhyTest {
    @Test
    void aFullBucketSaysNoRoomUnlessAllOfItFits() {
        assertEquals(HandFeeding.NO_ROOM, HandFeeding.why(1000, 1000, true, 140, 1000), "a bucket on 140 mB of a 1,000 mB tank");
        assertEquals(HandFeeding.NO_ROOM, HandFeeding.why(1000, 1000, true, 1, 1000), "a bucket on 1 mB");
        assertNull(HandFeeding.why(1000, 1000, true, 0, 1000), "a bucket that fits exactly had something to say");
        assertNull(HandFeeding.why(1000, 1000, true, 7000, 8000), "a bucket with exactly its room had something to say");
    }

    @Test
    void anotherFluidIsSaidBeforeTheRoom() {
        assertEquals(HandFeeding.OTHER_FLUID, HandFeeding.why(1000, 1000, false, 140, 1000));
        assertEquals(HandFeeding.OTHER_FLUID, HandFeeding.why(1000, 1000, false, 140, 8000), "room enough, but another fluid");
    }

    @Test
    void anEmptyBucketSaysTooLittleOnlyWhenThereIsSomeAndNotEnough() {
        assertEquals(HandFeeding.TOO_LITTLE, HandFeeding.why(0, 1000, true, 140, 1000));
        assertNull(HandFeeding.why(0, 1000, true, 0, 1000), "an empty bucket on an empty tank had something to say");
        assertNull(HandFeeding.why(0, 1000, true, 1000, 1000), "an empty bucket with a whole one to take had something to say");
    }

    @Test
    void amountsSetTheirThousandsApart() {
        assertEquals("140", HandFeeding.millibuckets(140));
        assertEquals("1,000", HandFeeding.millibuckets(1000));
        assertEquals("16,000", HandFeeding.millibuckets(16_000));
    }
}
